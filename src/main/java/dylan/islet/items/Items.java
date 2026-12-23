package dylan.islet.items;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dylan.islet.Islet;
import dylan.islet.Settings;
import dylan.islet.SkyItem;
import dylan.islet.Skyblock;
import dylan.islet.items.Recipe.Kind;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.registries.VanillaRegistries;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

//skyblock items as real item stacks, read from the item repo
public class Items {
    public static final ItemsSettings settings = Settings.add("items", new ItemsSettings());
    private static final Path ZIP = FabricLoader.getInstance().getGameDir().resolve("islet/repo.zip");
    private static final Path STATE = FabricLoader.getInstance().getGameDir().resolve("islet/repo.json");
    private static final String COINS = "SKYBLOCK_COIN";
    private static final Identifier PROBE = Identifier.fromNamespaceAndPath("islet", "no_such_model");

    private static volatile Map<String, Entry> entries = Map.of();
    private static volatile Map<String, ItemStack> icons = Map.of();
    private static volatile List<Recipe> recipes = List.of();
    private static volatile Sources sources;
    private static volatile boolean started;

    //Load only on joining SkyBlock or explicitly opening the guide.
    public static void setup() {
        Skyblock.onChange(on -> {
            if (on) start();
        });
        if (Skyblock.on()) start();
    }

    public static synchronized void start() {
        if (started) return;
        started = true;
        var registries = Minecraft.getInstance().getConnection() == null ? VanillaRegistries.createWorldLookup() : Minecraft.getInstance().getConnection().registryAccess(); //the real ones, vanillas have unbound tags and the tooltip fails on enchanted items
        Thread thread = new Thread(() -> {
            long begin = System.currentTimeMillis();
            try {
                Repo.update(ZIP, STATE);
                try (Repo repo = new Repo(ZIP)) {
                    load(repo, registries);
                }
            } catch (Exception e) {
                started = false; //retry when the player next joins SkyBlock
                Islet.LOG.error("couldnt read the item repo", e);
                return;
            }
            Islet.LOG.info("loaded " + entries.size() + " skyblock items and " + recipes.size() + " recipes in " + (System.currentTimeMillis() - begin) + " ms");
        }, "Islet items");
        thread.setDaemon(true);
        thread.start();
    }

    //fills the maps from a repo, skipping the items that fail
    public static void load(Repo repo, HolderLookup.Provider registries) throws Exception {
        Parse parse = new Parse(registries, new Pets(repo.constant("petnums")));
        List<String> order = categories();
        Map<String, Entry> found = new LinkedHashMap<>();
        List<Recipe> all = new ArrayList<>();
        Sources origins = new Sources(repo, repo.bazaar());
        int failed = 0;

        for (String name : repo.names()) {
            try {
                JsonObject json = repo.item(name);
                ItemStack stack = parse.stack(json, repo.overlay(name));
                Recipe[] own = Recipes.read(name, json).toArray(new Recipe[0]);
                all.addAll(List.of(own));
                boolean listed = !json.has("island") && !json.has("x") && !name.endsWith("_NPC") && !hasDrops(own);
                String wiki = json.has("info") && !json.getAsJsonArray("info").isEmpty() ? json.getAsJsonArray("info").get(0).getAsString() : "";
                found.put(name, entry(name, stack, listed, order, wiki));
                if (listed) origins.lore(name, String.join(" ", SkyItem.lore(stack).stream().map(Skyblock::plain).toList()));
            } catch (Exception e) {
                if (failed++ < 5) Islet.LOG.warn("skipped repo item " + name + ": " + e);
            }
        }
        if (failed > 0) Islet.LOG.warn("skipped " + failed + " repo items");
        origins.recipes(all, id -> found.containsKey(id) ? found.get(id).name() : id);
        for (Entry item : found.values()) {
            if (!item.listed()) continue;
            var routes = origins.get(item.id());
            if (routes.size() == 1 && routes.getFirst().method().equals("crafting")) continue;
            all.add(new Recipe(Kind.OBTAIN, "", List.of(), List.of(item.id()), List.of(), List.of(), ""));
        }
        all.addAll(Recipes.essence(repo.constant("essencecosts")));

        List<Entry> sorted = new ArrayList<>(found.values());
        sorted.sort(Comparator.comparingInt(Entry::category).thenComparingInt(Entry::rarity).thenComparing(Entry::name, String.CASE_INSENSITIVE_ORDER));
        Map<String, Entry> ordered = new LinkedHashMap<>();
        Map<String, ItemStack> names = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        for (Entry entry : sorted) {
            ordered.put(entry.id(), entry);
            names.putIfAbsent(entry.name(), entry.stack());
        }
        icons = names;
        sources = origins;
        recipes = Collections.unmodifiableList(all);
        entries = Collections.unmodifiableMap(ordered);
    }

