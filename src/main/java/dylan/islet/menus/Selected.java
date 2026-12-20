package dylan.islet.menus;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

//the value a filter, sort or toggle is on right now, the lore marks it with an arrow
public class Selected {
    private static final Pattern ARROW = Pattern.compile("^\\s*[\\u25b6\\u27a4\\u25ba\\u276f\\u25b8\\u203a\\u00bb]\\s*(.+?)\\s*$");
    private static final Pattern STATUS = Pattern.compile("^\\s*(?:Status|Current|Selected|Mode|Duration|Length|Amount|Type|Quantity)\\s*:\\s*(.+?)\\s*$");

    //null when the lore has no current value
    public static String of(List<String> lore) {
        for (String line : lore) {
            Matcher match = ARROW.matcher(line);
            if (match.matches()) return match.group(1);
        }
        for (String line : lore) {
            Matcher match = STATUS.matcher(line);
            if (match.matches()) return match.group(1);
        }
        return null;
    }
}
