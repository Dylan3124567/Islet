package dylan.islet.items;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;

//turns text with § codes into styled components
public class Codes {
    public static MutableComponent parse(String text) {
        MutableComponent line = Component.empty().withStyle(Style.EMPTY.withItalic(false));
        Style style = Style.EMPTY;
        StringBuilder word = new StringBuilder();

        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            ChatFormatting code = c == '§' && i + 1 < text.length() ? ChatFormatting.getByCode(text.charAt(i + 1)) : null;
            if (code == null) {
                word.append(c);
                continue;
            }
            i++;
            if (word.length() > 0) line.append(Component.literal(word.toString()).withStyle(style));
            word.setLength(0);
            if (code == ChatFormatting.RESET) style = Style.EMPTY;
            else if (code.ordinal() >= ChatFormatting.OBFUSCATED.ordinal()) style = style.applyFormat(code);
            else style = Style.EMPTY.applyFormat(code); //a color clears the formats
        }
        if (word.length() > 0) line.append(Component.literal(word.toString()).withStyle(style));
        return line;
    }
}
