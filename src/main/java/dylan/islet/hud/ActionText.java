package dylan.islet.hud;

import dylan.islet.words.Words;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ARGB;

//what is left of the action bar once the stats are cut out
public class ActionText extends Widget {
    public ActionText(Anchor anchor, int dx, int dy) {
        super("actionbar", anchor, dx, dy);
    }

    private static Component text() {
        return Hud.editing ? Component.translatable("islet.hud.sample.actionbar") : Words.line(Hud.rest());
    }

    @Override
    public boolean shows() {
        return Hud.settings.replaceActionBar && Hud.actionTime > 0 && !text().getString().isBlank();
    }

    @Override
    public int width() {
        return Draw.font().width(text());
    }

    @Override
    public int height() {
        return 9;
    }

    @Override
    public void draw(GuiGraphicsExtractor g, float tick) {
        int alpha = Hud.editing ? 255 : Math.min(255, (int) ((Hud.actionTime - tick) * 255 / 20));
        if (alpha < 8) return;
        g.textWithBackdrop(Draw.font(), text(), 0, 0, width(), ARGB.white(alpha));
    }
}
