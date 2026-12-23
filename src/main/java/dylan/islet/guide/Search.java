package dylan.islet.guide;

import com.google.gson.JsonObject;
import dylan.islet.items.Recipe;
import dylan.islet.words.Words;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

//everything you can look up, with one scan per search. built once, off the main thread
public class Search {
    public enum Kind {
        ITEM, NPC, PAGE, TEXT, MOB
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
    private final Map<String, String> npcTerms = new HashMap<>();
    private final Library lib;
    private volatile Alt[] alts; //the same titles in the players language, same order as all
    private volatile int probe = -1;

    public Search(Doc doc, Library lib) {
        this.lib = lib;
        for (Info info : lib.ordered) {
            String body = String.join(" ", info.lore) + " " + info.id.replace('_', ' ') + " " + info.craftText;
            all.add(new Entry(info.mob() ? Kind.MOB : Kind.ITEM, info.name, "item:" + info.id, info.id, info.stage, low(info.name), words(info.name), body, low(body)));
        }
        for (Info info : lib.npcs) {
            List<String> terms = new ArrayList<>(info.lore);
            terms.add(Place.area(lib, info.island));
            JsonObject notes = doc.npcs.get(info.id);
            if (notes != null) for (String key : List.of("why", "wants", "reward", "tip"))
                if (notes.has(key)) terms.add(plain(notes.get(key).getAsString(), lib));
            for (var recipe : info.own) if (recipe.kind() == Recipe.Kind.SHOP)
                for (String out : recipe.out()) terms.add(lib.name(Recipe.base(out)));
            String alias = info.id.equals("JAX_NPC") ? " archer archery arqueiro arquero стрелец лучник" : "";
            String body = String.join(" ", terms) + alias;
            npcTerms.merge(npcKey(info.name, info.island), low(body), (a, b) -> a + " " + b);
            all.add(new Entry(Kind.NPC, info.name, "item:" + info.id, info.id, info.stage, low(info.name), words(info.name + alias), body, low(body)));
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

    private static String npcKey(String name, String island) {
        return island + ":" + low(name).replace(" (npc)", "").strip();
    }

    public String npcTerms(String name, String island) {
        return npcTerms.getOrDefault(npcKey(name, island), "");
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

    static class Filters {
        Kind kind;
        int stage = -1, rarity = -1, craft;
        String method = "", group = "";

        boolean matches(Entry entry, Library lib) {
            if (kind != null && entry.kind != kind || stage >= 0 && entry.stage != stage) return false;
            if (craft == 0 && method.isEmpty() && rarity < 0 && group.isEmpty()) return true;
            if (entry.kind != Kind.ITEM) return false;
            Info info = lib.items.get(entry.ref);
            return (craft == 0 || (craft == 1) == lib.sources.has(info.id, "crafting"))
                && (method.isEmpty() || lib.sources.has(info.id, method))
                && (rarity < 0 || info.rarity == rarity)
                && (group.isEmpty() || group.equals(groupOf(info.kind)));
        }

        static String groupOf(String kind) {
            return switch (kind) {
                case "SWORD", "LONGSWORD", "BOW", "WAND" -> "weapons";
                case "HELMET", "CHESTPLATE", "LEGGINGS", "BOOTS" -> "armor";
                case "NECKLACE", "CLOAK", "BELT", "GLOVES", "BRACELET" -> "equipment";
                case "AXE", "PICKAXE", "DRILL", "SHOVEL", "ROD", "TOOL", "HOE" -> "tools";
                case "ACCESSORY" -> "accessories";
                case "PET" -> "pets";
                case "COSMETIC", "DYE", "SKIN" -> "cosmetics";
                default -> "other";
            };
        }
    }

    List<Hit> find(String query, Filters filters) {
        String[] tokens = words(query);
        List<Hit> hits = new ArrayList<>();
        String whole = low(query).trim();
        Alt[] names = alts;
        for (int i = 0; i < all.size(); i++) {
            Entry entry = all.get(i);
            if (!filters.matches(entry, lib)) continue;
            int score = tokens.length == 0 ? 1 : score(entry, names == null ? null : names[i], tokens, whole);
            if (score > 0) hits.add(new Hit(entry, score));
        }
        if (tokens.length != 0) hits.sort(Comparator.comparingInt((Hit hit) -> -hit.score).thenComparingInt(hit -> hit.entry.title.length()));
        return hits;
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
        else if (lower.contains(whole)) total += 30;
        else if (entry.kind == Kind.NPC && java.util.Arrays.asList(entry.words).contains(whole)) total += 150;
        return total + switch (entry.kind) {
            case PAGE -> 25;
            case NPC -> 10;
            case TEXT -> -5;
            case ITEM, MOB -> 0;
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
