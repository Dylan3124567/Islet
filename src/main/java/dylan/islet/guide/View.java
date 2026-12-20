package dylan.islet.guide;

import java.util.List;
import java.util.Locale;

//a laid out page: boxes in a column. only the boxes on screen get drawn
public class View {
    private final List<Box> boxes;
    private final int[] ys;
    public final int height;

    public View(List<Box> boxes) {
        this.boxes = boxes;
        ys = new int[boxes.size()];
        int y = 0;
        for (int i = 0; i < boxes.size(); i++) {
            if (i > 0) y += gap(boxes.get(i - 1), boxes.get(i));
            ys[i] = y;
            y += boxes.get(i).height;
        }
        height = y + 24;
    }

    private static int gap(Box before, Box now) {
        if (now instanceof Heading) return 14;
        if (now instanceof Flow flow && flow.listed() && before instanceof Flow other && other.listed()) return 3;
        return 8;
    }

    //x and y are where the top of the page is on screen, scroll already taken off
    public void draw(Paint p, int x, int y) {
        for (int i = 0; i < boxes.size(); i++) {
            Box box = boxes.get(i);
            int top = y + ys[i];
            if (top > p.bottom) break;
            if (top + box.height < p.top) continue;
            box.draw(p, x, top);
        }
    }

    public Hot at(int lx, int ly, int[] origin) {
        for (int i = 0; i < boxes.size(); i++) {
            Box box = boxes.get(i);
            if (ly < ys[i] || ly >= ys[i] + box.height) continue;
            Hot hot = box.at(lx, ly - ys[i]);
            if (hot != null) {
                origin[0] = 0;
                origin[1] = ys[i];
            }
            return hot;
        }
        return null;
    }

    //where the first box with these words is, or -1
    public int find(String words) {
        String low = words.toLowerCase(Locale.ROOT);
        for (int i = 0; i < boxes.size(); i++) if (boxes.get(i).plain().toLowerCase(Locale.ROOT).contains(low)) return ys[i];
        return -1;
    }
}
