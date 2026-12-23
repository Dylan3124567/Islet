package dylan.islet.coop;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.mojang.brigadier.arguments.StringArgumentType;
import dylan.islet.Chat;
import dylan.islet.Islet;
import dylan.islet.Settings;
import dylan.islet.coop.local.Languages;
import dylan.islet.inventory.Commands;
import dylan.islet.popups.Invite;
import dylan.islet.popups.Social;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;

//a chat for the co-op that doesnt go through hypixel, so nothing gets filtered. only who has the code can read it
public class Coop {
    private static final Path PATH = FabricLoader.getInstance().getConfigDir().resolve("islet").resolve("coop.json"); //not in the settings, people share those
    private static final Gson GSON = new Gson();
    private static final int KEEP = 300;
    private static final int FRESH = 60_000; //ms, older ones came while you were away
    private static final int SAVE_EVERY = 200; //ticks
    private static final int SECONDS = 10; //a message stays up for
    //what the invite looks like in hypixels own co-op chat
    private static final Pattern INVITE = Pattern.compile("^Co-op > (?:\\[[^]]+] ?)?(\\w{1,16})(?: \\[[^]]+])?: islet chat ([A-Z2-7-]{20,30})$");

    public static CoopSettings settings;
    private static final List<Line> lines = new ArrayList<>();
    private static Room room;
    private static Room archiving;
    private static String last = ""; //the newest message we got from the relay
    private static Relay relay;
    private static String connected = "";
    private static boolean dirty;
    private static int ticks;
    private static int unread;
    private static int missed;
    private static Screen pending;
    private static Runnable later;
    private static int wait;

    public static void setup() {
        settings = Settings.add("coop", new CoopSettings());
        load();
        Chat.take((text, plain) -> invited(plain));
        ClientTickEvents.END_CLIENT_TICK.register(Coop::tick);
        ClientLifecycleEvents.CLIENT_STOPPING.register(mc -> {
            save();
            if (relay != null) relay.close();
            Archive.IO.close();
        });
        ClientCommandRegistrationCallback.EVENT.register((commands, access) -> commands.register(
            ClientCommands.literal("islet").then(ClientCommands.literal("chat")
                .executes(run -> {
                    pending = new CoopScreen();
                    return 1;
                })
                .then(ClientCommands.literal("archive").executes(run -> {
                    Archive.open();
                    return 1;
                }))
                .then(ClientCommands.literal("join").then(ClientCommands.argument("code", StringArgumentType.greedyString()).executes(run -> {
                    Room found = Room.read(StringArgumentType.getString(run, "code"));
                    if (found != null && !found.equals(room)) join(found);
                    pending = new CoopScreen();
                    return 1;
                }))))
        ));
    }

    private static void tick(Minecraft mc) {
        Room wanted = settings.archive ? room : null;
        if (wanted != archiving) {
            archiving = wanted;
            if (wanted != null) for (Line line : lines) Archive.capture(wanted, line);
        }
        //the chat screen closes itself after a command, so ours opens on the next tick
        if (pending != null && !(mc.gui.screen() instanceof ChatScreen)) {
            mc.gui.setScreen(pending);
            pending = null;
        }
        if (later != null && --wait <= 0) {
            Runnable run = later;
            later = null;
            run.run();
        }
        if (++ticks % 20 == 0) {
            if (!(mc.gui.screen() instanceof dylan.islet.ui.SettingsScreen)) connect();
            languages(mc);
        }
        if (ticks % SAVE_EVERY == 0) save();
        if (missed > 0 && ticks % 40 == 0) {
            card("", Component.translatable(missed == 1 ? "islet.coop.missedOne" : "islet.coop.missed", missed));
            missed = 0;
        }
    }

    private static void languages(Minecraft mc) {
        Languages.tick();
        if (!settings.local) {
            if (mc.gui.screen() != null) return;
            if (settings.translate && lines.stream().anyMatch(line -> (line.local || line.receivedLocal && line.translating) && !mine(line) && !line.text.isEmpty() && Translate.foreign(line))) return;
            Languages.forget();
            return;
        }
        if (!settings.translate) return;
        for (Line line : lines) {
            if (!mine(line) && !line.text.isEmpty() && Translate.foreign(line)) Languages.need(Translate.code(line.lang), Translate.mine(), Translate.name(line.lang));
        }
    }

