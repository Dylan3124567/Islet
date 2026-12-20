package dylan.islet.mixin;

import dylan.islet.textures.Swing;
import dylan.islet.textures.Textures;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(HumanoidMobRenderer.class)
public class HumanoidMobRendererMixin {
    //some helmets are a block or a skull on hypixel, the ones we drew are worn like armor
    @Inject(method = "extractHumanoidRenderState", at = @At("TAIL"))
    private static void helmet(LivingEntity entity, HumanoidRenderState state, float partialTicks, ItemModelResolver resolver, CallbackInfo ci) {
        ItemStack head = entity.getItemBySlot(EquipmentSlot.HEAD);
        if (!head.isEmpty()) state.setData(Swing.KEY, Swing.of(entity, partialTicks == 1)); //only the inventory asks for a whole tick
        if (!state.headEquipment.isEmpty() || state.isBaby || !Textures.hasWorn(head)) return;
        state.headEquipment = head.copy();
        state.wornHeadType = null;
        state.headItem.clear();
    }
}
