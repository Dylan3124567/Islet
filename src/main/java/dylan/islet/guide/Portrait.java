package dylan.islet.guide;

//a big item in a frame, for the top of an item page
public class Portrait extends Box {
    public static final int SIZE = 56;

    private final String id;

    public Portrait(String id) {
        this.id = id;
        height = SIZE;
        hots.add(new Hot(0, 0, SIZE, SIZE, "", id));
    }

    @Override
    public void draw(Paint p, int x, int y) {
        p.g.fill(x, y, x + SIZE, y + SIZE, Look.SLOT);
        p.g.outline(x, y, SIZE, SIZE, Look.LINE);
        Icons.draw(p.g, id, x + 4, y + 4, 48);
    }
}
