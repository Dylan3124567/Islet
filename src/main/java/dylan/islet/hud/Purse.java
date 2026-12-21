package dylan.islet.hud;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Util;

//the purse as a widget of its own: a big gold number that counts up or down, and the change under it
public class Purse extends Widget {
    private static final Identifier PURSE = Draw.own("hud/purse"), BITS = Draw.own("hud/bits");
    private static final int CHANGE_MS = 2600, COUNT_MS = 450, ICON = 16;
    private static final float SCALE = 1.25f;
    private long known = -1, from, changedAt;
    private long change;
    private Stats source;

    public Purse(Anchor anchor, int dx, int dy) {
        super("purse", anchor, dx, dy);
    }

    static long parse(String text) {
        int dot = text.indexOf('.');
        String digits = (dot < 0 ? text : text.substring(0, dot)).replace(",", "");
        if (digits.isBlank()) return -1;
        try {
            return Long.parseLong(digits);
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    private long value() {
        return Hud.editing ? 17_798 : parse(Hud.stats.purse);
    }

    @Override
    public boolean shows() {
        return value() >= 0;
    }

    private String coins() {
        return String.format("%,d", Math.max(0, shownValue()));
    }

    private long shownValue() {
        long now = value();
        if (Hud.editing) return now;
        if (source != Hud.stats) {
            source = Hud.stats;
            known = -1;
            changedAt = change = 0;
        }
        if (known != now) {
            if (known >= 0) {
                from = shownAt();
                change = now - known;
                changedAt = Util.getMillis();
            }
            known = now;
        }
        long age = Util.getMillis() - changedAt;
        if (age >= COUNT_MS || changedAt == 0) return now;
        return shownAt(now, age);
    }

    private long shownAt() {
        return shownAt(known, Math.max(0, Util.getMillis() - changedAt));
    }

    private long shownAt(long target, long age) {
        double t = 1 - Math.pow(1 - Math.min(1d, age / (double) COUNT_MS), 3);
        return Math.round(from + (target - from) * t);
    }

    private String bits() {
        return Hud.editing ? "1,250" : Hud.stats.bits;
    }

    @Override
    public int width() {
        int coinsWidth = Math.round(Draw.font().width(coins()) * SCALE);
        String bits = bits();
        return Draw.PAD * 2 + ICON + 3 + Math.max(coinsWidth, 40) + (bits.isEmpty() ? 0 : 8 + 10 + 2 + Draw.font().width(bits));
    }

    @Override
    public int height() {
        return ICON + Draw.PAD * 2;
    }

    @Override
    public void draw(GuiGraphicsExtractor g, float tick) {
        String coins = coins();
        Draw.panel(g, width(), height());
        int x = Draw.PAD;
        g.blitSprite(RenderPipelines.GUI_TEXTURED, PURSE, x, Draw.PAD, ICON, ICON);
        x += ICON + 3;
        g.pose().pushMatrix();
        g.pose().translate(x, Draw.PAD + 1);
        g.pose().scale(SCALE, SCALE);
        g.text(Draw.font(), coins, 0, 0, 0xFFFFC72E, true);
        g.pose().popMatrix();
        long age = Util.getMillis() - changedAt;
        if (change != 0 && age < CHANGE_MS && !Hud.editing) {
            int alpha = Math.round(255 * Math.min(1f, (CHANGE_MS - age) / 700f));
            String text = (change > 0 ? "+" : "-") + String.format("%,d", Math.abs(change));
            int lift = Math.round(Math.min(age, 300) / 300f * 2);
            g.text(Draw.font(), text, x, Draw.PAD + ICON - 3 - lift + 2, ARGB.color(Math.max(alpha, 4), change > 0 ? 0x55FF55 : 0xFF5555), true);
        }
        String bits = bits();
        if (bits.isEmpty()) return;
        int bx = Draw.PAD + ICON + 3 + Math.max(Math.round(Draw.font().width(coins) * SCALE), 40) + 8;
        g.blitSprite(RenderPipelines.GUI_TEXTURED, BITS, bx, Draw.PAD + 1, 10, 10);
        g.text(Draw.font(), bits, bx + 12, Draw.PAD + 2, 0xFF55FFFF, true);
    }
}
