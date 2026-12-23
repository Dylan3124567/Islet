package dylan.islet.textures;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import dylan.islet.Islet;
import dylan.islet.SkyItem;
import dylan.islet.Settings;
import dylan.islet.Skyblock;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeSet;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.resource.v1.ResourceLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.util.Util;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.equipment.EquipmentAsset;
import net.minecraft.world.item.equipment.EquipmentAssets;

//skyblock items hypixel hasnt drawn get a model of ours. the stack is never touched, only the model that gets picked
public class Textures {
    //level, steps and flag are for potions, a strong one gets a bigger bottle and a splash one its own shape
    private record Variant(String field, boolean keys, String level, int[] steps, String flag, Map<String, Identifier> models) {
        Identifier pick(CompoundTag tag) {
            if (!keys) return models.get(name(tag));
            for (String key : tag.getCompoundOrEmpty(field).keySet()) {
                Identifier model = models.get(key.toLowerCase(Locale.ROOT));
                if (model != null) return model;
            }
            return null;
        }

        private String name(CompoundTag tag) {
            String name = tag.getStringOr(field, "");
            int size = 1;
            for (int step : steps) {
                if (tag.getIntOr(level, 0) >= step) size++;
            }
            if (size > 1) name += "_" + size;
            return tag.getBooleanOr(flag, false) ? name + "_" + flag : name;
        }
    }

    private static final Identifier RELOAD = Islet.id("textures");
    private static final int CACHE = 256;
    //how long a picture of moving armor stays, in milliseconds
    private static final int FRAME = 110;
    private static final Identifier NONE = Islet.id("none");
    private static final Identifier GEAR = Islet.id("skyblock_menu");
    public static final TextureSettings settings = Settings.add("textures", new TextureSettings());

    private static boolean hypixelPack;
    private static Map<String, Identifier> models = Map.of();
    private static Map<String, List<ResourceKey<EquipmentAsset>>> worn = Map.of();
    private static Map<String, Variant> variants = Map.of();
    private static Map<Identifier, Pattern> buttons = Map.of();
    private static final Object[] cacheKeys = new Object[CACHE];
    private static final Identifier[] cacheModels = new Identifier[CACHE];
    private static final CustomData[] idKeys = new CustomData[CACHE];
    private static final String[] ids = new String[CACHE];

    public static void setup() {
        ResourceLoader.get(PackType.CLIENT_RESOURCES).registerReloadListener(RELOAD, (ResourceManagerReloadListener) Textures::load);
    }

    //the model for a stack, or the one it already has when we dont have a better one
    public static Identifier model(ItemStack stack, Identifier current) {
        //without hypixels resource pack its items would be purple squares
        if (!hypixelPack && current != null && current.getNamespace().equals("hypixel_skyblock")) current = stack.getPrototype().get(DataComponents.ITEM_MODEL);
        if (!settings.itemTextures || !Skyblock.on() || current == null) return current;
        if (!current.getNamespace().equals("minecraft")
                && !(current.getNamespace().equals("hypixel_skyblock") && "GRAPPLING_HOOK".equals(idOf(stack)))) return current;
        Identifier ours = find(stack);
        return ours == null ? current : ours;
    }

    public static ResourceKey<EquipmentAsset> worn(ItemStack stack, ResourceKey<EquipmentAsset> current) {
        String id = wornId(stack);
        List<ResourceKey<EquipmentAsset>> ours = id == null ? null : worn.get(id);
        return ours == null ? current : ours.get((int) (Util.getMillis() / FRAME % ours.size()));
    }

    //draws the 3d parts of a worn piece, true when the flat one stays away
    public static boolean parts(ItemStack stack, HumanoidModel<?> body, HumanoidRenderState state, PoseStack pose, SubmitNodeCollector out, int light) {
        String id = wornId(stack);
        Worn extra = id == null ? null : Worn.get(id);
        return extra != null && extra.submit(body, state, stack.hasFoil(), pose, out, light);
    }

    //how many pixels a helmet sticks out over the head
    public static float tall(ItemStack stack) {
        String id = stack.isEmpty() ? null : wornId(stack);
        Worn extra = id == null ? null : Worn.get(id);
        return extra == null ? 0 : extra.tall;
    }

    public static boolean hasWorn(ItemStack stack) {
        String id = stack.isEmpty() ? null : wornId(stack);
        return id != null && worn.containsKey(id);
    }

    private static String wornId(ItemStack stack) {
        return !settings.armorTextures || !Skyblock.on() || SkyItem.hasArt(stack) ? null : idOf(stack);
    }

    public static boolean isGear(ItemStack stack) {
        return settings.itemTextures && Skyblock.on() && GEAR.equals(find(stack));
    }

    //a full lobby asks this hundreds of times a frame, reading the tag every time is slow
    private static String idOf(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        if (data == null) return null;
        int slot = System.identityHashCode(data) & (CACHE - 1);
        if (idKeys[slot] != data) {
            idKeys[slot] = data;
            ids[slot] = lookOf(data.copyTag());
        }
        return ids[slot];
    }

    //null with a skin on, then the look comes from hypixel. party hats have a picture for every color and mood
    private static String lookOf(CompoundTag tag) {
        String id = tag.getStringOr("id", "");
        if (!tag.getStringOr("skin", "").isEmpty()) return null;
        String party = id + "_" + tag.getStringOr("party_hat_color", tag.getStringOr("party_hat_emoji", "")).toUpperCase(Locale.ROOT);
        return models.containsKey(party) ? party : id;
    }

