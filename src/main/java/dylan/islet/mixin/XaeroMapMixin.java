package dylan.islet.mixin;

import dylan.islet.world.IslandMaps;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "xaero.map.gui.GuiMap", remap = false)
public class XaeroMapMixin {
    @Shadow private double cameraX, cameraZ, scale;

    @Inject(method = "extractRenderState", at = @At("TAIL"), require = 0)
    private void islet$areas(GuiGraphicsExtractor graphics, int mx, int my, float delta, CallbackInfo ci) {
        IslandMaps.draw(graphics, cameraX, cameraZ, scale);
    }
}
