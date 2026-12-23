package dylan.islet.hud;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;

//defense next to the hotbar, with the health it is worth
public class Defense extends Widget {
    private static final Identifier ICON = Draw.own("hud/defense"); //hypixels pack blanks the vanilla one
    private String text = "";
    private int builtFor = -1, width;
    private boolean builtSample;

    public Defense(Anchor anchor, int dx, int dy) {
        super("defense", anchor, dx, dy);
    }

    private void build() {
        if (builtFor == Hud.version && builtSample == Hud.editing) return;
        builtFor = Hud.version;
        builtSample = Hud.editing;
        Stats stats = Hud.view();
        text = Bar.number(stats.defense) + " §7(" + Bar.number(stats.effectiveHealth()) + " " + net.minecraft.network.chat.Component.translatable("islet.hud.effectiveHp").getString() + ")";
        width = 11 + Draw.font().width(text) + Draw.PAD;
    }

    @Override
    public boolean shows() {
        return Hud.stats.seenBars && !Hud.stats.rift && Hud.stats.defense > 0;
    }

    @Override
    public int width() {
        build();
        return width;
    }

    @Override
    public int height() {
        return 9;
    }

    @Override
    public void draw(GuiGraphicsExtractor g, float tick) {
        build();
        Draw.centered(g, ICON, 0, 0, 9);
        g.text(Draw.font(), text, 11, 1, 0xFF55FF55, true);
    }
}
