package dylan.islet.quests;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

//reads the objectives the server shows, in the sidebar and in the boss bar
public class Objectives {
    public record Seen(String text, double arrow) {
    }

    private static final Pattern HEAD = Pattern.compile("Objective\\s*([←↖↑↗→↘↓↙])?\\s*");
    private static final Pattern BAR = Pattern.compile("Objective:\\s*(.+)");
    private static final String ARROWS = "↑↗→↘↓↙←↖"; //clockwise from straight ahead
    private static final int MAX = 4;

    //the lines under the Objective heading, up to the next empty line. arrow is the heading arrow in degrees to the right
    public static List<Seen> sidebar(List<String> lines) {
        List<Seen> found = new ArrayList<>();
        for (int i = 0; i < lines.size(); i++) {
            Matcher head = HEAD.matcher(lines.get(i).trim());
            if (!head.matches()) continue;
            double arrow = head.group(1) == null ? Double.NaN : ARROWS.indexOf(head.group(1).charAt(0)) * 45.0;
            for (int j = i + 1; j < lines.size() && found.size() < MAX; j++) {
                String text = lines.get(j).trim();
                if (text.isEmpty()) break;
                found.add(new Seen(text, arrow));
            }
            break;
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
            for (int j = i + 1; j < hide.length && !lines.get(j).trim().isEmpty() && j - i <= MAX; j++) hide[j] = true;
            break;
        }
        return hide;
    }

    //the npc named in the text, the last one when there are two like in Give X to Y. null when none
    public static Npc npcIn(String text, String island) {
        String lower = Catalog.key(text);
        String best = null;
        int bestAt = -1;
        for (String name : Catalog.npcs().keySet()) {
            int at = lower.lastIndexOf(name);
            if (at < 0 || !boundary(lower, at, name.length())) continue;
            if (at > bestAt || at == bestAt && name.length() > best.length()) {
                best = name;
                bestAt = at;
            }
        }
        return best == null ? null : Catalog.npc(best, island);
    }

    private static boolean boundary(String text, int at, int length) {
        boolean before = at == 0 || !Character.isLetter(text.charAt(at - 1));
        boolean after = at + length >= text.length() || !Character.isLetter(text.charAt(at + length));
        return before && after;
    }
}
