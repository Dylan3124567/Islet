package dylan.islet.hud;

import dylan.islet.Islet;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;

//the small drawing jobs the widgets share
public class Draw {
    public static final int LINE = 10;
    public static final int PAD = 3;

    public static Font font() {
        return Minecraft.getInstance().font;
    }

    //the dark box behind text, same idea as the vanilla scoreboard
    public static void panel(GuiGraphicsExtractor g, int width, int height) {
        if (!Hud.settings.showPanels) return;
        int alpha = Hud.settings.panelOpacity * 255 / 100;
        g.fill(0, 0, width, height, alpha << 24);
    }

    public static void sprite(GuiGraphicsExtractor g, Identifier id, int x, int y, int size) {
        g.blitSprite(RenderPipelines.GUI_TEXTURED, id, x, y, size, size);
    }

    private static final java.util.Map<Identifier, int[]> SHIFT = new java.util.HashMap<>();

    //draws an icon so that what is painted on it sits in the middle of the box, whatever the picture leaves empty
    public static void centered(GuiGraphicsExtractor g, Identifier id, int x, int y, int size) {
        int[] shift = SHIFT.computeIfAbsent(id, Draw::measure);
        sprite(g, id, x + shift[0], y + shift[1], size);
    }

    private static int[] measure(Identifier id) {
        Identifier file = id.withPath("textures/gui/sprites/" + id.getPath() + ".png");
        try (var in = Minecraft.getInstance().getResourceManager().open(file); var image = com.mojang.blaze3d.platform.NativeImage.read(in)) {
            int minX = image.getWidth(), minY = image.getHeight(), maxX = -1, maxY = -1;
            for (int py = 0; py < image.getHeight(); py++) {
                for (int px = 0; px < image.getWidth(); px++) {
                    if (ARGB.alpha(image.getPixel(px, py)) < 40) continue;
                    minX = Math.min(minX, px);
                    maxX = Math.max(maxX, px);
                    minY = Math.min(minY, py);
                    maxY = Math.max(maxY, py);
                }
            }
            if (maxX < 0) return new int[2];
            return new int[] {Math.round((image.getWidth() - 1 - minX - maxX) / 2f), Math.round((image.getHeight() - 1 - minY - maxY) / 2f)};
        } catch (java.io.IOException | RuntimeException e) {
            return new int[2];
        }
    }

    public static Identifier own(String name) {
        return Islet.id(name);
    }

    //a vanilla looking bar with a dark frame. extra is a thin strip along the bottom, like absorption
    public static void bar(GuiGraphicsExtractor g, int x, int y, int width, int height, float fill, float extra, int color, int extraColor) {
        g.fill(x, y, x + width, y + height, 0xFF000000);
        g.fill(x + 1, y + 1, x + width - 1, y + height - 1, mix(color, 0xFF000000, 0.65f));
        int inner = width - 2;
        int filled = Math.round(inner * Math.clamp(fill, 0, 1));
        if (filled > 0) {
            g.fill(x + 1, y + 1, x + 1 + filled, y + height - 1, color);
            g.fill(x + 1, y + 1, x + 1 + filled, y + 2, mix(color, 0xFFFFFFFF, 0.35f));
            g.fill(x + 1, y + height - 2, x + 1 + filled, y + height - 1, mix(color, 0xFF000000, 0.3f));
        }
        int strip = Math.round(inner * Math.clamp(extra, 0, 1));
        if (strip > 0) g.fill(x + 1, y + height - 3, x + 1 + strip, y + height - 1, extraColor);
    }

    public static int mix(int a, int b, float amount) {
        return ARGB.srgbLerp(amount, a, b);
    }

    public static void text(GuiGraphicsExtractor g, net.minecraft.network.chat.Component text, int x, int y, int color) {
        g.text(font(), text, x, y, color, true);
    }
}
