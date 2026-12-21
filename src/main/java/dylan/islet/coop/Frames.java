package dylan.islet.coop;

import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Arrays;
import javax.imageio.ImageIO;
import javax.imageio.stream.MemoryCacheImageInputStream;
import net.minecraft.util.ARGB;
import org.w3c.dom.Element;

//Pixels in NativeImage order. The original GIF stays untouched for sending and saving.
record Frames(int width, int height, int[][] pixels, int[] ends) {
    static boolean gif(byte[] data) {
        return data.length >= 13 && data[0] == 'G' && data[1] == 'I' && data[2] == 'F';
    }

    static int dimension(byte[] data, int at) {
        return (data[at] & 255) | (data[at + 1] & 255) << 8;
    }

    static Frames still(BufferedImage image) {
        return new Frames(image.getWidth(), image.getHeight(), new int[][] {pixels(image)}, new int[] {1});
    }

    private static int[] pixels(BufferedImage image) {
        int[] colors = image.getRGB(0, 0, image.getWidth(), image.getHeight(), null, 0, image.getWidth());
        Arrays.setAll(colors, i -> ARGB.toABGR(colors[i]));
        return colors;
    }

    int frame(long millis) {
        int time = Math.floorMod(millis, ends[ends.length - 1]);
        int i = 0;
        while (time >= ends[i]) i++;
        return i;
    }

    static Frames decode(byte[] data, int widest) throws IOException {
        if (!gif(data) || data[3] != '8' || data[4] != '7' && data[4] != '9' || data[5] != 'a' || data[data.length - 1] != 0x3b)
            throw new IOException("Invalid GIF");
        int width = dimension(data, 6), height = dimension(data, 8);
        if (width == 0 || height == 0) throw new IOException("Empty GIF");
        if (data.length > Pictures.HEAVIEST || Math.max(width, height) > Pictures.WIDEST) throw new TooLarge();
        var reader = ImageIO.getImageReadersByFormatName("gif").next();
        try (var input = new MemoryCacheImageInputStream(new ByteArrayInputStream(data))) {
            reader.setInput(input, false, true); //skip comments and other non-rendering extensions
            int count = reader.getNumImages(true);
            if (count < 1) throw new IOException("Missing GIF frames");
            long work = (long) width * height * count;
            if (count > 300 || work > 96_000_000) throw new TooLarge();
            //Keep at most 8 MB per thumbnail or 48 MB for the enlarged animation.
            int budget = widest == Pictures.WIDEST ? 12_000_000 : 2_000_000;
            double scale = Math.min(Math.min(1, (double) widest / Math.max(width, height)), Math.sqrt((double) budget / work));
            int w = Math.max(1, (int) (scale * width)), h = Math.max(1, (int) (scale * height));
            var canvas = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
            var g = canvas.createGraphics();
            try {
                int[][] frames = new int[count][];
                int[] ends = new int[count];
                int elapsed = 0;
                for (int i = 0; i < count; i++) {
                    var meta = reader.getImageMetadata(i);
                    var root = (Element) meta.getAsTree(meta.getNativeMetadataFormatName());
                    var rect = (Element) root.getElementsByTagName("ImageDescriptor").item(0);
                    var control = (Element) root.getElementsByTagName("GraphicControlExtension").item(0);
                    int x = number(rect, "imageLeftPosition"), y = number(rect, "imageTopPosition");
                    int fw = number(rect, "imageWidth"), fh = number(rect, "imageHeight");
                    if (fw < 1 || fh < 1 || x + fw > width || y + fh > height) throw new IOException("Invalid GIF frame");
                    int delay = number(control, "delayTime");
                    ends[i] = elapsed += delay == 0 ? 100 : delay * 10;
                    String disposal = control.getAttribute("disposalMethod");
                    boolean transparent = Boolean.parseBoolean(control.getAttribute("transparentColorFlag"));
                    g.setBackground(transparent ? new Color(0, true) : background(data));
                    if (i == 0) g.clearRect(0, 0, width, height);
                    int[] before = disposal.equals("restoreToPrevious") ? canvas.getRGB(x, y, fw, fh, null, 0, fw) : null;
                    g.drawImage(reader.read(i), x, y, null);
                    frames[i] = pixels(w == width && h == height ? canvas : Pictures.draw(canvas, w, h, BufferedImage.TYPE_INT_ARGB));
                    if (before != null) canvas.setRGB(x, y, fw, fh, before, 0, fw);
                    else if (disposal.equals("restoreToBackgroundColor")) g.clearRect(x, y, fw, fh);
                }
                return new Frames(w, h, frames, ends);
            } finally {
                g.dispose();
            }
        } finally {
            reader.dispose();
        }
    }

    private static int number(Element node, String attribute) {
        return Integer.parseInt(node.getAttribute(attribute));
    }

    private static Color background(byte[] data) {
        int index = data[11] & 255, offset = 13 + 3 * index;
        if ((data[10] & 128) == 0 || index >= 2 << (data[10] & 7) || offset + 2 >= data.length) return new Color(0, true);
        return new Color(data[offset] & 255, data[offset + 1] & 255, data[offset + 2] & 255);
    }

    static class TooLarge extends IOException {
    }
}
