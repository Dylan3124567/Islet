package dylan.islet.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dylan.islet.words.Prompt;
import com.mojang.blaze3d.platform.InputConstants;
import dylan.islet.menus.MenuScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.PreeditEvent;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractSignEditScreen;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(AbstractSignEditScreen.class)
public abstract class SignEditMixin extends Screen {
    protected SignEditMixin(Component title) { super(title); }

    @Shadow
    @Final
    private String[] messages;

    @Unique private MenuScreen islet$browser;

    @Inject(method = "init", at = @At("TAIL"))
    private void islet$bind(CallbackInfo ci) {
        if (islet$browser == null) islet$browser = MenuScreen.takeSearch(messages);
        if (islet$browser == null) return;
        clearWidgets();
        dylan.islet.ui.WindowEditor.auction = islet$browser;
        var box = islet$browser.searchBox();
        if (box.getValue().isEmpty() && !islet$browser.submitted()) box.setValue(messages[0]);
        setInitialFocus(addWidget(box));
    }

    @Inject(method = "removed", at = @At("HEAD"))
    private void islet$clear(CallbackInfo ci) {
        dylan.islet.ui.WindowEditor.auction = null;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float a) {
        if (islet$browser == null) super.extractBackground(g, mx, my, a);
        else islet$browser.extractBackground(g, -1, -1, a);
    }

    @Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true)
    private void islet$search(GuiGraphicsExtractor g, int mx, int my, float a, CallbackInfo ci) {
        if (islet$browser == null) return;
        islet$browser.extractRenderState(g, -1, -1, a);
        ci.cancel();
    }

    @Unique private void islet$accept() {
        messages[0] = islet$browser.searchBox().getValue();
        islet$browser.waitForResults();
    }

    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void islet$queued(CallbackInfo ci) {
        if (islet$browser == null || minecraft.player == null || !dylan.islet.Skyblock.on()) return;
        //A server prompt can be backed by a temporary sign outside normal editing distance.
        ci.cancel();
        if (islet$browser.submitted()) islet$accept();
    }

    @Inject(method = "keyPressed", at = @At("HEAD"), cancellable = true)
    private void islet$key(KeyEvent e, CallbackInfoReturnable<Boolean> ci) {
        if (islet$browser == null) return;
        if (e.key() == InputConstants.KEY_RETURN || e.key() == InputConstants.KEY_NUMPADENTER) islet$accept();
        else if (e.key() == InputConstants.KEY_ESCAPE) onClose();
        else islet$browser.searchBox().keyPressed(e);
        ci.setReturnValue(true);
    }

    @Inject(method = "charTyped", at = @At("HEAD"), cancellable = true)
    private void islet$type(CharacterEvent e, CallbackInfoReturnable<Boolean> ci) {
        if (islet$browser != null) ci.setReturnValue(islet$browser.searchBox().charTyped(e));
    }

    @Inject(method = "preeditUpdated", at = @At("HEAD"), cancellable = true)
    private void islet$preedit(PreeditEvent e, CallbackInfoReturnable<Boolean> ci) {
        if (islet$browser != null) ci.setReturnValue(islet$browser.searchBox().preeditUpdated(e));
    }

    //only drawn in another language, the server still gets its own lines back
    @WrapOperation(method = "extractSignText", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;text(Lnet/minecraft/client/gui/Font;Ljava/lang/String;IIIZ)V"))
    private void islet$translate(GuiGraphicsExtractor g, Font font, String line, int x, int y, int color, boolean shadow, Operation<Void> draw, @Local(name = "i") int row) {
        String shown = Prompt.line(font, messages, row);
        if (shown.equals(messages[row])) draw.call(g, font, line, x, y, color, shadow);
        else draw.call(g, font, shown, -font.width(shown) / 2, y, color, shadow);
    }
}
