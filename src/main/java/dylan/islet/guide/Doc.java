package dylan.islet.guide;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

//the written part of the guide: chapters and pages from assets/islet/guide, and the marks of the npcs
public class Doc {
    public static final Pattern MARKUP = Pattern.compile("\\[\\[([^\\]|]+)(?:\\|([^\\]]*))?]]");

    public record Page(String id, String chapter, String title, String summary, List<JsonObject> blocks) {
    }

    public record Chapter(String id, boolean journey, String title, String summary, String icon, int from, int to, List<Page> pages) {
    }

    public final List<Chapter> journey = new ArrayList<>();
    public final List<Chapter> systems = new ArrayList<>();
    public final Map<String, Chapter> chapters = new LinkedHashMap<>();
    public final Map<String, Page> pages = new LinkedHashMap<>();
    public final Map<String, JsonObject> npcs = new HashMap<>();
    public final Map<String, List<Page>> mentions = new HashMap<>(); //which pages talk about an item

    public Doc() {
        JsonObject book = read("book");
        for (JsonElement id : book.getAsJsonArray("journey")) add(id.getAsString(), true);
        for (JsonElement id : book.getAsJsonArray("systems")) add(id.getAsString(), false);
        for (JsonElement file : book.getAsJsonArray("npcFiles")) {
            JsonObject marks = read("npc/" + file.getAsString());
            for (String id : marks.keySet()) npcs.put(id, marks.getAsJsonObject(id));
        }
        for (Page page : pages.values()) {
            for (JsonObject block : page.blocks()) {
                for (String id : ids(block)) {
                    List<Page> list = mentions.computeIfAbsent(id, k -> new ArrayList<>());
                    if (!list.contains(page)) list.add(page);
                }
            }
        }
    }

    private void add(String id, boolean journey) {
        JsonObject json = read("ch/" + id);
        List<Page> list = new ArrayList<>();
        for (JsonElement each : json.getAsJsonArray("pages")) {
            JsonObject page = each.getAsJsonObject();
            List<JsonObject> blocks = new ArrayList<>();
            for (JsonElement block : page.getAsJsonArray("blocks")) blocks.add(block.getAsJsonObject());
            list.add(new Page(page.get("id").getAsString(), id, page.get("title").getAsString(), text(page, "summary"), blocks));
        }
        JsonArray level = json.has("level") ? json.getAsJsonArray("level") : null;
        Chapter chapter = new Chapter(id, journey, json.get("title").getAsString(), json.get("summary").getAsString(),
            text(json, "icon"), level == null ? 0 : level.get(0).getAsInt(), level == null ? 0 : level.get(1).getAsInt(), list);
        (journey ? this.journey : systems).add(chapter);
        chapters.put(id, chapter);
        for (Page page : list) pages.put(page.id(), page);
    }

    private static String text(JsonObject json, String key) {
        return json.has(key) ? json.get(key).getAsString() : "";
    }

    //a page id, or a chapter id which means its first page
    public Page find(String id) {
        Page page = pages.get(id);
        if (page != null) return page;
        Chapter chapter = chapters.get(id);
        return chapter == null || chapter.pages().isEmpty() ? null : chapter.pages().get(0);
    }

    public List<String> order() {
        return journey.stream().map(Chapter::id).toList();
    }

    private static JsonObject read(String name) {
        try (var in = new InputStreamReader(Doc.class.getResourceAsStream("/assets/islet/guide/" + name + ".json"), StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(in).getAsJsonObject();
        } catch (java.io.IOException e) {
            throw new IllegalStateException(name, e);
        }
    }

    //every sentence in a block, as written
    public static List<String> strings(JsonObject block) {
        List<String> list = new ArrayList<>();
        switch (block.get("t").getAsString()) {
            case "p", "h", "hint" -> list.add(block.get("text").getAsString());
            case "list", "steps" -> block.getAsJsonArray("items").forEach(each -> list.add(each.getAsString()));
            case "table" -> {
                block.getAsJsonArray("head").forEach(each -> list.add(each.getAsString()));
                block.getAsJsonArray("rows").forEach(row -> row.getAsJsonArray().forEach(each -> list.add(each.getAsString())));
            }
            case "items" -> {
                if (block.has("title")) list.add(block.get("title").getAsString());
            }
            case "npcs" -> {
                for (JsonElement row : block.getAsJsonArray("rows")) {
                    JsonObject npc = row.getAsJsonObject();
                    for (String key : List.of("why", "wants", "reward")) if (npc.has(key)) list.add(npc.get(key).getAsString());
                }
            }
            default -> {
            }
        }
        return list;
    }

    //every item, npc or page a block points at, pages come with a # in front
    public static List<String> ids(JsonObject block) {
        List<String> list = new ArrayList<>();
        for (String text : strings(block)) {
            Matcher match = MARKUP.matcher(text);
            while (match.find()) list.add(match.group(1));
        }
        switch (block.get("t").getAsString()) {
            case "items" -> block.getAsJsonArray("ids").forEach(each -> list.add(each.getAsString()));
            case "npcs" -> block.getAsJsonArray("rows").forEach(row -> list.add(row.getAsJsonObject().get("id").getAsString()));
            case "recipe" -> list.add(block.get("id").getAsString());
            default -> {
            }
        }
        return list;
    }
}
