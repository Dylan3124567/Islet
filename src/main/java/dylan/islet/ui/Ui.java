package dylan.islet.ui;

import dylan.islet.Islet;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

//the pieces every islet screen is drawn with, so they all match
public class Ui {
    public static final int TEXT = 0xFF404040; //same gray as vanilla titles
    public static final int FAINT = 0xFF707070;

    private static final Identifier PANEL = Islet.id("panel");
    private static final Identifier INSET = Islet.id("inset");
    private static final Identifier CARD = Islet.id("card");
    private static final Identifier CARD_HOVER = Islet.id("card_hover");
    private static final Identifier CARD_OFF = Islet.id("card_off");
    private static final Identifier SLOT = Identifier.withDefaultNamespace("container/slot");

    public static void panel(GuiGraphicsExtractor g, int x, int y, int width, int height) {
        sprite(g, PANEL, x, y, width, height);
    }

    public static void inset(GuiGraphicsExtractor g, int x, int y, int width, int height) {
        sprite(g, INSET, x, y, width, height);
    }

    //a button you can put an icon and text on
    public static void card(GuiGraphicsExtractor g, int x, int y, int width, int height, boolean hovered, boolean enabled) {
        sprite(g, !enabled ? CARD_OFF : hovered ? CARD_HOVER : CARD, x, y, width, height);
    }

    //x and y are where the item goes, the frame is 1 px bigger on each side
    public static void slot(GuiGraphicsExtractor g, int x, int y) {
        sprite(g, SLOT, x - 1, y - 1, 18, 18);
    }

    public static void sprite(GuiGraphicsExtractor g, Identifier id, int x, int y, int width, int height) {
        g.blitSprite(RenderPipelines.GUI_TEXTURED, id, x, y, width, height);
    }

    //dark text on a light button looks smudged with the shadow the normal one draws
    public static void centered(GuiGraphicsExtractor g, Font font, Component text, int x, int y, int color) {
        g.text(font, text, x - font.width(text) / 2, y, color, false);
    }
}
