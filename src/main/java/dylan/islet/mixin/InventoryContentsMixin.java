package dylan.islet.mixin;

import dylan.islet.inventory.CraftScreen;
import dylan.islet.inventory.StorageScreen;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractContainerMenu.class)
public class InventoryContentsMixin {
    @Inject(method = "initializeContents", at = @At("RETURN"))
    private void synced(int state, List<ItemStack> items, ItemStack carried, CallbackInfo ci) {
        if (!((Object) this instanceof ChestMenu menu) || items.size() != menu.slots.size()) return;
        Minecraft mc = Minecraft.getInstance();
        if (!mc.isSameThread() || mc.player == null || mc.player.containerMenu != menu) return;
        if (mc.gui.screen() instanceof CraftScreen screen && screen.getMenu() == menu) screen.contents();
        if (mc.gui.screen() instanceof StorageScreen screen && screen.getMenu() == menu) screen.contents();
    }
}
