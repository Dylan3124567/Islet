package dylan.islet.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dylan.islet.textures.Textures;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.layers.EquipmentLayerRenderer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.resources.model.EquipmentClientInfo;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.EquipmentAsset;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(HumanoidArmorLayer.class)
public abstract class HumanoidArmorLayerMixin<S extends HumanoidRenderState, A extends HumanoidModel<S>> {
    @Shadow
    @Final
    private EquipmentLayerRenderer equipmentRenderer;

    @Shadow
    protected abstract A getArmorModel(S state, EquipmentSlot slot);

    @Inject(method = "renderArmorPiece", at = @At("HEAD"), cancellable = true)
    private void parts(PoseStack pose, SubmitNodeCollector out, ItemStack stack, EquipmentSlot slot, int light, S state, CallbackInfo ci) {
        if (stack.isEmpty() || state.isBaby) return;
        A model = getArmorModel(state, slot);
        if (Textures.parts(stack, model, state, pose, out, light)) {
            ci.cancel();
            return;
        }
        //a block on the head isnt armor for the game, see HumanoidMobRendererMixin
        ResourceKey<EquipmentAsset> ours = HumanoidArmorLayer.shouldRender(stack, slot) ? null : Textures.worn(stack, null);
        if (ours != null) equipmentRenderer.renderLayers(EquipmentClientInfo.LayerType.HUMANOID, ours, model, state, stack, pose, out, light, state.outlineColor);
    }
}