    static boolean offline(Line line) {
        if (settings.local && !line.receivedLocal) {
            line.receivedLocal = true;
            dirty = true;
        }
        return line.local || line.receivedLocal;
    }

    static void soon(int ticks, Runnable run) {
        later = run;
        wait = ticks;
    }

    //also when the room or the server changed in the settings
    private static void connect() {
        String wanted = settings.enabled && room != null ? settings.server + " " + room.code() : "";
        if (wanted.equals(connected)) {
            if (relay != null) relay.check();
            return;
        }
        connected = wanted;
        if (relay != null) relay.close();
        relay = null;
        if (wanted.isEmpty() || !Relay.valid(settings.server)) return;
        Room now = room;
        relay = new Relay(settings.server, now.topic(), last, (id, time, sealed, file) -> Minecraft.getInstance().execute(() -> {
            if (now == room && wanted.equals(connected)) hear(id, time, sealed, file);
        }));
    }

    private static void hear(String id, long time, String sealed, String file) {
        last = id;
        dirty = true;
        String plain = room.open(sealed);
        Line line = plain == null ? null : Line.unpack(plain, time);
        if (line == null) return;
        for (Line old : lines) {
            if (!old.id.equals(line.id)) continue;
            if (!old.who.equals(line.who)) return;
            old.local |= line.local;
            if (old.picture() && !file.isEmpty()) {
                old.url = file;
                old.gone = false;
            }
            if (!old.sent) {
                old.sent = true;
                Archive.capture(room, old);
            }
            old.failed = false;
            return;
        }
        line.url = file;
        line.gone = line.picture() && file.isEmpty();
        add(line);
        if (line.picture()) Pictures.fetch(line, room);
        if (mine(line)) return; //from another computer
        line.receivedLocal = settings.local;
        boolean open = Minecraft.getInstance().gui.screen() instanceof CoopScreen;
        if (!open) unread++;
        boolean fresh = System.currentTimeMillis() - time < FRESH;
        if (settings.translate && !line.joined() && Translate.foreign(line)) Translate.ask(line, () -> arrived(line, fresh));
        else arrived(line, fresh);
    }

    private static void arrived(Line line, boolean fresh) {
        if (!lines.contains(line)) return;
        dirty = true;
        if (!settings.popups || Minecraft.getInstance().gui.screen() instanceof CoopScreen) return;
        if (!fresh) missed++;
        else if (line.joined()) card(line.name, Component.translatable("islet.coop.joined", line.name));
        else card(line.name, Component.literal(line.name).withStyle(ChatFormatting.LIGHT_PURPLE), line.text.isEmpty() ? Component.translatable("islet.coop.sentPicture") : Emoji.text(shown(line)));
    }

    private static void card(String who, Component... text) {
        Social.add(new Invite(who, List.of(text), List.of(new Invite.Choice("reply", "/islet chat")), SECONDS));
    }

    public static String shown(Line line) {
        return line.translated.isEmpty() || !settings.translate ? line.text : line.translated;
    }

    private static void add(Line line) {
        //the order they come in is right, the relays clock only knows seconds
        if (!lines.isEmpty()) line.time = Math.max(line.time, lines.getLast().time);
        lines.add(line);
        Archive.capture(room, line);
        while (lines.size() > KEEP) Pictures.forget(lines.removeFirst());
        dirty = true;
    }

    private static Line write(String text) {
        var user = Minecraft.getInstance().getUser();
        Line line = new Line(user.getProfileId(), user.getName(), Minecraft.getInstance().getLanguageManager().getSelected(), Line.clean(text));
        line.local = settings.local;
        return line;
    }

    public static void send(String text) {
        Line line = write(text);
        add(line);
        post(line);
    }

    static void send(String text, Pictures.Attachment picture) {
        Line line = write(text);
        Room now = room;
        line.wide = picture.width();
        line.high = picture.height();
        Util.ioPool().execute(() -> {
            try {
                Pictures.keep(line, picture.data());
                Minecraft.getInstance().execute(() -> {
                    if (now != room) {
                        Pictures.forget(line);
                        return;
                    }
                    add(line);
                    post(line);
                });
            } catch (IOException e) {
                Islet.LOG.warn("couldnt store a chat picture", e);
                Minecraft.getInstance().execute(() -> {
                    if (now == room) card("", Component.translatable("islet.coop.saveFailed"));
                });
            }
        });
    }

