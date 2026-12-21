package dylan.islet.words;

import dylan.islet.Islet;
import dylan.islet.Runs;
import dylan.islet.Settings;
import dylan.islet.Skyblock;
import dylan.islet.popups.Rules;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.event.Event;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.Identifier;

//turns hypixels english into the players language, only where its drawn. the same text comes back when there is nothing to change
public class Words {
    private static final int CACHED = 4000;
    private static final int WIDTH = 210; //a translated tooltip wraps here, or where the english one did if thats wider
    //names that are put together from two others
    private static final Pattern[] PAIRS = {
        Pattern.compile("^\\[(Lvl (?:\\{LVL}|[\\d,]+))] (.+)"), //a pet
        Pattern.compile("^(\\(\\d+/\\d+\\)) (.+)$"), //the page of a menu
        Pattern.compile("^(.+) & (.+)$"),
        Pattern.compile("^(.+) [-➜] (.+)$"), //Oddities ➜ Shards
        Pattern.compile("^(.+) (Lvl \\d+)$"),
        Pattern.compile("^(.+) \\((.+)\\)$"), //Sadan (Master Mode)
        Pattern.compile("^(.+?) ((?:[IVXL]+|[\\d,.]+)(?: ?[➜➡] ?[IVXL\\d]+)?)$"), //Ender Pearl VIII
        Pattern.compile("^(.+?) (x[\\d,]+|[✪✦⍟➊-➎]+)$"), //an amount or dungeon stars
        Pattern.compile("^([+-]? ?[\\d,.]+[kMBx%]?) (.+)$") //3 Bits
    };
    private static final Pattern ICON = Pattern.compile("^\\p{So}+ ?(?=[A-Z])");
    private static final Pattern SPEAKER = Pattern.compile("^\\[(?:NPC|BOSS|MOB|STATUE|CROWD|SKULL)]");
    private static final String CHOOSE = "Select an option:";
    private static final Pattern ANSWER = Pattern.compile("\\[([^\\]]+)]");
    private static final int PAIR_WORDS = 7; //longer ones are sentences
    //[Lv30] Crypt Ghoul 2,000/2,000❤, the name and what comes after it
    private static final Pattern MOB = Pattern.compile("^(?:\\W*\\[Lv[\\d,]+]\\W*|[^\\w\\[]+)?(\\w.*?)(?: ([\\d.,]+[kMB]?(?:/[\\d.,]+[kMB]?)? ?❤.*|[\\d.,]+[kMB]?/[\\d.,]+[kMB]?(?: .*)?|\\d+ Hits?.*))?$");

