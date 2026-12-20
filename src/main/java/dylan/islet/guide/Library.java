package dylan.islet.guide;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dylan.islet.Islet;
import dylan.islet.items.Recipe;
import dylan.islet.items.Recipes;
import dylan.islet.items.Repo;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipFile;

//the whole repo as the guide needs it: every item, who makes it, who uses it, the constants, and the order of play
public class Library {
    private static final List<String> CONSTANTS = List.of("islands", "leveling", "pets", "petnums", "reforges", "reforgestones", "enchants",
        "essencecosts", "hotmlayout", "garden", "museum", "bestiary", "fairy_souls", "trophyfish", "gemstones", "bonuses", "parents", "george",
        "abiphone", "misc", "essenceshops", "rngscore");

    public final Map<String, Info> items = new LinkedHashMap<>();
    public final Map<String, List<Recipe>> making = new HashMap<>();
    public final Map<String, List<Recipe>> using = new HashMap<>();
    public final Map<String, JsonObject> constants = new HashMap<>();
    public final Set<String> bazaar = new HashSet<>();
    public final List<Info> ordered = new ArrayList<>(); //items and mobs in the order a player meets them
    public final List<Info> npcs = new ArrayList<>();
    public final Stages stages;

    public Library(Path zip, Stages stages) throws Exception {
        this.stages = stages;
        try (Repo repo = new Repo(zip)) {
            for (String name : repo.names()) {
                try {
                    items.put(name, Info.of(name, repo.item(name)));
                } catch (Exception e) {
                    Islet.LOG.warn("guide skipped " + name + ": " + e);
                }
            }
            for (String name : CONSTANTS) constants.put(name, repo.constant(name));
        }
        readBazaar(zip);
        index();
        stages.assign(this);
        sort();
    }

    //an array, which Repo.constant doesnt read
    private void readBazaar(Path zip) throws Exception {
        try (ZipFile file = new ZipFile(zip.toFile())) {
            var entry = file.stream().filter(e -> e.getName().endsWith("constants/bazaarstocks.json")).findFirst();
            if (entry.isEmpty()) return;
            try (var in = new InputStreamReader(file.getInputStream(entry.get()), StandardCharsets.UTF_8)) {
                for (JsonElement stock : JsonParser.parseReader(in).getAsJsonArray()) bazaar.add(stock.getAsJsonObject().get("id").getAsString());
            }
        }
    }

    private void index() {
        List<Recipe> all = new ArrayList<>();
        for (Info info : items.values()) all.addAll(info.own);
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
        int split = token.lastIndexOf(':');
        if (split <= 0) return token;
        return token.substring(split + 1).matches("[0-9.]+") ? token.substring(0, split) : token;
    }

    public static int count(String token) {
        int split = token.lastIndexOf(':');
        if (split <= 0 || !token.substring(split + 1).matches("[0-9.]+")) return 1;
        return Math.max(1, (int) Double.parseDouble(token.substring(split + 1)));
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
