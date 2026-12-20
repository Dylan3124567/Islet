package dylan.islet.hud;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;

//turns text into the old § code form and back, hypixel mixes styles and codes in the same line
public class Legacy {
    private static final String CODES = "0123456789abcdef";
    private static final int[] COLORS = {0x000000, 0x0000AA, 0x00AA00, 0x00AAAA, 0xAA0000, 0xAA00AA, 0xFFAA00, 0xAAAAAA,
        0x555555, 0x5555FF, 0x55FF55, 0x55FFFF, 0xFF5555, 0xFF55FF, 0xFFFF55, 0xFFFFFF};

    public static String code(Component text) {
        StringBuilder out = new StringBuilder();
        text.visit((style, part) -> {
            out.append("§r");
            TextColor color = style.getColor();
            if (color != null) out.append(named(color));
            if (style.isBold()) out.append("§l");
            if (style.isItalic()) out.append("§o");
            if (style.isUnderlined()) out.append("§n");
            if (style.isStrikethrough()) out.append("§m");
            out.append(part);
            return java.util.Optional.empty();
        }, Style.EMPTY);
        return out.toString();
    }

    public static Component parse(String coded) {
        MutableComponent out = Component.empty();
        Style style = Style.EMPTY;
        StringBuilder part = new StringBuilder();
        for (int i = 0; i < coded.length(); i++) {
            char c = coded.charAt(i);
            ChatFormatting format = c == '§' && i + 1 < coded.length() ? ChatFormatting.getByCode(coded.charAt(i + 1)) : null;
            if (format == null) {
                part.append(c);
                continue;
            }
            i++;
            if (!part.isEmpty()) out.append(Component.literal(part.toString()).withStyle(style));
            part.setLength(0);
            style = style.applyLegacyFormat(format);
        }
        if (!part.isEmpty()) out.append(Component.literal(part.toString()).withStyle(style));
        return out;
    }

    //hypixel only uses the 16 colors, anything else gets the closest
    private static String named(TextColor color) {
        int best = 0;
        for (int i = 1; i < COLORS.length; i++) {
            if (gap(COLORS[i], color.getValue()) < gap(COLORS[best], color.getValue())) best = i;
        }
        return "§" + CODES.charAt(best);
    }

    private static int gap(int a, int b) {
        int r = (a >> 16 & 255) - (b >> 16 & 255), g = (a >> 8 & 255) - (b >> 8 & 255), l = (a & 255) - (b & 255);
        return r * r + g * g + l * l;
    }
}
