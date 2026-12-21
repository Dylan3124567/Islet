package dylan.islet.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dylan.islet.inventory.StorageScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ClientPacketListener.class)
public class StorageTransitionMixin {
    @WrapOperation(method = "handleContainerClose", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;clientSideCloseContainer()V"))
    private void pageChange(LocalPlayer player, Operation<Void> original) {
        var prior = Minecraft.getInstance().gui.screen();
        original.call(player);
        if (prior instanceof StorageScreen storage) storage.waitForPage();
    }
}
