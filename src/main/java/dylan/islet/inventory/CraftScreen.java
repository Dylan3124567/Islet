package dylan.islet.inventory;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

//the Craft Item menu drawn as the inventory, the grid where the 2x2 was. the menu is the servers own, only the slots move
public class CraftScreen extends AbstractContainerScreen<ChestMenu> {
    private static final int[] GRID = {10, 11, 12, 19, 20, 21, 28, 29, 30};
    private static final int[] QUICK = {16, 25, 34};
    private static final int OUTPUT = 23;
    private static final int STATE = 45; //the first of the red or green row at the bottom
    private static final int OFF = -10000;
    private static final int RED = 0xFFC04040;
    private static final int GREEN = 0xFF40B040;
    private static final int GRAY = 0xFF8B8B8B;

    public CraftScreen(ChestMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, Frame.W, Frame.H);
    }

    @Override
    protected void init() {
        super.init();
        place();
    }

    private void place() {
        for (Slot slot : menu.slots) {
            int[] spot = spot(slot);
            slot.x = spot == null ? OFF : spot[0];
            slot.y = spot == null ? OFF : spot[1];
        }
    }

    private int[] spot(Slot slot) {
        int c = slot.getContainerSlot();
        if (slot.container instanceof Inventory) return Frame.bag(c < 9 ? 27 + c : c - 9);
        for (int i = 0; i < GRID.length; i++) {
            if (c == GRID[i]) return Frame.grid(i);
        }
        for (int i = 0; i < QUICK.length; i++) {
            if (c == QUICK[i]) return Frame.quick(i);
        }
        return c == OUTPUT ? Frame.output() : null;
    }

    private boolean quick(Slot slot) {
        return !(slot.container instanceof Inventory) && (slot.getContainerSlot() == QUICK[0] || slot.getContainerSlot() == QUICK[1] || slot.getContainerSlot() == QUICK[2]);
    }

    private int status() {
        if (menu.getRowCount() < 6) return GRAY;
        ItemStack pane = menu.getSlot(STATE).getItem();
        return pane.is(Items.STAINED_GLASS_PANE.red()) ? RED : pane.is(Items.STAINED_GLASS_PANE.lime()) ? GREEN : GRAY;
    }

    @Override
    public void extractContents(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        place(); //the server can resend slots, they keep our places but this is cheap
        super.extractContents(g, mouseX, mouseY, a);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractBackground(g, mouseX, mouseY, a);
        Frame.background(g, font, leftPos, topPos, status());
        Frame.model(g, leftPos, topPos, mouseX, mouseY, minecraft.player);
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor g, int mouseX, int mouseY) {
    }

    @Override
    protected void extractSlots(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        for (Slot slot : menu.slots) {
            if (slot.x <= OFF || Filler.is(slot.getItem())) continue;
            ItemStack stack = slot.getItem();
            if (quick(slot) && stack.is(Items.STAINED_GLASS_PANE.red())) {
                g.fill(slot.x, slot.y, slot.x + 16, slot.y + 16, 0x66C04040); //a quick slot with no recipe yet
                continue;
            }
            extractSlot(g, slot, mouseX, mouseY);
            if (stack.is(Items.BARRIER)) g.fill(slot.x, slot.y, slot.x + 16, slot.y + 16, 0xAAC6C6C6); //no recipe, the barrier is only a sign
        }
        Frame.gear(g, font, leftPos, topPos, mouseX, mouseY, true);
    }

    @Override
    protected void extractTooltip(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        super.extractTooltip(g, mouseX, mouseY);
        if (hoveredSlot != null || !menu.getCarried().isEmpty()) return;
        var spot = Frame.at(leftPos, topPos, mouseX, mouseY, true);
        if (spot != null) Frame.tooltip(g, font, spot, mouseX, mouseY);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
        var spot = hoveredSlot == null ? Frame.at(leftPos, topPos, event.x(), event.y(), true) : null;
        if (spot != null && event.button() == 1) return Frame.click(spot);
        return super.mouseClicked(event, doubled);
    }
}
