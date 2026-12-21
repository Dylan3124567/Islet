package dylan.islet.inventory;

import dylan.islet.SkyItem;
import dylan.islet.Skyblock;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

//reads how much a sack holds off the lore. normal items say Stored: 1,234/2.2k, gemstones have a line per quality and runes a line per level
public class Sack {
    public static final Pattern TITLE = Pattern.compile("^(Sack of Sacks|.* Sack)$");
    private static final String NUMBER = "([0-9][0-9,]*(?:\\.[0-9]+)?[kKmMbB]?)(?![0-9.,])";
    private static final Pattern STORED = Pattern.compile("Stored: " + NUMBER + "/" + NUMBER);
    private static final Pattern QUALITY = Pattern.compile("^(Rough|Flawed|Fine): " + NUMBER);
    private static final Pattern LEVEL = Pattern.compile("^(I{1,3}): " + NUMBER);
    private static final Pattern PLAIN = Pattern.compile("^Amount: " + NUMBER);

    //label is Rough, Flawed, Fine, I, II or III
    public record Part(String label, long value) {
    }

    //capacity is 0 when the lore doesnt say
    public record Amount(long stored, long capacity, List<Part> parts) {
    }

    //null when the item has no amount in its lore
    public static Long stored(ItemStack stack) {
        Amount amount = read(stack);
        return amount == null ? null : amount.stored();
    }

    public static Amount read(ItemStack stack) {
        List<String> lines = new ArrayList<>();
        for (Component line : SkyItem.lore(stack)) lines.add(Skyblock.plain(line).trim());
        return parse(lines);
    }

    static Amount parse(List<String> lines) {
        long stored = -1;
        long capacity = 0;
        List<Part> parts = new ArrayList<>();
        for (String line : lines) {
            Matcher match;
            if ((match = STORED.matcher(line)).find()) {
                stored = amount(match.group(1));
                capacity = amount(match.group(2));
            } else if ((match = QUALITY.matcher(line)).find() || (match = LEVEL.matcher(line)).find()) {
                parts.add(new Part(match.group(1), amount(match.group(2))));
            } else if (stored < 0 && (match = PLAIN.matcher(line)).find()) {
                stored = amount(match.group(1));
            }
        }
        if (stored < 0 && parts.isEmpty()) return null;
        if (stored < 0) stored = parts.stream().mapToLong(Part::value).sum();
        return new Amount(stored, capacity, parts);
    }

    public static long amount(String text) {
        text = text.replace(",", "");
        char last = Character.toLowerCase(text.charAt(text.length() - 1));
        long scale = last == 'k' ? 1_000 : last == 'm' ? 1_000_000 : last == 'b' ? 1_000_000_000 : 1;
        if (scale > 1) text = text.substring(0, text.length() - 1);
        return Math.round(Double.parseDouble(text) * scale);
    }

    //short enough for the corner of a slot, 1.2k or 34M
    public static String compact(long value) {
        if (value < 1_000) return Long.toString(value);
        if (value < 1_000_000) return shorten(value, 1_000, "k");
        if (value < 1_000_000_000) return shorten(value, 1_000_000, "M");
        return shorten(value, 1_000_000_000, "B");
    }

    private static String shorten(long value, long scale, String suffix) {
        double scaled = (double) value / scale;
        return scaled < 10 ? String.format(java.util.Locale.ROOT, "%.1f", scaled).replace(".0", "") + suffix : Math.round(scaled) + suffix;
    }
}
