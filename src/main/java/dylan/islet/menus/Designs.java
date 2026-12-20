package dylan.islet.menus;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dylan.islet.Islet;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

//the json files in assets/islet/menus. roles.json says which items are buttons like Close, the rest are layouts
public class Designs {
    public record Role(String role, Pattern item, Pattern name, String label) {
    }

    //a menu has to have this many slots that fit, so one title can mean different menus
    public record When(Pattern name, Pattern lore, int min) {
        boolean holds(List<Cell> cells) {
            int found = 0;
            for (Cell cell : cells) {
                if (cell.air() || name != null && !name.matcher(cell.name()).find()) continue;
                if (lore == null || cell.lore().stream().anyMatch(line -> lore.matcher(line.trim()).find())) found++;
            }
            return found >= min;
        }
    }

    public record Design(Pattern title, List<When> when, JsonObject spec) {
    }

    private static List<Role> roles = List.of();
    private static List<Design> designs = List.of();

    public static void load(Map<String, JsonObject> files) {
        List<Design> loaded = new ArrayList<>();
        for (var file : files.entrySet()) {
            try {
                if (file.getKey().equals("roles")) roles = readRoles(file.getValue().getAsJsonArray("roles"));
                else loaded.add(new Design(Pattern.compile(file.getValue().get("title").getAsString()), conditions(file.getValue()), file.getValue()));
            } catch (RuntimeException e) {
                Islet.LOG.warn("couldnt read the menu layout " + file.getKey(), e);
            }
        }
        designs = loaded;
    }

    private static List<When> conditions(JsonObject spec) {
        List<When> list = new ArrayList<>();
        if (!spec.has("when")) return list;
        for (JsonElement element : spec.getAsJsonArray("when")) {
            JsonObject when = element.getAsJsonObject();
            Pattern name = when.has("name") ? Pattern.compile(when.get("name").getAsString()) : null;
            Pattern lore = when.has("lore") ? Pattern.compile(when.get("lore").getAsString()) : null;
            list.add(new When(name, lore, when.has("min") ? when.get("min").getAsInt() : 1));
        }
        return list;
    }

    private static List<Role> readRoles(JsonArray array) {
        List<Role> list = new ArrayList<>();
        for (JsonElement element : array) {
            JsonObject role = element.getAsJsonObject();
            String label = role.has("label") ? role.get("label").getAsString() : "";
            list.add(new Role(role.get("role").getAsString(), Pattern.compile(role.get("item").getAsString()), Pattern.compile(role.get("name").getAsString()), label));
        }
        return list;
    }

    public static Role role(Cell cell) {
        if (cell.air() || cell.blank()) return null;
        for (Role role : roles) {
            if (role.item.matcher(cell.item()).find() && role.name.matcher(cell.name()).find()) return role;
        }
        return null;
    }

    public static Design find(String title, List<Cell> cells) {
        for (Design design : designs) {
            if (design.title.matcher(title).find() && design.when.stream().allMatch(when -> when.holds(cells))) return design;
        }
        return null;
    }
}
