package dylan.islet.inventory;

import dylan.islet.Skyblock;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;

//reads what the menus the player opens show, equipment and the pet
public class Watch {
    public static void tick(AbstractContainerScreen<?> screen) {
        if (!Skyblock.on() || !(screen.getMenu() instanceof ChestMenu menu)) return;
        String title = Skyblock.plain(screen.getTitle()).trim();
        boolean pets = title.equals("Pets");
        if (!pets && !Equipment.wants(title)) return;

        List<ItemStack> items = new ArrayList<>();
        for (int i = 0; i < menu.getRowCount() * 9; i++) items.add(menu.slots.get(i).getItem());
        Saved saved = Saved.current();
        Equipment.read(title, items, saved);
        Pet.read(title, items, saved);
    }
}
