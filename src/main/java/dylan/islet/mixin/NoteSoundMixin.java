package dylan.islet.mixin;

import dylan.islet.world.NoteMusic;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPacketListener.class)
public class NoteSoundMixin {
    @Inject(method = "handleSoundEvent", at = @At(value = "INVOKE", target = "Lnet/minecraft/network/protocol/game/ClientboundSoundPacket;getX()D"), cancellable = true)
    private void islet$music(ClientboundSoundPacket packet, CallbackInfo ci) {
        if (NoteMusic.note(packet)) ci.cancel();
    }
}
