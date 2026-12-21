package dylan.islet.test;

import com.mojang.blaze3d.platform.InputConstants;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import dylan.islet.GitHub;
import dylan.islet.Updates;
import dylan.islet.coop.Coop;
import dylan.islet.coop.CoopScreen;
import dylan.islet.coop.Line;
import dylan.islet.coop.Pictures;
import dylan.islet.coop.Room;
import dylan.islet.coop.Translate;
import dylan.islet.coop.local.Languages;
import dylan.islet.inventory.Commands;
import dylan.islet.popups.Social;
import dylan.islet.ui.SettingsScreen;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.Version;
import net.fabricmc.loader.api.VersionParsingException;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.network.chat.Component;

//the co-op chat with a relay, a translator and a github of our own, nothing leaves this computer
public class CoopTest implements FabricClientGameTest {
    private static final Map<String, String> WORDS = Map.of(
        "oi! vc tem uma galinha aí?", "hi! do you have a chicken there?",
        "achei um monte de diamante na caverna, vem me ajudar a pegar antes que eu morra de novo kkkk", "I found a lot of diamonds in the cave, come help me get them before I die again lol",
        "bora fazer a masmorra?", "let's do the dungeon?");

    private record Heard(String id, String topic, String body, byte[] file) {
    }

    private final List<Heard> heard = new CopyOnWriteArrayList<>();
    private final List<HttpExchange> open = new CopyOnWriteArrayList<>();
    private volatile boolean full;
    private volatile String asked = "";
    private final Map<String, byte[]> releases = new ConcurrentHashMap<>();
    private volatile boolean broken;

    @Override
    public void runTest(ClientGameTestContext context) {
        if (!Replay.wanted(this)) return;
        HttpServer server;
        try {
            server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        } catch (IOException e) {
            throw new AssertionError(e);
        }
        server.createContext("/", this::relay);
        server.createContext("/get", this::translate);
        server.createContext("/file/", this::file);
        server.createContext("/releases/", this::release);
        server.createContext("/download/", this::download);
        server.setExecutor(Executors.newCachedThreadPool(work -> {
            Thread thread = new Thread(work);
            thread.setDaemon(true);
            return thread;
        }));
        server.start();
        String url = "http://127.0.0.1:" + server.getAddress().getPort();
        codes();
        try (var world = context.worldBuilder().create()) {
            world.getConnection().waitForChunksRender();
            context.getInput().resizeWindow(1600, 900);
            context.runOnClient(mc -> {
                mc.options.guiScale().set(3);
                mc.resizeGui();
                dylan.islet.Skyblock.set(true);
                Coop.settings.server = url;
                Translate.url = url + "/get";
                GitHub.url = url + "/releases/";
                Commands.run("/islet chat");
            });
            context.waitTicks(10);
            context.takeScreenshot("coop_lobby");
            chat(context);
            pictures(context);
            away(context);
            invited(context);
            local(context);
            updates();
            context.runOnClient(mc -> {
                Coop.leave();
                dylan.islet.Skyblock.set(false);
            });
        } finally {
            server.stop(0);
        }
    }

    private static void codes() {
        Room room = Room.make();
        String sealed = room.seal("olá ✿");
        check(room.open(sealed).equals("olá ✿"), "a message came back different");
        check(Room.make().open(sealed) == null, "a stranger could read it");
        check(room.equals(Room.read(" " + room.shown().toLowerCase() + " ")), "the code didnt survive copying");
        check(Room.read("hello") == null, "hello is not a code");
        check(!room.topic().contains(room.code()), "the topic has the code in it");
        check(Line.unpack("{\"name\":\"x y\"}", 0) == null, "took a broken message");
    }