    private static boolean hasDrops(Recipe[] own) {
        for (Recipe recipe : own) if (recipe.kind() == Kind.DROPS) return true;
        return false;
    }

    private static Entry entry(String id, ItemStack stack, boolean listed, List<String> order, String wiki) {
        String category = "";
        SkyItem.Rarity rarity = SkyItem.rarity(stack);
        List<Component> lore = SkyItem.lore(stack);
        if (rarity != null && !lore.isEmpty()) {
            String last = lastRarityLine(lore);
            category = last.substring(Math.min(last.length(), rarity.name().length() + 1)).trim();
        }
        String word = category.substring(category.lastIndexOf(' ') + 1);
        int rank = order.contains(word) ? order.indexOf(word) : order.size();
        return new Entry(id, stack, listed, rank, rarity == null ? 0 : rarity.ordinal(), Skyblock.plain(stack.getHoverName()), wiki);
    }

    private static String lastRarityLine(List<Component> lore) {
        for (int i = lore.size() - 1; i >= 0; i--) {
            String line = Skyblock.plain(lore.get(i)).trim();
            if (line.startsWith("a ")) line = line.substring(2);
            if (SkyItem.rarity(line) != null) return line;
        }
        return "";
    }

    private static List<String> categories() throws Exception {
        try (var in = new InputStreamReader(Items.class.getResourceAsStream("/assets/islet/skyblock/categories.json"), StandardCharsets.UTF_8)) {
            JsonArray array = com.google.gson.JsonParser.parseReader(in).getAsJsonArray();
            List<String> list = new ArrayList<>();
            array.forEach(each -> list.add(each.getAsString()));
            return list;
        }
    }

    //keys use this so they dont fire while typing in the jei search box
    public static boolean typing() {
        return FabricLoader.getInstance().isModLoaded("jei") && dylan.islet.items.jei.Sync.typing();
    }

    public static boolean loaded() {
        return !entries.isEmpty();
    }

    //Shared read-only icon. Menus and popups can open before the repository finishes loading.
    public static ItemStack icon(String name) {
        return icons.getOrDefault(name, ItemStack.EMPTY);
    }

    //a copy of the repo item, or EMPTY when there isnt one
    public static ItemStack get(String id) {
        Entry entry = entries.get(id);
        return entry == null ? ItemStack.EMPTY : entry.stack().copy();
    }

    //any rarity of a pet, they share the same head. the name comes without the level
    public static ItemStack pet(String name) {
        for (Entry entry : entries.values()) {
            if (entry.name().endsWith("] " + name) && SkyItem.id(entry.stack()).equals("PET")) return shown(entry.stack());
        }
        return ItemStack.EMPTY;
    }

    //every repo item, npcs and mobs too. the stacks are shared so dont change them
    public static Collection<ItemStack> all() {
        return entries.values().stream().map(Entry::stack).toList();
    }

    public static Collection<Entry> entries() {
        return entries.values();
    }

    public static List<Recipe> recipes() {
        return recipes;
    }

    public static List<Sources.Route> sources(String id) {
        return sources == null ? List.of() : sources.get(id);
    }

    public static java.net.URI wiki(String id) {
        Entry entry = entries.get(id);
        return entry == null ? Entry.wiki(id, "") : Entry.wiki(entry.name(), entry.wiki());
    }

    //turns ENCHANTED_DIAMOND:16 into a stack. coins and items the repo doesnt know become something readable
    public static ItemStack stack(String token) {
        String id = Recipe.base(token);
        int count = Recipe.count(token);
        if (id.equals(COINS)) {
            ItemStack coins = new ItemStack(net.minecraft.world.item.Items.GOLD_NUGGET);
            coins.set(DataComponents.CUSTOM_NAME, Codes.parse("§6" + String.format(java.util.Locale.ROOT, "%,d", count) + " Coins"));
            return coins;
        }
        ItemStack stack = get(id);
        if (stack.isEmpty()) {
            stack = new ItemStack(net.minecraft.world.item.Items.PAPER);
            stack.set(DataComponents.CUSTOM_NAME, Component.literal(id));
        }
        stack.setCount(Math.max(1, count));
        return shown(stack);
    }

    //a copy that can be drawn. hypixels models only exist while its resource pack is on, without it the item keeps the model of its base item
    public static ItemStack shown(ItemStack stack) {
        var models = Minecraft.getInstance().getModelManager();
        Identifier model = stack.get(DataComponents.ITEM_MODEL);
        if (model != null && models.getItemModel(model) == models.getItemModel(PROBE)) {
            stack = stack.copy();
            stack.set(DataComponents.ITEM_MODEL, stack.getItem().components().get(DataComponents.ITEM_MODEL));
        }
        return stack;
    }

    //what a stack is in the repo. the same item can look different live (uuids, stars, reforges, enchants) so some are told apart by their own data
    public static String key(ItemStack stack) {
        return Keys.of(stack);
    }
}
