package dylan.islet.words;

import dylan.islet.Islet;
import dylan.islet.Runs;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.HashSet;
import java.util.Set;
import net.fabricmc.loader.api.FabricLoader;

//keeps a list of the english there are no words for yet, in islet/missing_words.txt. it never leaves your pc
public class Missing {
    private static final Path FILE = FabricLoader.getInstance().getGameDir().resolve("islet/missing_words.txt");
    private static final int SAVE = 600; //ticks
    private static final int MAX = 20000;
    private static final Set<String> SEEN = new HashSet<>();
    private static final StringBuilder unsaved = new StringBuilder();
    private static int age;

    static void add(Runs text) {
        Split.Piece core = Split.core(text);
        if (core == null) return;
        String key = Key.of(core.runs()).text();
        if (key.chars().filter(Character::isLetter).count() < 3 || SEEN.size() > MAX || !SEEN.add(key)) return;
        unsaved.append(key).append('\n');
    }

    static void tick() {
        if (++age < SAVE) return;
        age = 0;
        if (unsaved.isEmpty()) return;
        try {
            Files.createDirectories(FILE.getParent());
            Files.writeString(FILE, unsaved, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
            unsaved.setLength(0);
        } catch (IOException e) {
            Islet.LOG.warn("couldnt save the missing words", e);
        }
    }
}