    private void chat(ClientGameTestContext context) {
        context.runOnClient(mc -> {
            Coop.make();
            mc.gui.setScreen(new CoopScreen());
        });
        wait(context, "never got online", () -> Coop.online());
        context.waitTicks(20);
        context.takeScreenshot("coop_alone");
        double[] invite = context.computeOnClient(mc -> {
            var screen = mc.gui.screen();
            double scale = mc.getWindow().getGuiScale();
            return new double[] {(screen.width / 2 + 120) * scale, ((screen.height - Math.clamp(screen.height - 24, 150, 260)) / 2 + 15) * scale};
        });
        context.getInput().setCursorPos(invite[0], invite[1]);
        context.waitTicks(2);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(3);
        context.takeScreenshot("coop_code");
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        friend("", false);
        friend("oi! vc tem uma galinha aí?", false);
        wait(context, "no translation", () -> Coop.lines().size() == 3 && !Coop.lines().get(2).translated.isEmpty());
        check(!asked.contains("Robin"), "the translator got a name");
        context.getInput().typeChars("yeah lol, why do you need a damn chicken");
        context.getInput().pressKey(InputConstants.KEY_RETURN);
        wait(context, "my message never got there", () -> Coop.lines().size() == 4 && Coop.lines().get(3).sent);
        Heard mine = heard.getLast();
        check(!mine.body().contains("chicken") && context.computeOnClient(mc -> Coop.room().open(mine.body())).contains("damn chicken"), "the relay got something else");
        friend("achei um monte de diamante na caverna, vem me ajudar a pegar antes que eu morra de novo kkkk", false);
        friend("kkkk", false);
        friend("this one is from a stranger", true);
        wait(context, "the others never got here", () -> Coop.lines().size() == 6 && !Coop.lines().get(4).translated.isEmpty());
        full = true;
        context.getInput().typeChars("omw");
        context.getInput().pressKey(InputConstants.KEY_RETURN);
        wait(context, "a full relay went unnoticed", () -> Coop.lines().getLast().failed);
        full = false;
        context.waitTicks(20);
        check(Coop.lines().get(5).text.equals("kkkk"), "the messages are in the wrong order");
        check(Coop.lines().stream().noneMatch(line -> line.text.contains("stranger")), "a stranger got in");
        context.takeScreenshot("coop_chat");
        Line retry = Coop.lines().getLast();
        context.runOnClient(mc -> Coop.post(retry));
        wait(context, "a full relay prevented retry", () -> retry.sent && !retry.failed);
        emojis(context);
    }

