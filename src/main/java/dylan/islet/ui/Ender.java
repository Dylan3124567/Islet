package dylan.islet.ui;

import dylan.islet.Islet;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.client.gui.Font;

//a window into the end, for everything thats about other players
public class Ender {
    public static final int TEXT = 0xFFE9DDFB;
    public static final int FAINT = 0xFF9A86C0;
    public static final int BUTTON = 16;
    private static final int[] STARS = {0x2F8F86, 0x5CC4B0, 0x6A3FB5, 0x9B5FE0, 0x3D4FA8, 0xD9B8FF};

    public static void back(GuiGraphicsExtractor g, int width, int height, float time) {
        g.fillGradient(2, 2, width - 2, height - 2, 0xF41A0E30, 0xF40A0614);
        //three layers that drift at their own speed, like looking into an end portal
        for (int i = 0; i < width * height / 110; i++) {
            int seed = i * 0x9E3779B1 + i * i * 7919 & Integer.MAX_VALUE;
            int layer = 1 + i % 3;
            int size = layer == 3 && i % 4 == 0 ? 2 : 1;
            int x = 3 + (int) ((seed % width + time * layer * 0.09f) % (width - 6 - size));
            int y = 3 + (int) (((seed >> 9) % height + time * layer * 0.04f) % (height - 6 - size));
            int glow = (int) (130 + 110 * Math.sin(time * 0.08f + i * 1.7f)) * layer / 3;
            g.fill(x, y, x + size, y + size, glow << 24 | STARS[(seed >> 4) % STARS.length]);
        }
    }

    //the frame with a pearl on every corner
    public static void frame(GuiGraphicsExtractor g, int width, int height) {
        Ui.sprite(g, Islet.id("popup/ender"), 0, 0, width, height);
    }

    public static void button(GuiGraphicsExtractor g, Font font, Component label, int x, int y, int width, boolean yes, boolean over) {
        Ui.sprite(g, Islet.id(yes ? "popup/ender_yes" : "popup/ender_no"), x, y, width, BUTTON);
        if (over) g.fill(x + 2, y + 2, x + width - 2, y + BUTTON - 2, 0x38FFFFFF);
        g.text(font, label, x + 7, y + 4, 0xFFFFFFFF, true);
    }
}
