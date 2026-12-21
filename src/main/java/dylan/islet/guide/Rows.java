package dylan.islet.guide;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.Font;

//a long list of lines with an icon, a title and a second line. only the rows on screen get drawn. for search results and npc lists
public class Rows extends Box {
    public static final int ROW = 24, HEAD = 18;

    public record Row(String icon, String title, String sub, String go, int color, boolean header) {
    }

    private final List<Row> rows;
    private final int[] ys;
    private final int width;
    public int selected = -1;

    public Rows(Font font, List<Row> rows, int width) {
        this.width = width;
        this.rows = new ArrayList<>();
        ys = new int[rows.size() + 1];
        int y = 0;
        for (int i = 0; i < rows.size(); i++) {
            Row row = rows.get(i);
            this.rows.add(new Row(row.icon, fit(font, Markup.plain(row.title), width - 40), fit(font, Markup.plain(row.sub), width - 40), row.go, row.color, row.header));
            ys[i] = y;
            y += row.header ? HEAD : ROW;
        }
        ys[rows.size()] = y;
        height = y;
    }

    private static String fit(Font font, String text, int room) {
        if (font.width(text) <= room) return text;
        return font.plainSubstrByWidth(text, room - font.width("...")) + "...";
    }

    public Row row(int i) {
        return i >= 0 && i < rows.size() ? rows.get(i) : null;
    }

    public int count() {
        return rows.size();
    }

    //the row at a height, or -1
    public int rowAt(int ly) {
        if (ly < 0 || ly >= height) return -1;
        int low = 0, high = rows.size() - 1;
        while (low < high) {
            int mid = (low + high + 1) / 2;
            if (ys[mid] <= ly) low = mid;
            else high = mid - 1;
        }
        return low;
    }

    public int top(int i) {
        return ys[i];
    }

    @Override
    public Hot at(int lx, int ly) {
        if (lx < 0 || lx >= width) return null;
        int i = rowAt(ly);
        if (i < 0 || ly >= ys[i] + ROW - 2 || rows.get(i).header || rows.get(i).go.isEmpty()) return null;
        Row row = rows.get(i);
        return new Hot(0, ys[i], width, ROW, row.go, row.icon);
    }

    @Override
    public void draw(Paint p, int x, int y) {
        int first = Math.max(0, rowAt(Math.max(0, p.top - y)));
        for (int i = first; i < rows.size(); i++) {
            int top = y + ys[i];
            if (top > p.bottom) break;
            Row row = rows.get(i);
            if (row.header) {
                p.g.text(p.font, row.title, x + 2, top + 6, Look.HEAD, false);
                p.g.fill(x, top + HEAD - 2, x + width, top + HEAD - 1, Look.LINE);
                continue;
            }
            boolean hover = p.over(x, top, width, ROW - 2) || i == selected;
            p.g.fill(x, top, x + width, top + ROW - 2, hover ? Look.RAISED_HOVER : Look.RAISED);
            p.g.fill(x + 3, top + 2, x + 21, top + 20, Look.SLOT);
            if (!row.icon.isEmpty()) Icons.draw(p.g, row.icon, x + 4, top + 3, 16);
            p.g.text(p.font, row.title, x + 28, top + 3, row.color, false);
            p.g.text(p.font, row.sub, x + 28, top + 13, Look.DIM, false);
        }
    }
}
