package dylan.islet.items;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import dylan.islet.items.Recipe.Kind;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

//reads the recipes that sit inside the repo items, and the essence costs
public class Recipes {
    private static final String[] GRID = {"A1", "A2", "A3", "B1", "B2", "B3", "C1", "C2", "C3"};

    //one item file can hold several recipes
    public static List<Recipe> read(String id, JsonObject json) {
        List<Recipe> found = new ArrayList<>();
        boolean viewable = json.has("clickcommand") && json.get("clickcommand").getAsString().equals("viewrecipe");
        String text = json.has("crafttext") ? json.get("crafttext").getAsString() : "";
        List<String> note = text.isEmpty() ? List.of() : List.of(text.replaceFirst("^Requires (?=.)", "Requires: "));
        String view = viewable ? id : "";

        if (json.has("recipes")) {
            for (JsonElement each : json.getAsJsonArray("recipes")) {
                Recipe recipe = one(id, each.getAsJsonObject(), note, view);
                if (recipe != null) found.add(recipe);
            }
        }
        boolean hasCrafting = found.stream().anyMatch(recipe -> recipe.kind() == Kind.CRAFTING);
        if (json.has("recipe") && !hasCrafting) found.add(crafting(id, json.getAsJsonObject("recipe"), note, view));
        return found;
    }

    private static Recipe one(String id, JsonObject recipe, List<String> note, String view) {
        String out = recipe.has("overrideOutputId") ? recipe.get("overrideOutputId").getAsString() : id;
        String count = ":" + (recipe.has("count") ? recipe.get("count").getAsInt() : 1);
        switch (recipe.get("type").getAsString()) {
            case "crafting":
                return crafting(id, recipe, note, view);
            case "forge":
                return new Recipe(Kind.FORGE, "", strings(recipe.getAsJsonArray("inputs")), List.of(out + count), List.of(), List.of("Duration: " + time(recipe.get("duration").getAsLong())), "");
            case "npc_shop":
                return new Recipe(Kind.SHOP, id, strings(recipe.getAsJsonArray("cost")), List.of(recipe.get("result").getAsString()), List.of(), List.of(), "");
            case "trade":
                return new Recipe(Kind.TRADE, "", List.of(recipe.get("cost").getAsString()), List.of(recipe.get("result").getAsString()), List.of(), List.of(), "");
            case "katgrade":
                return upgrade(recipe);
            case "drops":
                return drops(id, recipe);
            default:
                return null;
        }
    }

    private static Recipe crafting(String id, JsonObject recipe, List<String> note, String view) {
        List<String> in = new ArrayList<>();
        for (String slot : GRID) in.add(recipe.has(slot) ? recipe.get(slot).getAsString() : "");
        String out = recipe.has("overrideOutputId") ? recipe.get("overrideOutputId").getAsString() : id;
        int count = recipe.has("count") ? recipe.get("count").getAsInt() : 1;
        return new Recipe(Kind.CRAFTING, "", in, List.of(out + ":" + count), List.of(), note, view.isEmpty() ? "" : out);
    }

    private static Recipe upgrade(JsonObject recipe) {
        List<String> in = new ArrayList<>(List.of(recipe.get("input").getAsString()));
        in.addAll(strings(recipe.getAsJsonArray("items")));
        List<String> lines = new ArrayList<>();
        long coins = recipe.get("coins").getAsLong();
        if (coins > 0) lines.add("Coins: " + String.format(Locale.ROOT, "%,d", coins));
        if (recipe.get("time").getAsLong() > 0) lines.add("Time: " + time(recipe.get("time").getAsLong()));
        return new Recipe(Kind.UPGRADE, "", in, List.of(recipe.get("output").getAsString()), List.of(), lines, "");
    }

    private static Recipe drops(String id, JsonObject recipe) {
        List<String> out = new ArrayList<>();
        List<String> chances = new ArrayList<>();
        for (JsonElement each : recipe.getAsJsonArray("drops")) {
            JsonObject drop = each.getAsJsonObject();
            out.add(drop.get("id").getAsString());
            chances.add(drop.has("chance") ? drop.get("chance").getAsString() : "");
        }
        List<String> lines = new ArrayList<>();
        if (recipe.has("name")) lines.add(recipe.get("name").getAsString() + (recipe.has("level") ? " §7Lvl " + recipe.get("level").getAsInt() : ""));
        if (recipe.has("extra")) recipe.getAsJsonArray("extra").forEach(line -> lines.add(line.getAsString()));
        return new Recipe(Kind.DROPS, id, List.of(), out, chances, lines, "");
    }

    //constants/essencecosts.json: one recipe for every star of every item
    public static List<Recipe> essence(JsonObject costs) {
        List<Recipe> found = new ArrayList<>();
        for (Map.Entry<String, JsonElement> entry : costs.entrySet()) {
            if (!(entry.getValue() instanceof JsonObject item) || !(item.get("type") instanceof JsonPrimitive type) || !type.isString()) continue;
            if (item.has("items") && !item.get("items").isJsonObject()) continue;
            String essence = "ESSENCE_" + type.getAsString().toUpperCase(Locale.ROOT) + ":";
            JsonObject extra = item.has("items") ? item.getAsJsonObject("items") : new JsonObject();
            for (String star : item.keySet()) {
                if (star.isEmpty() || !star.chars().allMatch(Character::isDigit)) continue;
                if (!(item.get(star) instanceof JsonPrimitive cost) || !cost.getAsString().matches("[0-9]{1,9}")) continue;
                List<String> in = new ArrayList<>(List.of(essence + cost.getAsString()));
                if (extra.has(star)) {
                    if (!(extra.get(star) instanceof JsonArray items) || items.asList().stream().anyMatch(token -> !token.isJsonPrimitive())) continue;
                    in.addAll(strings(items));
                }
                found.add(new Recipe(Kind.ESSENCE, "", in, List.of(entry.getKey() + ":1"), List.of(), List.of("Upgrade to star " + star), ""));
            }
        }
        return found;
    }

    private static List<String> strings(Iterable<JsonElement> array) {
        List<String> list = new ArrayList<>();
        for (JsonElement each : array) list.add(each.getAsString());
        return list;
    }

    private static String time(long seconds) {
        long days = seconds / 86400, hours = seconds / 3600 % 24, minutes = seconds / 60 % 60;
        String text = (days > 0 ? days + "d " : "") + (hours > 0 ? hours + "h " : "") + (minutes > 0 ? minutes + "m " : "");
        return text.isEmpty() ? seconds + "s" : text.trim();
    }
}
