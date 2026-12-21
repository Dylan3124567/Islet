package dylan.islet.quests;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dylan.islet.Islet;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

//the quests, npc positions and island routes that ship with the mod
public class Catalog {
    private static final String ROOT = "/assets/islet/quests/";
    private static final Gson GSON = new Gson();
    private static final Map<String, Quest> QUESTS = new LinkedHashMap<>();
    private static final Map<String, List<Npc>> NPCS = new HashMap<>();
    private static final Map<String, String> ISLAND_NAMES = new HashMap<>();
    private static final List<String> CATEGORIES = new ArrayList<>();
    private static JsonArray teleporters = new JsonArray();
    private static JsonArray warps = new JsonArray();

    public static void load() {
        CATEGORIES.clear();
        QUESTS.clear();
        NPCS.clear();
        ISLAND_NAMES.clear();
        try {
            for (JsonElement cat : read("index.json").getAsJsonArray()) {
                CATEGORIES.add(cat.getAsString());
                for (JsonElement one : read(cat.getAsString() + ".json").getAsJsonArray()) {
                    Quest quest = GSON.fromJson(one, Quest.class);
                    QUESTS.put(quest.id(), quest);
                }
            }
            for (JsonElement one : read("npcs.json").getAsJsonArray()) {
                Npc npc = GSON.fromJson(one, Npc.class);
                NPCS.computeIfAbsent(key(npc.name()), k -> new ArrayList<>()).add(npc);
            }
            JsonObject islands = read("map.json").getAsJsonObject();
            islands.getAsJsonObject("area_names").entrySet().forEach(e -> ISLAND_NAMES.put(e.getKey(), e.getValue().getAsString()));
            teleporters = islands.getAsJsonArray("teleporters");
            warps = islands.getAsJsonArray("island_warps");
        } catch (Exception e) {
            Islet.LOG.error("couldnt read the quest data", e);
        }
    }

    private static JsonElement read(String name) throws Exception {
        try (var in = new InputStreamReader(Catalog.class.getResourceAsStream(ROOT + name), StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(in);
        }
    }

    public static List<String> categories() {
        return CATEGORIES;
    }

    public static List<Quest> quests() {
        return List.copyOf(QUESTS.values());
    }

    public static Quest quest(String id) {
        return QUESTS.get(id);
    }

    public static String key(String name) {
        return name.toLowerCase(Locale.ROOT).trim();
    }

    public static String islandName(String id) {
        return ISLAND_NAMES.getOrDefault(id, id);
    }

    //the island id for what the tab list calls the area, empty when it is not one of them
    public static String islandId(String name) {
        if (name.equalsIgnoreCase("Your Island")) return "dynamic";
        if (name.equalsIgnoreCase("Hub Island")) return "hub";
        if (name.equalsIgnoreCase("Gold Mine")) return "mining_1";
        for (var entry : ISLAND_NAMES.entrySet()) {
            if (entry.getValue().equalsIgnoreCase(name.trim())) return entry.getKey();
        }
        return "";
    }

    public static Map<String, List<Npc>> npcs() {
        return NPCS;
    }

    //the npc with that name, the one on the island you are on when there are several
    public static Npc npc(String name, String island) {
        List<Npc> found = NPCS.get(key(name));
        if (found == null) return null;
        for (Npc npc : found) {
            if (npc.island().equals(island)) return npc;
        }
        return found.get(0);
    }

    //the first teleporter on the way from one island to another, null when there is none or you are already there
    public static JsonObject hop(String from, String to) {
        if (from.isEmpty() || from.equals(to)) return null;
        Map<String, JsonObject> first = new HashMap<>();
        ArrayDeque<String> queue = new ArrayDeque<>();
        queue.add(from);
        first.put(from, null);
        while (!queue.isEmpty()) {
            String at = queue.poll();
            for (JsonElement element : teleporters) {
                JsonObject tp = element.getAsJsonObject();
                String next = tp.get("to").getAsString();
                if (!tp.get("from").getAsString().equals(at) || first.containsKey(next)) continue;
                first.put(next, at.equals(from) ? tp : first.get(at));
                if (next.equals(to)) return first.get(next);
                queue.add(next);
            }
        }
        return null;
    }

    //the warp command that lands on that island, empty when there is none
    public static String warp(String island) {
        if (island.equals("hub")) return "hub";
        for (JsonElement element : warps) {
            JsonObject warp = element.getAsJsonObject();
            if (warp.get("mode").getAsString().equals(island)) return warp.get("warp").getAsString();
        }
        return "";
    }
}
