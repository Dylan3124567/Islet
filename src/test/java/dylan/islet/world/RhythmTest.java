package dylan.islet.world;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RhythmTest {
    @Test void jitterChordsAndRests() {
        var clock = new NoteMusic.Rhythm();
        int start = clock.frame(0), previous = start;
        for (long ms : new long[]{113, 195, 308, 392, 510, 598, 710}) {
            int frame = clock.frame(ms * 1_000_000L);
            assertEquals(2400, frame - previous, 75);
            assertEquals(frame, clock.frame((ms + 8) * 1_000_000L));
            previous = frame;
        }
        assertEquals(24000, clock.frame(1_000_000_000L) - start, 180);
    }
}
