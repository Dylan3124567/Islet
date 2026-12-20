package dylan.islet.guide;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.Font;

//rows and columns, every cell is a paragraph that wraps in its column
public class Table extends Box {
    private static final int PAD = 4;

    private final List<List<Flow>> rows = new ArrayList<>();
    private final List<Integer> ys = new ArrayList<>();
    private final int[] xs;
    private final int width;
    private final StringBuilder plain = new StringBuilder();

    public Table(Font font, List<String> head, List<List<String>> body, int width) {
        this.width = width;
        int columns = head.size();
        int[] natural = new int[columns];
        List<List<String>> all = new ArrayList<>();
        all.add(head);
        all.addAll(body);
        for (List<String> row : all) {
            for (int c = 0; c < columns; c++) natural[c] = Math.max(natural[c], font.width(Search.plain(row.get(c), Guide.book().lib())) + PAD * 2 + 12);
        }
        int[] sizes = share(natural, width);
        xs = new int[columns];
        for (int c = 1; c < columns; c++) xs[c] = xs[c - 1] + sizes[c - 1];
        int y = 0;
        for (int r = 0; r < all.size(); r++) {
            List<Flow> cells = new ArrayList<>();
            int tall = 0;
            for (int c = 0; c < columns; c++) {
                Flow cell = new Flow(font, r == 0 ? "**" + all.get(r).get(c) + "**" : all.get(r).get(c), sizes[c] - PAD * 2, r == 0 ? Look.HEAD : Look.TEXT);
                cells.add(cell);
                tall = Math.max(tall, cell.height);
                plain.append(cell.plain()).append(' ');
                for (Hot hot : cell.hots) hots.add(new Hot(xs[c] + PAD + hot.x(), y + PAD + hot.y(), hot.w(), hot.h(), hot.go(), hot.tip()));
            }
            rows.add(cells);
            ys.add(y);
            y += tall + PAD * 2;
        }
        height = y;
    }

    //columns keep their natural size when it all fits, otherwise the wide ones give way first
    static int[] share(int[] natural, int width) {
        int sum = 0;
        for (int n : natural) sum += n;
        int[] sizes = natural.clone();
        if (sum <= width) {
            int spare = (width - sum) / natural.length;
            for (int c = 0; c < sizes.length; c++) sizes[c] += spare;
            return sizes;
        }
        int floor = Math.min(70, width / natural.length);
        int fixed = 0, flexible = 0;
        for (int n : natural) {
            if (n <= floor) fixed += n;
            else flexible += n;
        }
        for (int c = 0; c < sizes.length; c++) {
            if (natural[c] > floor) sizes[c] = Math.max(floor, (int) ((long) (width - fixed) * natural[c] / Math.max(1, flexible)));
        }
        return sizes;
    }

    @Override
    public String plain() {
        return plain.toString();
    }

    @Override
    public void draw(Paint p, int x, int y) {
        for (int r = 0; r < rows.size(); r++) {
            int top = y + ys.get(r);
            int bottom = r + 1 < ys.size() ? y + ys.get(r + 1) : y + height;
            if (bottom < p.top || top > p.bottom) continue;
            p.g.fill(x, top, x + width, bottom, r == 0 ? Look.RAISED_HOVER : r % 2 == 0 ? Look.RAISED : Look.BACK);
            for (int c = 0; c < xs.length; c++) rows.get(r).get(c).draw(p, x + xs[c] + PAD, top + PAD);
        }
        p.g.outline(x, y, width, height, Look.LINE);
    }
}
