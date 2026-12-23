package dylan.islet.words;

import dylan.islet.Runs;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.network.chat.Style;

//what a piece of text is looked up by. numbers turn into #, icons into * and §1 §2 mark where the style changes,
//so one translation fits every amount and color. what was taken out is kept to put back in
public record Key(String text, String plain, List<Runs.Run> numbers, List<Runs.Run> icons, List<Style> styles) {
    //roman numbers go up to LXXXIX, like a skill level
    private static final Pattern NUMBER = Pattern.compile("\\d+(?:,\\d+)*(?:\\.\\d+)?|(?<= )(?:(?:XL|L?X{0,3})(?:IX|IV|V?I{1,3}|V)|XL|L?X{1,3}|L)(?=$|[,)/\\]➜.]| ?➜)|(?<= )(?:(?:XL|L?X{0,3})(?:IX|IV|VI{0,3}|II{1,2})|XL|L?X{1,3}|L)(?![\\w'’])");

    public static Key of(Runs runs) {
        StringBuilder text = new StringBuilder();
        StringBuilder plain = new StringBuilder();
        List<Runs.Run> numbers = new ArrayList<>();
        List<Runs.Run> icons = new ArrayList<>();
        List<Style> styles = new ArrayList<>();
        String whole = runs.plain();
        Matcher number = NUMBER.matcher(whole);
        int next = number.find() ? number.start() : -1;

        int at = 0;
        boolean space = false;
        for (Runs.Run run : runs.runs()) {
            boolean marked = styles.isEmpty();
            if (marked) styles.add(run.style());
            for (int i = 0; i < run.text().length(); i++, at++) {
                char c = run.text().charAt(i);
                if (next >= 0 && at >= number.end()) next = number.find() ? number.start() : -1;
                //a number that goes over a style change belongs to where it started
                if (next >= 0 && at > next) continue;
                if (c == ' ' || c == '\u00a0') {
                    space = text.length() > 0;
                    continue;
                }
                //spaces count for the run before them, hypixel puts the color code on either side
                if (space) {
                    text.append(' ');
                    plain.append(' ');
                    space = false;
                }
                if (!marked) {
                    marked = true;
                    if (!run.style().equals(styles.get(styles.size() - 1))) {
                        styles.add(run.style());
                        text.append('§').append(mark(styles.size() - 1));
                    }
                }
                if (at == next) {
                    numbers.add(new Runs.Run(number.group(), run.style()));
                    add(text, plain, '#');
                } else if (icon(c)) {
                    icons.add(new Runs.Run(String.valueOf(c), run.style()));
                    add(text, plain, '*');
                } else {
                    add(text, plain, c);
                }
            }
        }
        return new Key(text.toString(), plain.toString(), numbers, icons, styles);
    }

    private static void add(StringBuilder text, StringBuilder plain, char c) {
        text.append(c);
        plain.append(c);
    }

    public static char mark(int i) {
        return Character.forDigit(Math.min(i, 35), 36);
    }

    //hypixels own icons and the odd symbols it used before those
    private static boolean icon(char c) {
        if (c == '#' || c == '*') return true;
        if (c < 0x2010) return c == 0x46a || c == 0x489;
        return !(c >= 0x2010 && c <= 0x2026) || c == 0x2022 || c == 0x2023;
    }
}
