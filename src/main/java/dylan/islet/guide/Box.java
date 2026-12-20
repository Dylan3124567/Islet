package dylan.islet.guide;

import java.util.ArrayList;
import java.util.List;

//one block of a page. laid out once for a width, drawn every frame at the spot it is given
public abstract class Box {
    public int height;
    public final List<Hot> hots = new ArrayList<>();

    public abstract void draw(Paint p, int x, int y);

    public Hot at(int lx, int ly) {
        for (Hot hot : hots) if (hot.has(lx, ly)) return hot;
        return null;
    }

    //the sentence it holds, for jumping to a search result
    public String plain() {
        return "";
    }

    //a box made of other boxes put in a column
    public static int stack(List<Box> parts, int gap) {
        int y = 0;
        for (Box part : parts) y += part.height + gap;
        return Math.max(0, y - gap);
    }
}
