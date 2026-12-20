package dylan.islet.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dylan.islet.words.Words;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(AbstractContainerScreen.class)
public class ContainerTitleMixin {
    @ModifyExpressionValue(method = "extractLabels", at = @At(value = "FIELD", opcode = Opcodes.GETFIELD, target = "Lnet/minecraft/client/gui/screens/inventory/AbstractContainerScreen;title:Lnet/minecraft/network/chat/Component;"))
    private Component islet$translate(Component title) {
        return Words.line(title);
    }
}
