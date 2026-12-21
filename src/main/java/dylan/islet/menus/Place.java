package dylan.islet.menus;

import java.util.Locale;
import net.minecraft.resources.Identifier;

//where one real slot goes and how it looks. x and y are where the item sits
public class Place {
    public enum Frame { SLOT, BIG, NONE }

    public final int x;
    public final int y;
    public Rect hit;
    public Frame frame = Frame.SLOT;
    public boolean hideItem;
    public boolean dim;
    public boolean hideCount; //the stack size says the same as the card
    public boolean real; //an item slot the player puts things in, its clicks are shown right away
    public Identifier icon;
    public String text = ""; //what the search box looks at, lowercase

    public Place(int x, int y) {
        this.x = x;
        this.y = y;
        this.hit = new Rect(x - 1, y - 1, 18, 18);
    }

    public Place frame(Frame frame) {
        this.frame = frame;
        return this;
    }

    public void search(Cell cell) {
        String shown = Look.server(cell.name());
        text = (shown.equals(cell.name()) ? shown : shown + "\n" + cell.name()).toLowerCase(Locale.ROOT);
    }

    public Place hit(Rect hit) {
        this.hit = hit;
        return this;
    }
}
