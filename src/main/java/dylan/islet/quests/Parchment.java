package dylan.islet.quests;

import dylan.islet.Islet;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

//the dark wood and paper the quest log is drawn with
public class Parchment {
    public static final int INK = 0xFF3B2A18, FADED = 0xFF7B6544, GOLD = 0xFF9A6B14, BRIGHT = 0xFFE8B84A, GREEN = 0xFF3F7A2A, RED = 0xFF9A3322;
    public static final int WOOD = 0xFF2A1A0F, WOOD_LIGHT = 0xFF4A301B, WOOD_DARK = 0xFF1B100A;
    private static final Identifier PAPER = Islet.id("quest/paper");

    //a wooden frame with a few planks of different brightness
    public static void wood(GuiGraphicsExtractor g, int x, int y, int w, int h) {
        g.fill(x, y, x + w, y + h, WOOD);
        for (int i = 0; i < h; i += 5) {
            int tone = (i * 7 + x) % 3;
            g.fill(x, y + i, x + w, y + i + 1, tone == 0 ? 0x22FFFFFF & 0x14C8905A | 0x10000000 : tone == 1 ? 0x18000000 : 0x0AFFFFFF);
        }
        g.fill(x, y, x + w, y + 1, 0xFF6A4828);
        g.fill(x, y, x + 1, y + h, 0xFF5A3B22);
        g.fill(x, y + h - 1, x + w, y + h, WOOD_DARK);
        g.fill(x + w - 1, y, x + w, y + h, WOOD_DARK);
    }

    public static void paper(GuiGraphicsExtractor g, int x, int y, int w, int h) {
        g.blitSprite(RenderPipelines.GUI_TEXTURED, PAPER, x, y, w, h);
        g.fillGradient(x + 2, y + 2, x + w - 2, y + 8, 0x30402008, 0x00402008);
        g.fillGradient(x + 2, y + h - 8, x + w - 2, y + h - 2, 0x00402008, 0x38402008);
    }

    public static void bar(GuiGraphicsExtractor g, int x, int y, int w, int h, float fill, int color) {
        g.fill(x, y, x + w, y + h, 0xFF4A3A22);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, 0xFFB9A57B);
        int filled = Math.round((w - 2) * Math.clamp(fill, 0, 1));
        if (filled <= 0) return;
        g.fill(x + 1, y + 1, x + 1 + filled, y + h - 1, color);
        g.fill(x + 1, y + 1, x + 1 + filled, y + 2, 0x55FFFFFF);
    }

    //a rule with a small diamond in the middle
    public static void divider(GuiGraphicsExtractor g, int x, int y, int w) {
        int mid = x + w / 2;
        g.fill(x, y, mid - 4, y + 1, 0x66604020);
        g.fill(mid + 4, y, x + w, y + 1, 0x66604020);
        g.fill(mid - 1, y - 1, mid + 1, y + 2, GOLD);
        g.fill(mid - 2, y, mid + 2, y + 1, GOLD);
    }

    //a wooden button with a gold edge
    public static void button(GuiGraphicsExtractor g, int x, int y, int w, int h, boolean hover, boolean main) {
        g.fillGradient(x, y, x + w, y + h, hover ? 0xFF6A4624 : WOOD_LIGHT, hover ? 0xFF4A2F18 : WOOD);
        g.outline(x, y, w, h, main ? (hover ? 0xFFFFD36A : BRIGHT) : (hover ? 0xFFB08A48 : 0xFF7A5A2A));
        g.fill(x + 1, y + 1, x + w - 1, y + 2, 0x22FFFFFF);
    }

    public static void ring(GuiGraphicsExtractor g, int x, int y, int size, int color) {
        g.fill(x + 1, y, x + size - 1, y + 1, color);
        g.fill(x + 1, y + size - 1, x + size - 1, y + size, color);
        g.fill(x, y + 1, x + 1, y + size - 1, color);
        g.fill(x + size - 1, y + 1, x + size, y + size - 1, color);
    }
}
