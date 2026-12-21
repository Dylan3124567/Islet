package dylan.islet.coop;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ArchiveTest {
    @Test
    void rejoiningDoesNotRepeatHistoryAndLateGifsSurviveCacheRemoval(@TempDir Path root) throws IOException {
        Room room = Room.make();
        assertFalse(new CoopSettings().archive);
        assertNotEquals(room.topic(), room.archiveFolder());
        assertNotEquals(room.archiveFolder(), Room.make().archiveFolder());
        assertEquals(room.archiveFolder(), Room.read(room.shown()).archiveFolder());
        Path folder = root.resolve(room.archiveFolder());
        Path cache = root.resolve("picture");
        Line line = new Line(UUID.randomUUID(), "Robin", "pt_br", "Olá 😂");
        line.wide = line.high = 1;
        line.url = "private-relay-location";
        Archive.write(folder, line, cache);
        byte[] gif = java.util.Base64.getDecoder().decode("R0lGODlhAQABAIAAAAAAAP///ywAAAAAAQABAAACAUwAOw==");
        Files.write(cache, gif);
        Archive.write(root.resolve("other"), new Line(UUID.randomUUID(), "Jay", "en_us", "Other room"), cache);
        Archive.write(folder, line, cache);
        Files.delete(cache);
        assertArrayEquals(gif, Files.readAllBytes(folder.resolve(line.id + ".gif")));
        try (var files = Files.list(folder)) {
            var rows = Files.readAllLines(files.filter(path -> path.toString().endsWith(".txt")).findFirst().orElseThrow());
            assertEquals(1, rows.size());
            assertTrue(rows.getFirst().contains("<Robin> Olá 😂"));
            assertTrue(rows.getFirst().contains(line.id));
            assertFalse(rows.getFirst().contains(line.url));
            assertFalse(rows.getFirst().contains("Other room"));
        }
    }
}
