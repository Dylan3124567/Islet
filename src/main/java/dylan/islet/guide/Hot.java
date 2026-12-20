package dylan.islet.guide;

//a spot of a box you can click or hover. go is a place (item:ID, page:ID) or url:ADDRESS, tip is an item id to show a tooltip for
public record Hot(int x, int y, int w, int h, String go, String tip) {
    public boolean has(int px, int py) {
        return px >= x && py >= y && px < x + w && py < y + h;
    }
}
