package dylan.islet.mixin;

import dylan.islet.words.Words;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

//the box that opens when you hover over a part of the chat
@Mixin(GuiGraphicsExtractor.class)
public class ChatHoverMixin {
    @ModifyArg(method = "componentHoverEffect", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/Font;split(Lnet/minecraft/network/chat/FormattedText;I)Ljava/util/List;"), index = 0)
    private FormattedText islet$translate(FormattedText text) {
        return text instanceof Component component ? Words.hover(component) : text;
    }
}
