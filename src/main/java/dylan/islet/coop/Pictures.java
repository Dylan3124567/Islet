package dylan.islet.coop;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.FilterMode;
import dylan.islet.Islet;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.util.Util;
import org.lwjgl.sdl.SDLClipboard;
import org.lwjgl.sdl.SDLDialog;
import org.lwjgl.sdl.SDLStdinc;
import org.lwjgl.sdl.SDL_DialogFileCallback;
import org.lwjgl.sdl.SDL_DialogFileFilter;
import org.lwjgl.system.MemoryUtil;

//pictures in the co-op chat. makes them small enough to send, keeps them on the disk and puts them on the screen
public class Pictures {
    public static final int WIDEST = 1600;
    private static final Path FOLDER = FabricLoader.getInstance().getConfigDir().resolve("islet").resolve("coop");
    private static final int SMALL = 300_000; //bytes, up to here it stays a png
    private static final int HEAVIEST = 1_800_000; //the relay takes 2 mb
    private static final long HUGE = 60_000_000; //pixels
    private static final int THUMB = 640;
    private static final long REST = 30_000; //ms until it tries to get one again
    private static final List<String> KINDS = List.of("png", "jpg", "jpeg", "gif", "bmp");

    private record Shown(DynamicTexture texture, int width, int height) {
    }

    private static final Map<String, Shown> shown = new HashMap<>();
    private static final Set<String> loading = new HashSet<>();
    private static final Map<String, Long> tried = new HashMap<>();

    public static Path file(Line line) {
        return FOLDER.resolve(line.id);
    }

    //null when it isnt a picture. looks at the size first, a small file can be a giant picture
    public static BufferedImage read(byte[] data) {
        try (var in = ImageIO.createImageInputStream(new ByteArrayInputStream(data))) {
            var readers = ImageIO.getImageReaders(in);
            if (!readers.hasNext()) return null;
            ImageReader reader = readers.next();
            try {
                reader.setInput(in);
                return (long) reader.getWidth(0) * reader.getHeight(0) > HUGE ? null : reader.read(0);
            } finally {
                reader.dispose();
            }
        } catch (IOException | RuntimeException e) {
            return null;
        }
    }

    //halves it first, going down in one big step looks grainy
    public static BufferedImage fit(BufferedImage image, int widest) {
        double scale = Math.min(1, (double) widest / Math.max(image.getWidth(), image.getHeight()));
        int width = Math.max(1, (int) Math.round(image.getWidth() * scale));
        int height = Math.max(1, (int) Math.round(image.getHeight() * scale));
        while (image.getWidth() / 2 >= width && image.getHeight() / 2 >= height && image.getWidth() > 1) image = draw(image, image.getWidth() / 2, image.getHeight() / 2, BufferedImage.TYPE_INT_ARGB);
        return image.getWidth() == width && image.getHeight() == height ? image : draw(image, width, height, BufferedImage.TYPE_INT_ARGB);
    }

    private static BufferedImage draw(BufferedImage image, int width, int height, int type) {
        BufferedImage out = new BufferedImage(width, height, type);
        Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        if (type == BufferedImage.TYPE_INT_RGB) {
            g.setColor(new Color(0x1A0E30)); //jpg cant be see-through
            g.fillRect(0, 0, width, height);
        }
        g.drawImage(image, 0, 0, width, height, null);
        g.dispose();
        return out;
    }

