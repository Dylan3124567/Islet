package dylan.islet.guide;

import java.util.ArrayList;
import java.util.List;

//one box on the left, a column of boxes next to it
public class Beside extends Box {
    private final Box left;
    private final List<Box> column;
    private final List<Integer> ys = new ArrayList<>();
    private final int leftWidth;

    public Beside(Box left, int leftWidth, List<Box> column, int gap) {
        this.left = left;
        this.leftWidth = leftWidth + gap;
        this.column = column;
        int y = 0;
        for (Box box : column) {
            ys.add(y);
            for (Hot hot : box.hots) hots.add(new Hot(this.leftWidth + hot.x(), y + hot.y(), hot.w(), hot.h(), hot.go(), hot.tip()));
            y += box.height + 2;
        }
        for (Hot hot : left.hots) hots.add(hot);
        height = Math.max(left.height, y);
    }

    @Override
    public void draw(Paint p, int x, int y) {
        left.draw(p, x, y);
        for (int i = 0; i < column.size(); i++) column.get(i).draw(p, x + leftWidth, y + ys.get(i));
    }
}
