package dylan.islet.items;

import java.util.List;
import java.util.regex.Pattern;

//every item is an id with a count after a colon, like ENCHANTED_DIAMOND:16
public record Recipe(Kind kind, String source, List<String> in, List<String> out, List<String> chances, List<String> lines, String viewrecipe) {
    private static final Pattern COUNT = Pattern.compile("[0-9]+(?:\\.[0-9]+)?");

    private static int split(String token) {
        int at = token.lastIndexOf(':');
        return at > 0 && COUNT.matcher(token).region(at + 1, token.length()).matches() ? at : -1;
    }

    public static String base(String token) {
        int at = split(token);
        return at < 0 ? token : token.substring(0, at);
    }

    public static int count(String token) {
        int at = split(token);
        return at < 0 ? 1 : (int) Double.parseDouble(token.substring(at + 1));
    }

    public enum Kind {
        CRAFTING, FORGE, SHOP, TRADE, DROPS, UPGRADE, ESSENCE, OBTAIN
    }
}
