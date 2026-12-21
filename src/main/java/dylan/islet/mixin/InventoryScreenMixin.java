package dylan.islet.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import dylan.islet.inventory.Frame;
import dylan.islet.inventory.InventoryLook;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.ImageButton;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(InventoryScreen.class)
public abstract class InventoryScreenMixin {
    //this is the vanilla picture, ours goes in its place when the look is on
    @WrapOperation(method = "extractBackground", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blit(Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIFFIIII)V"))
    private void look(GuiGraphicsExtractor g, RenderPipeline pipeline, Identifier texture, int x, int y, float u, float v, int w, int h, int tw, int th, Operation<Void> original) {
        InventoryScreen screen = (InventoryScreen) (Object) this;
        if (InventoryLook.active(screen.getMenu())) InventoryLook.background(screen, g);
        else original.call(g, pipeline, texture, x, y, u, v, w, h, tw, th);
    }

    //the player goes where the look has its picture of them
    @WrapOperation(method = "extractBackground", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/inventory/InventoryScreen;extractEntityInInventoryFollowsMouse(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IIIIIFFFLnet/minecraft/world/entity/LivingEntity;)V"))
    private void model(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1, int size, float offsetY, float mouseX, float mouseY, LivingEntity entity, Operation<Void> original) {
        InventoryScreen screen = (InventoryScreen) (Object) this;
        if (InventoryLook.active(screen.getMenu())) Frame.model(g, screen.leftPos, screen.topPos, mouseX, mouseY, entity);
        else original.call(g, x0, y0, x1, y1, size, offsetY, mouseX, mouseY, entity);
    }

    //the recipe book only works on the grid we hide
    @Inject(method = "init", at = @At("TAIL"))
    private void book(CallbackInfo ci) {
        InventoryScreen screen = (InventoryScreen) (Object) this;
        InventoryLook.place(screen, true);
        if (!InventoryLook.active(screen.getMenu())) return;
        for (var child : screen.children()) {
            if (child instanceof ImageButton button) {
                button.visible = false;
                button.active = false;
            }
        }
    }
}
