package dylan.islet.inventory;

import dylan.islet.SkyItem;
import dylan.islet.Skyblock;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

//Keep the player's first click as a selection until the destination is known.
//No stacks are moved locally, and switching menus never needs an extra pickup.
public record Pickup(Saved owner, int origin, int button, ItemStack source, ItemStack carried) {
    private static AbstractContainerScreen<?> screen;
    private static Pickup selected;

    public static boolean select(AbstractContainerScreen<?> from, Slot slot, int button, ContainerInput input) {
        if (input != ContainerInput.PICKUP || slot == null || !(slot.container instanceof Inventory)
            || slot.getContainerSlot() >= Inventory.INVENTORY_SIZE || !slot.hasItem() || !from.getMenu().getCarried().isEmpty()
            || button < 0 || button > 1 || !Skyblock.on()) return false;
        if (!(from instanceof StorageScreen || from instanceof InventoryScreen inv && InventoryLook.active(inv.getMenu()))) return false;
        Minecraft mc = Minecraft.getInstance();
        if (mc.gui.screen() != from || mc.player == null || mc.player.isSpectator() || mc.player.containerMenu != from.getMenu()
            || !slot.mayPickup(mc.player) || SkyItem.id(slot.getItem()).equals("SKYBLOCK_MENU")) return false;
        ItemStack stack = slot.getItem().copy();
        new Pickup(Saved.current(), slot.getContainerSlot(), button, stack,
            button == 0 ? stack : stack.copyWithCount((stack.getCount() + 1) / 2)).preview(from);
        return true;
    }

    void preview(AbstractContainerScreen<?> on) {
        if (origin < 0) return;
        screen = on;
        selected = this;
    }

    public static void clear(AbstractContainerScreen<?> from) {
        if (screen != from) return;
        screen = null;
        selected = null;
    }

    public static Pickup current(AbstractContainerScreen<?> from) {
        if (screen != from) return null;
        if (!Skyblock.on() || !from.getMenu().getCarried().isEmpty() || selected.owner != Saved.current()
            || !ItemStack.matches(from.getMenu().getSlot(selected.index(from)).getItem(), selected.source)) clear(from);
        return selected;
    }

    //A real cursor stack (for example, the remainder after another placement) is never re-picked.
    static Pickup capture(AbstractContainerScreen<?> from) {
        Pickup pick = current(from);
        return pick != null ? pick : new Pickup(Saved.current(), -1, 0, ItemStack.EMPTY, from.getMenu().getCarried().copy());
    }

    private int index(AbstractContainerScreen<?> at) {
        int start = at instanceof InventoryScreen ? 9 : at.getMenu().slots.size() - Inventory.INVENTORY_SIZE;
        return start + (origin < 9 ? 27 + origin : origin - 9);
    }

    public static ItemStack remaining(AbstractContainerScreen<?> from, Slot slot, ItemStack actual) {
        if (screen != from || !(slot.container instanceof Inventory) || slot.getContainerSlot() != selected.origin) return actual;
        Pickup pick = current(from);
        return pick == null ? actual : actual.copyWithCount(actual.getCount() - pick.carried.getCount());
    }

    //Only the original slot, with the exact components and count the player saw, can satisfy a pickup.
    public boolean send(AbstractContainerScreen<?> to) {
        clear(to);
        Minecraft mc = Minecraft.getInstance();
        var menu = to.getMenu();
        if (!Skyblock.on() || owner != Saved.current() || mc.gui.screen() != to || mc.player == null
            || mc.gameMode == null || mc.player.isSpectator() || mc.player.containerMenu != menu) return false;
        if (origin >= 0) {
            Slot slot = menu.getSlot(index(to));
            if (slot.container != mc.player.getInventory() || slot.getContainerSlot() != origin || !slot.mayPickup(mc.player)
                || !menu.getCarried().isEmpty() || !ItemStack.matches(slot.getItem(), source)) return false;
            mc.gameMode.handleContainerInput(menu.containerId, slot.index, button, ContainerInput.PICKUP, mc.player);
        }
        return ItemStack.matches(menu.getCarried(), carried);
    }
}
