package dylan.islet.inventory;

import dylan.islet.ui.Ui;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

//a short line over the screen for when we didnt send something
public class Hint {
    private static final long SHOWN = 2500; //ms
    private static Component text = Component.empty();
    private static long until;

    public static void show(Component message) {
        text = message;
        until = System.currentTimeMillis() + SHOWN;
    }

    public static void clear() {
        until = 0;
    }

    public static void draw(GuiGraphicsExtractor g, Font font, int centerX, int y) {
        if (System.currentTimeMillis() > until) return;
        int width = font.width(text) + 12;
        Ui.card(g, centerX - width / 2, y, width, 14, false, true);
        Ui.centered(g, font, text, centerX, y + 3, 0xFFA02020);
    }
}
