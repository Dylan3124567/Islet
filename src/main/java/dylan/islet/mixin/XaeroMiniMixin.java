package dylan.islet.mixin;

import dylan.islet.Skyblock;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xaero.hud.minimap.info.BuiltInInfoDisplays;
import xaero.hud.minimap.info.InfoDisplay;
import xaero.hud.minimap.info.InfoDisplays;
import xaero.hud.minimap.info.widget.InfoDisplayCommonWidgetFactories;

@Pseudo
@Mixin(targets = "xaero.hud.minimap.info.InfoDisplays", remap = false)
public class XaeroMiniMixin {
    @Inject(method = "<init>", at = @At("RETURN"), require = 0)
    private void islet$registerArea(CallbackInfo ci) {
        var manager = ((InfoDisplays) (Object) this).getManager();
        InfoDisplay.Builder.<Boolean>begin().setId("islet_area").setName(Component.translatable("islet.world.area"))
            .setDefaultState(true).setCodec(BuiltInInfoDisplays.BIOME.getCodec())
            .setWidgetFactory(InfoDisplayCommonWidgetFactories.OFF_ON).setLegacyGetter(settings -> true)
            .setCompiler((display, out, session, width, pos) -> {
                if (Skyblock.on() && display.getEffectiveState() && !Skyblock.area().isEmpty())
                    out.addWords(dylan.islet.words.Words.text(Skyblock.area()));
            }).setDestination(manager::add).build();
    }
}
