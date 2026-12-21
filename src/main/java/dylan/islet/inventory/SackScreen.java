package dylan.islet.inventory;

import com.mojang.blaze3d.platform.InputConstants;
import dylan.islet.Skyblock;
import dylan.islet.menus.Ghost;
import dylan.islet.ui.Ui;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

//a sack menu with a card for every item: how full it is as a bar and the amount in words. every click still goes to the real slot
public class SackScreen extends AbstractContainerScreen<ChestMenu> {
    private static final int W = 176;
    private static final int COLS = 6;
    private static final int CELL_W = 26;
    private static final int PLAIN_H = 32; //the item, the amount and the bar
    private static final int PARTS_H = 43; //the item and a line for each quality or level
    private static final int GRID_X = 10;
    private static final int OFF = -10000;
    private static final float SMALL = 0.75f;
    private static final float PARTS_SMALL = 0.65f; //three lines have to fit in a card
    private static final int[] PART_COLORS = {0xFFB0B0B0, 0xFF2E8B2E, 0xFF2F5FC4};
    private static final int TRACK = 0xFF6B6B6B;

    private record Cell(Slot slot, Sack.Amount amount, long saved) {
    }

    private final Saved owner = Saved.current();
    private final boolean listing; //the menu that lists all your sacks
    private final String name;
    private final Map<Long, int[]> hits = new HashMap<>();
    private List<Cell> cells = List.of();
    private List<Slot> others = List.of();
    private final Controls controls = new Controls();
    private int toolbarY;
    private int seen = Integer.MIN_VALUE;
    private int gridY;
    private int rows;
    private int cellHeight;
    private int pickY;
    private int invLabelY;
    private boolean picking;

