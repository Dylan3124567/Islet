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
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

//the game talking through chat, shown as popups instead
public class Popups {
    private static final Pattern RULER = Pattern.compile("\\s*▬{20,}\\s*");
    private static final Pattern DASHES = Pattern.compile("\\s*-{20,}\\s*");
    private static final int BLOCK_TICKS = 10;
    private static final int BLOCK_LINES = 40;
    private static final int REPEAT = 60_000; //ms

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
    private static Component notice; //the last line in chat with something to click
    private static long noticeTime;

    public static void setup() {
        settings = Settings.add("popups", new PopupSettings());
        rules = new Rules();
        Chat.take(Popups::hear);
        Social.setup();
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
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
            dashed = false;
            Social.clear();
            Toasts.clear();
            Banner.clear();
        });
    }

    private static boolean hear(Component message, String plain) {
        if (!settings.enabled) return false;
        if (plain.endsWith("\n") && !plain.isBlank()) return hear(Runs.of(message).trim().text(), plain.strip());
        boolean social = social(plain);
        boolean took = social ? ask(message, plain) : take(message, plain) || repeated(message, plain);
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
        if (line && dashed) asked();
        else dashed = true;
        return true;
    }

    //whatever a popup cant show goes to chat the way it came
    private static void asked() {
        List<Component> lines = List.copyOf(asked);
        asked.clear();
        dashed = false;
        if (invite(lines)) return;
        for (Component line : lines) Minecraft.getInstance().gui.hud.getChat().addServerSystemMessage(line);
    }

    //true when chat doesnt need it
    private static boolean invite(List<Component> lines) {
        if (settings.social == Show.CHAT || lines.stream().anyMatch(line -> rules.list(Skyblock.plain(line)))) return false;
        Invite invite = Invite.read(lines);
        if (invite == null) return false;
        if (settings.social == Show.HIDDEN) return invite.choices().isEmpty();
        Social.add(invite);
        return settings.social == Show.POPUP;
    }

    //hypixel says some things every few seconds, the first one is still there to click
    private static boolean repeated(Component message, String plain) {
        if (Rules.fromPlayer(plain) || !clicks(message)) return false;
        long now = System.currentTimeMillis();
        if (message.equals(notice) && now - noticeTime < REPEAT) return true;
        notice = message;
        noticeTime = now;
        return false;
    }

    private static boolean take(Component message, String plain) {
        if (plain.contains("\n")) return whole(message, plain);
        String head = rules.head(plain);
        boolean ruler = RULER.matcher(plain).matches();
        //what belongs to a big line is indented
        if (headIcon != null && !block.isEmpty() && (head != null || ruler || !plain.isBlank() && !plain.startsWith("  "))) finish();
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
            block.add(message);
            if (block.size() > BLOCK_LINES) giveBack();
            return true;
        }
        Popup popup = rules.find(message);
        return popup != null && show(popup, plain.toLowerCase().contains("click") && clicks(message));
    }

    //some blocks come as one message with line breaks in it
    private static boolean whole(Component message, String plain) {
        List<Component> lines = lines(message);
        if (lines.size() < 3 || lines.size() > BLOCK_LINES || !RULER.matcher(lines.get(0).getString()).matches()) return false;
        Popup popup = popup(lines);
        if (popup == null) return false;
        List<Component> links = links(lines);
        if (!show(popup, false)) return false;
        keep(links);
        return true;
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
        Popup popup = popup(block);
        List<Component> links = links(block);
        if (popup == null || !show(popup, false)) giveBack();
        else keep(links);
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
            if (head == null) head = runs.text();
            else if (clicks(line) && runs.plain().toLowerCase().contains("click")) links.add(head.copy().append(" ").append(runs.text()));
        }
        return links;
    }

    private static void keep(List<Component> links) {
        for (Component link : links) Minecraft.getInstance().gui.hud.getChat().addServerSystemMessage(link);
    }

    private static Popup popup(List<Component> lines) {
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
        var chat = Minecraft.getInstance().gui.hud.getChat();
        for (Component line : block) chat.addServerSystemMessage(line);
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
            else if (popup.banner()) Banner.add(popup);
            else Toasts.add(popup);
        }
        return show == Show.POPUP && !clicks; //something you can click has to stay clickable
    }
}
