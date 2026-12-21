package dylan.islet.guide;

import dylan.islet.SkyItem;
import java.util.ArrayList;
import java.util.List;

//thousands of items in rows of icons, grouped under headings. only the rows on screen are drawn
public class BigGrid extends Box {
    public static final int CELL = 20, HEAD = 22;

    public record Group(String title, List<String> ids) {
    }

    private final List<Group> groups;
    private final int[] tops;
    private final int columns, width;
    private final Library lib;

    public BigGrid(Library lib, List<Group> groups, int width) {
        this.lib = lib;
        this.groups = groups;
        this.width = width;
        columns = Math.max(1, width / CELL);
        tops = new int[groups.size() + 1];
        int y = 0;
        for (int i = 0; i < groups.size(); i++) {
            tops[i] = y;
            y += HEAD + (groups.get(i).ids.size() + columns - 1) / columns * CELL + 6;
        }
        tops[groups.size()] = y;
        height = y;
    }

    @Override
    public Hot at(int lx, int ly) {
        if (lx < 0) return null;
        for (int i = 0; i < groups.size(); i++) {
            if (ly < tops[i] + HEAD || ly >= tops[i + 1] - 6) continue;
            int index = (ly - tops[i] - HEAD) / CELL * columns + lx / CELL;
            if (lx >= columns * CELL || index >= groups.get(i).ids.size()) return null;
            String id = groups.get(i).ids.get(index);
            int cx = index % columns * CELL, cy = tops[i] + HEAD + index / columns * CELL;
            return new Hot(cx, cy, CELL, CELL, "item:" + id, id);
        }
        return null;
    }

    @Override
    public void draw(Paint p, int x, int y) {
        for (int i = 0; i < groups.size(); i++) {
            int top = y + tops[i];
            if (top > p.bottom) break;
            if (y + tops[i + 1] < p.top) continue;
            Group group = groups.get(i);
            p.g.text(p.font, group.title + "  " + group.ids.size(), x + 2, top + 5, Look.HEAD, false);
            p.g.fill(x, top + HEAD - 3, x + width, top + HEAD - 2, Look.LINE);
            int rowTop = top + HEAD;
            int firstRow = Math.max(0, (p.top - rowTop) / CELL);
            for (int row = firstRow; row * columns < group.ids.size(); row++) {
                int cy = rowTop + row * CELL;
                if (cy > p.bottom) break;
                for (int c = 0; c < columns && row * columns + c < group.ids.size(); c++) cell(p, group.ids.get(row * columns + c), x + c * CELL, cy);
            }
        }
    }

    private void cell(Paint p, String id, int cx, int cy) {
        Info info = lib.items.get(id);
        boolean hover = p.over(cx, cy, CELL, CELL);
        p.g.fill(cx, cy, cx + CELL - 1, cy + CELL - 1, hover ? Look.RAISED_HOVER : Look.RAISED);
        if (info != null && info.rarity > 0) p.g.fill(cx, cy + CELL - 3, cx + CELL - 1, cy + CELL - 1, SkyItem.Rarity.values()[info.rarity].color | 0xFF000000);
        Icons.draw(p.g, id, cx + 1, cy + 1, 16);
    }
}
