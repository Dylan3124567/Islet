package dylan.islet.popups;

import dylan.islet.Chat;
import dylan.islet.Islet;
import dylan.islet.Runs;
import dylan.islet.Settings;
import dylan.islet.Skyblock;
import dylan.islet.popups.PopupSettings.Show;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

//the game talking through chat, shown as popups instead
public class Popups {
    private static final Pattern RULER = Pattern.compile("\\s*▬{20,}\\s*");
    private static final Pattern DASHES = Pattern.compile("\\s*-{20,}\\s*");
    private static final int BLOCK_TICKS = 10;
    private static final int BLOCK_LINES = 40;
    private static final String COLLECTION = "islet:icon/collections";
    private static final List<Component> login = new ArrayList<>();
    private static int loginAge;
    private static boolean collecting;

    public static PopupSettings settings;
    public static Rules rules;
    private static final List<Component> block = new ArrayList<>(); //lines between two rulers like a level up, or under a big line
    private static int blockAge;
    private static String headIcon; //null when the block started with a ruler
    private static final List<Component> asked = new ArrayList<>(); //what other people want, between two lines of dashes
    private static boolean dashed;
    private static int askedAge;
    private static boolean tookLast;
    private static Component lastTaken; //what a Click here under it is about
    private static Component blank; //an empty line waits to see if it belongs to a popup

