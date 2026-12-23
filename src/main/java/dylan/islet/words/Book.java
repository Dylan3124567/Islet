package dylan.islet.words;

import com.google.gson.JsonParser;
import dylan.islet.Islet;
import dylan.islet.Runs;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.UnaryOperator;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.network.chat.Style;

//the words of one language, from assets/islet/words
public class Book {
    private static final Map<String, String> FILES = Map.of("pt", "pt_br", "es", "es_es", "mk", "mk_mk", "ru", "ru_ru");

    private static final Pattern SLOT = Pattern.compile("\\{(\\d)([=@]?)}");
    private static final int SLOT_WORDS = 7; //more than that isnt a name
    private static final String NAME = "((?:(?![!?] |" + Split.TAG + ").)+?)"; //never goes over the end of a sentence
    private static final Set<String> JOINS = Set.of("of", "the", "and", "in", "on", "to", "a", "an", "for", "with", "from", "at");
    private static final Pattern NOT_A_NAME = Pattern.compile(" (?:to|for|from|with) (?:your|my|the) | (?:is|are|was|has|have) |\\b(?:you|your)\\b");

    //a sentence with names in it, like You bought {1}!. the english is a regex, {1=} stays as it is and {1@} is a single word
    private record Shape(Pattern match, String words) {
    }

    public final String language;
    private final Map<String, String> words = new HashMap<>();
    private final Map<String, String> plain = new HashMap<>(); //without the style marks, for when the colors are cut up differently

    private final List<Shape> shapes = new ArrayList<>();

    private Book(String language) {
        this.language = language;
    }

    //brazil and portugal share one, so do all the spanish ones. null when there is none
    public static Book open(String code) {
        String file = FILES.get(code.split("_")[0]);
        if (file == null) return null;
        try (InputStream in = Book.class.getResourceAsStream("/assets/islet/words/" + file + ".json")) {
            if (in == null) return null;
            return read(code.split("_")[0], new InputStreamReader(in, StandardCharsets.UTF_8));
        } catch (IOException | RuntimeException e) {
            Islet.LOG.error("couldnt read the words for " + code, e);
            return null;
        }
    }

    public static Book read(String language, java.io.Reader json) {
        Book book = new Book(language);
        JsonParser.parseReader(json).getAsJsonObject().entrySet().forEach(entry -> {
            if (entry.getKey().contains("{1")) {
                //one bad shape must not take the whole book down
                try {
                    book.shapes.add(new Shape(Pattern.compile(entry.getKey().replaceAll("\\{\\d@}", "(\\\\S+?)").replaceAll("\\{\\d=?}", Matcher.quoteReplacement(NAME))), entry.getValue().getAsString()));
                } catch (java.util.regex.PatternSyntaxException bad) {
                    Islet.LOG.warn("bad shape in the words: " + entry.getKey());
                }
                return;
            }
            book.words.put(entry.getKey(), entry.getValue().getAsString());
            book.plain.putIfAbsent(entry.getKey().replaceAll("§.", ""), entry.getValue().getAsString());
        });
        return book;
    }

    public int size() {
        return words.size();
    }

    //null when its not in here
    public Runs find(Runs text) {
        if (text.runs().isEmpty()) return null;
        Key key = Key.of(text);
        String found = words.get(key.text());
        if (found != null) return fill(found, key, true);
        found = plain.get(key.plain());
        if (found == null && (!key.numbers().isEmpty() || !key.icons().isEmpty())) found = plain.get(text.plain());
        //the icon in front of a place is missing in some of the english lines
        if (found == null && !key.plain().startsWith("*")) found = plain.get(key.plain().replace("* ", ""));
        // The server also sends bullet descriptions without their leading icon.
        if (found == null && key.plain().contains(" ")) {
            String bullet = plain.get("* " + key.plain());
            if (bullet != null && bullet.startsWith("* ")) found = bullet.substring(2);
        }
        return found == null ? null : fill(found, key, false);
    }

    //the names go through names, whats around them keeps the style it had in english
    public Runs shape(Runs text, UnaryOperator<Runs> names) {
        String plain = text.plain();
        for (Shape shape : shapes) {
            Matcher m = shape.match.matcher(plain);
            Runs done = m.matches() ? fill(shape, text, m, names) : null;
            if (done != null) return done;
        }
        return null;
    }

