package dylan.islet.mixin;

import dylan.islet.words.Words;
import net.minecraft.client.renderer.entity.DisplayRenderer;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(DisplayRenderer.TextDisplayRenderer.class)
public class TextDisplayMixin {
    @ModifyVariable(method = "splitLines", at = @At("HEAD"), argsOnly = true)
    private Component islet$translate(Component text) {
        return Words.name(text);
    }
}
