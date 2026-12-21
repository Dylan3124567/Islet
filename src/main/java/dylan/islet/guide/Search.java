package dylan.islet.guide;

import com.google.gson.JsonObject;
import dylan.islet.words.Words;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

//everything you can look up, with one scan per search. built once, off the main thread
public class Search {
    public enum Kind {
        ITEM, NPC, PAGE, TEXT
    }

    //ref is the item id or page id, stage is the journey chapter it belongs to or -1
    public record Entry(Kind kind, String title, String go, String ref, int stage, String lower, String[] words, String body, String bodyLow) {
    }

    public record Hit(Entry entry, int score) {
    }

    private static final Pattern SPLIT = Pattern.compile("[^\\p{L}\\p{N}]+");
    private static final Pattern BOLD = Pattern.compile("\\*\\*");

    private record Alt(String lower, String[] words, String body) {
    }

    private final List<Entry> all = new ArrayList<>();
    private volatile Alt[] alts; //the same titles in the players language, same order as all
    private volatile int probe = -1;

    public Search(Doc doc, Library lib) {
        for (Info info : lib.ordered) all.add(new Entry(Kind.ITEM, info.name, "item:" + info.id, info.id, info.stage, low(info.name), words(info.name), low(String.join(" ", info.lore)), low(String.join(" ", info.lore))));
        for (Info info : lib.npcs) {
            String place = lib.stages.order.get(Math.max(0, info.stage));
            all.add(new Entry(Kind.NPC, info.name, "item:" + info.id, info.id, info.stage, low(info.name), words(info.name), low(String.join(" ", info.lore) + " " + place), low(String.join(" ", info.lore) + " " + place)));
        }
        List<String> order = doc.order();
        for (Doc.Page page : doc.pages.values()) {
            int stage = order.indexOf(page.chapter());
            String chapter = doc.chapters.get(page.chapter()).title();
            all.add(new Entry(Kind.PAGE, page.title(), "page:" + page.id(), page.id(), stage, low(page.title()), words(page.title()), low(chapter + " " + page.summary()), low(chapter + " " + page.summary())));
            for (JsonObject block : page.blocks()) {
                for (String text : Doc.strings(block)) {
                    String plain = plain(text, lib);
                    if (plain.length() > 25) all.add(new Entry(Kind.TEXT, page.title(), "page:" + page.id(), page.id(), stage, low(page.title()), words(page.title()), plain, low(plain)));
                }
            }
        }
    }

    //when a language is on, the titles are translated once on a thread of their own, so searching works in both languages
    public void refresh() {
        int now = Words.on() ? Words.version() : -1;
        if (now == probe) return;
        probe = now;
        alts = null;
        if (now == -1) return;
        Thread thread = new Thread(() -> {
            Alt[] made = new Alt[all.size()];
            for (int i = 0; i < made.length; i++) {
                Entry entry = all.get(i);
                String title = Words.text(entry.title);
                made[i] = new Alt(low(title), words(title), entry.kind == Kind.TEXT ? low(Words.text(entry.body)) : entry.bodyLow);
            }
            if (probe == now) alts = made;
        }, "Islet guide words");
        thread.setDaemon(true);
        thread.start();
    }

    public boolean translated() {
        return alts != null;
    }

    //the sentence without its markup, which is what the player reads
    public static String plain(String text, Library lib) {
        String done = Doc.MARKUP.matcher(Markup.strip(text)).replaceAll(match -> java.util.regex.Matcher.quoteReplacement(match.group(2) != null ? match.group(2) : name(match.group(1), lib)));
        return BOLD.matcher(done).replaceAll("");
    }

    private static String name(String id, Library lib) {
        return id.startsWith("#") ? id.substring(1).replace('_', ' ') : lib.name(id);
    }

    public List<Hit> find(String query, Set<Kind> kinds, int stage, int limit) {
        String[] tokens = words(query);
        List<Hit> hits = new ArrayList<>();
        if (tokens.length == 0) return hits;
        String whole = low(query).trim();
        Alt[] names = alts;
        for (int i = 0; i < all.size(); i++) {
            Entry entry = all.get(i);
            if (!kinds.contains(entry.kind) || stage >= 0 && entry.stage != stage) continue;
            int score = score(entry, names == null ? null : names[i], tokens, whole);
            if (score > 0) hits.add(new Hit(entry, score));
        }
        hits.sort(Comparator.comparingInt((Hit hit) -> -hit.score).thenComparingInt(hit -> hit.entry.title.length()));
        return hits.size() > limit ? hits.subList(0, limit) : hits;
    }

    //looks at the english names and the translated ones, whichever fits better
    private int score(Entry entry, Alt alt, String[] tokens, String whole) {
        int total = 0;
        for (String token : tokens) {
            int best = word(entry.words, entry.bodyLow, entry.kind, token);
            if (alt != null) best = Math.max(best, word(alt.words, alt.body, entry.kind, token));
            if (best == 0) return 0;
            total += best;
        }
        String lower = entry.lower;
        if (alt != null && !lower.contains(whole) && alt.lower.contains(whole)) lower = alt.lower;
        if (lower.equals(whole)) total += 300;
        else if (lower.startsWith(whole)) total += 150;
        else if (lower.contains(whole)) total += 60;
        return total + switch (entry.kind) {
            case PAGE -> 25;
            case NPC -> 10;
            case TEXT -> -5;
            case ITEM -> 0;
        };
    }

    private static int word(String[] words, String body, Kind kind, String token) {
        int best = 0;
        for (String word : words) {
            if (word.equals(token)) return 100;
            if (word.startsWith(token)) best = Math.max(best, 80);
            else if (word.contains(token)) best = Math.max(best, 50);
            else if (token.length() >= 3 && Math.abs(word.length() - token.length()) <= 2) {
                int allowed = token.length() >= 7 ? 2 : 1;
                int far = distance(word, token, allowed);
                if (far <= allowed) best = Math.max(best, 40 - far * 10);
            }
        }
        if (best > 0) return best;
        return body.contains(token) ? (kind == Kind.TEXT ? 20 : 12) : 0;
    }

    //edit distance with swaps counted as one, gives up once it is over the limit
    static int distance(String a, String b, int limit) {
        int[] twoBack = new int[b.length() + 1], back = new int[b.length() + 1], row = new int[b.length() + 1];
        for (int j = 0; j <= b.length(); j++) back[j] = j;
        for (int i = 1; i <= a.length(); i++) {
            row[0] = i;
            int low = row[0];
            for (int j = 1; j <= b.length(); j++) {
                int cost = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
                row[j] = Math.min(Math.min(row[j - 1] + 1, back[j] + 1), back[j - 1] + cost);
                if (i > 1 && j > 1 && a.charAt(i - 1) == b.charAt(j - 2) && a.charAt(i - 2) == b.charAt(j - 1)) row[j] = Math.min(row[j], twoBack[j - 2] + 1);
                low = Math.min(low, row[j]);
            }
            if (low > limit) return low;
            int[] spare = twoBack;
            twoBack = back;
            back = row;
            row = spare;
        }
        return back[b.length()];
    }

    private static String low(String text) {
        return text.toLowerCase(Locale.ROOT);
    }

    public static String[] words(String text) {
        List<String> list = new ArrayList<>();
        for (String word : SPLIT.split(low(text))) if (!word.isEmpty()) list.add(word);
        return list.toArray(new String[0]);
    }
}