    private static Runs fill(Shape shape, Runs text, Matcher m, UnaryOperator<Runs> names) {
        List<Runs.Run> out = new ArrayList<>();
        Style style = styleAt(text, 0);
        Matcher slot = SLOT.matcher(shape.words);
        int at = 0;
        while (slot.find()) {
            int which = slot.group(1).charAt(0) - '0';
            if (which > m.groupCount() || m.start(which) < 0 || m.start(which) == m.end(which)) return null;
            flush(out, new StringBuilder(shape.words.substring(at, slot.start())), style);
            Runs name = text.cut(m.start(which), m.end(which));
            if (slot.group(2).isEmpty()) {
                Runs done = names.apply(name);
                if (done == null && m.group(which).endsWith("s")) done = names.apply(text.cut(m.start(which), m.end(which) - 1));
                if (done == null && !nameLike(m.group(which))) return null;
                if (done != null) name = done;
            }
            for (Runs.Run run : name.runs()) add(out, run.text(), run.style());
            int next = m.end(which);
            while (next < text.plain().length() - 1 && text.plain().charAt(next) == ' ') next++; //the space often still has the color of the name
            style = styleAt(text, next);
            at = slot.end();
        }
        flush(out, new StringBuilder(shape.words.substring(at)), style);
        return new Runs(out);
    }

    //Use in a crafting table. isnt about an item called in a crafting table. a name has no small words except the ones that join names
    private static boolean nameLike(String text) {
        if (Character.isLowerCase(text.charAt(0)) || text.endsWith(".") || text.contains(": ") || text.split(" ").length > SLOT_WORDS || NOT_A_NAME.matcher(text).find()) return false;
        for (String word : text.split(" ")) {
            if (!word.isEmpty() && Character.isLowerCase(word.charAt(0)) && !JOINS.contains(word)) return false;
        }
        return true;
    }

    private static Style styleAt(Runs text, int at) {
        int end = text.plain().length();
        return text.cut(Math.min(at, end - 1), Math.min(at, end - 1) + 1).runs().get(0).style();
    }

    //puts the numbers, icons and colors back in. a style mark says which part of the english it belongs to
    private Runs fill(String words, Key key, boolean marks) {
        List<Runs.Run> out = new ArrayList<>();
        StringBuilder part = new StringBuilder();
        Style style = key.styles().get(0);
        int number = 0;
        int icon = 0;
        for (int i = 0; i < words.length(); i++) {
            char c = words.charAt(i);
            if (c == '§' && i + 1 < words.length()) {
                int which = Character.digit(words.charAt(++i), 36);
                if (!marks || which < 0 || which >= key.styles().size()) continue;
                flush(out, part, style);
                style = key.styles().get(which);
            } else if (c == '#' && !key.numbers().isEmpty()) {
                int which = number++;
                if (i + 1 < words.length() && Character.isDigit(words.charAt(i + 1))) which = words.charAt(++i) - '1';
                Runs.Run value = key.numbers().get(Math.clamp(which, 0, key.numbers().size() - 1));
                flush(out, part, style);
                add(out, value.text(), marks ? style : value.style());
            } else if (c == '*' && icon < key.icons().size()) {
                Runs.Run value = key.icons().get(icon++);
                flush(out, part, style);
                add(out, value.text(), marks ? style : value.style());
            } else if (c == '{' && words.indexOf('|', i) > 0 && words.indexOf('}', i) > words.indexOf('|', i)) {
                int end = words.indexOf('}', i);
                String[] forms = words.substring(i + 1, end).split("\\|");
                Runs.Run value = key.numbers().isEmpty() ? null : key.numbers().get(Math.clamp(number - 1, 0, key.numbers().size() - 1));
                part.append(forms[Math.min(forms.length - 1, value == null ? forms.length - 1 : form(value.text()))]);
                i = end;
            } else {
                part.append(c);
            }
        }
        flush(out, part, style);
        return new Runs(out);
    }

    private static void flush(List<Runs.Run> out, StringBuilder part, Style style) {
        if (!part.isEmpty()) add(out, part.toString(), style);
        part.setLength(0);
    }

    private static void add(List<Runs.Run> out, String text, Style style) {
        Runs.Run last = out.isEmpty() ? null : out.getLast();
        if (last != null && last.style().equals(style)) out.set(out.size() - 1, new Runs.Run(last.text() + text, style));
        else out.add(new Runs.Run(text, style));
    }

    //which of {coin|coins} fits the number
    int form(String number) {
        long value;
        try {
            value = Long.parseLong(number.replace(",", "").split("\\.")[0]);
        } catch (NumberFormatException e) {
            return language.equals("ru") ? 2 : 1; //roman numbers
        }
        if (number.contains(".")) return 1;
        long last = value % 10;
        boolean teen = value % 100 >= 11 && value % 100 <= 14;
        if (language.equals("ru")) return last == 1 && !teen ? 0 : last >= 2 && last <= 4 && !teen ? 1 : 2;
        if (language.equals("mk")) return last == 1 && value % 100 != 11 ? 0 : 1;
        return value == 1 ? 0 : 1;
    }
}
