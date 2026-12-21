package dylan.islet.inventory;

import dylan.islet.Skyblock;
import dylan.islet.SkyItem;
import java.util.Set;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

//slots and items you locked cant be dropped by accident. an item with a uuid is followed around, anything else is locked by its slot
public class Locks {
    private static final int GOLD = 0xFFFFC83C;
    private static final int DARK = 0xFF3A2A00;

    public static boolean on() {
        return Skyblock.on() && Inventories.keys.slotLocking;
    }

    public static boolean locked(ItemStack stack, int inventorySlot) {
        Saved saved = Saved.current();
        String uuid = SkyItem.uuid(stack);
        return saved.lockedSlots.contains(inventorySlot) || !uuid.isEmpty() && saved.lockedIds.contains(uuid);
    }

    //Only inventory slots have positional locks. An item's UUID follows it into storage.
    public static boolean locked(Slot slot) {
        return locked(slot.getItem(), slot.container instanceof Inventory ? slot.getContainerSlot() : -1);
    }

    public static void toggle(ItemStack stack, int inventorySlot) {
        Saved saved = Saved.current();
        String uuid = SkyItem.uuid(stack);
        if (uuid.isEmpty() || saved.lockedSlots.contains(inventorySlot)) toggle(saved.lockedSlots, inventorySlot);
        else toggle(saved.lockedIds, uuid);
        saved.touch();
    }

    private static <T> void toggle(Set<T> set, T value) {
        if (!set.remove(value)) set.add(value);
    }

    //a small padlock in the top left of the slot
    public static void draw(GuiGraphicsExtractor g, int x, int y) {
        g.fill(x + 1, y + 1, x + 4, y + 2, GOLD); //the loop on top
        g.fill(x + 1, y + 2, x + 2, y + 3, GOLD);
        g.fill(x + 3, y + 2, x + 4, y + 3, GOLD);
        g.fill(x, y + 3, x + 5, y + 7, DARK);
        g.fill(x + 1, y + 4, x + 4, y + 6, GOLD);
    }
}
