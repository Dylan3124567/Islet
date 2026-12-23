package dylan.islet.mixin;

import dylan.islet.world.NoteMusic;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(ClientboundSoundPacket.class)
public class NoteArrivalMixin implements NoteMusic.Arrival {
    // Capture packet decode time before a slow frame can bunch several beats together.
    @Unique private final long islet$received = System.nanoTime();
    @Override public long islet$arrival() { return islet$received; }
}
