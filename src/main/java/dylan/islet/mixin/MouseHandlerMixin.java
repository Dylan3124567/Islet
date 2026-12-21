package dylan.islet.mixin;

import com.mojang.blaze3d.platform.InputConstants;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dylan.islet.ui.WindowEditor;
import dylan.islet.inventory.StorageScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MouseHandler.class)
public class MouseHandlerMixin {
    @Shadow
    @Final
    private Minecraft minecraft;
    @Shadow
    private double xpos;
    @Shadow
    private double ypos;

    @ModifyReturnValue(method = "getScaledXPos(Lcom/mojang/blaze3d/platform/Window;)D", at = @At("RETURN"))
    private double islet$x(double x) {
        return WindowEditor.transform(minecraft.gui.screen()).mouseX(x);
    }

    @ModifyReturnValue(method = "getScaledYPos(Lcom/mojang/blaze3d/platform/Window;)D", at = @At("RETURN"))
    private double islet$y(double y) {
        return WindowEditor.transform(minecraft.gui.screen()).mouseY(y);
    }

    @ModifyExpressionValue(method = "handleAccumulatedMovement", at = {
        @At(value = "INVOKE", target = "Lnet/minecraft/client/MouseHandler;getScaledXPos(Lcom/mojang/blaze3d/platform/Window;D)D"),
        @At(value = "INVOKE", target = "Lnet/minecraft/client/MouseHandler;getScaledYPos(Lcom/mojang/blaze3d/platform/Window;D)D")})
    private double islet$drag(double delta) {
        return delta / WindowEditor.transform(minecraft.gui.screen()).scale();
    }

    //the mouse stays where it was when you go from one storage page to the next
    @Inject(method = "releaseMouse", at = @At("TAIL"))
    private void stay(CallbackInfo info) {
        double[] at = StorageScreen.cursor();
        if (at == null) return;
        xpos = at[0];
        ypos = at[1];
        InputConstants.releaseMouse(minecraft.getWindow(), xpos, ypos);
    }
}
