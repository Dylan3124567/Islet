package dylan.islet.guide;

import net.minecraft.network.chat.Component;

//the guides own words from the lang file. the strings are marked, so the paragraph layout knows they are already in the players language and the names put into them are not
public class L {
    public static String t(String key, Object... args) {
        Object[] wrapped = new Object[args.length];
        for (int i = 0; i < args.length; i++) wrapped[i] = args[i] instanceof String text ? Markup.ARG + text + Markup.ARG_END : args[i];
        return Markup.LANG + Component.translatable("islet.guide." + key, wrapped).getString() + Markup.LANG_END;
    }

    //same words without the markers, for text that is drawn as it is
    public static String p(String key, Object... args) {
        return Component.translatable("islet.guide." + key, args).getString();
    }

    public static Component c(String key, Object... args) {
        return Component.translatable("islet.guide." + key, args);
    }

    //1200 becomes 1.2k
    public static String compact(long n) {
        if (n >= 1_000_000_000L) return trim(n / 1e9) + "B";
        if (n >= 1_000_000L) return trim(n / 1e6) + "M";
        if (n >= 10_000L) return trim(n / 1e3) + "k";
        return Long.toString(n);
    }

    private static String trim(double v) {
        String s = String.format(java.util.Locale.ROOT, "%.1f", v);
        return s.endsWith(".0") ? s.substring(0, s.length() - 2) : s;
    }

    public static String coins(long n) {
        return String.format(java.util.Locale.ROOT, "%,d", n);
    }
}
