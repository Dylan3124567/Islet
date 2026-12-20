package dylan.islet.guide;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dylan.islet.SkyItem;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.Font;

//tables made from the repo constants, so the numbers are never typed by hand
public class Gen {
    public static List<Box> of(Font font, Book book, JsonObject block, int width) {
        Library lib = book.lib();
        String what = block.get("what").getAsString();
        List<String> head;
        List<List<String>> rows = new ArrayList<>();
        switch (what) {
            case "skillxp" -> {
                head = cols("gen.level", "gen.xp", "gen.total", "gen.level", "gen.xp", "gen.total");
                JsonArray xp = lib.constant("leveling").getAsJsonArray("leveling_xp");
                long[] total = new long[xp.size() + 1];
                for (int i = 0; i < xp.size(); i++) total[i + 1] = total[i] + xp.get(i).getAsLong();
                int half = (xp.size() + 1) / 2;
                for (int i = 0; i < half; i++) {
                    List<String> row = new ArrayList<>(List.of(String.valueOf(i + 1), L.coins(xp.get(i).getAsLong()), L.coins(total[i + 1])));
                    int j = i + half;
                    if (j < xp.size()) row.addAll(List.of(String.valueOf(j + 1), L.coins(xp.get(j).getAsLong()), L.coins(total[j + 1])));
                    else row.addAll(List.of("", "", ""));
                    rows.add(row);
                }
            }
            case "slayerxp" -> {
                JsonObject slayers = lib.constant("leveling").getAsJsonObject("slayer_xp");
                List<String> names = new ArrayList<>(slayers.keySet());
                head = new ArrayList<>(List.of(L.t("gen.level")));
                for (String name : names) head.add(pretty(name));
                for (int level = 0; level < 9; level++) {
                    List<String> row = new ArrayList<>(List.of(String.valueOf(level + 1)));
                    for (String name : names) {
                        JsonArray list = slayers.getAsJsonArray(name);
                        row.add(level < list.size() ? L.coins(list.get(level).getAsLong()) : "-");
                    }
                    rows.add(row);
                }
            }
            case "slayercost" -> {
                head = cols("gen.tier", "gen.coins");
                JsonArray cost = lib.constant("misc").getAsJsonArray("slayer_cost");
                for (int i = 0; i < cost.size(); i++) rows.add(List.of(String.valueOf(i + 1), L.coins(cost.get(i).getAsLong())));
            }
            case "trophyfish" -> {
                head = cols("gen.fish", "gen.bronze", "gen.silver", "gen.gold", "gen.diamond");
                JsonObject fish = lib.constant("trophyfish");
                for (String name : fish.keySet()) {
                    JsonArray tiers = fish.getAsJsonArray(name);
                    List<String> row = new ArrayList<>(List.of(trophy(lib, name)));
                    for (JsonElement tier : tiers) row.add(tier.getAsString());
                    rows.add(row);
                }
            }
            case "gardenxp" -> {
                head = cols("gen.level", "gen.xp");
                JsonArray xp = lib.constant("garden").getAsJsonArray("garden_exp");
                for (int i = 0; i < xp.size(); i++) rows.add(List.of(String.valueOf(i + 1), L.coins(xp.get(i).getAsLong())));
            }
            case "petrarity" -> {
                head = cols("gen.rarity", "gen.petOffset", "gen.petScore");
                JsonObject offset = lib.constant("pets").getAsJsonObject("pet_rarity_offset");
                JsonObject score = lib.constant("bonuses").getAsJsonObject("pet_value");
                for (String rarity : offset.keySet()) {
                    if (!score.has(rarity)) continue;
                    rows.add(List.of(pretty(rarity), offset.get(rarity).getAsString(), score.get(rarity).getAsString()));
                }
            }
            case "essence" -> {
                head = cols("gen.star", "gen.essence", "gen.extra");
                String id = block.get("id").getAsString();
                JsonObject item = lib.constant("essencecosts").getAsJsonObject(id);
                if (item == null) return List.of();
                for (String key : item.keySet()) {
                    if (!key.chars().allMatch(Character::isDigit)) continue;
                    String extra = "";
                    if (item.has("items") && item.getAsJsonObject("items").has(key)) {
                        List<String> parts = new ArrayList<>();
                        for (JsonElement each : item.getAsJsonObject("items").getAsJsonArray(key)) parts.add(Ways.token(lib, each.getAsString()));
                        extra = String.join(", ", parts);
                    }
                    rows.add(List.of(key, item.get(key).getAsString() + " " + item.get("type").getAsString(), extra));
                }
                List<Box> boxes = new ArrayList<>();
                boxes.add(new Flow(font, L.t("gen.essenceFor", "[[" + id + "]]"), width, Look.HEAD));
                if (!rows.isEmpty()) boxes.add(new Table(font, head, rows, width));
                return boxes;
            }
            case "gemstones" -> {
                head = cols("gen.gem", "gen.stat", "gen.rough", "gen.perfect");
                JsonObject types = lib.constant("gemstones").getAsJsonObject("gemstoneTypes");
                for (String name : types.keySet()) {
                    JsonObject gem = types.getAsJsonObject(name);
                    JsonObject stats = gem.getAsJsonObject("stats");
                    rows.add(List.of(pretty(name), gem.get("statName").getAsString(), range(stats.getAsJsonObject("ROUGH")), range(stats.getAsJsonObject("PERFECT"))));
                }
            }
            case "hotm" -> {
                head = cols("gen.perk", "gen.maxLevel", "gen.powder");
                JsonObject perks = lib.constant("hotmlayout").getAsJsonObject("hotm").getAsJsonObject("perks");
                for (String key : perks.keySet()) {
                    JsonObject perk = perks.getAsJsonObject(key);
                    if (!perk.has("name") || !perk.has("maxLevel")) continue;
                    rows.add(List.of(Info.plain(perk.get("name").getAsString()), perk.get("maxLevel").getAsString(), perk.has("powder") ? pretty(perk.get("powder").getAsString()) : "-"));
                }
            }
            case "bestiary" -> {
                JsonObject brackets = lib.constant("bestiary").getAsJsonObject("brackets");
                head = new ArrayList<>(List.of(L.t("gen.tier")));
                for (int b = 1; b <= 8; b++) head.add("#" + b);
                int tiers = brackets.getAsJsonArray("1").size();
                for (int t = 0; t < tiers; t++) {
                    List<String> row = new ArrayList<>(List.of(String.valueOf(t + 1)));
                    for (int b = 1; b <= 8; b++) row.add(brackets.has(String.valueOf(b)) ? L.compact(brackets.getAsJsonArray(String.valueOf(b)).get(t).getAsLong()) : "-");
                    rows.add(row);
                }
            }
            case "fairysouls" -> {
                head = cols("gen.place", "gen.souls");
                JsonObject souls = lib.constant("fairy_souls");
                for (String key : souls.keySet()) {
                    if (key.equals("//") || key.equals("Max Souls") || !souls.get(key).isJsonPrimitive()) continue;
                    rows.add(List.of(Place.area(lib, key), souls.get(key).getAsString()));
                }
                rows.add(List.of(L.t("gen.all"), souls.get("Max Souls").getAsString()));
            }
            default -> {
                return List.of();
            }
        }
        return List.of(new Table(font, head, rows, width));
    }

    private static List<String> cols(String... keys) {
        List<String> list = new ArrayList<>();
        for (String key : keys) list.add(L.t(key));
        return list;
    }

    private static String range(JsonObject by) {
        List<String> parts = new ArrayList<>();
        for (SkyItem.Rarity rarity : List.of(SkyItem.Rarity.COMMON, SkyItem.Rarity.MYTHIC)) if (by.has(rarity.name())) parts.add(by.get(rarity.name()).getAsString());
        return String.join(" - ", parts);
    }

    private static String trophy(Library lib, String id) {
        Info info = lib.items.get(id + "_BRONZE");
        return info == null ? pretty(id) : info.name.replace(" (Bronze)", "").replace("Bronze", "").trim();
    }

    //SULPHUR_SKITTER becomes Sulphur Skitter
    static String pretty(String id) {
        StringBuilder text = new StringBuilder();
        for (String word : id.toLowerCase(Locale.ROOT).split("_")) {
            if (word.isEmpty()) continue;
            text.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1)).append(' ');
        }
        return text.toString().trim();
    }
}
