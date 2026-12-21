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

    private static final Pattern SAYS = Pattern.compile("^\\[NPC] ([^:\\r\\n]+?): ");
    private static final Pattern PAGE = Pattern.compile("\\s*\\[(\\d{1,4})/(\\d{1,4})]\\s*$");
    private static final String PROMPT = "Select an option:";

    //null when its not an npc talking
    public static Line of(Component message) {
        Runs runs = Runs.of(message).trim();
        String plain = runs.plain();
        Matcher says = SAYS.matcher(plain);
        if (!says.find() || says.group(1).isBlank()) return null;

        int end = plain.length();
        int prompt = plain.indexOf(PROMPT, says.end());
        if (prompt >= 0) end = prompt;
        int page = 0;
        int pages = 0;
        Matcher count = PAGE.matcher(plain.substring(0, end));
        if (count.find()) {
            end = count.start();
            page = Integer.parseInt(count.group(1));
            pages = Integer.parseInt(count.group(2));
        }
        if (end <= says.end()) return null;
        return new Line(says.group(1).trim(), runs.cut(says.end(), end).trim().text(), page, pages);
    }

    //the answers under Select an option, each one is a piece of text you can click
    public static List<Choice> choices(Component message) {
        Runs runs = Runs.of(message).trim();
        String plain = runs.plain();
        int prompt = plain.indexOf(PROMPT);
        if (prompt > 0 && !SAYS.matcher(plain).find()) return List.of();
        if (prompt >= 0) runs = runs.cut(prompt + PROMPT.length(), plain.length());
        //An answer can arrive in the next packet, without its own prompt.
        else if (!plain.startsWith("➜") && !plain.startsWith("[")) return List.of();

        List<Choice> found = new ArrayList<>();
        ClickEvent click = null;
        int start = 0;
        int at = 0;
        for (Runs.Run run : runs.runs()) {
            ClickEvent next = run.style().getClickEvent();
            if (next != null) {
                if (prompt < 0 && (!(next instanceof ClickEvent.RunCommand command) || !command.command().startsWith("/selectnpcoption "))) return List.of();
                if (!(next instanceof ClickEvent.RunCommand || next instanceof ClickEvent.Custom
                    || next instanceof ClickEvent.ShowDialog || next instanceof ClickEvent.SuggestCommand)) return List.of();
            }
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
