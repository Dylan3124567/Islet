package dylan.islet.inventory;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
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
        ClientLifecycleEvents.CLIENT_STOPPING.register(mc -> current.save());
    }

    public static Saved current() {
        HolderLookup.Provider now = registries();
        if (now != null && current.from != now) {
            if (current.from != null) current = current.moved(now);
            else current = current.id.isEmpty() ? current.on(now) : load(current.id);
        }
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
        dirty = !Settings.write(file(id), toJson(from.createSerializationContext(JsonOps.INSTANCE)).toString());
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
        if (json.get("lockedIds") instanceof JsonArray ids) {
            for (var value : ids) if (value instanceof JsonPrimitive id && id.isString() && !id.getAsString().isBlank()) lockedIds.add(id.getAsString());
        }
        if (json.get("lockedSlots") instanceof JsonArray slots) {
            for (var value : slots) {
                long slot = number(value);
                if (slot >= 0 && slot <= 40) lockedSlots.add((int) slot);
            }
        }
        if (json.get("equipment") instanceof JsonArray gear) {
            for (int i = 0; i < equipment.length && i < gear.size(); i++) equipment[i] = readStack(ops, gear.get(i));
            equipmentKnown = json.get("equipmentKnown") instanceof JsonPrimitive known && known.getAsBoolean();
        }
        if (json.has("pet")) pet = readStack(ops, json.get("pet"));
        scroll = Math.clamp(number(json.get("scroll")), 0, Integer.MAX_VALUE);
        if (json.get("layout") instanceof JsonArray entries) {
            Set<String> seen = new HashSet<>();
            for (JsonElement element : entries) {
                try {
                    JsonObject entry = element.getAsJsonObject();
                    Page page = new Page(entry.get("key").getAsString(), entry.get("name").getAsString(), Math.toIntExact(number(entry.get("slots"))), entry.get("state").getAsString());
                    if (page.key().matches("ec[1-9]|bp([1-9]|1[0-8])") && page.slots() >= 0 && page.slots() <= Pages.ENDER_SLOTS
                        && List.of(Page.OPEN, Page.LOCKED, Page.EMPTY).contains(page.state()) && seen.add(page.key())) layout.add(page);
                } catch (RuntimeException e) {
                    Islet.LOG.warn("skipped an unreadable storage entry for {}", id);
                }
            }
        }
        if (json.get("pages") instanceof JsonObject stored) {
            for (var entry : stored.entrySet()) {
                if (entry.getValue() instanceof JsonArray array && array.size() <= Pages.ENDER_SLOTS) pages.put(entry.getKey(), readStacks(ops, array));
            }
        }
        if (json.get("sacks") instanceof JsonObject stored) {
            for (var sack : stored.entrySet()) {
                if (!(sack.getValue() instanceof JsonObject contents)) continue;
                Map<String, Long> items = new LinkedHashMap<>();
                for (var item : contents.entrySet()) {
                    long count = number(item.getValue());
                    if (count >= 0) items.put(item.getKey(), count);
                }
                sacks.put(sack.getKey(), items);
            }
        }
    }

    //Gson's getAsInt can wrap an oversized value into a real inventory index.
    private static long number(JsonElement value) {
        if (!(value instanceof JsonPrimitive number) || !number.isNumber()) return -1;
        try {
            return Long.parseLong(number.getAsString());
        } catch (NumberFormatException e) {
            return -1;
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
        try {
            return ItemStack.OPTIONAL_CODEC.parse(ops, element).resultOrPartial(message -> Islet.LOG.warn("skipped a saved item: " + message)).orElse(ItemStack.EMPTY);
        } catch (RuntimeException e) {
            Islet.LOG.warn("skipped an unreadable saved item", e);
            return ItemStack.EMPTY;
        }
    }
}
