package dylan.islet.items;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dylan.islet.SkyItem;
import java.util.Locale;
import java.util.Map;

//fills the {LVL} and stat holes in pet names and lore with the numbers from the top level
public class Pets {
    private final JsonObject nums;

    public Pets(JsonObject nums) {
        this.nums = nums;
    }

    //the pet id looks like ARMADILLO;1 where the number is the rarity
    public String fill(String id, String line) {
        int split = id.indexOf(';');
        if (split < 0 || !line.contains("{")) return line;
        JsonObject tiers = nums.has(id.substring(0, split)) ? nums.getAsJsonObject(id.substring(0, split)) : null;
        String rarity = SkyItem.Rarity.values()[Math.min(Integer.parseInt(id.substring(split + 1)), 5)].name();
        if (tiers == null || !tiers.has(rarity)) return line;

        JsonObject levels = tiers.getAsJsonObject(rarity);
        String top = "1";
        for (String level : levels.keySet()) if (level.chars().allMatch(Character::isDigit) && Integer.parseInt(level) > Integer.parseInt(top)) top = level;
        JsonObject best = levels.getAsJsonObject(top);

        line = line.replace("{LVL}", top);
        for (Map.Entry<String, JsonElement> stat : best.getAsJsonObject("statNums").entrySet()) {
            line = line.replace("{" + stat.getKey() + "}", number(stat.getValue().getAsDouble()));
        }
        int i = 0;
        for (JsonElement other : best.getAsJsonArray("otherNums")) line = line.replace("{" + i++ + "}", number(other.getAsDouble()));
        return line;
    }

    private static String number(double value) {
        if (value == Math.rint(value)) return Long.toString((long) value);
        return String.format(Locale.ROOT, "%.2f", value).replaceAll("0+$", "");
    }
}
