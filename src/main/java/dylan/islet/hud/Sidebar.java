package dylan.islet.hud;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

//splits the scoreboard into what the info panel shows and what stays on the board
public class Sidebar {
    private static final Pattern FIRST = Pattern.compile("(\\d+/\\d+/\\d+)\\s*(\\S*)");
    private static final Pattern DATE = Pattern.compile("((?:Early |Late )?(?:Spring|Summer|Autumn|Winter) \\d+\\w\\w)");
    private static final Pattern TIME = Pattern.compile("(\\d+:\\d+[ap]m)");
    private static final Pattern PURSE = Pattern.compile("(?:Purse|Piggy): ([\\d,.]+)");
    private static final Pattern BITS = Pattern.compile("Bits: ([\\d,.]+)");
    private static final String PINS = "\ue067⏣ф";

    //true for every line that should stay on the board
    public static boolean[] read(List<String> lines, Stats stats) {
        boolean[] keep = new boolean[lines.size()];
        stats.rift = false;
        stats.location = stats.server = stats.date = stats.time = stats.purse = stats.bits = "";
        for (int i = 0; i < keep.length; i++) {
            String line = lines.get(i).trim();
            keep[i] = !line.isEmpty() && !take(line, stats);
        }
        return keep;
    }

    private static boolean take(String line, Stats stats) {
        Matcher m = FIRST.matcher(line);
        if (m.lookingAt()) {
            stats.server = m.group(2);
            return true;
        }
        if (PINS.indexOf(line.charAt(0)) >= 0) {
            stats.rift = line.charAt(0) == 'ф';
            stats.location = line.substring(1).trim();
            return true;
        }
        if (line.contains("www.hypixel.net")) return true;
        if ((m = DATE.matcher(line)).lookingAt()) stats.date = m.group(1);
        else if ((m = TIME.matcher(line)).lookingAt()) stats.time = m.group(1);
        else if ((m = PURSE.matcher(line)).lookingAt()) stats.purse = m.group(1);
        else if ((m = BITS.matcher(line)).lookingAt()) stats.bits = m.group(1);
        else return false;
        return true;
    }
}
