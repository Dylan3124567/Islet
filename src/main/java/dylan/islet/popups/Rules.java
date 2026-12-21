package dylan.islet.popups;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dylan.islet.Runs;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;

//knows which chat lines are the game talking, from popups.json
public class Rules {
    private record Rule(Pattern match, String group, String look, String title, String text, String icon, String key, int count, boolean items) {
    }

    private record Head(Pattern match, String icon) {
    }

    //players can type anything, so a line that looks like a player said it is never touched
    private static final Pattern PLAYER = Pattern.compile("^(?:(?:Party|Guild|Officer|Co-op|P|G|O) > .*|(?:From (?!stash: )|To ).*|(?:«[^»]*» ?)?(?:\\[\\d+[^]]*] ?)?(?:\\[[^]]{1,8}] ?)?\\w{1,16}(?: \\[[^]]{1,8}])?: .*)", Pattern.DOTALL);
    //SKILL LEVEL UP and so on. a friend request has the same lines around it, but nobody shouts there
    private static final Pattern NEWS = Pattern.compile("\\W*[A-Z]{3,}\\b.*", Pattern.DOTALL);
    private static final Pattern GROUP = Pattern.compile("\\$(\\d)");
    private static final Pattern ITEM = Pattern.compile("\\s*([+-][\\d,]+ .+?)(?: \\([^)]+\\))?\\s*");
    private static final int ITEMS = 5;

    private final List<Rule> rules = new ArrayList<>();
    private final List<Head> heads = new ArrayList<>(); //big lines like NEW OBJECTIVE with more lines under them
    private final List<Pattern> social = new ArrayList<>(); //words in a message between two lines
    private final List<Pattern> alone = new ArrayList<>(); //messages without lines around them
    private final List<Pattern> lists = new ArrayList<>();
    public final Map<String, String> skills = new HashMap<>();

    public Rules() {
        JsonObject json = JsonParser.parseReader(new InputStreamReader(Rules.class.getResourceAsStream("/assets/islet/popups.json"), StandardCharsets.UTF_8)).getAsJsonObject();
        for (var entry : json.getAsJsonArray("rules")) {
            JsonObject rule = entry.getAsJsonObject();
            rules.add(new Rule(Pattern.compile(rule.get("match").getAsString()), rule.get("group").getAsString(), rule.get("look").getAsString(),
                text(rule, "title"), text(rule, "text"), text(rule, "icon"), text(rule, "key"), rule.has("count") ? rule.get("count").getAsInt() : 0, rule.has("items")));
        }
        for (var entry : json.getAsJsonArray("heads")) {
            heads.add(new Head(Pattern.compile(entry.getAsJsonObject().get("match").getAsString()), entry.getAsJsonObject().get("icon").getAsString()));
        }
        read(json, "social", social);
        read(json, "alone", alone);
        read(json, "lists", lists);
        json.getAsJsonObject("skills").entrySet().forEach(skill -> skills.put(skill.getKey(), skill.getValue().getAsString()));
    }

    private static void read(JsonObject json, String name, List<Pattern> into) {
        for (var entry : json.getAsJsonArray(name)) into.add(Pattern.compile(entry.getAsString()));
    }

    private static String text(JsonObject rule, String name) {
        return rule.has(name) ? rule.get(name).getAsString() : "";
    }

    //the icon for a big line, null when its something else
    public String head(String plain) {
        for (Head head : heads) {
            if (head.match.matcher(plain).matches()) return head.icon;
        }
        return null;
    }

    public boolean news(String first) {
        return NEWS.matcher(first).matches();
    }

    //whats about other players never looks like a reward
    public boolean social(String plain) {
        return found(social, plain);
    }

    public boolean alone(String plain) {
        return found(alone, plain);
    }

    //who is in your party or guild, thats for reading
    public boolean list(String plain) {
        return found(lists, plain);
    }

    private static boolean found(List<Pattern> patterns, String plain) {
        return patterns.stream().anyMatch(line -> line.matcher(plain).find());
    }

    public static boolean fromPlayer(String plain) {
        return PLAYER.matcher(plain.strip()).matches();
    }

    //null when its not something to pop up. a rule with the look none gives a popup without a title
    public Popup find(Component message) {
        Runs runs = Runs.of(message);
        String plain = runs.plain();
        if (plain.isBlank() || fromPlayer(plain)) return null;
        for (Rule rule : rules) {
            Matcher m = rule.match.matcher(plain);
            if (!m.matches()) continue;
            Component title = rule.look.equals("none") ? null : part(rule.title, runs, m);
            List<Component> lines = rule.text.isEmpty() ? List.of() : List.of(part(rule.text, runs, m));
            List<Component> items = rule.items ? items(runs) : List.of();
            if (!items.isEmpty()) lines = items;
            int count = count(rule, m);
            if (count < 1) return null;
            return new Popup(rule.group, rule.look.equals("banner"), fill(rule.icon, m), title, lines, count, fill(rule.key, m));
        }
        return null;
    }

    //what went into the sacks is only in the tooltip of the line
    private static List<Component> items(Runs message) {
        Set<Component> tooltips = new LinkedHashSet<>();
        for (Runs.Run run : message.runs()) {
            if (run.style().getHoverEvent() instanceof HoverEvent.ShowText show) tooltips.add(show.value());
        }
        List<Component> items = new ArrayList<>();
        for (Component tooltip : tooltips) {
            Runs runs = Runs.of(tooltip);
            int from = 0;
            for (String line : runs.plain().split("\n", -1)) {
                Matcher m = ITEM.matcher(line);
                if (m.matches()) items.add(runs.cut(from + m.start(1), from + m.end(1)).text());
                from += line.length() + 1;
            }
        }
        if (items.size() <= ITEMS) return items;
        List<Component> some = new ArrayList<>(items.subList(0, ITEMS - 1));
        some.add(Component.translatable("islet.popups.more", items.size() - some.size()));
        return some;
    }

    private static int count(Rule rule, Matcher m) {
        if (rule.count == 0 || m.group(rule.count) == null) return 1;
        try {
            return Integer.parseInt(m.group(rule.count).replace(",", ""));
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    //a lone $1 keeps hypixels colors, anything else is either our own text or put together from parts
    private static Component part(String template, Runs runs, Matcher m) {
        if (template.matches("\\$\\d")) {
            int group = template.charAt(1) - '0';
            if (m.start(group) < 0) return Component.empty();
            return runs.cut(m.start(group), m.end(group)).trim().text();
        }
        return template.contains("$") ? Component.literal(fill(template, m)) : Component.translatable(template);
    }

    private static String fill(String template, Matcher m) {
        return GROUP.matcher(template).replaceAll(found -> {
            String group = m.group(Integer.parseInt(found.group(1)));
            return Matcher.quoteReplacement(group == null ? "" : group.strip());
        });
    }
}
