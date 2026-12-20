package dylan.islet.menus;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

//how far along something is, read from its lore
public record Progress(float fraction, String text) {
    private static final Pattern PERCENT = Pattern.compile("(?:Progress|Unlocked)[^%]*?(\\d+(?:\\.\\d+)?)%");
    private static final Pattern FILLED = Pattern.compile("(?:Filled|[Dd]onated|[Cc]rafted|Completed|Collected|Found):\\s*([\\d,.]+[kKmMbB]?)\\s*/\\s*([\\d,.]+[kKmMbB]?)");
    private static final Pattern RATIO = Pattern.compile("^\\s*([\\d,.]+[kKmMbB]?)\\s*/\\s*([\\d,.]+[kKmMbB]?)(?:\\s*XP)?\\s*$");

    //null when the lore has nothing like it
    public static Progress of(List<String> lore) {
        for (String line : lore) {
            Matcher percent = PERCENT.matcher(line);
            if (percent.find()) return new Progress(Float.parseFloat(percent.group(1)) / 100f, percent.group(1) + "%");
        }
        for (String line : lore) {
            Matcher filled = FILLED.matcher(line);
            float total = filled.find() ? number(filled.group(2)) : 0;
            if (total > 0) return new Progress(number(filled.group(1)) / total, Math.round(number(filled.group(1)) * 100 / total) + "%");
        }
        for (String line : lore) {
            Matcher ratio = RATIO.matcher(line);
            if (!ratio.matches()) continue;
            float total = number(ratio.group(2));
            if (total <= 0) continue;
            return new Progress(number(ratio.group(1)) / total, ratio.group(1) + "/" + ratio.group(2));
        }
        return null;
    }

    //2,790.6 or 7.5k
    static float number(String text) {
        text = text.replace(",", "");
        char last = Character.toLowerCase(text.charAt(text.length() - 1));
        float scale = last == 'k' ? 1e3f : last == 'm' ? 1e6f : last == 'b' ? 1e9f : 1f;
        if (scale != 1f) text = text.substring(0, text.length() - 1);
        try {
            return Float.parseFloat(text) * scale;
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}
