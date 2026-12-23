package dylan.islet.guide;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dylan.islet.Islet;
import dylan.islet.items.Recipe;
import dylan.islet.items.Recipes;
import dylan.islet.items.Repo;
import dylan.islet.items.Sources;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

//the whole repo as the guide needs it: every item, who makes it, who uses it, the constants, and the order of play
public class Library {
    private static final List<String> CONSTANTS = List.of("islands", "leveling", "pets", "petnums", "reforges", "reforgestones", "enchants",
        "essencecosts", "hotmlayout", "garden", "museum", "bestiary", "fairy_souls", "trophyfish", "gemstones", "bonuses", "parents", "george",
        "abiphone", "misc", "essenceshops", "rngscore");

    public final Map<String, Info> items = new LinkedHashMap<>();
    public final Map<String, List<Recipe>> making = new HashMap<>();
    public final Map<String, List<Recipe>> using = new HashMap<>();
    public final Map<String, JsonObject> constants = new HashMap<>();
    public final Set<String> bazaar;
    public final Sources sources;
    public final List<Info> ordered = new ArrayList<>(); //items and mobs in the order a player meets them
    public final List<Info> npcs = new ArrayList<>();
    public final Stages stages;

    public Library(Path zip, Stages stages) throws Exception {
        this.stages = stages;
        try (Repo repo = new Repo(zip)) {
            bazaar = repo.bazaar();
            sources = new Sources(repo, bazaar);
            for (String name : repo.names()) {
                try {
                    items.put(name, Info.of(name, repo.item(name)));
                    sources.lore(name, String.join(" ", items.get(name).lore));
                } catch (Exception e) {
                    Islet.LOG.warn("guide skipped " + name + ": " + e);
                }
            }
            for (String name : CONSTANTS) constants.put(name, repo.constant(name));
        }
        index();
        stages.assign(this);
        sort();
    }

    private void index() {
        List<Recipe> all = new ArrayList<>();
        for (Info info : items.values()) all.addAll(info.own);
        sources.recipes(all, this::name);
        all.addAll(Recipes.essence(constant("essencecosts")));
        for (Recipe recipe : all) {
            for (String out : recipe.out()) making.computeIfAbsent(base(out), k -> new ArrayList<>()).add(recipe);
            for (String in : recipe.in()) if (!in.isEmpty()) using.computeIfAbsent(base(in), k -> new ArrayList<>()).add(recipe);
        }
    }

    private void sort() {
        List<String> kinds = kinds();
        Comparator<Info> order = Comparator.comparingInt((Info info) -> info.stage)
            .thenComparingInt(info -> kinds.contains(info.kind) ? kinds.indexOf(info.kind) : kinds.size())
            .thenComparingInt(info -> info.rarity)
            .thenComparing(info -> info.name, String.CASE_INSENSITIVE_ORDER);
        for (Info info : items.values()) (info.npc() ? npcs : ordered).add(info);
        ordered.sort(order);
        npcs.sort(Comparator.comparingInt((Info info) -> info.stage).thenComparing(info -> info.island).thenComparing(info -> info.name));
    }

    public static List<String> kinds() {
        try (var in = new InputStreamReader(Library.class.getResourceAsStream("/assets/islet/skyblock/categories.json"), StandardCharsets.UTF_8)) {
            JsonArray array = JsonParser.parseReader(in).getAsJsonArray();
            List<String> list = new ArrayList<>();
            array.forEach(each -> list.add(each.getAsString()));
            return list;
        } catch (java.io.IOException e) {
            return List.of();
        }
    }

    //ENCHANTED_DIAMOND:16 is ENCHANTED_DIAMOND, FROG;0:1 is FROG;0
    public static String base(String token) {
        return Recipe.base(token);
    }

    public static int count(String token) {
        return Math.max(1, Recipe.count(token));
    }

    public String name(String id) {
        Info info = items.get(id);
        if (info != null) return info.name;
        return id.equals("SKYBLOCK_COIN") ? "Coins" : id;
    }

    public JsonObject constant(String name) {
        return constants.getOrDefault(name, new JsonObject());
    }

    public List<Recipe> made(String id) {
        return making.getOrDefault(id, List.of());
    }

    public List<Recipe> used(String id) {
        return using.getOrDefault(id, List.of());
    }
}
