package dylan.islet.guide;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dylan.islet.SkyItem;
import dylan.islet.items.Recipe;
import dylan.islet.items.Recipes;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

//what the guide knows about one repo item, read straight from its json so nothing here needs minecraft
public class Info {
    private static final Pattern CODES = Pattern.compile("§.");

    public final String id, name, kind, island, panorama, slayer, wiki, craftText;
    public final int rarity, x, y, z;
    public final List<String> lore = new ArrayList<>();
    public final List<Recipe> own;
    public int stage, keyword; //keyword is the stage the lore talks about, used when nothing says where the item comes from

    private Info(String id, JsonObject json) {
        this.id = id;
        name = plain(json.get("displayname").getAsString()).replace("[Lvl {LVL}] ", "");
        for (JsonElement line : json.getAsJsonArray("lore")) lore.add(plain(line.getAsString()));
        String last = rarityLine();
        SkyItem.Rarity found = last.isEmpty() ? null : SkyItem.rarity(last);
        rarity = found == null ? 0 : found.ordinal();
        String after = found == null ? "" : last.substring(Math.min(last.length(), found.name().length() + 1)).trim();
        kind = after.substring(after.lastIndexOf(' ') + 1);

        island = json.has("island") ? json.get("island").getAsString() : "";
        x = json.has("x") ? json.get("x").getAsInt() : 0;
        y = json.has("y") ? json.get("y").getAsInt() : 0;
        z = json.has("z") ? json.get("z").getAsInt() : 0;
        slayer = json.has("slayer_req") ? json.get("slayer_req").getAsString() : "";
        craftText = json.has("crafttext") ? plain(json.get("crafttext").getAsString()) : "";
        wiki = json.has("info") && json.getAsJsonArray("info").size() > 0 ? json.getAsJsonArray("info").get(0).getAsString() : "";
        own = Recipes.read(id, json);
        panorama = panorama(json);
    }

    public static Info of(String id, JsonObject json) {
        return new Info(id, json);
    }

    public boolean npc() {
        return !island.isEmpty();
    }

    //its recipe list has drops, so this is a mob
    public boolean mob() {
        return own.stream().anyMatch(recipe -> recipe.kind() == Recipe.Kind.DROPS);
    }

    public boolean placed() {
        return x != 0 || y != 0 || z != 0;
    }

    public static String plain(String text) {
        return CODES.matcher(text).replaceAll("");
    }

    private String rarityLine() {
        for (int i = lore.size() - 1; i >= 0; i--) {
            String line = lore.get(i).trim();
            if (line.startsWith("a ")) line = line.substring(2);
            if (SkyItem.rarity(line) != null) return line;
        }
        return "";
    }

    private static String panorama(JsonObject json) {
        if (!json.has("recipes")) return "";
        for (JsonElement each : json.getAsJsonArray("recipes")) {
            JsonObject recipe = each.getAsJsonObject();
            if (recipe.has("panorama")) return recipe.get("panorama").getAsString();
        }
        return "";
    }
}
