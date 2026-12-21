package dylan.islet.inventory;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import dylan.islet.Settings;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.fabricmc.loader.api.FabricLoader;

//which quick buttons show and in what order, one choice for every profile
public class Order {
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("islet").resolve("buttons.json");
    private static List<String> ids;
    private static Set<String> hidden;

    private static void load() {
        if (ids != null) return;
        ids = new ArrayList<>();
        hidden = new HashSet<>();
        JsonObject json = Settings.read(FILE);
        Set<String> known = new HashSet<>();
        if (json.get("order") instanceof JsonArray order) {
            for (var id : order) {
                if (!(id instanceof JsonPrimitive value && value.isString())) continue;
                Entry entry = Commands.find(id.getAsString());
                if (entry != null && entry.button() && known.add(entry.id())) ids.add(entry.id());
            }
        }
        if (json.get("hidden") instanceof JsonArray off) {
            for (var id : off) if (id instanceof JsonPrimitive value && value.isString()) hidden.add(value.getAsString());
        }
        //Older layouts saved every default-off button in hidden. Respect edits made after the new default.
        if (!json.has("questsDefault")) hidden.remove("quests");
        for (Entry entry : Commands.buttons()) {
            if (!known.add(entry.id())) continue;
            ids.add(position(entry), entry.id());
            if (!entry.show()) hidden.add(entry.id());
        }
    }

    //a new button goes after the last one of its group
    private static int position(Entry entry) {
        int at = ids.size();
        for (int i = 0; i < ids.size(); i++) {
            if (entry.group().equals(Commands.find(ids.get(i)).group())) at = i + 1;
        }
        return at;
    }

    //every button in the players order, shown or not
    public static List<Entry> all() {
        load();
        return ids.stream().map(Commands::find).toList();
    }

    public static List<Entry> shown() {
        return all().stream().filter(entry -> !hidden(entry)).toList();
    }

    public static boolean hidden(Entry entry) {
        load();
        return hidden.contains(entry.id());
    }

    public static void toggle(Entry entry) {
        load();
        if (!hidden.remove(entry.id())) hidden.add(entry.id());
        save();
    }

    //puts the button where another one is now
    public static void move(Entry entry, Entry target) {
        load();
        int to = ids.indexOf(target.id());
        ids.remove(entry.id());
        ids.add(Math.min(to, ids.size()), entry.id());
        save();
    }

    private static void save() {
        JsonObject json = new JsonObject();
        JsonArray order = new JsonArray();
        ids.forEach(order::add);
        JsonArray off = new JsonArray();
        hidden.forEach(off::add);
        json.add("order", order);
        json.add("hidden", off);
        json.addProperty("questsDefault", true);
        Settings.write(FILE, json.toString());
    }

    //back to commands.json, for tests
    public static void reset() {
        ids = null;
    }
}
