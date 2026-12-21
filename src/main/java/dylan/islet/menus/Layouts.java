package dylan.islet.menus;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dylan.islet.Islet;
import java.util.ArrayList;
import java.util.List;

//picks how a menu looks: its own layout, the cleaned up plain one, or null for the vanilla chest
public class Layouts {
    private static final JsonObject MORE = spec("{\"type\":\"cards\",\"title\":\"islet.menus.more\",\"columns\":2,\"fill\":true}");
    private static final JsonObject CARDS = spec("{\"columns\":2,\"fill\":true}");
    private static final JsonObject LIST = spec("{\"columns\":2,\"fill\":true,\"visible\":6}");
    private static final JsonObject REAL = spec("{\"real\":true}");
    private static final JsonObject TITLED = spec("{\"real\":true,\"title\":\"islet.menus.items\"}");

    private static JsonObject spec(String json) {
        return JsonParser.parseString(json).getAsJsonObject();
    }

    public static Layout pick(List<Cell> cells, String title, int screenWidth, int screenHeight, boolean own, boolean clean) {
        return pick(cells, title, screenWidth, screenHeight, own, clean, 0);
    }

    public static Layout pick(List<Cell> cells, String title, int screenWidth, int screenHeight, boolean own, boolean clean, int scroll) {
        if (own) {
            Designs.Design design = Designs.find(title, cells);
            Builder builder = new Builder(cells, title, screenWidth);
            builder.scroll = scroll;
            Layout layout = design == null ? null : design(design.spec(), builder, screenHeight);
            if (good(layout, cells, screenWidth, screenHeight, title)) return layout;
        }
        if (!clean) return null;
        Builder builder = new Builder(cells, title, screenWidth);
        builder.scroll = scroll;
        Layout layout = plain(builder, screenHeight);
        return good(layout, cells, screenWidth, screenHeight, title) ? layout : null;
    }

    private static boolean good(Layout layout, List<Cell> cells, int screenWidth, int screenHeight, String title) {
        if (layout == null) return false;
        // A decorative pane can look like an empty input. Keep the server's grid if the table changed.
        if (title.equals("Enchant Item")) {
            Place input = layout.places.get(19);
            if (cells.size() != 54 || input == null || !input.real || cells.get(19).pane() || !layout.showInventory()) return false;
        }
        String problem = layout.problem(cells);
        if (problem != null) Islet.LOG.warn("menu " + title + " fell back to a simpler layout: " + problem);
        return problem == null && layout.height <= screenHeight && layout.width <= screenWidth;
    }

    //every pane gone. buttons become cards, items the player owns and empty slots stay a grid, the rest goes in the footer. null when there are no panes to clean up
    public static Layout plain(Builder builder, int screenHeight) {
        if (!builder.hasChrome()) return null;
        List<Cell> bar = builder.takeBar();
        List<Cell> rest = builder.takeRest(true);
        List<Cell> items = rest.stream().filter(cell -> cell.air() || cell.real()).toList();
        List<Cell> buttons = rest.stream().filter(cell -> !cell.air() && !cell.real()).toList();
        List<Block> blocks = new ArrayList<>();
        if (!buttons.isEmpty()) builder.minWidth = 250;
        if (!buttons.isEmpty()) blocks.add(builder.block("cards", buttons.size() <= 6 ? CARDS : LIST, buttons));
        if (!items.isEmpty()) blocks.add(new Grid(buttons.isEmpty() ? REAL : TITLED, items));
        return builder.finish(blocks, bar, "true", screenHeight);
    }

    public static Layout design(JsonObject spec, Builder builder, int screenHeight) {
        try {
            if (spec.has("width")) builder.minWidth = spec.get("width").getAsInt();
            List<Block> blocks = new ArrayList<>();
            List<Cell> titled = spec.has("header") || spec.has("band") ? builder.takeTitled() : List.of();
            if (spec.has("band")) blocks.add(builder.band(spec.getAsJsonObject("band"), titled));
            else if (spec.has("header")) {
                if (!titled.isEmpty()) blocks.add(builder.block("cards", spec.getAsJsonObject("header"), titled));
            }
            if (spec.has("blocks")) {
                for (JsonElement element : spec.getAsJsonArray("blocks")) {
                    Block block = builder.make(element.getAsJsonObject());
                    if (block != null) blocks.add(block);
                }
            }
            List<Cell> bar = spec.has("bar") ? builder.takeBar() : List.of();
            List<Cell> rest = builder.takeRest(false);
            if (!rest.isEmpty()) {
                JsonObject more = spec.has("rest") ? spec.getAsJsonObject("rest") : MORE;
                blocks.add(builder.block(more.get("type").getAsString(), more, rest));
            }
            String inventory = spec.has("inventory") ? spec.get("inventory").getAsString() : "fit";
            return builder.finish(blocks, bar, inventory, screenHeight);
        } catch (RuntimeException e) {
            Islet.LOG.warn("couldnt build the layout for " + spec.get("title"), e);
            return null;
        }
    }
}
