package dylan.islet.coop;

import com.mojang.blaze3d.Blaze3D;
import dylan.islet.Islet;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.time.ZoneId;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

//Original messages and attachments only. The relay addresses and room code stay out of the archive.
final class Archive {
    static final ExecutorService IO = Executors.newSingleThreadExecutor(Thread.ofPlatform().daemon().name("islet chat archive").factory());
    private static final Set<String> ids = new HashSet<>();
    private static Path current;
    private static boolean warned;

    private static Path folder(Room room) {
        Path root = FabricLoader.getInstance().getGameDir().resolve("islet/chat");
        return room == null ? root : root.resolve(room.archiveFolder());
    }

    static void open() {
        try {
            Blaze3D.openPath(Files.createDirectories(folder(Coop.room())));
        } catch (IOException e) {
            failed(e);
        }
    }

    static void capture(Room room, Line line) {
        if (room == null || !Coop.settings.archive || !line.sent || IO.isShutdown()) return;
        IO.execute(() -> {
            try {
                write(folder(room), line, Pictures.file(line));
            } catch (IOException e) {
                failed(e);
            }
        });
    }

    //The relay replays recent messages on rejoining. Only index one day's IDs at a time.
    static void write(Path folder, Line line, Path picture) throws IOException {
        var time = Instant.ofEpochMilli(line.time).atZone(ZoneId.systemDefault());
        Path log = Files.createDirectories(folder).resolve(time.toLocalDate() + ".txt");
        if (!log.equals(current) || !Files.exists(log)) {
            current = null;
            ids.clear();
            if (Files.exists(log)) try (var rows = Files.lines(log)) {
                rows.filter(row -> row.length() >= 36).forEach(row -> ids.add(row.substring(row.length() - 36)));
            }
            current = log;
        }
        if (!ids.contains(line.id)) {
            String text = line.joined() ? "[joined]" : Line.clean(line.text) + (line.picture() ? " [image]" : "");
            Files.writeString(log, "[" + time.toLocalTime().withNano(0) + "] <" + line.name + "> " + text + "\t" + line.id + "\n",
                StandardOpenOption.CREATE, StandardOpenOption.APPEND);
            ids.add(line.id);
        }
        if (!line.picture() || !Files.isRegularFile(picture)) return;
        try (var in = Files.newInputStream(picture)) {
            byte[] header = in.readNBytes(13);
            if (header.length < 13) return;
            String ext = Frames.gif(header) ? ".gif" : header[0] == (byte) 0xFF ? ".jpg" : ".png";
            Path target = folder.resolve(line.id + ext);
            if (!Files.exists(target)) Files.copy(picture, target);
        }
    }

    private static void failed(IOException e) {
        Islet.LOG.warn("Could not save co-op chat archive", e);
        Minecraft mc = Minecraft.getInstance();
        mc.execute(() -> {
            if (!warned) mc.gui.hud.getChat().addServerSystemMessage(Component.translatable("islet.coop.archiveFailed"));
            warned = true;
        });
    }
}
