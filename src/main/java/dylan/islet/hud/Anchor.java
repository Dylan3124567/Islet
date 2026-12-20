package dylan.islet.hud;

//which corner or edge of the screen a widget is pinned to, so it survives another gui scale
public enum Anchor {
    TOP_LEFT(0, 0), TOP(0.5f, 0), TOP_RIGHT(1, 0),
    LEFT(0, 0.5f), CENTER(0.5f, 0.5f), RIGHT(1, 0.5f),
    BOTTOM_LEFT(0, 1), BOTTOM(0.5f, 1), BOTTOM_RIGHT(1, 1);

    public final float x, y;

    Anchor(float x, float y) {
        this.x = x;
        this.y = y;
    }

    //the anchor of the third of the screen a point is in
    public static Anchor nearest(float x, float y) {
        int column = x < 1 / 3f ? 0 : x > 2 / 3f ? 2 : 1;
        int row = y < 1 / 3f ? 0 : y > 2 / 3f ? 2 : 1;
        return values()[row * 3 + column];
    }
}
