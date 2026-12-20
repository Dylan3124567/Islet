package dylan.islet.menus;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

//a click on a button still goes out like vanilla sends it, but what the click would have done is not shown. the server answers with the real contents
public class Ghost {
    private final AbstractContainerMenu menu;
    private boolean dragging; //a drag started over a button, so its last step is quiet too

    public Ghost(AbstractContainerMenu menu) {
        this.menu = menu;
    }

    public void click(boolean button, ContainerInput input, int mask, Runnable send) {
        boolean quiet = button;
        if (input == ContainerInput.QUICK_CRAFT) {
            int step = AbstractContainerMenu.getQuickcraftHeader(mask);
            if (step == 0) dragging = false;
            if (button && step == 1) dragging = true;
            quiet = button || dragging && step == 2;
            if (step == 2) dragging = false;
        }
        if (!quiet) {
            send.run();
            return;
        }
        List<ItemStack> before = new ArrayList<>();
        for (Slot slot : menu.slots) before.add(slot.getItem().copy());
        ItemStack carried = menu.getCarried().copy();
        send.run();
        for (int i = 0; i < before.size(); i++) menu.slots.get(i).set(before.get(i));
        menu.setCarried(carried);
    }
}
