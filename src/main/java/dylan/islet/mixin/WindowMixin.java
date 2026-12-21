package dylan.islet.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dylan.islet.ui.WindowEditor;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(Screen.class)
public class WindowMixin {
    @WrapMethod(method = "extractRenderStateWithTooltipAndSubtitles")
    private void islet$place(GuiGraphicsExtractor g, int mx, int my, float a, Operation<Void> draw) {
        var t = WindowEditor.transform((Screen) (Object) this);
        if (t == WindowEditor.Transform.NONE) {
            draw.call(g, mx, my, a);
            return;
        }
        g.pose().pushMatrix();
        try {
            g.pose().translate(t.x(), t.y()).scale(t.scale());
            draw.call(g, mx, my, a);
        } finally {
            g.pose().popMatrix();
        }
    }

    @WrapMethod(method = "extractTransparentBackground")
    private void islet$backdrop(GuiGraphicsExtractor g, Operation<Void> draw) {
        g.pose().pushMatrix();
        try {
            g.pose().identity();
            draw.call(g);
        } finally {
            g.pose().popMatrix();
        }
    }
}
