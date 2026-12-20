package dylan.islet.guide;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

//what a box needs to draw itself. top and bottom are the visible part, so long lists only draw what is on screen
public class Paint {
    public GuiGraphicsExtractor g;
    public Font font;
    public int mx, my, top, bottom;

    public boolean over(int x, int y, int w, int h) {
        return mx >= x && my >= y && mx < x + w && my < y + h && my >= top && my < bottom;
    }
}