    public static byte[] pack(BufferedImage image) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(image, "png", out);
        if (out.size() <= SMALL) return out.toByteArray();
        for (float quality = 0.9f; ; quality -= 0.2f) {
            byte[] jpg = jpg(image, quality);
            if (jpg.length <= HEAVIEST || quality < 0.3f) return jpg;
        }
    }

    private static byte[] jpg(BufferedImage image, float quality) throws IOException {
        ImageWriter writer = ImageIO.getImageWritersByFormatName("jpg").next();
        ImageWriteParam param = writer.getDefaultWriteParam();
        param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
        param.setCompressionQuality(quality);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (var stream = ImageIO.createImageOutputStream(out)) {
            writer.setOutput(stream);
            writer.write(null, new IIOImage(draw(image, image.getWidth(), image.getHeight(), BufferedImage.TYPE_INT_RGB), null, null), param);
        } finally {
            writer.dispose();
        }
        return out.toByteArray();
    }

    public static void keep(Line line, byte[] data) throws IOException {
        Files.createDirectories(FOLDER);
        Path part = FOLDER.resolve(line.id + ".part");
        Files.write(part, data);
        Files.move(part, file(line), StandardCopyOption.REPLACE_EXISTING);
    }

    public static void forget(Line line) {
        if (line.picture()) Util.ioPool().execute(() -> {
            try {
                Files.deleteIfExists(file(line));
            } catch (IOException e) {
                Islet.LOG.warn("couldnt delete an old chat picture", e);
            }
        });
    }

    //gets it from the relay, it only waits there for 3 hours
    public static void fetch(Line line, Room room) {
        if (line.gone || line.url.isEmpty() || Files.exists(file(line)) || !loading.add(line.id)) return;
        tried.put(line.id, System.currentTimeMillis());
        Util.ioPool().execute(() -> {
            boolean gone = false;
            try {
                var answer = Relay.HTTP.send(HttpRequest.newBuilder(URI.create(line.url)).timeout(Duration.ofSeconds(60)).build(), HttpResponse.BodyHandlers.ofInputStream());
                try (InputStream in = answer.body()) {
                    gone = answer.statusCode() == 404 || answer.statusCode() == 410;
                    byte[] plain = answer.statusCode() == 200 ? room.open(in.readNBytes(HEAVIEST * 2)) : null;
                    if (plain != null) keep(line, plain);
                    else if (answer.statusCode() == 200) gone = true; //somebody elses, or broken
                }
            } catch (IOException | RuntimeException e) {
                Islet.LOG.warn("couldnt get a chat picture", e);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            boolean lost = gone;
            Minecraft.getInstance().execute(() -> {
                line.gone |= lost;
                loading.remove(line.id);
            });
        });
    }

    //false while it isnt there yet. fills the whole box
    public static boolean draw(GuiGraphicsExtractor g, Path file, int widest, int x, int y, int width, int height) {
        Shown found = load(file, widest);
        if (found == null) return false;
        g.blit(found.texture().getTextureView(), RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR), x, y, x + width, y + height, 0, 1, 0, 1);
        return true;
    }

    public static boolean thumb(GuiGraphicsExtractor g, Line line, int x, int y, int width, int height) {
        if (draw(g, file(line), THUMB, x, y, width, height)) return true;
        if (!line.gone && System.currentTimeMillis() - tried.getOrDefault(line.id, 0L) > REST && Coop.room() != null) fetch(line, Coop.room());
        return false;
    }

    private static Shown load(Path file, int widest) {
        String key = widest + " " + file;
        Shown found = shown.get(key);
        if (found != null || loading.contains(key) || !Files.exists(file)) return found;
        loading.add(key);
        Util.ioPool().execute(() -> {
            NativeImage image = null;
            try {
                BufferedImage read = read(Files.readAllBytes(file));
                if (read != null) image = pixels(fit(read, widest));
            } catch (IOException e) {
                Islet.LOG.warn("couldnt read a chat picture", e);
            }
            NativeImage ready = image;
            Minecraft.getInstance().execute(() -> {
                if (ready == null) return; //stays in loading, so it isnt read again every frame
                loading.remove(key);
                show(key, ready);
            });
        });
        return null;
    }

    private static void show(String key, NativeImage image) {
        Shown old = shown.put(key, new Shown(new DynamicTexture(() -> "islet chat picture", image), image.getWidth(), image.getHeight()));
        if (old != null) old.texture().close();
    }

    static NativeImage pixels(BufferedImage image) {
        NativeImage out = new NativeImage(image.getWidth(), image.getHeight(), false);
        for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) out.setPixel(x, y, image.getRGB(x, y));
        }
        return out;
    }

    public static BufferedImage image(NativeImage image) {
        BufferedImage out = new BufferedImage(image.getWidth(), image.getHeight(), BufferedImage.TYPE_INT_ARGB);
        out.setRGB(0, 0, image.getWidth(), image.getHeight(), image.getPixels(), 0, image.getWidth());
        return out;
    }

    //the screen closed, the graphics card doesnt need them any more
    public static void clear() {
        shown.values().forEach(found -> found.texture().close());
        shown.clear();
        loading.removeIf(key -> key.contains(" "));
    }

    public static List<Path> newest(int count) {
        Path folder = Minecraft.getInstance().gameDirectory.toPath().resolve("screenshots");
        if (!Files.isDirectory(folder)) return List.of();
        try (var files = Files.list(folder)) {
            return files.filter(Pictures::picture).sorted(Comparator.comparingLong((Path file) -> file.toFile().lastModified()).reversed()).limit(count).toList();
        } catch (IOException e) {
            Islet.LOG.warn("couldnt look through the screenshots", e);
            return List.of();
        }
    }

    public static boolean picture(Path file) {
        String name = file.getFileName().toString().toLowerCase();
        return KINDS.contains(name.substring(name.lastIndexOf('.') + 1));
    }

    //then gets null when it isnt a picture
    public static void open(Path file, Consumer<BufferedImage> then) {
        Util.ioPool().execute(() -> {
            BufferedImage image = null;
            try {
                image = read(Files.readAllBytes(file));
            } catch (IOException e) {
                Islet.LOG.warn("couldnt read " + file.getFileName(), e);
            }
            BufferedImage found = image;
            Minecraft.getInstance().execute(() -> then.accept(found));
        });
    }

    //what was copied with win shift s or in a browser, null when thats text
    public static BufferedImage pasted() {
        if (SDLClipboard.SDL_HasClipboardText()) return null;
        for (String kind : new String[] {"image/png", "image/bmp", "image/jpeg"}) {
            if (!SDLClipboard.SDL_HasClipboardData(kind)) continue;
            ByteBuffer data = SDLClipboard.SDL_GetClipboardData(kind);
            if (data == null) continue;
            byte[] copy = new byte[data.remaining()];
            data.get(copy);
            SDLStdinc.SDL_free(data.rewind());
            BufferedImage image = read(copy);
            if (image != null) return image;
        }
        return null;
    }

    //the normal window of the system for opening a file
    public static void choose(Consumer<Path> then) {
        SDL_DialogFileFilter.Buffer filter = SDL_DialogFileFilter.calloc(1);
        ByteBuffer name = MemoryUtil.memUTF8("PNG, JPG, GIF, BMP");
        ByteBuffer pattern = MemoryUtil.memUTF8(String.join(";", KINDS));
        filter.get(0).name(name).pattern(pattern);
        SDL_DialogFileCallback[] call = new SDL_DialogFileCallback[1];
        call[0] = SDL_DialogFileCallback.create((user, files, chosen) -> {
            long first = files == 0 ? 0 : MemoryUtil.memGetAddress(files);
            String path = first == 0 ? null : MemoryUtil.memUTF8(first);
            Minecraft.getInstance().execute(() -> {
                call[0].free();
                filter.free();
                MemoryUtil.memFree(name);
                MemoryUtil.memFree(pattern);
                if (path != null) then.accept(Path.of(path));
            });
        });
        SDLDialog.SDL_ShowOpenFileDialog(call[0], 0, Minecraft.getInstance().getWindow().handle(), filter, (CharSequence) null, false);
    }

    //next to the normal screenshots
    public static void save(Line line) {
        Util.ioPool().execute(() -> {
            try {
                byte[] data = Files.readAllBytes(file(line));
                Path folder = Minecraft.getInstance().gameDirectory.toPath().resolve("screenshots");
                Files.createDirectories(folder);
                String name = Util.getFilenameFormattedDateTime() + "_" + line.name + (data[0] == (byte) 0xFF ? ".jpg" : ".png");
                Files.write(folder.resolve(name), data);
            } catch (IOException e) {
                Islet.LOG.warn("couldnt save a chat picture", e);
            }
        });
    }

    //when you leave a chat its pictures go too
    public static void forget(List<Line> lines) {
        lines.forEach(Pictures::forget);
    }
}
