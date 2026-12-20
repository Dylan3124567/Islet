package dylan.islet.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import dylan.islet.textures.Textures;
import net.minecraft.client.renderer.item.CuboidItemModelWrapper;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(CuboidItemModelWrapper.class)
public class CuboidItemModelWrapperMixin {
    //the menu item is a nether star and those always shine purple, that ruins the gear
    @ModifyExpressionValue(method = "update", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;hasFoil()Z"))
    private boolean foil(boolean foil, @Local(argsOnly = true) ItemStack stack) {
        return foil && !Textures.isGear(stack);
    }
}
