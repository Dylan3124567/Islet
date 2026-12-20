package dylan.islet.inventory;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

//the item on your mouse. it stays there when a menu opens, but a menu that closes puts it back in the inventory, or drops it when there is no room
public class Carry {
    //true when nothing is on the mouse or it fits somewhere
    public static boolean allows(Minecraft mc) {
        ItemStack carried = mc.player.containerMenu.getCarried();
        var inventory = mc.player.getInventory();
        if (carried.isEmpty() || inventory.getFreeSlot() >= 0 || inventory.getSlotWithRemainingSpace(carried) >= 0) return true;
        Hint.show(Component.translatable("islet.inventory.hint.noRoom"));
        return false;
    }

    //right clicking a stack with something on the mouse would put one down instead
    public static boolean empty(Minecraft mc) {
        if (mc.player.containerMenu.getCarried().isEmpty()) return true;
        Hint.show(Component.translatable("islet.inventory.hint.handFull"));
        return false;
    }
}