    private void emojis(ClientGameTestContext context) {
        var input = context.getInput();
        input.typeChars("go :heart: !");
        input.pressKey(InputConstants.KEY_LEFT);
        click(context, 208, 1);
        context.waitTicks(3);
        context.takeScreenshot("coop_emoji_picker");
        context.runOnClient(mc -> {
            var screen = mc.gui.screen();
            int tall = Math.clamp(screen.height - 24, 150, 260);
            var shiftClick = new MouseButtonEvent(screen.width / 2 - 150 + 69, (screen.height - tall) / 2 + tall - 70,
                new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, InputConstants.MOD_SHIFT));
            check(screen.mouseClicked(shiftClick, false), "Shift-click missed the picker");
        });
        click(context, 69, 2);
        String message = "go ❤ 😂😂!";
        check(context.computeOnClient(mc -> mc.gui.screen().getFocused() instanceof EditBox box && box.getValue().equals(message)), "emoji did not insert at cursor");
        input.pressKey(InputConstants.KEY_RETURN);
        wait(context, "emoji message not sent", () -> Coop.lines().getLast().text.equals(message) && Coop.lines().getLast().sent);
        check(Coop.room().open(heard.getLast().body()).contains(message), "emoji lost in transit");
        input.typeChars("draft");
        input.pressKey(InputConstants.KEY_UP);
        check(context.computeOnClient(mc -> ((EditBox) mc.gui.screen().getFocused()).getValue().equals(message)), "failed to recall emoji");
        input.pressKey(InputConstants.KEY_DOWN);
        context.runOnClient(mc -> {
            EditBox box = (EditBox) mc.gui.screen().getFocused();
            check(box.getValue().equals("draft"), "lost draft");
            box.setValue("a".repeat(Line.LONGEST - 1));
        });
        click(context, 208, 1);
        input.pressKey(InputConstants.KEY_RIGHT); //wink
        input.pressKey(InputConstants.KEY_RETURN);
        context.runOnClient(mc -> {
            EditBox box = (EditBox) mc.gui.screen().getFocused();
            check(box.getValue().equals("a".repeat(Line.LONGEST - 1)), "split a surrogate pair");
            box.setHighlightPos(Line.LONGEST - 2);
        });
        input.pressKey(InputConstants.KEY_RETURN);
        context.runOnClient(mc -> {
            EditBox box = (EditBox) mc.gui.screen().getFocused();
            check(box.getValue().equals("a".repeat(Line.LONGEST - 2) + "😉"), "failed to replace selection at limit");
            box.setValue("");
        });
        context.waitTicks(3);
        context.takeScreenshot("coop_emoji_chat");
    }

    //with the chat closed a message is a card, and J opens the chat
    private void away(ClientGameTestContext context) {
        context.runOnClient(mc -> mc.gui.setScreen(null));
        friend("bora fazer a masmorra?", false);
        wait(context, "no popup", Social::busy);
        context.waitTicks(25);
        check(Coop.unread() == 1, "unread is " + Coop.unread());
        context.takeScreenshot("coop_popup");
        context.getInput().pressKey(InputConstants.KEY_J);
        context.waitTicks(10);
        check(context.computeOnClient(mc -> mc.gui.screen() instanceof CoopScreen) && Coop.unread() == 0, "J didnt open the chat");
    }

    private void invited(ClientGameTestContext context) {
        Room room = Room.make();
        context.runOnClient(mc -> {
            Coop.leave();
            mc.gui.setScreen(null);
            Social.clear();
            mc.gui.hud.getChat().clearMessages(true);
            mc.gui.chatListener().handleSystemMessage(Component.literal("§bCo-op > §a[VIP] Robin§f: islet chat " + room.shown()), true);
        });
        context.waitTicks(25);
        context.takeScreenshot("coop_invited");
        context.getInput().pressKey(InputConstants.KEY_J);
        context.waitTicks(10);
        check(room.equals(Coop.room()), "J didnt join");
    }

    //The first message has to wait for its pack. With no fixtures, exercise the broken pack path.
    private void local(ClientGameTestContext context) {
        String real = System.getenv("ISLET_LANGUAGES");
        String name = "translate-pb_en-1_9_islet.argosmodel";
        String reverse = "translate-en_pb-1_9_islet.argosmodel";
        try {
            releases.put(name, real == null ? new byte[3_000_000] : Files.readAllBytes(Path.of(real, name)));
            releases.put(reverse, real == null ? new byte[3_000_000] : Files.readAllBytes(Path.of(real, reverse)));
        } catch (IOException e) {
            throw new AssertionError(e);
        }
        String before = asked;
        Path file = FabricLoader.getInstance().getConfigDir().resolve("islet/languages").resolve(name);
        context.runOnClient(mc -> {
            Social.clear();
            Coop.settings.local = true;
        });
        friend("vc viu quanto ta custando a picareta?", false);
        wait(context, "never started to download", () -> Languages.done() > 0.3);
        context.takeScreenshot("coop_download");
        wait(context, "the language never got here", () -> Files.exists(file));
        wait(context, "first local message stalled", () -> !Coop.lines().getLast().translating);
        check(Coop.lines().getLast().translated.equals(real == null ? "" : "did you see how much the pickaxe is costing?"), "first message missed the local translator");
        context.waitTicks(20);
        context.takeScreenshot("coop_downloaded");
        int count = Coop.lines().size();
        friend("eu coloquei os diamantes no baú kkkk ;-;", false);
        wait(context, "second translation stalled", () -> Coop.lines().size() > count && !Coop.lines().getLast().translating);
        if (real != null) {
            check(Coop.lines().getLast().translated.equals("I put the diamonds in the chest lmao ;-;"), "it says " + Coop.lines().getLast().translated);
            for (String text : List.of("vc viu quanto ta custando a picareta?", "pega o Hyperion no bau. eu to na ilha, vc vem?", "😂 morri de novo")) friend(text, false);
            wait(context, "stopped translating", () -> Coop.lines().size() == count + 4 && !Coop.lines().getLast().translated.isEmpty());
            context.waitTicks(10);
            context.takeScreenshot("coop_local");
        } else {
            check(Coop.lines().getLast().translated.isEmpty(), "a broken pack changed the original");
        }
        Line both = new Line(UUID.randomUUID(), "Robin", "pt_br", "morri de novo kkkkkk");
        both.local = true;
        take(Coop.room().topic(), Coop.room().seal(both.pack()), null);
        wait(context, "both-offline translation stalled", () -> Coop.lines().getLast().id.equals(both.id) && !Coop.lines().getLast().translating);
        check(Coop.lines().getLast().translated.equals(real == null ? "" : "I died again lmao"), "both-offline translation was wrong");
        //Offline when first sent, or newly enabled before a retry. Preserve the stricter choice.
        for (boolean first : new boolean[] {true, false}) {
            full = true;
            context.runOnClient(mc -> {
                Coop.settings.local = first;
                Coop.send("check the chest");
            });
            wait(context, "a retry was not offered", () -> Coop.lines().getLast().failed);
            full = false;
            String id = Coop.lines().getLast().id;
            int sent = heard.size();
            context.runOnClient(mc -> {
                Coop.settings.local = !first;
                Coop.post(Coop.lines().getLast());
            });
            wait(context, "message never retried", () -> heard.size() > sent && Coop.lines().getLast().sent);
            Line copy = Line.unpack(Coop.room().open(heard.getLast().body()), 0);
            check(copy.local && copy.id.equals(id), "a retry lost the offline request");
        }
        try {
            Path other = Files.createTempFile(file.getParent(), "translate-xx_yy-", ".argosmodel");
            context.runOnClient(mc -> {
                Coop.settings.local = false;
                mc.gui.setScreen(null);
            });
            context.waitTicks(25);
            check(Files.exists(file), "an offline peer still needs this pack");
            context.runOnClient(mc -> Coop.settings.translate = false);
            wait(context, "unused pack remained after disabling translation", () -> !Files.exists(file));
            context.runOnClient(mc -> Coop.settings.translate = true);
            context.waitTicks(2);
            check(Files.deleteIfExists(other), "removed an unrelated translation model");
        } catch (IOException e) {
            throw new AssertionError(e);
        }
        //Replay the sent packet as the other player, with only the sender requesting offline.
        String original = context.computeOnClient(mc -> mc.getLanguageManager().getSelected());
        context.runOnClient(mc -> mc.getLanguageManager().setSelected("pt_br"));
        try {
            Line peer = Line.unpack(Coop.room().open(heard.getLast().body()), 0);
            peer.id = UUID.randomUUID().toString();
            peer.who = UUID.nameUUIDFromBytes("friend".getBytes());
            peer.name = "Robin";
            take(Coop.room().topic(), Coop.room().seal(peer.pack()), null);
            wait(context, "peer-only local translation stalled", () -> Coop.lines().getLast().id.equals(peer.id) && !Coop.lines().getLast().translating);
            context.waitTicks(25);
            check(!Coop.settings.local && Files.exists(file.resolveSibling(reverse)), "sender-only pack was cancelled or purged");
            check(Coop.lines().getLast().translated.equals(real == null ? "" : "verifique o baú"), "sender's offline request was ignored");
        } finally {
            context.runOnClient(mc -> mc.getLanguageManager().setSelected(original));
        }
        Line unsupported = new Line(UUID.randomUUID(), "Robin", "de_de", "Guten Tag!");
        unsupported.local = true;
        take(Coop.room().topic(), Coop.room().seal(unsupported.pack()), null);
        wait(context, "unsupported pair stalled", () -> Coop.lines().getLast().id.equals(unsupported.id) && !Coop.lines().getLast().translating);
        check(Coop.shown(Coop.lines().getLast()).equals(unsupported.text), "unsupported language changed");
        context.runOnClient(mc -> Translate.ask(Coop.lines().getLast(), () -> {}));
        wait(context, "manual offline retry stalled", () -> !Coop.lines().getLast().translating);
        context.runOnClient(mc -> {
            Coop.settings.local = true;
            Coop.settings.translate = false;
        });
        friend("vc viu quanto ta custando a picareta?", false);
        wait(context, "disabled translation blocked delivery", () -> Coop.lines().getLast().text.equals("vc viu quanto ta custando a picareta?"));
        context.runOnClient(mc -> {
            Coop.settings.local = false;
            Translate.ask(Coop.lines().getLast(), () -> {});
        });
        context.waitTicks(25);
        check(Coop.lines().getLast().translated.isEmpty() && asked.equals(before), "offline or disabled message reached MyMemory");
        context.runOnClient(mc -> {
            Coop.settings.translate = true;
            Translate.ask(Coop.lines().getLast(), () -> {});
        });
        wait(context, "manual translation stalled", () -> !Coop.lines().getLast().translating);
        check(asked.equals(before), "a manual retry lost the original receiver's offline preference");
        check(Coop.lines().getLast().translated.equals(real == null ? "" : "did you see how much the pickaxe is costing?"), "manual retry ignored the local pack");
        //Switch rooms during a peer-requested download. Ignore its completion in the next room.
        String cancelled = "translate-fr_en-1_9_islet.argosmodel";
        releases.put(cancelled, new byte[100_000]);
        Line previous = new Line(UUID.randomUUID(), "Robin", "fr_fr", "Bonjour");
        previous.local = true;
        take(Coop.room().topic(), Coop.room().seal(previous.pack()), null);
        wait(context, "peer download never began", () -> Languages.done() > 0.1);
        Line pending = context.computeOnClient(mc -> Coop.lines().getLast());
        context.runOnClient(mc -> {
            Coop.make();
            Social.clear();
        });
        wait(context, "room change left a queued translation", () -> !pending.translating && Coop.online());
        check(Coop.lines().size() == 1 && Coop.lines().getFirst().joined() && !Files.exists(file.resolveSibling(cancelled)) && asked.equals(before), "stale translation in a new room");
        context.runOnClient(mc -> mc.gui.setScreen(new SettingsScreen(null, "coop")));
        context.waitTicks(5);
        context.takeScreenshot("coop_settings");
        context.runOnClient(mc -> mc.gui.setScreen(null));
    }

    private void updates() {
        try {
            Path mods = Files.createTempDirectory("islet");
            Path own = Files.writeString(mods.resolve("islet-0.1.0+26.3.jar"), "old");
            Path next = mods.resolve("islet-0.2.0+26.3.jar");
            Version mine = Version.parse("0.1.0+26.3");
            releases.put("islet-0.2.0+26.4.jar", new byte[10]);
            check(Updates.look(own, mine, "26.3").isEmpty(), "took one for another minecraft");
            releases.put("islet-0.1.0+26.3.jar", new byte[10]);
            check(Updates.look(own, mine, "26.3").isEmpty(), "took the same version again");
            releases.put("islet-0.2.0+26.3.jar", new byte[5_000_000]);
            broken = true;
            try {
                Updates.look(own, mine, "26.3");
                throw new AssertionError("took a broken one");
            } catch (IOException expected) {
                check(!Files.exists(next), "kept a broken one");
            }
            broken = false;
            check(Updates.look(own, mine, "26.3").equals("0.2.0") && Files.size(next) == 5_000_000, "didnt get the new one");
            Updates.cleanup(own);
            check(Files.exists(own), "removed the one thats running");
            Path marker = FabricLoader.getInstance().getConfigDir().resolve("islet/replaced.txt");
            for (String other : List.of("jei.jar", "islet-0.1.0+26.4.jar", "islet-0.3.0+26.3.jar")) {
                Path unrelated = Files.writeString(mods.resolve(other), "unrelated");
                Files.writeString(marker, other);
                Updates.cleanup(next);
                check(Files.exists(unrelated), "updater removed " + other);
            }
            Files.writeString(marker, own.getFileName().toString());
            Updates.cleanup(next);
            check(!Files.exists(own) && Files.exists(next), "the old one is still there");
        } catch (IOException | InterruptedException | VersionParsingException e) {
            throw new AssertionError(e);
        }
    }

    private void release(HttpExchange exchange) throws IOException {
        StringBuilder files = new StringBuilder();
        String host = "http://" + exchange.getRequestHeaders().getFirst("Host");
        for (var file : releases.entrySet()) {
            if (file.getKey().startsWith("islet") != exchange.getRequestURI().getPath().endsWith("/latest")) continue;
            files.append(files.isEmpty() ? "" : ",").append("{\"name\":\"" + file.getKey() + "\",\"size\":" + file.getValue().length + ",\"digest\":\"sha256:" + sha(file.getValue()) + "\",\"browser_download_url\":\"" + host + "/download/" + file.getKey() + "\"}");
        }
        byte[] answer = ("{\"assets\":[" + files + "]}").getBytes(StandardCharsets.UTF_8);
        exchange.sendResponseHeaders(200, answer.length);
        exchange.getResponseBody().write(answer);
        exchange.close();
    }

    private static String sha(byte[] file) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(file));
        } catch (GeneralSecurityException e) {
            throw new AssertionError(e);
        }
    }

    //takes about two seconds, so theres something to see
    private void download(HttpExchange exchange) throws IOException {
        byte[] file = releases.get(exchange.getRequestURI().getPath().substring("/download/".length()));
        exchange.sendResponseHeaders(200, 0);
        int step = file.length / 40 + 1;
        for (int at = 0; at < file.length; at += step) {
            exchange.getResponseBody().write(file, at, Math.min(step, file.length - at));
            try {
                Thread.sleep(50);
            } catch (InterruptedException e) {
                return;
            }
        }
        if (broken) exchange.getResponseBody().write(1);
        exchange.close();
    }

    private void friend(String text, boolean stranger) {
        Room room = Room.read(Coop.room().shown());
        Line line = new Line(UUID.nameUUIDFromBytes("friend".getBytes()), "Robin", "pt_br", text);
        take(room.topic(), (stranger ? Room.make() : room).seal(line.pack()), null);
    }

    private void pictures(ClientGameTestContext context) {
        //a friend sends one, its scrambled on the way
        Room room = Coop.room();
        Line line = new Line(UUID.nameUUIDFromBytes("friend".getBytes()), "Robin", "pt_br", "olha isso!");
        BufferedImage picture = new BufferedImage(1200, 700, BufferedImage.TYPE_INT_RGB);
        for (int i = 0; i < 1200 * 700; i++) picture.setRGB(i % 1200, i / 1200, (i % 1200 / 60 + i / 1200 / 50) % 2 == 0 ? 0x35B5A0 : 0x2A1050 + i % 1200 / 6);
        line.wide = 1200;
        line.high = 700;
        byte[] packed;
        try {
            packed = Pictures.pack(picture);
        } catch (IOException e) {
            throw new AssertionError(e);
        }
        take(room.topic(), room.seal(line.pack()), room.seal(packed));
        wait(context, "the picture never came", () -> java.nio.file.Files.exists(Pictures.file(line)));
        //one thats gone by now, and a name that wants to get out of the folder
        Line missing = new Line(line.who, "Robin", "en_us", "");
        missing.wide = missing.high = 100;
        take(room.topic(), room.seal(missing.pack()), null);
        wait(context, "missing attachment kept loading", () -> Coop.lines().getLast().id.equals(missing.id) && Coop.lines().getLast().gone);
        Line gone = new Line(line.who, "Robin", "en_us", "");
        gone.wide = gone.high = 300;
        take(room.topic(), room.seal(gone.pack()), new byte[0]);
        check(Line.unpack(line.pack().replace(line.id, "../../../../options.txt"), 0) == null, "took a bad id");

        //ours, taken with the button
        click(context, 220, 1);
        context.waitTicks(10);
        context.takeScreenshot("coop_pick");
        click(context, 30, 3);
        wait(context, "the chat never came back with the screenshot", () -> Minecraft.getInstance().gui.screen() instanceof CoopScreen);
        context.getInput().typeChars("look at this");
        context.waitTicks(10);
        context.takeScreenshot("coop_shot");
        int before = Coop.lines().size();
        context.getInput().pressKey(InputConstants.KEY_RETURN);
        wait(context, "the screenshot never got there", () -> Coop.lines().size() > before && Coop.lines().getLast().sent);
        Heard mine = heard.getLast();
        check(mine.file().length > 1000 && mine.file().length < 2_000_000 && Pictures.read(mine.file()) == null, "the relay can see the picture");
        check(Pictures.read(room.open(mine.file())).getWidth() == 1600, "the picture came out wrong");
        context.waitTicks(30);
        context.takeScreenshot("coop_pictures");
        check(Coop.lines().stream().anyMatch(old -> old.id.equals(gone.id) && old.gone), "didnt notice one is gone");
        double[] at = context.computeOnClient(mc -> new double[] {mc.getWindow().getWidth() / 2.0 + 200, mc.getWindow().getHeight() / 2.0 + 150});
        context.getInput().setCursorPos(at[0], at[1]);
        context.waitTicks(2);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(30);
        context.takeScreenshot("coop_zoom");
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        //dropping something that isnt a picture says so
        context.runOnClient(mc -> mc.gui.screen().onFilesDrop(List.of(mc.gameDirectory.toPath().resolve("options.txt"))));
        context.waitTicks(40);
        context.takeScreenshot("coop_notapicture");
        gifs(context, room, line.who);
        System.out.println("a picture on the clipboard: " + context.computeOnClient(mc -> org.lwjgl.sdl.SDLClipboard.SDL_HasClipboardData("image/bmp")));
        java.nio.file.Path kept = Pictures.file(line);
        context.runOnClient(mc -> Coop.join(room));
        wait(context, "leaving left a picture behind", () -> !java.nio.file.Files.exists(kept) || Coop.lines().size() > 3);
        //the relay tells everything again
        wait(context, "the old messages never came back", () -> Coop.lines().stream().anyMatch(old -> old.text.equals("look at this")));
        context.waitTicks(20);
    }

    private void gifs(ClientGameTestContext context, Room room, UUID friend) {
        try {
            var bytes = new ByteArrayOutputStream();
            var writer = ImageIO.getImageWritersByFormatName("gif").next();
            try (var output = ImageIO.createImageOutputStream(bytes)) {
                writer.setOutput(output);
                writer.prepareWriteSequence(null);
                for (int color : new int[] {0xF34387, 0xF9BE42, 0x33EADB, 0x9E75FE}) {
                    var tile = new BufferedImage(128, 96, BufferedImage.TYPE_INT_RGB);
                    for (int y = 0; y < 96; y++) for (int x = 0; x < 128; x++)
                        tile.setRGB(x, y, Math.abs(x - 64) + Math.abs(y - 48) < 40 ? color : 0x231339);
                    writer.writeToSequence(new IIOImage(tile, null, null), null);
                }
                writer.endWriteSequence();
            } finally {
                writer.dispose();
            }
            byte[] gif = bytes.toByteArray();
            Path sample = Files.createTempFile(FabricLoader.getInstance().getGameDir(), "sample", ".gif");
            try {
                Files.write(sample, gif);
                context.runOnClient(mc -> mc.gui.screen().onFilesDrop(List.of(sample)));
                context.waitTicks(30);
                click(context, 208, 1);
                context.getInput().pressKey(InputConstants.KEY_RETURN);
                context.getInput().typeChars(" :fire:");
                context.waitTicks(3);
                context.takeScreenshot("coop_gif_preview");
                int before = heard.size();
                context.getInput().pressKey(InputConstants.KEY_RETURN);
                wait(context, "GIF did not send", () -> heard.size() > before && Coop.lines().getLast().sent);
                check(Coop.lines().getLast().text.equals("😀 🔥"), "GIF caption lost its emoji");
                byte[] sent = heard.getLast().file();
                check(sent != null && !Arrays.equals(sent, gif) && Arrays.equals(gif, room.open(sent)), "GIF changed or sent without encryption");
            } finally {
                Files.deleteIfExists(sample);
            }
            Line reply = new Line(friend, "Robin", "en_us", "");
            reply.wide = 128;
            reply.high = 96;
            take(room.topic(), room.seal(reply.pack()), room.seal(gif));
            wait(context, "GIF did not download", () -> Files.exists(Pictures.file(reply)));
            check(Arrays.equals(gif, Files.readAllBytes(Pictures.file(reply))), "received GIF changed");
            context.waitTicks(15);
            context.takeScreenshot("coop_gif_chat");
            context.getInput().setCursorPos(650, 600);
            context.waitTicks(2);
            context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            context.waitTicks(12);
            int first = middle(context.takeScreenshot("coop_gif_zoom"));
            int next = first;
            for (int i = 0; i < 5 && first == next; i++) {
                context.waitTicks(3 + i);
                next = middle(context.takeScreenshot("coop_gif_frame" + i));
            }
            check(first != next, "GIF is frozen");
            context.getInput().pressKey(InputConstants.KEY_SPACE);
            context.waitTicks(3);
            int paused = middle(context.takeScreenshot("coop_gif_paused"));
            context.waitTicks(6);
            check(paused == middle(context.takeScreenshot("coop_gif_still")), "GIF did not pause");
            context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        } catch (IOException e) {
            throw new AssertionError(e);
        }
    }

    private static int middle(Path screenshot) throws IOException {
        var image = ImageIO.read(screenshot.toFile());
        return image.getRGB(image.getWidth() / 2, image.getHeight() / 2);
    }

    //1 for the composer controls, 2 for emoji, 3 for the screenshot button
    private static void click(ClientGameTestContext context, int x, int what) {
        double[] at = context.computeOnClient(mc -> {
            var screen = mc.gui.screen();
            int tall = Math.clamp(screen.height - 24, 150, 260);
            double scale = mc.getWindow().getGuiScale();
            int y = (screen.height - tall) / 2 + tall - (what == 1 ? 19 : what == 2 ? 70 : 84);
            return new double[] {(screen.width / 2 - 150 + x + (what == 1 ? 14 : 0)) * scale, y * scale};
        });
        context.getInput().setCursorPos(at[0], at[1]);
        context.waitTicks(2);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
    }

    private static void wait(ClientGameTestContext context, String message, java.util.function.BooleanSupplier done) {
        for (int i = 0; i < 100; i++) {
            if (context.computeOnClient(mc -> done.getAsBoolean())) return;
            context.waitTicks(2);
        }
        throw new AssertionError(message);
    }

    private static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }

    private synchronized void take(String topic, String body, byte[] file) {
        Heard message = new Heard("m" + heard.size(), topic, body, file);
        heard.add(message);
        for (HttpExchange line : open) tell(line, message);
    }

    private static void tell(HttpExchange line, Heard message) {
        try {
            OutputStream out = line.getResponseBody();
            String file = message.file() == null ? "" : ",\"attachment\":{\"name\":\"picture.bin\",\"url\":\"http://" + line.getRequestHeaders().getFirst("Host") + "/file/" + message.id() + "\"}";
            out.write(("{\"id\":\"" + message.id() + "\",\"time\":" + System.currentTimeMillis() / 1000 + ",\"event\":\"message\",\"message\":\"" + message.body() + "\"" + file + "}\n").getBytes(StandardCharsets.UTF_8));
            out.flush();
        } catch (IOException e) {
            line.close();
        }
    }

    private void relay(HttpExchange exchange) throws IOException {
        String path = exchange.getRequestURI().getPath();
        boolean file = exchange.getRequestMethod().equals("PUT");
        if (file || exchange.getRequestMethod().equals("POST")) {
            byte[] sent = exchange.getRequestBody().readAllBytes();
            String body = file ? exchange.getRequestHeaders().getFirst("Message") : new String(sent, StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(full ? 429 : 200, -1);
            exchange.close();
            if (!full) take(path.substring(1), body, file ? sent : null);
            return;
        }
        exchange.sendResponseHeaders(200, 0);
        synchronized (this) {
            exchange.getResponseBody().write("{\"id\":\"x\",\"time\":1,\"event\":\"open\"}\n".getBytes());
            exchange.getResponseBody().flush();
            for (Heard message : heard) {
                if (path.equals("/" + message.topic() + "/json")) tell(exchange, message);
            }
            open.add(exchange);
        }
    }

    private void file(HttpExchange exchange) throws IOException {
        String id = exchange.getRequestURI().getPath().substring("/file/".length());
        byte[] file = heard.stream().filter(message -> message.id().equals(id)).findFirst().orElseThrow().file();
        exchange.sendResponseHeaders(file.length == 0 ? 404 : 200, file.length == 0 ? -1 : file.length);
        exchange.getResponseBody().write(file);
        exchange.close();
    }

    private void translate(HttpExchange exchange) throws IOException {
        asked += exchange.getRequestURI().getRawQuery() + "\n";
        String text = URLDecoder.decode(exchange.getRequestURI().getRawQuery().replaceAll("^q=|&langpair.*", ""), StandardCharsets.UTF_8);
        byte[] answer = ("{\"responseData\":{\"translatedText\":\"" + WORDS.getOrDefault(text, text) + "\"},\"responseStatus\":200}").getBytes(StandardCharsets.UTF_8);
        exchange.sendResponseHeaders(200, answer.length);
        exchange.getResponseBody().write(answer);
        exchange.close();
    }
}
