package dylan.islet.coop.local;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.UnaryOperator;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

//faces, laughing and everything else people only write in chats. the list comes with the language file
public class Terms {
    private static final Pattern STAYS = Pattern.compile("[\\p{IsExtended_Pictographic}\\p{IsEmoji_Modifier}\\x{1F1E6}-\\x{1F1FF}\\x{FE0F}\\x{200D}]+|https?://\\S+|(?<!\\S)/\\w(?!/).*|:[a-z_]{2,}:");
    private static final String SIDES = "\\p{L}\\p{N}";
    private static final String LOOSE = "-.,'\"*~="; //rock-n-roll and 1.3.5 have these too
    private static final Pattern REST = Pattern.compile("[.!?…]*|,+\\s*(.+)");

    //to is null for one that stays how it is
    private record Term(String from, String to) {
    }

    private static class Swap {
        final List<Term> terms;
        final Pattern pattern;

        //the longest first, so >:( wins over :(
        Swap(List<Term> all, String first) {
            terms = new ArrayList<>(all);
            terms.sort((a, b) -> b.from().length() - a.from().length());
            StringBuilder any = new StringBuilder(first);
            for (Term term : terms) any.append(any.isEmpty() ? "" : "|").append('(').append(pattern(term.from())).append(')');
            pattern = Pattern.compile(any.isEmpty() ? "(?!)" : any.toString(), Pattern.UNICODE_CASE);
        }

        String apply(MatchResult m) {
            for (int i = 1; i <= m.groupCount(); i++) {
                String to = m.group(i) == null ? null : terms.get(i - 1).to();
                if (to != null) return like(m.group(i), to);
            }
            return m.group();
        }

        String apply(String text) {
            return pattern.matcher(text).replaceAll(m -> Matcher.quoteReplacement(apply(m)));
        }
    }

    private final Swap out;
    private final Swap alone;
    private final Swap read;
    private final Swap write;

    public Terms(JsonObject list) {
        List<Term> plain = new ArrayList<>();
        for (JsonElement face : list.has("keep") ? list.getAsJsonArray("keep") : new JsonArray()) plain.add(new Term(face.getAsString(), null));
        plain.addAll(terms(list, "say"));
        out = new Swap(plain, STAYS.pattern());
        alone = new Swap(terms(list, "alone"), "");
        read = new Swap(terms(list, "read"), "");
        write = new Swap(terms(list, "write"), "");
    }

    private static List<Term> terms(JsonObject list, String name) {
        List<Term> terms = new ArrayList<>();
        if (list.has(name)) list.getAsJsonObject(name).entrySet().forEach(one -> terms.add(new Term(one.getKey(), one.getValue().getAsString())));
        return terms;
    }

    //;-; is also ;--; and haha is also hahahaha. short faces have to be written like in the list, b) isnt B)
    private static String pattern(String from) {
        boolean word = from.codePoints().allMatch(c -> Character.isLetter(c) || c == ' ' || c == '\'');
        int unit = 1;
        while (unit < from.length() && !from.equals(from.substring(0, unit).repeat(from.length() / unit))) unit++;
        StringBuilder out = new StringBuilder(word || from.length() > 2 ? "(?i:" : "(?:");
        if (Character.isLetterOrDigit(from.codePointAt(0))) out.append(word ? "(?<![" + SIDES + "'’-])" : "(?<![" + SIDES + "])");
        else if (LOOSE.indexOf(from.charAt(0)) >= 0) out.append("(?<![" + SIDES + "])");
        else if (from.length() < 3) out.append("(?<!\\p{N})(?<!(?<!\\p{L})\\p{L})"); //12:30 and x:3 arent cats
        if (unit < from.length()) {
            out.append("(?:").append(Pattern.quote(from.substring(0, unit))).append("){").append(from.length() / unit).append(",}");
            if (unit > 1) out.append("(?:").append(Pattern.quote(from.substring(0, 1))).append(")?");
        } else {
            for (int i = 0; i < from.length(); ) {
                int c = from.codePointAt(i);
                int count = 0;
                for (; i < from.length() && from.codePointAt(i) == c; i += Character.charCount(c)) count++;
                out.append(Pattern.quote(Character.toString(c))).append('{').append(count).append(",}");
            }
        }
        if (Character.isLetterOrDigit(from.codePointBefore(from.length()))) out.append(word ? "(?![" + SIDES + "'’-])" : "(?![" + SIDES + "])");
        else if (LOOSE.indexOf(from.charAt(from.length() - 1)) >= 0) out.append("(?![" + SIDES + "])");
        return out.append(')').toString();
    }

    //LMAO is louder than lmao
    private static String like(String typed, String to) {
        if (typed.length() > 2 && typed.equals(typed.toUpperCase(Locale.ROOT)) && !typed.equals(typed.toLowerCase(Locale.ROOT))) return to.toUpperCase(Locale.ROOT);
        return Character.isUpperCase(typed.codePointAt(0)) ? Character.toUpperCase(to.charAt(0)) + to.substring(1) : to;
    }

    //gives everything between the faces to the translator
    String say(String text, UnaryOperator<String> translate) {
        StringBuilder said = new StringBuilder();
        Matcher m = out.pattern.matcher(text);
        int at = 0;
        while (m.find()) {
            said.append(translate.apply(text.substring(at, m.start()))).append(out.apply(m));
            at = m.end();
            while (at < text.length() && ",.!?…".indexOf(text.charAt(at)) >= 0) said.append(text.charAt(at++));
        }
        return said.append(translate.apply(text.substring(at))).toString();
    }

    //nossa is wow, but nossa ilha is our island
    String alone(String text, UnaryOperator<String> translate) {
        Matcher m = alone.pattern.matcher(text);
        if (!m.lookingAt()) return translate.apply(text);
        Matcher rest = REST.matcher(text.substring(m.end()));
        if (!rest.matches()) return translate.apply(text);
        return alone.apply(m) + (rest.group(1) == null ? rest.group() : ", " + alone(rest.group(1), translate));
    }

    String before(String text) {
        return read.apply(text);
    }

    String after(String text) {
        return write.apply(text);
    }
}
