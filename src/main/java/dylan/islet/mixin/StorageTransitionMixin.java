package dylan.islet.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dylan.islet.inventory.Craft;
import dylan.islet.inventory.StorageScreen;
import dylan.islet.menus.MenuScreen;
import dylan.islet.ui.WindowEditor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ClientPacketListener.class)
public class StorageTransitionMixin {
    @WrapOperation(method = "handleContainerClose", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;clientSideCloseContainer()V"))
    private void pageChange(LocalPlayer player, Operation<Void> original) {
        Minecraft mc = Minecraft.getInstance();
        var prior = mc.gui.screen();
        if (prior instanceof InventoryScreen || prior instanceof StorageScreen || prior instanceof MenuScreen)
            WindowEditor.transitionCursor = new double[]{mc.mouseHandler.xpos(), mc.mouseHandler.ypos()};
        try {
            if (prior instanceof InventoryScreen inventory) Craft.serverClose(inventory, () -> original.call(player));
            else original.call(player);
            if (prior instanceof StorageScreen storage) storage.waitForPage();
            if (prior instanceof MenuScreen browser) browser.waitForSign();
        } finally {
            WindowEditor.transitionCursor = null;
        }
    }
}
