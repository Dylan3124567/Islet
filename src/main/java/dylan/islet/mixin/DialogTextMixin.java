package dylan.islet.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dylan.islet.words.Words;
import net.minecraft.client.gui.screens.dialog.DialogScreen;
import net.minecraft.network.chat.Component;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

//screens the server opens with a dialog, the title at the top
@Mixin(DialogScreen.class)
public class DialogTextMixin {
    @ModifyExpressionValue(method = "createTitleWithWarningButton", at = @At(value = "FIELD", opcode = Opcodes.GETFIELD, target = "Lnet/minecraft/client/gui/screens/dialog/DialogScreen;title:Lnet/minecraft/network/chat/Component;"))
    private Component islet$translate(Component title) {
        return Words.line(title);
    }
}
