package dylan.islet.guide;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.Font;

//the written blocks of a page turned into boxes for one width
public class Blocks {
    private static final int GAP = 6;

    public static List<Box> of(Font font, Book book, Doc.Page page, int width) {
        List<Box> boxes = new ArrayList<>();
        for (JsonObject block : page.blocks()) {
            List<Box> made = one(font, book, block, width);
            boxes.addAll(made);
        }
        return boxes;
    }

    private static List<Box> one(Font font, Book book, JsonObject block, int width) {
        List<Box> list = new ArrayList<>();
        switch (block.get("t").getAsString()) {
            case "p" -> list.add(new Flow(font, block.get("text").getAsString(), width, Look.TEXT));
            case "h" -> list.add(new Heading(font, block.get("text").getAsString(), width, false));
            case "hint" -> list.add(new Hint(font, block.get("kind").getAsString(), block.get("text").getAsString(), width));
            case "list" -> {
                for (JsonElement each : block.getAsJsonArray("items")) list.add(new Flow(font, each.getAsString(), width, Look.TEXT, "\u2022", 14));
            }
            case "steps" -> {
                int n = 1;
                for (JsonElement each : block.getAsJsonArray("items")) list.add(new Flow(font, each.getAsString(), width, Look.TEXT, (n++) + ".", 18));
            }
            case "table" -> list.add(new Table(font, strings(block.getAsJsonArray("head")), rows(block), width));
            case "items" -> {
                if (block.has("title")) list.add(new Flow(font, "**" + block.get("title").getAsString() + "**", width, Look.HEAD));
                list.add(new Gallery(font, book.lib(), strings(block.getAsJsonArray("ids")), width));
            }
            case "npcs" -> {
                for (JsonElement row : block.getAsJsonArray("rows")) {
                    JsonObject npc = row.getAsJsonObject();
                    list.add(new NpcCard(font, book, npc.get("id").getAsString(), npc, width));
                }
            }
            case "recipe" -> list.addAll(Ways.of(font, book, block.get("id").getAsString(), width));
            case "gen" -> list.addAll(Gen.of(font, book, block, width));
            default -> {
            }
        }
        return list;
    }

    private static List<String> strings(com.google.gson.JsonArray array) {
        List<String> list = new ArrayList<>();
        array.forEach(each -> list.add(each.getAsString()));
        return list;
    }

    private static List<List<String>> rows(JsonObject block) {
        List<List<String>> rows = new ArrayList<>();
        block.getAsJsonArray("rows").forEach(row -> rows.add(strings(row.getAsJsonArray())));
        return rows;
    }
}
