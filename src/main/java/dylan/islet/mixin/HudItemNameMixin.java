package dylan.islet.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dylan.islet.words.Words;
import net.minecraft.client.gui.Hud;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Hud.class)
public class HudItemNameMixin {
    @ModifyExpressionValue(method = "extractSelectedItemName", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;getHoverName()Lnet/minecraft/network/chat/Component;"))
    private Component islet$translate(Component name) {
        return Words.line(name);
    }
}
