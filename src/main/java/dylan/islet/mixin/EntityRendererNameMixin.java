package dylan.islet.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dylan.islet.words.Words;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

//npcs, mobs and signs in the air. players keep their names
@Mixin(EntityRenderer.class)
public class EntityRendererNameMixin {
    @ModifyReturnValue(method = "getNameTag", at = @At("RETURN"))
    private Component islet$translate(Component name, Entity entity) {
        return entity instanceof Player ? name : Words.name(name);
    }
}
