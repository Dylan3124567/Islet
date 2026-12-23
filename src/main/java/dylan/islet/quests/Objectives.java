package dylan.islet.quests;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

//reads the objectives the server shows, in the sidebar and in the boss bar
public class Objectives {
    public record Seen(String text, double arrow) {
    }

    record Match(Quest quest, int step, String count) {
        Quest.Step stop() {
            return quest.steps().get(step);
        }
    }

    private static final Pattern HEAD = Pattern.compile("(?i)Objective:?\\s*([←↖↑↗→↘↓↙])?\\s*");
    private static final Pattern BAR = Pattern.compile("(?i)Objective:\\s*(.+)");
    private static final Pattern END = Pattern.compile("(?i)(?:Purse|Piggy|Bits|Bank|Area|Profile|Server):.*|www\\.hypixel\\.net|[⏣ф\\ue067].*");
    private static final Pattern COUNT = Pattern.compile("[\\[(]?\\d+\\s*/\\s*\\d+[\\])]?");
    private static final Pattern PROGRESS = Pattern.compile("(.+?)(?:\\s*:\\s*|\\s+|(?=[\\[(]))[\\[(]?(\\d{1,6})\\s*/\\s*([1-9]\\d{0,5})[\\])]?");
    private static final Pattern ACTION = Pattern.compile("(?i)^(?:talk to|speak to|return to|visit|meet|give|bring|deliver|show|find|help)\\s+");
    private static final Pattern BADGE = Pattern.compile("[\\p{Co}⏣ф]\\s*|[.!]$");
    private static final String ARROWS = "↑↗→↘↓↙←↖"; //clockwise from straight ahead
    private static final int MAX = 4;

    //the lines under the Objective heading, up to the next empty line. arrow is the heading arrow in degrees to the right
    public static List<Seen> sidebar(List<String> lines) {
        List<Seen> found = new ArrayList<>();
        boolean[] block = lines(lines);
        double arrow = Double.NaN;
        for (int i = 0; i < lines.size(); i++) {
            if (!block[i]) continue;
            String text = lines.get(i).trim();
            Matcher head = HEAD.matcher(text);
            if (head.matches()) {
                if (head.group(1) != null) arrow = ARROWS.indexOf(head.group(1)) * 45.0;
            } else if (!found.isEmpty() && COUNT.matcher(text).matches()) {
                Seen previous = found.removeLast();
                found.add(new Seen(previous.text() + " " + text, previous.arrow()));
            } else found.add(new Seen(text, found.isEmpty() ? arrow : Double.NaN));
        }
        return found;
    }

    //the boss bar says Objective: text
    public static Seen bar(String name) {
        Matcher m = BAR.matcher(name.trim());
        return m.matches() ? new Seen(m.group(1).trim(), Double.NaN) : null;
    }

    public static boolean isBar(String name) {
        return BAR.matcher(name.trim()).matches();
    }

    //true for the heading and the lines under it, so they can be left off the board
    public static boolean[] lines(List<String> lines) {
        boolean[] hide = new boolean[lines.size()];
        for (int i = 0; i < hide.length; i++) {
            if (!HEAD.matcher(lines.get(i).trim()).matches()) continue;
            hide[i] = true;
            for (int j = i + 1; j < hide.length && j - i <= MAX; j++) {
                String text = lines.get(j).trim();
                if (text.isEmpty() || END.matcher(text).matches()) break;
                hide[j] = true;
            }
            break;
        }
        return hide;
    }

    static String key(String text) {
        Matcher count = PROGRESS.matcher(text.trim());
        return Catalog.key(BADGE.matcher(count.matches() ? count.group(1) : text.trim()).replaceAll("")).replace('’', '\'');
    }

    //A boss bar may supply the count while only the sidebar has the arrow.
    static void merge(List<Seen> found, Seen boss) {
        for (int i = 0; i < found.size(); i++) {
            Seen side = found.get(i);
            if (!key(side.text()).equals(key(boss.text()))) continue;
            if (PROGRESS.matcher(boss.text()).matches() && match(boss.text()) != null)
                found.set(i, new Seen(boss.text(), side.arrow()));
            return;
        }
        found.add(boss);
    }

    //After a hand-in Hypixel reuses the greeting label, e.g. "Talk to the Bartender".
    static Match current(String text) {
        Match match = match(text);
        if (match == null || match.step() != 0 || match.stop().npc().isEmpty()) return match;
        Quest quest = match.quest();
        int next = Progress.now().next(quest);
        //The End switches straight from 4/5 to the original greeting without a completion banner.
        if (quest.id().equals("lone_adventurer") && next == 1) {
            String last = Progress.now().state(quest.id()).lastCount;
            if (last.equals("4/5") || last.equals("5/5")) return new Match(quest, 2, "");
        }
        if (quest.ordered() && next >= 2 && quest.steps().get(next).npc().equals(match.stop().npc())
            && quest.steps().get(next).place() == null) return new Match(quest, next, "");
        return match;
    }

    static String destination(String text) {
        String key = key(text);
        if (!key.startsWith("travel to ") && !key.startsWith("visit ") && !key.startsWith("go to ")) return "";
        String name = key.substring(key.startsWith("travel to ") ? 10 : 6);
        String island = Catalog.islandId(name);
        return !island.isEmpty() || !name.startsWith("the ") ? island : Catalog.islandId(name.substring(4));
    }

    //Only an entire step or an explicit server label can identify a quest. A shared NPC cannot.
    static Match match(String text) {
        Matcher count = PROGRESS.matcher(text.trim());
        String total = count.matches() ? count.group(3) : null;
        if (total != null && Integer.parseInt(count.group(2)) > Integer.parseInt(total)) return null;
        String key = key(text);
        if (key.isEmpty()) return null;
        Match found = null;
        for (Quest quest : Catalog.quests()) {
            for (int i = 0; i < quest.steps().size(); i++) {
                Quest.Step step = quest.steps().get(i);
                if (!step.text().equalsIgnoreCase(key) && (step.objectives() == null ||
                    step.objectives().stream().noneMatch(key::equalsIgnoreCase))) continue;
                //The same action can appear in different challenges. Require a matching quota.
                if (total != null && !List.of(step.text().split(" ")).contains(total)) continue;
                if (found != null) return null;
                found = new Match(quest, i, total == null ? "" : count.group(2) + "/" + total);
            }
        }
        return found;
    }

    //The recipient comes last in "Give X to Y". Prefer the complete name over a suffix.
    public static Npc npcIn(String text, String island) {
        String lower = Catalog.key(text);
        if (!ACTION.matcher(lower).find()) return null;
        String best = null;
        int bestAt = -1;
        for (String name : Catalog.npcs().keySet()) {
            int at = lower.lastIndexOf(name);
            if (at < 0 || !boundary(lower, at, name.length())) continue;
            if (best == null || at + name.length() > bestAt + best.length() ||
                at + name.length() == bestAt + best.length() && name.length() > best.length()) {
                best = name;
                bestAt = at;
            }
        }
        return best == null ? null : Catalog.npc(best, island);
    }

    private static boolean boundary(String text, int at, int length) {
        boolean before = at == 0 || !Character.isLetterOrDigit(text.charAt(at - 1));
        boolean after = at + length >= text.length() || !Character.isLetterOrDigit(text.charAt(at + length));
        return before && after;
    }
}
