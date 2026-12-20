package dylan.islet.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dylan.islet.words.Prompt;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractSignEditScreen;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(AbstractSignEditScreen.class)
public class SignEditMixin {
    @Shadow
    @Final
    private String[] messages;

    //only drawn in another language, the server still gets its own lines back
    @WrapOperation(method = "extractSignText", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;text(Lnet/minecraft/client/gui/Font;Ljava/lang/String;IIIZ)V"))
    private void islet$translate(GuiGraphicsExtractor g, Font font, String line, int x, int y, int color, boolean shadow, Operation<Void> draw, @Local(name = "i") int row) {
        String shown = Prompt.line(font, messages, row);
        if (shown.equals(messages[row])) draw.call(g, font, line, x, y, color, shadow);
        else draw.call(g, font, shown, -font.width(shown) / 2, y, color, shadow);
    }
}
