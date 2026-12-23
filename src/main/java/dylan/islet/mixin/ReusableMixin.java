package dylan.islet.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import dylan.islet.SkyItem;
import dylan.islet.Skyblock;
import dylan.islet.hud.Pickups;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(BlockItem.class)
public class ReusableMixin {
    // Only skip the vanilla prediction. Slot updates, drops and server consumption still win.
    @WrapWithCondition(method = "place", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;consume(ILnet/minecraft/world/entity/LivingEntity;)V"))
    private boolean islet$consume(ItemStack stack, int amount, LivingEntity user) {
        return user == null || !user.level().isClientSide() || !Skyblock.on() || !Pickups.reusable(SkyItem.id(stack));
    }
}
