package dylan.islet;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.LinkedHashMap;
import java.util.Map;
import net.fabricmc.loader.api.FabricLoader;

//every part of the mod adds a plain object here. its public fields are the settings
public class Settings {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path PATH = FabricLoader.getInstance().getConfigDir().resolve("islet.json");
    private static final Map<String, Object> SECTIONS = new LinkedHashMap<>();
    private static JsonObject saved;

    public static <T> T add(String name, T defaults) {
        if (saved == null) saved = read(PATH);
        T section = defaults;
        if (saved.has(name)) {
            try {
                section = section(saved.getAsJsonObject(name), defaults);
            } catch (IllegalAccessException | RuntimeException e) {
                Islet.LOG.warn("couldnt read the " + name + " settings, using defaults", e);
                backup(PATH);
            }
        }
        SECTIONS.put(name, section);
        return section;
    }

    static <T> T section(JsonObject json, T defaults) throws IllegalAccessException {
        T loaded = (T) GSON.fromJson(json, defaults.getClass());
        for (var field : defaults.getClass().getFields()) {
            if (field.get(loaded) == null) field.set(loaded, field.get(defaults));
            Range range = field.getAnnotation(Range.class);
            if (range != null && field.getType() == int.class)
                field.setInt(loaded, Math.clamp(field.getInt(loaded), (int) range.min(), (int) range.max()));
        }
        return loaded;
    }

    public static Map<String, Object> sections() {
        return SECTIONS;
    }

    public static void save() {
        write(PATH, GSON.toJson(SECTIONS));
    }

    public static JsonObject read(Path path) {
        if (!Files.exists(path)) return new JsonObject();
        try {
            return JsonParser.parseString(Files.readString(path)).getAsJsonObject();
        } catch (IOException | RuntimeException e) {
            Islet.LOG.warn("couldnt read " + path.getFileName() + ", starting fresh", e);
            backup(path);
            return new JsonObject();
        }
    }

    //writes next to it and swaps, so a crash halfway never eats the old file
    public static boolean write(Path path, String text) {
        try {
            Files.createDirectories(path.getParent());
            Path temp = path.resolveSibling(path.getFileName() + ".tmp");
            Files.writeString(temp, text);
            Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING);
            return true;
        } catch (IOException e) {
            Islet.LOG.error("couldnt save " + path.getFileName(), e);
            return false;
        }
    }

    public static void backup(Path path) {
        try {
            Files.copy(path, path.resolveSibling(path.getFileName() + ".bak"), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            Islet.LOG.error("couldnt back up " + path.getFileName(), e);
        }
    }
}