    public static void setup() {
        settings = Settings.add("popups", new PopupSettings());
        rules = new Rules();
        Chat.take(Popups::hear);
        Discovery.setup();
        ClientPlayConnectionEvents.DISCONNECT.register((listener, mc) -> mc.execute(login::clear));
        Social.setup();
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (!login.isEmpty() && ++loginAge > (login.size() == 1 && !collecting ? 2 : 60)) {
                keep(login);
                login.clear();
            }
            if (!block.isEmpty() && ++blockAge > BLOCK_TICKS) {
                if (headIcon != null) finish();
                else giveBack();
            }
            if (dashed && ++askedAge > BLOCK_TICKS) asked();
            Social.tick(mc);
            Toasts.tick();
            Banner.tick();
        });
        HudElementRegistry.addLast(Islet.id("popups"), (g, delta) -> {
            if (Minecraft.getInstance().gui.hud.isHidden()) return;
            float tick = delta.getGameTimeDeltaPartialTick(false);
            Toasts.draw(g, tick);
            Banner.draw(g, tick);
            Social.draw(g, tick);
        });
        Skyblock.onChange(on -> {
            block.clear();
            asked.clear();
            headIcon = null;
            blank = lastTaken = null;
            tookLast = false;
            dashed = false;
            Social.clear();
            Toasts.clear();
            Banner.clear();
            if (on) {
                for (Component line : login) if (!hear(line, Skyblock.plain(line))) keep(List.of(line));
                login.clear();
            }
        });
    }

    //Hypixel sends offline rewards before the first SkyBlock sidebar tick.
    public static boolean joining(Component message, String plain) {
        Minecraft mc = Minecraft.getInstance();
        if (settings == null || !settings.enabled || settings.progress == Show.CHAT || mc.player == null
                || mc.hasSingleplayerServer() || mc.gui.hud.isHidden() || login.size() >= 256) return false;
        String brand = mc.player.connection.serverBrand();
        if (brand == null || !brand.toLowerCase(java.util.Locale.ROOT).contains("hypixel")) return false;
        if (login.isEmpty()) {
            loginAge = 0;
            collecting = false;
        }
        if (plain.contains("\n") && plain.lines().anyMatch(line -> COLLECTION.equals(rules.head(line)))) collecting = false;
        else if (RULER.matcher(plain).matches()) collecting = false;
        else if (COLLECTION.equals(rules.head(plain))) collecting = true;
        else if (!collecting || Rules.fromPlayer(plain) || !plain.isBlank() && !plain.startsWith("  ")) return false;
        login.add(message);
        return true;
    }

    private static boolean hear(Component message, String plain) {
        if (!settings.enabled || Minecraft.getInstance().gui.hud.isHidden()) return false;
        if (plain.endsWith("\n") && !plain.isBlank()) return hear(Runs.of(message).trim().text(), plain.strip());
        if (plain.stripLeading().startsWith("[NPC] ") || plain.stripLeading().startsWith("Select an option:")) {
            if (headIcon != null) finish();
            blank = lastTaken = null;
            tookLast = false;
            return false;
        }
        boolean social = social(plain);
        boolean took = social ? ask(message, plain) : take(message, plain);
        //the empty lines around a popup go with it
        if (!took && !social && plain.isBlank() && !plain.contains("\n")) {
            if (!tookLast) blank = message;
            return true;
        }
        var chat = Minecraft.getInstance().gui.hud.getChat();
        if (!took && blank != null) chat.addServerSystemMessage(blank);
        blank = null;
        boolean link = !took && tookLast && plain.strip().startsWith("Click here") && clicks(message);
        if (link) chat.addServerSystemMessage(Component.empty().append(lastTaken).append(" ").append(message));
        tookLast = took;
        if (took) lastTaken = message;
        return took || link;
    }

    //parties, friends and guilds talk between two lines, mostly dashes
    private static boolean social(String plain) {
        if (Rules.fromPlayer(plain)) return false;
        if (plain.contains("\n")) return plain.startsWith("-----") || rules.social(plain) && !rules.news(plain.replace("▬", ""));
        return dashed || DASHES.matcher(plain).matches() || framed(plain) || rules.alone(plain);
    }

    //a level up can have any word in it, only the first line says what a block is about
    private static boolean framed(String plain) {
        boolean first = headIcon == null && block.stream().allMatch(old -> old.getString().isBlank() || RULER.matcher(Skyblock.plain(old)).matches());
        return !block.isEmpty() && first && rules.social(plain);
    }

    //the lines wait here until the second line of dashes
    private static boolean ask(Component message, String plain) {
        if (plain.contains("\n")) return invite(lines(message));
        boolean line = DASHES.matcher(plain).matches() || dashed && RULER.matcher(plain).matches();
        if (framed(plain)) {
            asked.addAll(block);
            block.clear();
            dashed = true;
        }
        if (!dashed && !line) return invite(List.of(message));
        if (!block.isEmpty()) giveBack();
        asked.add(message);
        askedAge = 0;
        if (line && dashed || asked.size() > BLOCK_LINES) asked();
        else dashed = true;
        return true;
    }

    //whatever a popup cant show goes to chat the way it came
    private static void asked() {
        List<Component> lines = List.copyOf(asked);
        asked.clear();
        dashed = false;
        if (!invite(lines)) keep(lines);
    }

    //true when chat doesnt need it
    private static boolean invite(List<Component> lines) {
        if (settings.social == Show.CHAT || lines.size() > BLOCK_LINES || lines.stream().anyMatch(line -> rules.list(Skyblock.plain(line)))) return false;
        if (lines.stream().map(Skyblock::plain).noneMatch(line -> rules.social(line) || rules.alone(line))) return false;
        Invite invite = Invite.read(lines);
        if (invite == null) return false;
        if (settings.social == Show.HIDDEN) return invite.choices().isEmpty();
        Social.add(invite, settings.social == Show.POPUP ? lines : List.of());
        return settings.social == Show.POPUP;
    }

    private static boolean take(Component message, String plain) {
        if (plain.contains("\n")) return whole(message);
        String head = rules.head(plain);
        boolean ruler = RULER.matcher(plain).matches();
        //what belongs to a big line is indented
        if (headIcon != null && !block.isEmpty() && (head != null || ruler || !plain.isBlank() && !plain.startsWith("  "))) {
            boolean end = ruler && COLLECTION.equals(headIcon);
            if (end) block.add(message);
            finish();
            if (end) return true;
        }
        if (head != null && block.isEmpty()) {
            block.add(message);
            headIcon = head;
            blockAge = 0;
            return true;
        }
        if (ruler) {
            block.add(message);
            if (block.size() > 1) {
                finish();
                return true;
            }
            headIcon = null;
            blockAge = 0;
            return true;
        }
        if (!block.isEmpty() && !Rules.fromPlayer(plain)) {
            if (COLLECTION.equals(head)) headIcon = COLLECTION;
            block.add(message);
            if (block.size() > BLOCK_LINES) giveBack();
            return true;
        }
        Popup popup = rules.find(message);
        return popup != null && show(popup, clicks(message));
    }

    //some blocks come as one message with line breaks in it
    private static boolean whole(Component message) {
        List<Component> lines = lines(message);
        if (lines.isEmpty()) return false;
        boolean framed = RULER.matcher(lines.getFirst().getString()).matches();
        String head = rules.head(lines.getFirst().getString());
        if (!framed && head == null) {
            Popup single = rules.find(message);
            return single != null && show(single, clicks(message));
        }
        if (lines.size() > 256 || framed && !RULER.matcher(lines.getLast().getString()).matches()) return false;
        //Validate the entire message before taking it. Adjacent rewards can share their divider.
        List<Popup> rewards = new ArrayList<>();
        List<Component> clickable = new ArrayList<>();
        int start = 0;
        for (int i = 0; i <= lines.size(); i++) {
            if (i < lines.size() && !RULER.matcher(lines.get(i).getString()).matches()) continue;
            if (i > start) {
                var part = lines.subList(start, i);
                if (part.size() > BLOCK_LINES || part.stream().anyMatch(line -> Rules.fromPlayer(line.getString()))) return false;
                var reward = popup(part, rules.head(part.getFirst().getString()));
                if (reward == null) return false;
                rewards.add(reward);
                clickable.addAll(links(part));
            }
            start = i + 1;
        }
        boolean took = !rewards.isEmpty();
        for (Popup reward : rewards) took &= show(reward, false);
        if (took) keep(clickable);
        return took;
    }

    private static List<Component> lines(Component message) {
        Runs runs = Runs.of(message);
        List<Component> lines = new ArrayList<>();
        int from = 0;
        for (String line : runs.plain().split("\n", -1)) {
            if (!line.isBlank()) lines.add(runs.cut(from, from + line.length()).text());
            from += line.length() + 1;
        }
        return lines;
    }

    private static void finish() {
        Popup popup = popup(block, headIcon);
        if (popup == null || !show(popup, false)) giveBack();
        else keep(links(block));
        block.clear();
        headIcon = null;
    }

    //CLICK TO CLAIM under a finished task, with the big line in front so you know what its for
    private static List<Component> links(List<Component> lines) {
        Component head = null;
        List<Component> links = new ArrayList<>();
        for (Component line : lines) {
            Runs runs = Runs.of(line).trim();
            if (runs.plain().isEmpty() || RULER.matcher(runs.plain()).matches()) continue;
            if (clicks(line)) links.add(head == null ? runs.text() : head.copy().append(" ").append(runs.text()));
            if (head == null && links.isEmpty()) head = runs.text();
        }
        return links;
    }

    static void keep(List<Component> links) {
        for (Component link : links) Minecraft.getInstance().gui.hud.getChat().addServerSystemMessage(link);
    }

    private static Popup popup(List<Component> lines, String headIcon) {
        List<Component> text = new ArrayList<>();
        for (Component line : lines) {
            Runs runs = Runs.of(line).trim();
            if (!runs.plain().isEmpty() && !RULER.matcher(runs.plain()).matches()) text.add(runs.text());
        }
        if (text.isEmpty() || headIcon == null && !rules.news(text.get(0).getString())) return null;
        String icon = "minecraft:experience_bottle";
        for (var skill : rules.skills.entrySet()) {
            if (text.get(0).getString().contains(skill.getKey())) icon = skill.getValue();
        }
        if (headIcon != null) icon = headIcon;
        else if (COLLECTION.equals(rules.head(text.getFirst().getString()))) icon = COLLECTION;
        splitHead(text);
        return new Popup("progress", true, icon, text.get(0), List.copyOf(text.subList(1, text.size())), 1, "");
    }

    //SKILL LEVEL UP is bold and what leveled up isnt, so they go on their own lines
    private static void splitHead(List<Component> text) {
        Runs head = Runs.of(text.get(0));
        int bold = 0;
        for (Runs.Run run : head.runs()) {
            if (!run.style().isBold()) break;
            bold += run.text().length();
        }
        if (bold == 0 || bold == head.plain().length()) return;
        text.set(0, head.cut(0, bold).trim().text());
        text.add(1, head.cut(bold, head.plain().length()).trim().text());
    }

    //a block that never ended, or one the popup cant show, goes to chat after all
    private static void giveBack() {
        keep(block);
        block.clear();
        headIcon = null;
    }

    private static boolean clicks(Component message) {
        return Runs.of(message).runs().stream().anyMatch(run -> run.style().getClickEvent() != null);
    }

    //returns true when the line is done with and chat doesnt need it
    private static boolean show(Popup popup, boolean clicks) {
        Show show = settings.of(popup.group());
        if (show == Show.CHAT) return false;
        if (show == Show.HIDDEN) return !clicks;
        if (popup.title() != null) {
            if (popup.group().equals("social")) Social.add(new Invite(popup.title().getString(), List.of(popup.title().copy().append(" ").append(popup.lines().get(0))), List.of(), 0));
            else if (popup.banner()) {
                Banner.add(popup);
                if (popup.icon().equals("islet:icon/travel")) Discovery.shown(popup);
            }
            else Toasts.add(popup);
        }
        return show == Show.POPUP && !clicks; //something you can click has to stay clickable
    }
}
