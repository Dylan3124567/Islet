package dylan.islet.guide;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;

//a free box: item slots, arrows and paragraphs put at spots, for recipes and prices
public class Canvas extends Box {
    public static final int SLOT = 18, STEP = 20;

    private record Slot(int x, int y, String id, String label) {
    }

    private record Put(int x, int y, Flow flow) {
    }

    private final List<Slot> slots = new ArrayList<>();
    private final List<Put> puts = new ArrayList<>();
    private final List<int[]> arrows = new ArrayList<>();
    private final StringBuilder plain = new StringBuilder();

    //a token like ENCHANTED_DIAMOND:16, coins show their amount in the corner
    public void slot(int x, int y, String token) {
        String id = Library.base(token);
        int count = Library.count(token);
        String label = id.equals("SKYBLOCK_COIN") ? L.compact(count) : count > 1 ? L.compact(count) : "";
        slots.add(new Slot(x, y, id, label));
        hots.add(new Hot(x, y, SLOT, SLOT, id.equals("SKYBLOCK_COIN") ? "" : "item:" + id, id));
    }

    public void hot(int x, int y, int w, int h, String go, String tip) {
        hots.add(new Hot(x, y, w, h, go, tip));
    }

    public void put(int x, int y, Flow flow) {
        puts.add(new Put(x, y, flow));
        plain.append(flow.plain()).append(' ');
        for (Hot hot : flow.hots) hots.add(new Hot(x + hot.x(), y + hot.y(), hot.w(), hot.h(), hot.go(), hot.tip()));
    }

    public void arrow(int x, int y) {
        arrows.add(new int[] {x, y});
    }

    @Override
    public String plain() {
        return plain.toString();
    }

    @Override
    public void draw(Paint p, int x, int y) {
        GuiGraphicsExtractor g = p.g;
        for (Put put : puts) put.flow.draw(p, x + put.x, y + put.y);
        for (int[] arrow : arrows) {
            int ax = x + arrow[0], ay = y + arrow[1];
            g.fill(ax, ay + 3, ax + 12, ay + 5, Look.DIM);
            g.fill(ax + 12, ay, ax + 14, ay + 8, Look.DIM);
            g.fill(ax + 14, ay + 2, ax + 16, ay + 6, Look.DIM);
        }
        for (Slot slot : slots) {
            int sx = x + slot.x, sy = y + slot.y;
            if (sy + SLOT < p.top || sy > p.bottom) continue;
            g.fill(sx, sy, sx + SLOT, sy + SLOT, Look.SLOT);
            g.outline(sx, sy, SLOT, SLOT, Look.LINE);
            Icons.draw(g, slot.id, sx + 1, sy + 1, 16);
            if (!slot.label.isEmpty()) {
                g.pose().pushMatrix();
                g.pose().translate(sx + SLOT - 1 - p.font.width(slot.label) * 0.75f, sy + SLOT - 8);
                g.pose().scale(0.75f, 0.75f);
                g.text(p.font, slot.label, 0, 0, 0xFFFFFFFF, true);
                g.pose().popMatrix();
            }
            if (p.over(sx, sy, SLOT, SLOT)) g.fill(sx + 1, sy + 1, sx + SLOT - 1, sy + SLOT - 1, 0x55FFFFFF);
        }
    }
}
