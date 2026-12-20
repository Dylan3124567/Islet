package dylan.islet.talk;

import dylan.islet.Runs;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;

//one thing an npc says. page and pages are 0 when the server doesnt count them
public record Line(String name, Component text, int page, int pages) {
    public record Choice(Component label, ClickEvent click) {
    }

    private static final Pattern SAYS = Pattern.compile("^\\[NPC] ([^:]+?): ", Pattern.DOTALL);
    private static final Pattern PAGE = Pattern.compile("\\s*\\[(\\d+)/(\\d+)]\\s*$");

    //null when its not an npc talking
    public static Line of(Component message) {
        Runs runs = Runs.of(message).trim();
        String plain = runs.plain();
        Matcher says = SAYS.matcher(plain);
        if (!says.find()) return null;

        int end = plain.length();
        int page = 0;
        int pages = 0;
        Matcher count = PAGE.matcher(plain);
        if (count.find()) {
            end = count.start();
            page = Integer.parseInt(count.group(1));
            pages = Integer.parseInt(count.group(2));
        }
        return new Line(says.group(1).trim(), runs.cut(says.end(), end).trim().text(), page, pages);
    }

    //the answers under Select an option, each one is a piece of text you can click
    public static List<Choice> choices(Component message) {
        Runs runs = Runs.of(message);
        if (!runs.plain().stripLeading().startsWith("Select an option")) return List.of();

        List<Choice> found = new ArrayList<>();
        ClickEvent click = null;
        int start = 0;
        int at = 0;
        for (Runs.Run run : runs.runs()) {
            ClickEvent next = run.style().getClickEvent();
            if (next == null || !next.equals(click)) {
                if (click != null) add(found, runs.cut(start, at), click);
                start = at;
                click = next;
            }
            at += run.text().length();
        }
        if (click != null) add(found, runs.cut(start, at), click);
        return found;
    }

    private static void add(List<Choice> found, Runs runs, ClickEvent click) {
        String plain = runs.plain();
        int from = 0;
        int to = plain.length();
        while (from < to && "➜ \n[".indexOf(plain.charAt(from)) >= 0) from++;
        while (to > from && " \n]".indexOf(plain.charAt(to - 1)) >= 0) to--;
        if (from < to) found.add(new Choice(runs.cut(from, to).text(), click));
    }
}
