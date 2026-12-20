package dylan.islet.inventory;

import dylan.islet.Skyblock;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public class Filler {
    //the black panes the server pads its menus with, they have no name and do nothing
    public static boolean is(ItemStack stack) {
        return stack.is(Items.STAINED_GLASS_PANE.black()) && Skyblock.plain(stack.getHoverName()).isBlank();
    }
}
