package dylan.islet.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dylan.islet.words.Words;
import net.minecraft.client.gui.screens.inventory.BookViewScreen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

//the pages of a written book
@Mixin(BookViewScreen.class)
public class BookTextMixin {
    @ModifyExpressionValue(method = "visitText", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/inventory/BookViewScreen$BookAccess;getPage(I)Lnet/minecraft/network/chat/Component;"))
    private Component islet$translate(Component page) {
        return Words.name(page);
    }
}
