package dylan.islet.menus;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import net.minecraft.resources.Identifier;

//an item that only stands in for an empty slot, so it is drawn as the empty slot it means
public record Rule(Pattern item, Pattern name, Pattern lore, Identifier icon, boolean dim) {
    public static List<Rule> read(JsonObject spec) {
        List<Rule> rules = new ArrayList<>();
        if (!spec.has("placeholders")) return rules;
        for (JsonElement element : spec.getAsJsonArray("placeholders")) {
            JsonObject rule = element.getAsJsonObject();
            Pattern item = rule.has("item") ? Pattern.compile(rule.get("item").getAsString()) : null;
            Pattern name = rule.has("name") ? Pattern.compile(rule.get("name").getAsString()) : null;
            Pattern lore = rule.has("lore") ? Pattern.compile(rule.get("lore").getAsString()) : null;
            Identifier icon = rule.has("icon") ? Identifier.parse(rule.get("icon").getAsString()) : null;
            rules.add(new Rule(item, name, lore, icon, rule.has("dim") && rule.get("dim").getAsBoolean()));
        }
        return rules;
    }

    //first rule that fits wins
    public static void apply(List<Rule> rules, Cell cell, Place place) {
        for (Rule rule : rules) {
            if (rule.item != null && !rule.item.matcher(cell.item()).find()) continue;
            if (rule.name != null && !rule.name.matcher(cell.name()).find()) continue;
            if (rule.lore != null && cell.lore().stream().noneMatch(line -> rule.lore.matcher(line.trim()).find())) continue;
            place.hideItem = true;
            place.dim = rule.dim;
            place.icon = rule.icon;
            return;
        }
    }
}
