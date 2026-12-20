package dylan.islet.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dylan.islet.words.Words;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.blockentity.AbstractSignRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.util.FormattedCharSequence;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

//signs in the world. what you type on a sign stays as it is
@Mixin(AbstractSignRenderer.class)
public class SignTextMixin {
    @WrapOperation(method = "/lambda\\$submitSignText\\$\\d+/", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/Font;split(Lnet/minecraft/network/chat/FormattedText;I)Ljava/util/List;"))
    private List<FormattedCharSequence> islet$translate(Font font, FormattedText line, int width, Operation<List<FormattedCharSequence>> split) {
        if (line instanceof Component component) {
            Component done = Words.name(component);
            //a sign cuts off what doesnt fit
            if (font.width(done) <= width) line = done;
        }
        return split.call(font, line, width);
    }
}
