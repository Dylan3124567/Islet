package dylan.islet.words;

import dylan.islet.Runs;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;

//takes text apart into pieces that make sense on their own, the same way when it looks words up and when the word lists are made
public class Split {
    //one piece of a longer text. before and after are kept as they are
    public record Piece(Runs runs, int from, int to) {
    }

    private static final int WRAP = 27; //shorter lines than this were ended on purpose
    static final String TAG = "\\[(?:Bazaar|Auction|Sacks|Important)]"; //hypixel puts these in front of a message
    private static final Pattern SHOUT = Pattern.compile("(?<=[A-Za-z][!?]|" + TAG + ")\\s+(?=\\S)"); //SOUL! You found a Fairy Soul!
    private static final Pattern SENTENCE = Pattern.compile("(?<=[a-z)\\]%’'\"\\d][.!?])(?<!\\b(?:Dr|Mr|Mrs|Ms|Mk|St|vs|Jr)\\.)\\s+(?=[A-Z\"“(\\[+\\d])");
    private static final Pattern LABEL = Pattern.compile("^(\\[NPC] [^:]{2,40}|[^:.!?]{2,40}): (?=\\S)");
    private static final Pattern LABEL_LINE = Pattern.compile("^\\W*[A-Z][\\w'’& ]{1,28}: ?.*");
    private static final Pattern COUNT = Pattern.compile("\\(\\d+[/:]\\d+\\)$"); //like the (0/4) after a set bonus
    private static final Pattern CORE = Pattern.compile("^[\\s●•‣➜»>\\-–—=▶⋗(\\[{\"“✔✖❣☠⚔✦⚠■➤✆⚑\ue000-\uf8ff]*(.*?)[\\s●•➜»<\\-–—=)\\]}\"”\ue000-\uf8ff]*$", Pattern.DOTALL);

    //puts lines that were wrapped back together, empty lines stay as they are
    public static List<List<Runs>> paragraphs(List<Component> lines) {
        List<List<Runs>> out = new ArrayList<>();
        List<Runs> part = new ArrayList<>();
        for (Component line : lines) {
            Runs runs = Runs.of(line);
            if (!part.isEmpty() && !goesOn(part.get(0), part.get(part.size() - 1), runs)) {
                out.add(part);
                part = new ArrayList<>();
            }
            part.add(runs);
        }
        if (!part.isEmpty()) out.add(part);
        return out;
    }

    private static boolean goesOn(Runs first, Runs a, Runs b) {
        String above = a.plain().strip();
        String below = b.plain().strip();
        if (above.isEmpty() || below.isEmpty() || b.plain().startsWith("  ")) return false;
        if (".!?:".indexOf(above.charAt(above.length() - 1)) >= 0) return false;
        if (COUNT.matcher(above).find()) return false;
        if (above.length() + 1 + below.split(" ", 2)[0].length() < WRAP) return false;
        if (!Character.isLetterOrDigit(below.charAt(0)) && "+(\"'“*".indexOf(below.charAt(0)) < 0 && below.charAt(0) < 0xe000) return false;
        if (LABEL_LINE.matcher(below).matches()) return false;
        //An area icon can be the last glyph on one line and its coloured name on the next.
        if (Character.getType(above.charAt(above.length() - 1)) == Character.PRIVATE_USE) return true;

        Style last = style(a, false);
        Style next = style(b, true);
        if (last.equals(next)) return true;
        Style base = style(first, true);
        return next.equals(base) || last.equals(base) && !LABEL_LINE.matcher(above).matches();
    }

    private static Style style(Runs runs, boolean first) {
        Style found = Style.EMPTY;
        for (Runs.Run run : runs.runs()) {
            if (run.text().isBlank()) continue;
            found = run.style();
            if (first) return found;
        }
        return found;
    }

    public static Runs join(List<Runs> lines) {
        if (lines.size() == 1) return lines.get(0);
        List<Runs.Run> all = new ArrayList<>();
        for (Runs line : lines) {
            Runs trimmed = line.trim();
            if (!all.isEmpty()) {
                Runs.Run end = all.remove(all.size() - 1);
                all.add(new Runs.Run(end.text() + " ", end.style()));
            }
            all.addAll(trimmed.runs());
        }
        return new Runs(all);
    }

    public static List<Piece> sentences(Runs runs) {
        return cut(runs, SENTENCE);
    }

    public static List<Piece> shouts(Runs runs) {
        return cut(runs, SHOUT);
    }

    private static List<Piece> cut(Runs runs, Pattern ends) {
        List<Piece> out = new ArrayList<>();
        String plain = runs.plain();
        Matcher m = ends.matcher(plain);
        int from = 0;
        while (m.find()) {
            out.add(new Piece(runs.cut(from, m.start()), from, m.start()));
            from = m.end();
        }
        out.add(new Piece(runs.cut(from, plain.length()), from, plain.length()));
        return out;
    }

    //the part without bullets and brackets around it, null when there are no letters in it
    public static Piece core(Runs runs) {
        String plain = runs.plain();
        Matcher m = CORE.matcher(plain);
        if (!m.matches()) return null;
        int from = m.start(1);
        int to = m.end(1);
        //only take brackets off when both sides go
        if (from > 0 && to == plain.length() && "([".indexOf(plain.charAt(from - 1)) >= 0) from--;
        if (to < plain.length() && from == 0 && ")]".indexOf(plain.charAt(to)) >= 0) to++;
        if (plain.substring(from, to).chars().noneMatch(Character::isLetter)) return null;
        return new Piece(runs.cut(from, to), from, to);
    }

    //Strength: +5 gives where the name ends and where the value starts
    public static int[] label(Runs runs) {
        Matcher m = LABEL.matcher(runs.plain());
        return m.find() ? new int[] {m.end(1), m.end()} : null;
    }

    //a value next to a label is its own piece, unless its really a sentence with a colon in it
    public static boolean shortValue(String value) {
        return value.split(" ").length <= 5;
    }

    public static List<Piece> list(Runs runs) {
        String plain = runs.plain();
        if (!plain.contains(", ") || ".!?".indexOf(plain.charAt(plain.length() - 1)) >= 0) return List.of();
        String[] parts = plain.split(", ");
        List<Piece> out = new ArrayList<>();
        int at = 0;
        for (String part : parts) {
            if (part.split(" ").length > 4) return List.of();
            out.add(new Piece(runs.cut(at, at + part.length()), at, at + part.length()));
            at += part.length() + 2;
        }
        return out;
    }
}