    private static Identifier find(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        Identifier found = data == null ? null : cached(data);
        if (found != null || !settings.menuIcons || !inMenu()) return found;
        Component name = stack.get(DataComponents.CUSTOM_NAME);
        return name == null ? null : cached(name);
    }

    private static boolean inMenu() {
        return Minecraft.getInstance().gui.screen() instanceof AbstractContainerScreen<?> screen && screen.getMenu() instanceof ChestMenu;
    }

    //the data and the name are the same object until the stack changes, so a small cache saves looking every frame
    private static Identifier cached(Object key) {
        int slot = System.identityHashCode(key) & (CACHE - 1);
        if (cacheKeys[slot] == key) {
            Identifier hit = cacheModels[slot];
            return hit == NONE ? null : hit;
        }
        Identifier found = key instanceof CustomData data ? lookup(data.copyTag()) : button(Skyblock.plain((Component) key).trim());
        cacheKeys[slot] = key;
        cacheModels[slot] = found == null ? NONE : found;
        return found;
    }

    private static Identifier lookup(CompoundTag tag) {
        String id = tag.getStringOr("id", "");
        Variant variant = variants.get(id);
        if (variant != null) {
            Identifier model = variant.pick(tag);
            if (model != null) return model;
        }
        //the item repo calls them SPEED;3 and so on, the tags are the same
        if (id.indexOf(';') > 0) {
            for (Variant other : variants.values()) {
                Identifier model = other.pick(tag);
                if (model != null) return model;
            }
        }
        String look = lookOf(tag);
        return look == null ? null : models.get(look);
    }

    private static Identifier button(String name) {
        for (var entry : buttons.entrySet()) {
            if (entry.getValue().matcher(name).matches()) return entry.getKey();
        }
        return null;
    }

    private static void load(ResourceManager manager) {
        hypixelPack = manager.getNamespaces().contains("hypixel_skyblock");
        Map<String, Identifier> newModels = new HashMap<>();
        Map<String, Map<String, Identifier>> folders = new HashMap<>();
        FileToIdConverter items = FileToIdConverter.json("items");
        for (Identifier file : items.listMatchingResources(manager).keySet()) {
            if (!file.getNamespace().equals("islet")) continue;
            Identifier id = items.fileToId(file);
            int slash = id.getPath().indexOf('/');
            if (slash < 0) newModels.put(id.getPath().toUpperCase(java.util.Locale.ROOT), id);
            else folders.computeIfAbsent(id.getPath().substring(0, slash), k -> new HashMap<>()).put(id.getPath().substring(slash + 1), id);
        }

        //armor that moves has its other pictures in a folder, they sort behind the first one
        Map<String, List<ResourceKey<EquipmentAsset>>> newWorn = new HashMap<>();
        FileToIdConverter equipment = FileToIdConverter.json("equipment");
        for (Identifier file : new TreeSet<>(equipment.listMatchingResources(manager).keySet())) {
            if (!file.getNamespace().equals("islet")) continue;
            Identifier id = equipment.fileToId(file);
            newWorn.computeIfAbsent(id.getPath().split("/")[0].toUpperCase(java.util.Locale.ROOT), k -> new ArrayList<>()).add(ResourceKey.create(EquipmentAssets.ROOT_ID, id));
        }
        Worn.load(manager);

        Map<String, Variant> newVariants = new HashMap<>();
        Map<Identifier, Pattern> newButtons = new HashMap<>();
        try {
            for (var entry : read(manager, "variants.json").entrySet()) {
                JsonObject v = entry.getValue().getAsJsonObject();
                Map<String, Identifier> found = folders.getOrDefault(v.get("dir").getAsString(), Map.of());
                int[] steps = v.has("steps") ? v.getAsJsonArray("steps").asList().stream().mapToInt(JsonElement::getAsInt).toArray() : new int[0];
                newVariants.put(entry.getKey(), new Variant(v.get("field").getAsString(), v.get("keys").getAsBoolean(), text(v, "level"), steps, text(v, "flag"), found));
            }
            Icon.load(manager, read(manager, "icon_items.json"));
            for (var entry : read(manager, "menu_icons.json").entrySet()) {
                newButtons.put(Icon.model(Islet.id(entry.getKey())), Pattern.compile(entry.getValue().getAsString()));
            }
        } catch (IOException | RuntimeException e) {
            Islet.LOG.warn("couldnt read the item variants, books, potions and menu buttons keep their plain look", e);
        }

        models = newModels;
        worn = newWorn;
        variants = newVariants;
        buttons = newButtons;
        Arrays.fill(cacheKeys, null);
        Arrays.fill(idKeys, null);
        Islet.LOG.info("loaded " + newModels.size() + " item models, " + newWorn.size() + " worn sets, " + folders.values().stream().mapToInt(Map::size).sum() + " variants");
    }

    private static JsonObject read(ResourceManager manager, String file) throws IOException {
        try (var in = new InputStreamReader(manager.getResourceOrThrow(Islet.id(file)).open(), StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(in).getAsJsonObject();
        }
    }

    private static String text(JsonObject json, String field) {
        return json.has(field) ? json.get(field).getAsString() : "";
    }
}
