package dylan.islet.inventory;

import dylan.islet.words.Words;
import net.minecraft.client.gui.Font;

//every name from the server that we draw ourselves goes through name(), so the translation lives in one place
public class Say {
    public static String name(String text) {
        return Words.text(text);
    }

    //ends with an ellipsis when it doesnt fit
    public static String fit(Font font, String text, int width) {
        if (font.width(text) <= width) return text;
        return font.plainSubstrByWidth(text, width - font.width("\u2026")) + "\u2026";
    }
}