    public static WordsSettings settings;
    private static volatile Book book;
    private static volatile boolean reading;
    private static volatile int version;
    private static String language = "";
    private static final Map<Object, Object> CACHE = new LinkedHashMap<>(256, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Object, Object> oldest) {
            return size() > CACHED;
        }
    };

    private record Tooltip(List<Runs> lines) {
    }

    public static void setup() {
        settings = Settings.add("words", new WordsSettings());
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (active()) follow(mc.getLanguageManager().getSelected());
            Missing.tick();
        });

        //last, so other mods still read the english
        Identifier last = Islet.id("words");
        ItemTooltipCallback.EVENT.addPhaseOrdering(Event.DEFAULT_PHASE, last);
        ItemTooltipCallback.EVENT.register(last, (stack, context, flag, lines) -> tooltip(lines));
        ClientReceiveMessageEvents.MODIFY_GAME.addPhaseOrdering(Event.DEFAULT_PHASE, last);
        ClientReceiveMessageEvents.MODIFY_GAME.register(last, (text, overlay) -> overlay || said(Skyblock.plain(text)) ? text : line(text));
        ClientReceiveMessageEvents.MODIFY_TITLE.register(Words::line);
        ClientReceiveMessageEvents.MODIFY_SUBTITLE.register(Words::line);
    }

    //reads the words for the language minecraft is set to, off the game thread
    private static void follow(String selected) {
        if (selected.equals(language)) return;
        language = selected;
        use(null);
        Thread thread = new Thread(() -> {
            Book read = Book.open(selected);
            Minecraft.getInstance().execute(() -> {
                if (selected.equals(language)) use(read);
            });
        }, "islet words");
        thread.setDaemon(true);
        thread.start();
    }

    //the tests hand in their own
    public static void use(Book next) {
        book = next;
        synchronized (CACHE) {
            CACHE.clear();
        }
        version++;
    }

    public static boolean on() {
        return book != null && active() && settings.translate;
    }

    //the guide and the quest log can be read anywhere, not only on skyblock
    public static void reading(boolean now) {
        reading = now;
    }

    private static boolean active() {
        return Skyblock.on() || reading;
    }

    //goes up when the words change, so an open page knows it has to be laid out again
    public static int version() {
        return version;
    }

    //a player said it. [BOSS] Storm: and Rewards: look the same, but nobody is called like that
    static boolean said(String plain) {
        if (!Rules.fromPlayer(plain)) return false;
        int colon = plain.indexOf(':');
        if (colon < 0) return true;
        String name = plain.substring(0, colon).strip();
        if (SPEAKER.matcher(name).find()) return false;
        return book == null || book.find(Runs.of(Component.literal(name))) == null;
    }

    public static String text(String text) {
        return on() ? line(Component.literal(text)).getString() : text;
    }

    public static Component line(Component line) {
        return line(line, true);
    }

    //for names of things in the world, those can be players so they never end up in the missing words
    public static Component name(Component name) {
        return line(name, false);
    }

    private static Component line(Component line, boolean remember) {
        if (line == null || !on() || line.getContents() instanceof TranslatableContents) return line;
        Runs runs = Runs.of(line);
        return (Component) cached(runs, key -> {
            Runs done = sentences(runs, true, remember);
            return done == null ? line : done.text();
        });
    }

    //a whole tooltip at once, sentences run over more than one line there
    public static List<Component> lore(List<Component> lines) {
        if (!on()) return lines;
        Tooltip key = new Tooltip(lines.stream().map(Runs::of).toList());
        return (List<Component>) cached(key, tooltip -> List.copyOf(wrapped(lines)));
    }

    //the box that opens over a part of the chat, its lines are split at the new lines
    public static Component hover(Component text) {
        if (!on()) return text;
        Runs runs = Runs.of(text);
        List<Component> lines = new ArrayList<>();
        int at = 0;
        for (String line : runs.plain().split("\n", -1)) {
            lines.add(runs.cut(at, at + line.length()).text());
            at += line.length() + 1;
        }
        MutableComponent out = Component.empty();
        boolean first = true;
        for (Component line : lore(lines)) {
            if (!first) out.append("\n");
            out.append(line);
            first = false;
        }
        return out;
    }

    private static Object cached(Object key, Function<Object, Object> make) {
        synchronized (CACHE) {
            Object found = CACHE.get(key);
            if (found == null) CACHE.put(key, found = make.apply(key));
            return found;
        }
    }

    private static void tooltip(List<Component> lines) {
        if (!on() || lines.isEmpty()) return;
        List<Component> english = new ArrayList<>(lines);
        List<Component> done = new ArrayList<>(lore(english.subList(1, english.size())));
        done.add(0, line(english.get(0))); //the name is never part of the text under it
        String name = Skyblock.plain(english.get(0)).strip();
        if (settings.originalNames && !done.get(0).getString().strip().equals(name)) {
            done.add(1, Component.literal(name).withStyle(ChatFormatting.DARK_GRAY));
        }
        lines.clear();
        lines.addAll(done);
    }

    private static List<Component> wrapped(List<Component> lines) {
        var font = Minecraft.getInstance().font;
        int width = WIDTH;
        for (Component line : lines) width = Math.max(width, font.width(line));

        List<Component> out = new ArrayList<>();
        for (List<Runs> part : Split.paragraphs(lines)) {
            Runs done = sentences(Split.join(part), part.size() == 1, true);
            if (done == null && part.size() > 1) {
                //maybe they dont belong together after all
                for (Runs line : part) {
                    Runs alone = sentences(line, true, true);
                    out.add((alone == null ? line : alone).text());
                }
                continue;
            }
            if (done == null) {
                for (Runs line : part) out.add(line.text());
                continue;
            }
            for (var row : font.getSplitter().splitLines(done.text(), width, Style.EMPTY)) {
                List<Runs.Run> runs = new ArrayList<>();
                row.visit((style, text) -> {
                    runs.add(new Runs.Run(text, style));
                    return java.util.Optional.empty();
                }, Style.EMPTY);
                out.add(new Runs(runs).text());
            }
        }
        return out;
    }

    //null when nothing in it could be translated. partly is ok for a line, half a paragraph isnt
    private static Runs sentences(Runs runs, boolean partly, boolean remember) {
        Runs whole = book.find(runs.trim());
        if (whole == null) whole = piece(runs, 0);
        if (whole == null) whole = book.shape(runs.trim(), name -> piece(name, 1));
        if (whole != null) return whole;

        List<Runs.Run> out = new ArrayList<>();
        int at = 0;
        boolean any = false;
        for (Split.Piece sentence : Split.sentences(runs)) {
            Runs done = piece(sentence.runs(), 0);
            if (done == null && partly) done = swap(sentence.runs(), Split.shouts(sentence.runs()), 0);
            if (done == null) {
                if (remember) Missing.add(sentence.runs());
                if (!partly && Split.core(sentence.runs()) != null) return null;
            }
            any |= done != null;
            out.addAll(runs.cut(at, sentence.from()).runs());
            out.addAll((done == null ? sentence.runs() : done).runs());
            at = sentence.to();
        }
        return any ? new Runs(out) : null;
    }

    private static Runs piece(Runs runs, int depth) {
        Split.Piece core = Split.core(runs);
        if (core == null || depth > 3) return null;
        Runs text = core.runs();
        Runs done = book.find(text);
        String plain = text.plain();
        if (done == null && plain.startsWith("The ")) done = book.find(text.cut(4, plain.length()));
        if (done == null && plain.endsWith(":")) {
            Runs label = piece(text.cut(0, plain.length() - 1), depth);
            if (label != null) done = joined(label, text.cut(plain.length() - 1, plain.length()));
        }
        Matcher icon = ICON.matcher(plain);
        if (done == null && icon.find()) {
            Runs name = piece(text.cut(icon.end(), plain.length()), depth);
            if (name != null) done = joined(text.cut(0, icon.end()), name);
        }
        if (done == null) done = apart(text, depth);
        if (done == null) return null;
        List<Runs.Run> out = new ArrayList<>(runs.cut(0, core.from()).runs());
        out.addAll(done.runs());
        out.addAll(runs.cut(core.to(), runs.plain().length()).runs());
        return new Runs(out);
    }

    private static Runs apart(Runs text, int depth) {
        String plain = text.plain();
        Runs shape = book.shape(text, name -> piece(name, depth + 1));
        if (shape != null) return shape;
        Runs choice = choices(text, plain, depth);
        if (choice != null) return choice;
        int[] label = Split.label(text);
        if (label != null) return swap(text, List.of(part(text, 0, label[0]), part(text, label[1], plain.length())), depth);
        Runs mob = mob(text, plain, depth);
        if (mob != null) return mob;
        for (Pattern pair : PAIRS) {
            Matcher m = pair.matcher(plain);
            if (!m.matches() || plain.split(" ").length > PAIR_WORDS) continue;
            Runs done = swap(text, List.of(part(text, m.start(1), m.end(1)), part(text, m.start(2), m.end(2))), depth);
            if (done != null) return done;
        }
        List<Split.Piece> list = Split.list(text);
        if (!list.isEmpty()) return swap(text, list, depth);
        return reforged(text, plain);
    }

    private static Runs mob(Runs text, String plain, int depth) {
        Matcher m = MOB.matcher(plain);
        if (!plain.contains("[Lv") && !plain.contains("❤") || !m.matches()) return null;
        List<Split.Piece> parts = new ArrayList<>(List.of(part(text, m.start(1), m.end(1))));
        if (m.group(2) != null) parts.add(part(text, m.start(2), m.end(2)));
        return swap(text, parts, depth);
    }

    //Select an option: [Yes] [No], every answer is translated on its own
    private static Runs choices(Runs text, String plain, int depth) {
        if (!plain.startsWith(CHOOSE)) return null;
        List<Split.Piece> parts = new ArrayList<>(List.of(part(text, 0, CHOOSE.length() - 1)));
        Matcher m = ANSWER.matcher(plain);
        while (m.find()) parts.add(part(text, m.start(1), m.end(1)));
        return swap(text, parts, depth);
    }

    private static Runs joined(Runs a, Runs b) {
        List<Runs.Run> out = new ArrayList<>(a.runs());
        out.addAll(b.runs());
        return new Runs(out);
    }

    private static Split.Piece part(Runs text, int from, int to) {
        return new Split.Piece(text.cut(from, to), from, to);
    }

    private static Runs swap(Runs text, List<Split.Piece> parts, int depth) {
        List<Runs.Run> out = new ArrayList<>();
        int at = 0;
        boolean any = false;
        for (Split.Piece part : parts) {
            Runs done = piece(part.runs(), depth + 1);
            any |= done != null;
            out.addAll(text.cut(at, part.from()).runs());
            out.addAll((done == null ? part.runs() : done).runs());
            at = part.to();
        }
        out.addAll(text.cut(at, text.plain().length()).runs());
        return any ? new Runs(out) : null;
    }

    //Fierce Zombie Boots, the first word or two are a reforge and dont change with the item in most languages
    private static Runs reforged(Runs text, String plain) {
        int cut = plain.indexOf(' ');
        for (int words = 1; words <= 2 && cut > 0; words++, cut = plain.indexOf(' ', cut + 1)) {
            if (!Character.isLetter(plain.charAt(cut - 1))) return null; //RARE DROP! isnt a reforge
            Runs reforge = book.find(text.cut(0, cut));
            Runs item = reforge == null ? null : book.find(text.cut(cut + 1, plain.length()));
            if (item == null) continue;
            List<Runs.Run> out = new ArrayList<>(item.runs());
            Style style = text.runs().get(0).style();
            out.add(new Runs.Run(" (", style));
            out.addAll(reforge.runs());
            out.add(new Runs.Run(")", style));
            return new Runs(out);
        }
        return null;
    }
}
