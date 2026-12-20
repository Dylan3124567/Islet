package dylan.islet.menus;

public record Rect(int x, int y, int w, int h) {
    public boolean has(double px, double py) {
        return px >= x && px < x + w && py >= y && py < y + h;
    }

    public boolean touches(Rect other) {
        return x < other.x + other.w && other.x < x + w && y < other.y + other.h && other.y < y + h;
    }
}
