package dylan.islet.mixin;

import dylan.islet.words.Words;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

//the texts in the body of a dialog
@Mixin(targets = {"net.minecraft.client.gui.screens.dialog.body.DialogBodyHandlers$PlainMessageHandler", "net.minecraft.client.gui.screens.dialog.body.DialogBodyHandlers$ItemHandler"})
public class DialogBodyMixin {
    @ModifyArg(method = "createControls", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/components/FocusableTextWidget;builder(Lnet/minecraft/network/chat/Component;Lnet/minecraft/client/gui/Font;)Lnet/minecraft/client/gui/components/FocusableTextWidget$Builder;"), index = 0)
    private Component islet$translate(Component text) {
        return Words.line(text);
    }
}
