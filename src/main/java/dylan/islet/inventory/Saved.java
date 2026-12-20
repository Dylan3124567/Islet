package dylan.islet.inventory;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import dylan.islet.Islet;
import dylan.islet.Settings;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.core.HolderLookup;
import net.minecraft.resources.RegistryOps;
import net.minecraft.world.item.ItemStack;

//everything we remember about one profile, saved next to the settings
public class Saved {
    private static final Path FOLDER = FabricLoader.getInstance().getConfigDir().resolve("islet").resolve("profiles");
    private static final int SAVE_EVERY = 200; //ticks
    private static Saved current = new Saved("");

    public final String id;
    public final ItemStack[] equipment = new ItemStack[4];
    public boolean equipmentKnown;
    public ItemStack pet = ItemStack.EMPTY;
    public List<Page> layout = new ArrayList<>();
    public final Map<String, List<ItemStack>> pages = new LinkedHashMap<>();
    public final Map<String, Map<String, Long>> sacks = new LinkedHashMap<>();
    public final Set<String> lockedIds = new HashSet<>();
    public final Set<Integer> lockedSlots = new HashSet<>();
    public int scroll;
    private boolean dirty;
    private HolderLookup.Provider from; //items only fit the server they came from

    public Saved(String id) {
        this.id = id;
        Arrays.fill(equipment, ItemStack.EMPTY);
    }