    //again for one that didnt make it
    public static void post(Line line) {
        if (!lines.contains(line)) return;
        line.local |= settings.local;
        dirty = true;
        line.failed = relay == null;
        if (relay == null) return;
        byte[] file = null;
        try {
            if (line.picture()) file = room.seal(Files.readAllBytes(Pictures.file(line)));
        } catch (IOException e) {
            Islet.LOG.warn("the picture of a message is missing", e);
            line.failed = true;
            return;
        }
        relay.send(room.seal(line.pack()), file, code -> Minecraft.getInstance().execute(() -> {
            if (!lines.contains(line)) return;
            //The relay can echo the message before its HTTP response times out.
            if (!line.sent && code == 200) {
                line.sent = true;
                Archive.capture(room, line);
            }
            line.failed = !line.sent;
            dirty = true;
        }));
    }

    public static boolean mine(Line line) {
        return line.who.equals(Minecraft.getInstance().getUser().getProfileId());
    }

    public static void make() {
        join(Room.make());
    }

    public static void join(Room next) {
        leave();
        room = next;
        connect();
        send("");
    }

    public static void leave() {
        Languages.reset();
        room = null;
        last = "";
        unread = 0;
        missed = 0;
        Pictures.forget(lines);
        lines.clear();
        dirty = true;
        connect();
    }

    //through hypixels co-op chat, only the co-op can read that
    public static boolean invite() {
        return Commands.run("/cc islet chat " + room.shown());
    }

    private static boolean invited(String plain) {
        Matcher m = INVITE.matcher(plain);
        if (!settings.enabled || !m.matches()) return false;
        Room found = Room.read(m.group(2));
        if (found == null) return false;
        if (found.equals(room) || m.group(1).equals(Minecraft.getInstance().getUser().getName())) return true;
        Social.add(new Invite(m.group(1), List.of(Component.translatable("islet.coop.invited", m.group(1))),
            List.of(new Invite.Choice("join", "/islet chat join " + found.shown()), new Invite.Choice("later", "")), 300));
        return true;
    }

    public static Room room() {
        return room;
    }

    public static List<Line> lines() {
        return lines;
    }

    public static boolean online() {
        return relay != null && relay.online();
    }

    public static int unread() {
        return unread;
    }

    public static void read() {
        unread = 0;
    }

    //everybody who wrote something or joined, the last one first
    public static Map<UUID, String> members() {
        Map<UUID, String> found = new LinkedHashMap<>();
        for (Line line : lines.reversed()) found.putIfAbsent(line.who, line.name);
        return found;
    }

    private static void load() {
        JsonObject json = Settings.read(PATH);
        try {
            if (json.has("code")) room = Room.read(json.get("code").getAsString());
            if (room == null) return;
            if (json.has("last") && json.get("last").isJsonPrimitive() && json.get("last").getAsString().matches("[A-Za-z0-9_-]{1,128}"))
                last = json.get("last").getAsString();
            if (!json.has("lines")) return;
            var history = json.getAsJsonArray("lines");
            for (int i = Math.max(0, history.size() - KEEP); i < history.size(); i++) {
                try {
                    Line line = GSON.fromJson(history.get(i), Line.class);
                    if (line == null || !line.valid()) continue;
                    if (!line.translated.isEmpty()) Translate.put(line, line.translated);
                    if (!Relay.sameServer(settings.server, line.url)) {
                        line.url = "";
                        if (line.picture()) line.gone = !Files.isRegularFile(Pictures.file(line));
                    }
                    line.failed |= !line.sent;
                    lines.add(line);
                } catch (RuntimeException e) {
                    Islet.LOG.warn("skipped a damaged chat message", e);
                }
            }
        } catch (RuntimeException e) {
            Islet.LOG.warn("couldnt read the co-op chat", e);
        }
    }

    private static void save() {
        if (!dirty) return;
        JsonObject json = new JsonObject();
        if (room != null) json.addProperty("code", room.shown());
        json.addProperty("last", last);
        json.add("lines", GSON.toJsonTree(lines));
        dirty = !Settings.write(PATH, json.toString());
    }
}
