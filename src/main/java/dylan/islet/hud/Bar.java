package dylan.islet.hud;

import java.util.function.ToIntFunction;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;

//health and mana, an icon and a bar with the numbers on it
public class Bar extends Widget {
    private static final int WIDTH = 82, HEIGHT = 9, ICON = 9;

    private final Identifier icon;
    private final int color, extraColor;
    private final ToIntFunction<Stats> value, max, extra;
    private float shown = -1, shownExtra;
    private long last;

    public Bar(String id, Anchor anchor, int dx, int dy, Identifier icon, int color, int extraColor,
               ToIntFunction<Stats> value, ToIntFunction<Stats> max, ToIntFunction<Stats> extra) {
        super(id, anchor, dx, dy);
        this.icon = icon;
        this.color = color;
        this.extraColor = extraColor;
        this.value = value;
        this.max = max;
        this.extra = extra;
    }

    @Override
    public boolean shows() {
        return Hud.stats.seenBars && !Hud.stats.rift;
    }

    @Override
    public int width() {
        return WIDTH;
    }

    @Override
    public int height() {
        return HEIGHT;
    }

    @Override
    public void draw(GuiGraphicsExtractor g, float tick) {
        Stats stats = Hud.view();
        int have = value.applyAsInt(stats), most = Math.max(1, max.applyAsInt(stats)), more = extra.applyAsInt(stats);
        float fill = (float) have / most, strip = (float) more / most;
        step(fill, strip);

        Draw.centered(g, icon, 0, 0, ICON);
        int x = ICON + 2;
        Draw.bar(g, x, 0, WIDTH - x, HEIGHT, shown, shownExtra, color, extraColor);

        int room = WIDTH - x - 4;
        String text = number(have) + "/" + number(most) + (more > 0 ? " +" + number(more) : "");
        if (Draw.font().width(text) > room) text = number(have) + "/" + number(most);
        if (Draw.font().width(text) > room) text = number(have);
        g.centeredText(Draw.font(), text, x + (WIDTH - x) / 2, 1, 0xFFFFFFFF);
    }

    //eases toward the real value, by time so it looks the same at any frame rate
    private void step(float fill, float strip) {
        long now = Util.getMillis();
        float ease = 1 - (float) Math.exp(-(now - last) / 90.0);
        last = now;
        if (shown < 0 || !Hud.settings.smoothBars) {
            shown = fill;
            shownExtra = strip;
            return;
        }
        shown += (fill - shown) * ease;
        shownExtra += (strip - shownExtra) * ease;
    }

    static String number(int value) {
        return String.format("%,d", value);
    }
}
