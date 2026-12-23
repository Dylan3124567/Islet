package dylan.islet.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.platform.InputConstants;
import dylan.islet.SkyItem;
import dylan.islet.Skyblock;
import dylan.islet.inventory.InventoryLook;
import dylan.islet.inventory.Craft;
import dylan.islet.inventory.Keys;
import dylan.islet.inventory.Locks;
import dylan.islet.inventory.Pickup;
import dylan.islet.inventory.StorageScreen;
import dylan.islet.inventory.Tabs;
import dylan.islet.inventory.Watch;
import dylan.islet.menus.Ghost;
import dylan.islet.menus.MenuScreen;
import dylan.islet.ui.ExtraAreas;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

//tabs, the inventory look, keys and slot locks all hang off the one base screen so every container screen gets them
@Mixin(AbstractContainerScreen.class)
public abstract class ContainerScreenMixin implements ExtraAreas {
    @Unique private int islet$consumedButton;

    private AbstractContainerScreen<?> self() {
        return (AbstractContainerScreen<?>) (Object) this;
    }

    //The vanilla sprite highlights just the item, even on a full-width button.
    @Inject(method = {"extractSlotHighlightBack", "extractSlotHighlightFront"}, at = @At("HEAD"), cancellable = true)
    private void islet$highlight(GuiGraphicsExtractor g, CallbackInfo ci) {
        if (self() instanceof MenuScreen screen && screen.customHighlight(screen.hoveredSlot)) ci.cancel();
    }

    private InventoryScreen inventory() {
        return self() instanceof InventoryScreen screen ? screen : null;
    }

    @Override
    public List<Rect2i> extraAreas() {
        return Tabs.areas(self());
    }

    @Inject(method = "extractContents", at = @At("HEAD"))
    private void place(GuiGraphicsExtractor g, int mouseX, int mouseY, float a, CallbackInfo ci) {
        if (inventory() != null) InventoryLook.place(inventory(), true);
    }

    @Inject(method = "extractContents", at = @At("TAIL"))
    private void tabs(GuiGraphicsExtractor g, int mouseX, int mouseY, float a, CallbackInfo ci) {
        Tabs.draw(self(), g, mouseX, mouseY);
        if (inventory() != null) InventoryLook.tooltip(inventory(), g, mouseX, mouseY);
    }

    @Inject(method = "extractSlots", at = @At("TAIL"))
    private void equipment(GuiGraphicsExtractor g, int mouseX, int mouseY, CallbackInfo ci) {
        if (inventory() != null) InventoryLook.slots(inventory(), g, mouseX, mouseY);
    }

    @Inject(method = "extractSlot", at = @At("TAIL"))
    private void lock(GuiGraphicsExtractor g, Slot slot, int mouseX, int mouseY, CallbackInfo ci) {
        if (Locks.on() && Locks.locked(slot)) Locks.draw(g, slot.x + 1, slot.y + 1);
    }

    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
    private void click(MouseButtonEvent event, boolean doubled, CallbackInfoReturnable<Boolean> cir) {
        if (Tabs.click(self(), event.x(), event.y(), event.button()) || inventory() != null && InventoryLook.click(inventory(), event)) {
            islet$consumedButton = event.button();
            cir.setReturnValue(true);
            return;
        }
        Pickup pick = Pickup.current(self());
        if (pick != null && (event.button() == InputConstants.MOUSE_BUTTON_LEFT || event.button() == InputConstants.MOUSE_BUTTON_RIGHT)) {
            //Outside clicks cancel a selection without ever dropping its stack into the world.
            if (event.x() < self().leftPos || event.y() < self().topPos || event.x() >= self().leftPos + self().imageWidth
                || event.y() >= self().topPos + self().imageHeight || !pick.send(self())) {
                Pickup.clear(self());
                islet$consumedButton = event.button();
                cir.setReturnValue(true);
            }
        }
    }

    @Inject(method = "slotClicked(Lnet/minecraft/world/inventory/Slot;ILnet/minecraft/client/input/MouseButtonEvent;Lnet/minecraft/world/inventory/ContainerInput;)V", at = @At("HEAD"), cancellable = true)
    private void select(Slot slot, int slotId, MouseButtonEvent event, ContainerInput input, CallbackInfo ci) {
        int button = event.button() == InputConstants.MOUSE_BUTTON_LEFT ? 0 : event.button() == InputConstants.MOUSE_BUTTON_RIGHT ? 1 : -1;
        if (Pickup.select(self(), slot, button, input)) ci.cancel();
    }

    @ModifyExpressionValue(method = {"extractCarriedItem", "extractTooltip"}, at = @At(value = "INVOKE", target = "Lnet/minecraft/world/inventory/AbstractContainerMenu;getCarried()Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack selection(ItemStack actual) {
        Pickup pick = Pickup.current(self());
        if (pick != null) return pick.carried();
        return self() instanceof StorageScreen storage ? storage.cursorPreview(actual) : actual;
    }

    @ModifyExpressionValue(method = "extractSlot", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/inventory/Slot;getItem()Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack remainder(ItemStack actual, GuiGraphicsExtractor g, Slot slot, int mouseX, int mouseY) {
        return Pickup.remaining(self(), slot, actual);
    }

    @Inject(method = "mouseReleased", at = @At("HEAD"), cancellable = true)
    private void release(MouseButtonEvent event, CallbackInfoReturnable<Boolean> cir) {
        //Vanilla treats releasing over a tab as dropping the cursor stack outside the window.
        if (Tabs.release(self(), event.x(), event.y()) || event.button() == islet$consumedButton) {
            islet$consumedButton = 0;
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "keyPressed", at = @At("HEAD"), cancellable = true)
    private void key(KeyEvent event, CallbackInfoReturnable<Boolean> cir) {
        if (Keys.screenKey(self(), event)) {
            if (inventory() != null) Craft.cancel();
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "slotClicked(Lnet/minecraft/world/inventory/Slot;IILnet/minecraft/world/inventory/ContainerInput;)V", at = @At("HEAD"), cancellable = true)
    private void protect(Slot slot, int slotId, int button, ContainerInput input, CallbackInfo ci) {
        if (!Locks.on()) return;
        var carried = self().getMenu().getCarried();
        boolean thrown = slot != null && input == ContainerInput.THROW && Locks.locked(slot);
        boolean dropped = slot == null && slotId == -999 && input != ContainerInput.QUICK_CRAFT && !carried.isEmpty() && Locks.locked(carried, -1);
        if (thrown || dropped) ci.cancel();
    }

    //the skyblock menu item in the last slot is a button, it isnt picked up
    @WrapMethod(method = "slotClicked(Lnet/minecraft/world/inventory/Slot;IILnet/minecraft/world/inventory/ContainerInput;)V")
    private void quiet(Slot slot, int slotId, int button, ContainerInput input, Operation<Void> original) {
        Runnable send = () -> original.call(slot, slotId, button, input);
        if (slot != null && Skyblock.on() && SkyItem.id(slot.getItem()).equals("SKYBLOCK_MENU")) new Ghost(self().getMenu()).click(true, input, button, send);
        else send.run();
    }

    @Inject(method = "tick", at = @At("TAIL"))
    private void watch(CallbackInfo ci) {
        Watch.tick(self());
    }

    @Inject(method = "removed", at = @At("HEAD"))
    private void restore(CallbackInfo ci) {
        if (inventory() != null) Craft.cancel();
        Pickup.clear(self());
        Tabs.leave();
        if (inventory() != null) InventoryLook.place(inventory(), false);
    }
}
