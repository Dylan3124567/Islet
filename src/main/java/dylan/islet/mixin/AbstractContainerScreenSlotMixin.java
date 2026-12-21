package dylan.islet.mixin;

import dylan.islet.hud.ItemExtras;
import dylan.islet.inventory.Pickup;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractContainerScreen.class)
public abstract class AbstractContainerScreenSlotMixin {
    @Inject(method = "extractSlot", at = @At("HEAD"))
    private void rarityBehind(GuiGraphicsExtractor graphics, Slot slot, int mouseX, int mouseY, CallbackInfo ci) {
        ItemExtras.behind(graphics, Pickup.remaining((AbstractContainerScreen<?>) (Object) this, slot, slot.getItem()), slot.x, slot.y);
    }

    @Inject(method = "extractSlot", at = @At("RETURN"))
    private void cornerOver(GuiGraphicsExtractor graphics, Slot slot, int mouseX, int mouseY, CallbackInfo ci) {
        var screen = (AbstractContainerScreen<?>) (Object) this;
        ItemExtras.over(graphics, screen.getFont(), Pickup.remaining(screen, slot, slot.getItem()), slot.x, slot.y);
    }
}
