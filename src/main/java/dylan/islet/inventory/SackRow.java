package dylan.islet.inventory;

import dylan.islet.Skyblock;
import dylan.islet.ui.Ui;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

//a small row of the sacks in your inventory, biggest first, to pick which one to open
public class SackRow {
    private static final int GOLD = 0xFFE0A030;
    private static final int MAX = 8;
    private static List<Bags.Sack> cache = List.of();
    private static int tick = -1;
    private static Object owner;

    static void reset() {
        owner = null;
        cache = List.of();
    }

    //looked up once a tick, the lore is slow to read and every frame asks
    public static List<Bags.Sack> list() {
        var player = Minecraft.getInstance().player;
        if (player == null) return List.of();
        if (player.tickCount != tick || player != owner) {
            List<Bags.Sack> all = Bags.sacks(player.getInventory());
            cache = all.subList(0, Math.min(MAX, all.size())); //what fits in a row
            tick = player.tickCount;
            owner = player;
        }
        return cache;
    }

    //the width it takes, so the caller can place it
    public static int width(int count) {
        return count * Frame.CELL + 6;
    }

    //x and y are the first item. current is the name of the sack that is open, if any
    public static void draw(GuiGraphicsExtractor g, Font font, int x, int y, int mouseX, int mouseY, String current) {
        List<Bags.Sack> sacks = list();
        Ui.card(g, x - 4, y - 4, width(sacks.size()) + 2, 26, false, true);
        for (int i = 0; i < sacks.size(); i++) {
            Bags.Sack sack = sacks.get(i);
            int sx = x + i * Frame.CELL;
            Ui.slot(g, sx, y);
            g.item(sack.stack(), sx, y);
            boolean open = !current.isEmpty() && Skyblock.plain(sack.stack().getHoverName()).contains(current);
            if (open) g.outline(sx - 1, y - 1, 18, 18, GOLD);
            if (at(i, x, y, mouseX, mouseY)) {
                g.fill(sx, y, sx + 16, y + 16, 0x80FFFFFF);
                g.setTooltipForNextFrame(font, sack.stack(), mouseX, mouseY);
            }
        }
    }

    //the sack under the mouse
    public static Bags.Sack at(int x, int y, double mouseX, double mouseY) {
        List<Bags.Sack> sacks = list();
        for (int i = 0; i < sacks.size(); i++) {
            if (at(i, x, y, mouseX, mouseY)) return sacks.get(i);
        }
        return null;
    }

    private static boolean at(int i, int x, int y, double mouseX, double mouseY) {
        int sx = x + i * Frame.CELL;
        return mouseX >= sx - 1 && mouseX < sx + 17 && mouseY >= y - 1 && mouseY < y + 17;
    }
}
