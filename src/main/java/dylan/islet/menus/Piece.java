package dylan.islet.menus;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

//something a layout draws, mouse is relative to the window
public interface Piece {
    void draw(GuiGraphicsExtractor g, Font font, int mx, int my);
}
