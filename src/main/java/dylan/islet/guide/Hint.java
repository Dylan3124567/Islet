package dylan.islet.guide;

import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;

//a boxed note: a tip, a warning, or something good to know
public class Hint extends Box {
    private final Flow flow;
    private final Component label;
    private final int color;
    private final int width;

    public Hint(Font font, String kind, String text, int width) {
        this.width = width;
        color = switch (kind) {
            case "warn" -> Look.WARN;
            case "info" -> Look.INFO;
            default -> Look.GOOD;
        };
        label = Component.translatable("islet.guide.hint." + kind);
        flow = new Flow(font, text, width - 18, Look.TEXT);
        flow.hots.forEach(hot -> hots.add(new Hot(hot.x() + 12, hot.y() + 14, hot.w(), hot.h(), hot.go(), hot.tip())));
        height = flow.height + 14 + 8;
    }

    @Override
    public void draw(Paint p, int x, int y) {
        p.g.fill(x, y, x + width, y + height, Look.RAISED);
        p.g.fill(x, y, x + 3, y + height, color);
        p.g.text(p.font, label, x + 12, y + 5, color, false);
        flow.draw(p, x + 12, y + 14);
    }

    @Override
    public String plain() {
        return flow.plain();
    }
}
