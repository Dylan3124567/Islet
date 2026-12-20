package dylan.islet.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dylan.islet.words.Words;
import net.minecraft.client.gui.Hud;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

//the action bar and the sidebar of the normal game, for when our own hud is switched off
@Mixin(Hud.class)
public class HudTextMixin {
    @ModifyExpressionValue(method = "extractOverlayMessage", at = @At(value = "FIELD", opcode = Opcodes.GETFIELD, target = "Lnet/minecraft/client/gui/Hud;overlayMessageString:Lnet/minecraft/network/chat/Component;"))
    private Component islet$actionBar(Component text) {
        return Words.line(text);
    }

    @ModifyExpressionValue(method = "displayScoreboardSidebar", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/scores/Objective;getDisplayName()Lnet/minecraft/network/chat/Component;"))
    private Component islet$sidebarTitle(Component title) {
        return Words.name(title);
    }

    //the lines are made in a lambda, so the width of the sidebar is worked out from the translated text
    @ModifyExpressionValue(method = "/lambda\\$displayScoreboardSidebar\\$\\d+/", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/scores/PlayerTeam;formatNameForTeam(Lnet/minecraft/world/scores/Team;Lnet/minecraft/network/chat/Component;)Lnet/minecraft/network/chat/MutableComponent;"))
    private MutableComponent islet$sidebarLine(MutableComponent line) {
        Component done = Words.name(line);
        return done instanceof MutableComponent mutable ? mutable : done.copy();
    }
}
