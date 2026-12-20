package dylan.islet.guide;

import dylan.islet.SkyItem;
import java.util.List;
import net.minecraft.client.gui.Font;

//items as small cards: the icon and the name, each opens the item
public class Gallery extends Box {
    private static final int ROW = 26;

    public Gallery(Font font, Library lib, List<String> ids, int width) {
        int columns = Math.max(1, width / 150);
        int cell = width / columns;
        int i = 0;
        for (String id : ids) {
            Info info = lib.items.get(id);
            if (info == null) continue;
            int x = i % columns * cell, y = i / columns * ROW;
            Flow name = new Flow(font, "**" + info.name.replace("[", "(") + "**", cell - 26, SkyItem.Rarity.values()[info.rarity].color | 0xFF000000);
            cards.add(new Card(x, y, id, name));
            hots.add(new Hot(x, y, cell - 4, ROW - 2, "item:" + id, id));
            i++;
        }
        height = (i + columns - 1) / columns * ROW;
    }

    private record Card(int x, int y, String id, Flow name) {
    }

    private final java.util.List<Card> cards = new java.util.ArrayList<>();

    @Override
    public void draw(Paint p, int x, int y) {
        for (Card card : cards) {
            int cx = x + card.x, cy = y + card.y;
            if (cy + ROW < p.top || cy > p.bottom) continue;
            boolean hover = p.over(cx, cy, hots.get(0).w(), ROW - 2);
            p.g.fill(cx, cy, cx + hots.get(0).w(), cy + ROW - 2, hover ? Look.RAISED_HOVER : Look.RAISED);
            Icons.draw(p.g, card.id, cx + 3, cy + 3, 16);
            card.name.draw(p, cx + 24, cy + Math.max(1, (ROW - 2 - card.name.height) / 2));
        }
    }
}
