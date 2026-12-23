package dylan.islet.inventory;

import com.mojang.blaze3d.platform.InputConstants;
import dylan.islet.SkyItem;
import dylan.islet.Skyblock;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

//One pending shift-click per source. Inventory indices survive a change of menu;
//negative keys identify cells on the one storage page being opened.
final class QuickMoves {
    private final Saved owner = Saved.current();
    private final Map<Integer, ItemStack> sources = new LinkedHashMap<>();
    private final long until = System.currentTimeMillis() + 3000;

    static boolean shift(MouseButtonEvent event) {
        return event.hasShiftDown() && event.button() == InputConstants.MOUSE_BUTTON_LEFT;
    }

    static Slot playerSlot(AbstractContainerScreen<?> screen, MouseButtonEvent event) {
        if (!screen.getMenu().getCarried().isEmpty() || Pickup.current(screen) != null) return null;
        double x = event.x() - screen.leftPos, y = event.y() - screen.topPos;
        for (Slot slot : screen.getMenu().slots) {
            if (slot.container instanceof Inventory && slot.getContainerSlot() < Inventory.INVENTORY_SIZE
                && x >= slot.x - 1 && x < slot.x + 17 && y >= slot.y - 1 && y < slot.y + 17
                && slot.hasItem() && !SkyItem.id(slot.getItem()).equals("SKYBLOCK_MENU")) return slot;
        }
        return null;
    }

    boolean valid() {
        return owner == Saved.current() && System.currentTimeMillis() < until && Skyblock.on();
    }

    boolean empty() { return sources.isEmpty(); }

    void deposit(Slot slot) {
        sources.putIfAbsent(slot.getContainerSlot(), slot.getItem().copy());
    }

    void withdraw(int cell, ItemStack expected) {
        sources.putIfAbsent(-1 - cell, expected.copy());
    }

    //Display pending input without committing invented contents to the inventory or page cache.
    void draw(GuiGraphicsExtractor g, AbstractContainerScreen<?> screen, boolean crafting) {
        if (sources.isEmpty() || !valid()) return;
        int cell = 0;
        for (var entry : sources.entrySet()) {
            if (entry.getKey() < 0) continue;
            Slot slot = player(screen, entry.getKey());
            if (!ItemStack.matches(slot.getItem(), entry.getValue())) continue;
            g.fill(slot.x, slot.y, slot.x + 16, slot.y + 16, 0x99888888);
            g.outline(slot.x - 1, slot.y - 1, 18, 18, 0xFFFFD34D);
            if (crafting && cell < 9) {
                int[] p = Frame.grid(cell++);
                g.item(entry.getValue(), p[0], p[1]);
                g.itemDecorations(screen.getFont(), entry.getValue(), p[0], p[1]);
                g.outline(p[0] - 1, p[1] - 1, 18, 18, 0xFFFFD34D);
            }
        }
    }

    private static Slot player(AbstractContainerScreen<?> screen, int origin) {
        int start = screen.getMenu() instanceof ChestMenu ? screen.getMenu().slots.size() - 36 : 9;
        return screen.getMenu().getSlot(start + (origin < 9 ? 27 + origin : origin - 9));
    }

    void apply(AbstractContainerScreen<ChestMenu> screen, int[] grid) {
        Minecraft mc = Minecraft.getInstance();
        ChestMenu menu = screen.getMenu();
        int end = menu.getRowCount() * 9;
        boolean changed = false;
        for (var entry : sources.entrySet()) {
            if (!valid() || mc.player == null || mc.player.isSpectator() || mc.gameMode == null
                || mc.gui.screen() != screen || mc.player.containerMenu != menu || !menu.getCarried().isEmpty()) break;
            int origin = entry.getKey();
            if (origin < 0 && (grid != null || 8 - origin >= end)) {
                changed = true;
                continue;
            }
            Slot slot = origin < 0 ? menu.getSlot(8 - origin) : player(screen, origin);
            if (!ItemStack.matches(slot.getItem(), entry.getValue()) || !slot.mayPickup(mc.player)
                || origin >= 0 && (slot.container != mc.player.getInventory() || slot.getContainerSlot() != origin)
                || origin < 0 && Filler.is(slot.getItem())) {
                changed = true;
                continue;
            }
            if (origin >= 0 && !room(menu, grid, slot.getItem())) {
                Hint.show(Component.translatable("islet.inventory.full"));
                continue;
            }
            mc.gameMode.handleContainerInput(menu.containerId, slot.index, 0, ContainerInput.QUICK_MOVE, mc.player);
        }
        sources.clear();
        if (changed) Hint.show(Component.translatable("islet.inventory.changed"));
    }

    private static boolean room(ChestMenu menu, int[] grid, ItemStack stack) {
        int count = grid == null ? menu.getRowCount() * 9 - 9 : grid.length;
        for (int i = 0; i < count; i++) {
            Slot slot = menu.getSlot(grid == null ? 9 + i : grid[i]);
            if (slot.mayPlace(stack) && (!slot.hasItem() || ItemStack.isSameItemSameComponents(stack, slot.getItem())
                && slot.getItem().getCount() < slot.getMaxStackSize(stack))) return true;
        }
        return false;
    }
}