    public SackScreen(ChestMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, W, 170);
        name = Skyblock.plain(title).trim();
        listing = name.equals("Sack of Sacks");
    }

    @Override
    protected void init() {
        seen = Integer.MIN_VALUE;
        super.init();
        refresh();
    }

    //contents arrive after the screen opens and change while its open, so this runs every frame and only works when they changed
    private void refresh() {
        int now = SackRow.list().size();
        for (int i = 0; i < menu.getRowCount() * 9; i++) now = now * 31 + System.identityHashCode(menu.getSlot(i).getItem());
        if (now == seen) return;
        seen = now;
        sort();
        remember();
        layout();
    }

    private void sort() {
        List<Cell> list = new ArrayList<>();
        List<Slot> other = new ArrayList<>();
        for (int i = 0; i < menu.getRowCount() * 9; i++) {
            Slot slot = menu.getSlot(i);
            ItemStack stack = slot.getItem();
            if (stack.isEmpty() || Filler.is(stack)) continue;
            Sack.Amount amount = listing ? null : Sack.read(stack);
            if (listing ? !Skyblock.plain(stack.getHoverName()).trim().endsWith("Sack") : amount == null) {
                other.add(slot);
                continue;
            }
            Map<String, Long> known = listing && Inventories.sacks.rememberAmounts ? owner.sacks.get(Skyblock.plain(stack.getHoverName()).trim()) : null;
            long total = known == null ? -1 : known.values().stream().mapToLong(Long::longValue).sum();
            list.add(new Cell(slot, amount, total));
        }
        cells = list;
        others = other;
    }

    private void remember() {
        if (listing || !Inventories.sacks.rememberAmounts || owner != Saved.current()) return;
        Map<String, Long> seen = new LinkedHashMap<>();
        for (Cell cell : cells) seen.put(Skyblock.plain(cell.slot().getItem().getHoverName()).trim(), cell.amount().stored());
        Saved saved = Saved.current();
        if (seen.isEmpty() || seen.equals(saved.sacks.get(name))) return;
        saved.sacks.put(name, seen);
        saved.touch();
    }

    //sizes the panel to what is in the menu and puts every slot in its place
    private void layout() {
        boolean parts = cells.stream().anyMatch(cell -> cell.amount() != null && !cell.amount().parts().isEmpty());
        cellHeight = parts ? PARTS_H : PLAIN_H;
        rows = Math.max(2, (cells.size() + COLS - 1) / COLS);
        picking = SackRow.list().size() > 1;
        pickY = 20;
        gridY = picking ? 46 : 22;
        toolbarY = gridY + rows * cellHeight + 6;
        invLabelY = toolbarY + 24;
        int invY = invLabelY + 12;
        imageHeight = invY + 54 + 4 + 18 + 7;
        leftPos = (width - imageWidth) / 2;
        topPos = (height - imageHeight) / 2;

        for (Slot slot : menu.slots) {
            slot.x = OFF;
            slot.y = OFF;
        }
        hits.clear();
        for (int i = 0; i < cells.size(); i++) {
            Slot slot = cells.get(i).slot();
            int cx = GRID_X + i % COLS * CELL_W;
            int cy = gridY + i / COLS * cellHeight;
            slot.x = cx + 5;
            slot.y = cy + 1;
            hits.put(key(slot.x, slot.y), new int[] {cx, cy, CELL_W, cellHeight});
        }
        controls.rebuild(font, others, 6, W - 12, false);
        int base = menu.getRowCount() * 9;
        for (int i = 0; i < 36; i++) {
            Slot slot = menu.getSlot(base + i);
            slot.x = 8 + i % 9 * 18;
            slot.y = i < 27 ? invY + i / 9 * 18 : invY + 58;
        }
    }

    private static long key(int x, int y) {
        return (long) x << 32 ^ y;
    }

    //the whole card is the button, not only the item
    @Override
    public boolean isHovering(int left, int top, int w, int h, double mx, double my) {
        int[] card = w == 16 && h == 16 ? hits.get(key(left, top)) : null;
        if (card == null) return super.isHovering(left, top, w, h, mx, my);
        return mx >= leftPos + card[0] && mx < leftPos + card[0] + card[2] && my >= topPos + card[1] && my < topPos + card[1] + card[3];
    }

    @Override
    public void extractContents(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        refresh();
        super.extractContents(g, mouseX, mouseY, a);
        controls.draw(g, font, leftPos, topPos, toolbarY, mouseX, mouseY);
        if (picking) SackRow.draw(g, font, leftPos + GRID_X + 4, topPos + pickY + 2, mouseX, mouseY, name);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractBackground(g, mouseX, mouseY, a);
        Ui.panel(g, leftPos, topPos, imageWidth, imageHeight);
        Ui.inset(g, leftPos + 6, topPos + gridY - 2, W - 12, rows * cellHeight + 4);
        for (Slot slot : menu.slots) {
            if (slot.x > OFF) Ui.slot(g, leftPos + slot.x, topPos + slot.y);
        }
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        g.text(font, Say.fit(font, Say.name(name), W - 16), 8, 6, Ui.TEXT, false);
        g.text(font, playerInventoryTitle, 8, invLabelY, Ui.TEXT, false);
    }

    @Override
    protected void extractSlots(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        for (Slot slot : menu.slots) {
            if (slot.x <= OFF || Filler.is(slot.getItem())) continue;
            extractSlot(g, slot, mouseX, mouseY);
        }
        if (!Inventories.sacks.showAmounts) return;
        for (Cell cell : cells) draw(g, cell);
    }

    private void draw(GuiGraphicsExtractor g, Cell cell) {
        int cx = cell.slot().x - 5;
        int cy = cell.slot().y - 1;
        Sack.Amount amount = cell.amount();
        if (amount == null) { //the list of sacks, what we remembered of each
            if (cell.saved() >= 0) text(g, Sack.compact(cell.saved()), cx + CELL_W / 2, cy + 20, Ui.TEXT);
            return;
        }
        if (!amount.parts().isEmpty()) {
            for (int i = 0; i < amount.parts().size() && i < 3; i++) part(g, amount.parts().get(i), cx, cy + 19 + i * 8, PART_COLORS[i]);
            return;
        }
        boolean empty = amount.stored() == 0;
        if (empty) g.fill(cell.slot().x, cell.slot().y, cell.slot().x + 16, cell.slot().y + 16, 0x77C6C6C6);
        text(g, Sack.compact(amount.stored()), cx + CELL_W / 2, cy + 19, empty ? Ui.FAINT : Ui.TEXT);
        if (amount.capacity() > 0) bar(g, cx + 2, cy + PLAIN_H - 4, CELL_W - 4, (double) amount.stored() / amount.capacity());
    }

    //the color of the quality on the left and the number on the right of the card
    private void part(GuiGraphicsExtractor g, Sack.Part part, int cx, int y, int color) {
        String label = part.label().startsWith("I") ? part.label() : ""; //gems only get the color, theres no room for more
        String value = Sack.compact(part.value());
        g.pose().pushMatrix();
        g.pose().translate(cx + 2, y);
        g.pose().scale(PARTS_SMALL, PARTS_SMALL);
        g.fill(0, 1, 4, 6, color);
        g.text(font, label, 6, 0, Ui.TEXT, false);
        g.text(font, value, (int) ((CELL_W - 4) / PARTS_SMALL) - font.width(value), 0, part.value() == 0 ? Ui.FAINT : Ui.TEXT, false);
        g.pose().popMatrix();
    }

    private void text(GuiGraphicsExtractor g, String text, int centerX, int y, int color) {
        g.pose().pushMatrix();
        g.pose().translate(centerX, y);
        g.pose().scale(SMALL, SMALL);
        g.text(font, text, -font.width(text) / 2, 0, color, false);
        g.pose().popMatrix();
    }

    //green while there is room, gold when nearly full and red when full
    private void bar(GuiGraphicsExtractor g, int x, int y, int width, double fraction) {
        g.fill(x, y, x + width, y + 3, 0xFF373737);
        g.fill(x + 1, y + 1, x + width - 1, y + 2, TRACK);
        int fill = (int) Math.round((width - 2) * Math.min(1, fraction));
        int color = fraction >= 1 ? 0xFFD05050 : fraction >= 0.9 ? 0xFFE0A030 : 0xFF4CAF50;
        if (fill > 0) g.fill(x + 1, y + 1, x + 1 + fill, y + 2, color);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
        if (!Skyblock.on() || minecraft.player == null || minecraft.player.containerMenu != menu || owner != Saved.current()) return true;
        Controls.Button button = controls.at(leftPos, topPos, toolbarY, event.x(), event.y());
        if (button != null) {
            if (!button.accepts(event) || !Carry.empty(minecraft)) return true;
            int mouse = event.button() == InputConstants.MOUSE_BUTTON_LEFT ? 0 : 1;
            new Ghost(menu).click(true, ContainerInput.PICKUP, mouse, () -> slotClicked(button.slot(), button.slot().index, mouse, ContainerInput.PICKUP));
            return true;
        }
        if (picking && event.button() == 1) {
            var sack = SackRow.at(leftPos + GRID_X + 4, topPos + pickY + 2, event.x(), event.y());
            if (sack != null) {
                Bags.click(sack);
                return true;
            }
        }
        return super.mouseClicked(event, doubled);
    }
}
