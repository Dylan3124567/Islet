package dylan.islet.mixin;

import dylan.islet.hud.ItemExtras;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Hud.class)
public abstract class HudSlotMixin {
    @Inject(method = "extractSlot", at = @At("HEAD"))
    private void rarityBehind(GuiGraphicsExtractor graphics, int x, int y, DeltaTracker delta, Player player, ItemStack stack, int seed, CallbackInfo ci) {
        ItemExtras.behind(graphics, stack, x, y);
    }

    @Inject(method = "extractSlot", at = @At("RETURN"))
    private void cornerOver(GuiGraphicsExtractor graphics, int x, int y, DeltaTracker delta, Player player, ItemStack stack, int seed, CallbackInfo ci) {
        ItemExtras.over(graphics, Minecraft.getInstance().font, stack, x, y);
    }
}