    public static void setup() {
        Profile.onChange(id -> {
            current.save();
            current = load(id);
        });
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (mc.player != null && mc.player.tickCount % SAVE_EVERY == 0) current().save();
        });
        ClientPlayConnectionEvents.DISCONNECT.register((listener, mc) -> current.save());
        ClientLifecycleEvents.CLIENT_STOPPING.register(mc -> current.save());
    }

    public static Saved current() {
        HolderLookup.Provider now = registries();
        if (now != null && current.from != now) current = current.from == null ? current.on(now) : current.moved(now);
        return current;
    }

    private Saved on(HolderLookup.Provider registries) {
        from = registries;
        return this;
    }

    //every server has its own enchantments, an item with one from the last server cant be saved on this one
    public Saved moved(HolderLookup.Provider registries) {
        Saved saved = new Saved(id).on(registries);
        saved.fromJson(toJson(from.createSerializationContext(JsonOps.INSTANCE)), registries.createSerializationContext(JsonOps.INSTANCE));
        saved.dirty = dirty;
        return saved;
    }

    public static void use(Saved saved) {
        current = saved;
    }

    public void touch() {
        dirty = true;
    }

    public static Path file(String id) {
        return FOLDER.resolve(id + ".json");
    }

    public void save() {
        if (!dirty || id.isEmpty() || from == null) return;
        dirty = false;
        Settings.write(file(id), toJson(from.createSerializationContext(JsonOps.INSTANCE)).toString());
    }

    public static Saved load(String id) {
        Saved saved = new Saved(id);
        HolderLookup.Provider registries = registries();
        if (id.isEmpty() || registries == null) return saved;
        saved.on(registries);
        Path path = file(id);
        saved.fromJson(Settings.read(path), registries.createSerializationContext(JsonOps.INSTANCE));
        return saved;
    }

    private static HolderLookup.Provider registries() {
        Minecraft mc = Minecraft.getInstance();
        return mc.level == null ? null : mc.level.registryAccess();
    }

    public JsonObject toJson(RegistryOps<JsonElement> ops) {
        JsonObject json = new JsonObject();
        json.add("equipment", stacks(ops, Arrays.asList(equipment)));
        json.addProperty("equipmentKnown", equipmentKnown);
        json.add("pet", stack(ops, pet));
        json.addProperty("scroll", scroll);

        JsonArray layoutJson = new JsonArray();
        for (Page page : layout) {
            JsonObject entry = new JsonObject();
            entry.addProperty("key", page.key());
            entry.addProperty("name", page.name());
            entry.addProperty("slots", page.slots());
            entry.addProperty("state", page.state());
            layoutJson.add(entry);
        }
        json.add("layout", layoutJson);

        JsonObject pagesJson = new JsonObject();
        pages.forEach((key, items) -> pagesJson.add(key, stacks(ops, items)));
        json.add("pages", pagesJson);

        JsonObject sacksJson = new JsonObject();
        sacks.forEach((name, items) -> {
            JsonObject sack = new JsonObject();
            items.forEach(sack::addProperty);
            sacksJson.add(name, sack);
        });
        json.add("sacks", sacksJson);

        JsonArray ids = new JsonArray();
        lockedIds.forEach(ids::add);
        JsonArray slots = new JsonArray();
        lockedSlots.forEach(slots::add);
        json.add("lockedIds", ids);
        json.add("lockedSlots", slots);
        return json;
    }

    //a broken part is skipped so one bad item never costs the rest
    public void fromJson(JsonObject json, RegistryOps<JsonElement> ops) {
        try {
            if (json.has("equipment")) {
                List<ItemStack> gear = readStacks(ops, json.getAsJsonArray("equipment"));
                for (int i = 0; i < 4 && i < gear.size(); i++) equipment[i] = gear.get(i);
            }
            equipmentKnown = json.has("equipmentKnown") && json.get("equipmentKnown").getAsBoolean();
            if (json.has("pet")) pet = readStack(ops, json.get("pet"));
            if (json.has("scroll")) scroll = json.get("scroll").getAsInt();

            if (json.has("layout")) {
                for (JsonElement element : json.getAsJsonArray("layout")) {
                    JsonObject entry = element.getAsJsonObject();
                    layout.add(new Page(entry.get("key").getAsString(), entry.get("name").getAsString(), entry.get("slots").getAsInt(), entry.get("state").getAsString()));
                }
            }
            if (json.has("pages")) {
                json.getAsJsonObject("pages").entrySet().forEach(entry -> pages.put(entry.getKey(), readStacks(ops, entry.getValue().getAsJsonArray())));
            }
            if (json.has("sacks")) {
                json.getAsJsonObject("sacks").entrySet().forEach(sack -> {
                    Map<String, Long> items = new LinkedHashMap<>();
                    sack.getValue().getAsJsonObject().entrySet().forEach(item -> items.put(item.getKey(), item.getValue().getAsLong()));
                    sacks.put(sack.getKey(), items);
                });
            }
            if (json.has("lockedIds")) json.getAsJsonArray("lockedIds").forEach(id -> lockedIds.add(id.getAsString()));
            if (json.has("lockedSlots")) json.getAsJsonArray("lockedSlots").forEach(slot -> lockedSlots.add(slot.getAsInt()));
        } catch (RuntimeException e) {
            Islet.LOG.warn("part of the saved data for " + id + " was unreadable, skipping it", e);
        }
    }

    private static JsonArray stacks(RegistryOps<JsonElement> ops, List<ItemStack> list) {
        JsonArray array = new JsonArray();
        for (ItemStack stack : list) array.add(stack(ops, stack));
        return array;
    }

    private static JsonElement stack(RegistryOps<JsonElement> ops, ItemStack stack) {
        return ItemStack.OPTIONAL_CODEC.encodeStart(ops, stack).resultOrPartial(message -> Islet.LOG.warn("couldnt save an item: " + message)).orElseGet(JsonObject::new);
    }

    private static List<ItemStack> readStacks(RegistryOps<JsonElement> ops, JsonArray array) {
        List<ItemStack> list = new ArrayList<>();
        for (JsonElement element : array) list.add(readStack(ops, element));
        return list;
    }

    private static ItemStack readStack(RegistryOps<JsonElement> ops, JsonElement element) {
        return ItemStack.OPTIONAL_CODEC.parse(ops, element).resultOrPartial(message -> Islet.LOG.warn("skipped a saved item: " + message)).orElse(ItemStack.EMPTY);
    }
}
