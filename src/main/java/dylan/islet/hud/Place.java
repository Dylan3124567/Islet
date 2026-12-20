package dylan.islet.hud;

//where a widget sits. the offset is from the anchor on the screen to the same point on the widget
public class Place {
    public Anchor anchor = Anchor.TOP_LEFT;
    public int dx, dy;
    public float scale = 1;
    public boolean on = true;

    public Place() {
    }

    public Place(Anchor anchor, int dx, int dy) {
        this.anchor = anchor;
        this.dx = dx;
        this.dy = dy;
    }

    public Place copy() {
        Place place = new Place(anchor, dx, dy);
        place.scale = scale;
        place.on = on;
        return place;
    }
}
