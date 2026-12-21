package dylan.islet.coop;

import static org.junit.jupiter.api.Assertions.*;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Arrays;
import java.util.HexFormat;
import org.junit.jupiter.api.Test;

class FramesTest {
    //Transparent, red, green and blue palette. Each frame updates one pixel of a 3x1 canvas.
    private static byte[] gif(int count) {
        var out = new ByteArrayOutputStream();
        out.writeBytes(HexFormat.of().parseHex("47494638396103000100810000000000ff000000ff000000ff"));
        for (int i = 0; i < count; i++) {
            int x = switch (i) { case 1 -> 1; case 2, 4 -> 2; default -> 0; };
            int disposal = switch (i) { case 1 -> 3; case 2 -> 2; default -> 1; };
            out.writeBytes(new byte[] {0x21, (byte) 0xf9, 4, (byte) (disposal << 2 | 1), (byte) (i * 5), 0, 0, 0});
            out.writeBytes(new byte[] {0x2c, (byte) x, 0, 0, 0, 1, 0, 1, 0, 0, 2, 2, (byte) (0x44 | (i + 1 & 3) << 3), 1, 0});
        }
        out.write(0x3b);
        return out.toByteArray();
    }

    @Test
    void compositeAndSend() throws IOException {
        byte[] bytes = gif(5);
        var attachment = Pictures.prepare(bytes);
        var frames = attachment.preview();
        int red = 0xff0000ff, green = 0xff00ff00, blue = 0xffff0000; //ABGR
        assertEquals(3, attachment.width());
        assertEquals(1, attachment.height());
        assertArrayEquals(new int[] {red, 0, 0}, frames.pixels()[0]);
        assertArrayEquals(new int[] {red, green, 0}, frames.pixels()[1]);
        assertArrayEquals(new int[] {red, 0, blue}, frames.pixels()[2]);
        assertArrayEquals(new int[] {red, 0, 0}, frames.pixels()[3]);
        assertArrayEquals(new int[] {red, 0, red}, frames.pixels()[4]);
        assertArrayEquals(new int[] {100, 150, 250, 400, 600}, frames.ends());
        assertEquals(0, frames.frame(99));
        assertEquals(1, frames.frame(100));
        assertEquals(4, frames.frame(599));
        assertEquals(0, frames.frame(600));
        Room room = Room.make();
        assertArrayEquals(bytes, room.open(room.seal(attachment.data())));
        var png = Pictures.pack(new BufferedImage(4, 5, BufferedImage.TYPE_INT_ARGB));
        assertEquals(1, Pictures.prepare(png).preview().pixels().length);
    }

    @Test
    void rejectInvalidAndOversized() {
        byte[] bytes = gif(2);
        assertThrows(IOException.class, () -> Pictures.prepare(Arrays.copyOf(bytes, bytes.length - 1)));
        assertThrows(Frames.TooLarge.class, () -> Pictures.prepare(gif(301)));
        bytes[6] = 1;
        assertThrows(IOException.class, () -> Pictures.prepare(bytes)); //second tile outside canvas
        bytes[7] = 100;
        assertThrows(Frames.TooLarge.class, () -> Pictures.prepare(bytes));
        byte[] large = Arrays.copyOf(gif(2), Pictures.HEAVIEST + 1);
        large[large.length - 1] = 0x3b;
        assertThrows(Frames.TooLarge.class, () -> Pictures.prepare(large));
    }
}
