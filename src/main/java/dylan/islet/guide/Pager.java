package dylan.islet.guide;

import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;

//the previous and next page at the bottom of a page
public class Pager extends Box {
    private static final int H = 30;

    private final Doc.Page before, after;
    private final String beforeTitle, afterTitle;
    private final int half;
    private final Component back = L.c("pager.back"), next = L.c("pager.next");

    public Pager(Font font, Doc.Page before, Doc.Page after, int width) {
        this.before = before;
        this.after = after;
        half = (width - 6) / 2;
        beforeTitle = before == null ? "" : fit(font, Markup.plain(before.title()), half - 12);
        afterTitle = after == null ? "" : fit(font, Markup.plain(after.title()), half - 12);
        height = H;
        if (before != null) hots.add(new Hot(0, 0, half, H, "page:" + before.id(), ""));
        if (after != null) hots.add(new Hot(half + 6, 0, half, H, "page:" + after.id(), ""));
    }

    private static String fit(Font font, String text, int room) {
        return font.width(text) <= room ? text : font.plainSubstrByWidth(text, room - font.width("...")) + "...";
    }

    @Override
    public void draw(Paint p, int x, int y) {
        if (before != null) card(p, x, y, back, beforeTitle, false);
        if (after != null) card(p, x + half + 6, y, next, afterTitle, true);
    }

    private void card(Paint p, int x, int y, Component label, String title, boolean right) {
        boolean hover = p.over(x, y, half, H);
        p.g.fill(x, y, x + half, y + H, hover ? Look.RAISED_HOVER : Look.RAISED);
        p.g.outline(x, y, half, H, hover ? Look.HEAD : Look.LINE);
        int lx = right ? x + half - 6 - p.font.width(label) : x + 6;
        int tx = right ? x + half - 6 - p.font.width(title) : x + 6;
        p.g.text(p.font, label, lx, y + 5, Look.DIM, false);
        p.g.text(p.font, title, tx, y + 16, Look.LINK, false);
    }
}
