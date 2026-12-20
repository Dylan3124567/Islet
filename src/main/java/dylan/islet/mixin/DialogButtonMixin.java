package dylan.islet.mixin;

import dylan.islet.words.Words;
import net.minecraft.client.gui.screens.dialog.DialogControlSet;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

//the buttons of a dialog
@Mixin(DialogControlSet.class)
public class DialogButtonMixin {
    @ModifyArg(method = "createDialogButton", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/components/Button;builder(Lnet/minecraft/network/chat/Component;Lnet/minecraft/client/gui/components/Button$OnPress;)Lnet/minecraft/client/gui/components/Button$Builder;"), index = 0)
    private static Component islet$translate(Component label) {
        return Words.line(label);
    }
}
