package dylan.islet.guide;

import net.minecraft.client.gui.Font;

//a heading inside a page, or the big title at the top when big is true
public class Heading extends Box {
    private final Flow flow;
    private final boolean big;
    private final int width;

    public Heading(Font font, String text, int width, boolean big) {
        this.big = big;
        this.width = width;
        flow = new Flow(font, "**" + text + "**", big ? (int) (width / 1.6f) : width, Look.HEAD);
        height = big ? (int) (flow.height * 1.6f) + 10 : flow.height + 8;
    }

    @Override
    public void draw(Paint p, int x, int y) {
        p.g.pose().pushMatrix();
        p.g.pose().translate(x, y + (big ? 2 : 4));
        if (big) p.g.pose().scale(1.6f, 1.6f);
        drawFlow(p);
        p.g.pose().popMatrix();
        p.g.fill(x, y + height - 2, x + width, y + height - 1, Look.LINE);
        p.g.fill(x, y + height - 2, x + (big ? 48 : 24), y + height - 1, Look.HEAD);
    }

    //the heading colour comes from the bold text being drawn in gold, so the flow is drawn in place
    private void drawFlow(Paint p) {
        Paint inner = new Paint();
        inner.g = p.g;
        inner.font = p.font;
        inner.top = -100000;
        inner.bottom = 100000;
        inner.mx = inner.my = -1;
        flow.draw(inner, 0, 0);
    }

    @Override
    public String plain() {
        return flow.plain();
    }

}
