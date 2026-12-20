package dylan.islet.mixin;

import dylan.islet.inventory.Locks;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MultiPlayerGameMode.class)
public class DropMixin {
    @Inject(method = "dropItem", at = @At("HEAD"), cancellable = true)
    private void protect(LocalPlayer player, boolean all, CallbackInfo ci) {
        var inventory = player.getInventory();
        if (Locks.on() && Locks.locked(inventory.getSelectedItem(), inventory.getSelectedSlot())) ci.cancel();
    }
}
