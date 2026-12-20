package dylan.islet.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import dylan.islet.textures.Textures;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ItemModelResolver.class)
public class ItemModelResolverMixin {
    //swaps the model for skyblock items hypixel hasnt drawn, the stack itself stays as it is
    @ModifyExpressionValue(
        method = {"shouldPlaySwapAnimation", "swapAnimationScale"},
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;get(Lnet/minecraft/core/component/DataComponentType;)Ljava/lang/Object;")
    )
    private Object model(Object model, @Local(argsOnly = true) ItemStack stack) {
        return model instanceof Identifier id ? Textures.model(stack, id) : model;
    }

    //a helmet thats really a block keeps the block on your head, an icon would float there flat
    @ModifyExpressionValue(
        method = "appendItemLayers",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;get(Lnet/minecraft/core/component/DataComponentType;)Ljava/lang/Object;")
    )
    private Object drawn(Object model, @Local(argsOnly = true) ItemStack stack, @Local(argsOnly = true) ItemDisplayContext context) {
        return context == ItemDisplayContext.HEAD ? model : model(model, stack);
    }
}
