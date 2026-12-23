package dylan.islet.guide;

import dylan.islet.items.Recipe;
import dylan.islet.items.Recipe.Kind;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.gui.Font;

//every way to get an item, drawn: the crafting grid, forge slots, shop and drop tables
public class Ways {
    private static final Pattern LEVEL = Pattern.compile("Lvl (\\d+)");
    private static final int MORE = 40;

    public static List<Box> of(Font font, Book book, String id, int width) {
        Library lib = book.lib();
        List<Recipe> all = new ArrayList<>(lib.made(id));
        all.sort(Comparator.comparingInt(recipe -> recipe.kind().ordinal()));
        List<Box> boxes = new ArrayList<>();
        for (var route : lib.sources.get(id)) {
            switch (route.method()) {
                case "crafting", "forge", "shop", "drops", "upgrade" -> { } //Detailed recipes below.
                case "trade" -> {
                    if (all.stream().noneMatch(recipe -> recipe.kind() == Kind.TRADE)) boxes.add(new Flow(font, L.t("source.trade"), width, Look.GOOD));
                }
                default -> boxes.add(new Flow(font, Markup.LANG + route.label().getString() + Markup.LANG_END, width, Look.GOOD));
            }
        }
        List<Recipe> shops = new ArrayList<>(), drops = new ArrayList<>(), trades = new ArrayList<>(), upgrades = new ArrayList<>(), stars = new ArrayList<>();
        int crafts = 0;
        for (Recipe recipe : all) {
            switch (recipe.kind()) {
                case CRAFTING -> {
                    if (crafts++ < 4) boxes.add(grid(font, lib, recipe, width));
                }
                case FORGE -> boxes.add(forge(font, recipe, width));
                case SHOP -> shops.add(recipe);
                case DROPS -> drops.add(recipe);
                case TRADE -> trades.add(recipe);
                case UPGRADE -> upgrades.add(recipe);
                case ESSENCE -> stars.add(recipe);
            }
        }
        if (crafts > 4) boxes.add(new Flow(font, L.t("way.moreRecipes", crafts - 4), width, Look.DIM));
        if (!shops.isEmpty()) boxes.addAll(shop(font, lib, shops, id, width));
        if (!drops.isEmpty()) boxes.addAll(drops(font, lib, drops, id, width));
        if (!trades.isEmpty()) boxes.addAll(simple(font, lib, "way.trade", List.of("way.cost", "way.gets"), trades, width));
        if (!upgrades.isEmpty()) boxes.addAll(simple(font, lib, "way.upgrade", List.of("way.cost", "way.gets"), upgrades, width));
        if (!stars.isEmpty()) boxes.addAll(stars(font, lib, stars, width));
        return boxes;
    }

    //"16x [[ENCHANTED_DIAMOND]]", or the coins written out
    public static String token(Library lib, String token) {
        String id = Library.base(token);
        int count = Library.count(token);
        if (id.equals("SKYBLOCK_COIN")) return L.t("coins", L.coins(token.equals(id) ? 1 : (long) Double.parseDouble(token.substring(id.length() + 1))));
        String name = lib.items.containsKey(id) ? "[[" + id + "]]" : id;
        return count > 1 ? count + "x " + name : name;
    }

    static String tokens(Library lib, List<String> list) {
        List<String> parts = new ArrayList<>();
        for (String each : list) if (!each.isEmpty()) parts.add(token(lib, each));
        return String.join(", ", parts);
    }

    private static Box grid(Font font, Library lib, Recipe recipe, int width) {
        Canvas canvas = new Canvas();
        canvas.put(0, 0, new Flow(font, "**" + L.t("way.craft") + "**", width, Look.HEAD));
        for (int i = 0; i < 9; i++) if (!recipe.in().get(i).isEmpty()) canvas.slot(6 + i % 3 * Canvas.STEP, 16 + i / 3 * Canvas.STEP, recipe.in().get(i));
        canvas.arrow(74, 16 + Canvas.STEP + 5);
        canvas.slot(98, 16 + Canvas.STEP + 1, recipe.out().get(0));
        //what it requires is already on top of the page
        int count = Library.count(recipe.out().get(0));
        if (count > 1) canvas.put(126, 18, new Flow(font, L.t("way.makes", count), Math.max(60, width - 130), Look.DIM));
        canvas.height = 16 + 3 * Canvas.STEP + 2;
        return canvas;
    }

    private static Box forge(Font font, Recipe recipe, int width) {
        Canvas canvas = new Canvas();
        canvas.put(0, 0, new Flow(font, "**" + L.t("way.forge") + "**", width, Look.HEAD));
        int x = 6, y = 16;
        for (String in : recipe.in()) {
            if (x + Canvas.SLOT > width) {
                x = 6;
                y += Canvas.STEP;
            }
            canvas.slot(x, y, in);
            x += Canvas.STEP;
        }
        if (x + 90 > width) {
            x = 6;
            y += Canvas.STEP;
        }
        canvas.arrow(x + 2, y + 5);
        canvas.slot(x + 22, y, recipe.out().get(0));
        int ty = y + 4;
        for (String line : recipe.lines()) {
            Flow flow = new Flow(font, line, Math.max(40, width - x - 50), Look.DIM);
            canvas.put(x + 46, ty, flow);
            ty += flow.height;
        }
        canvas.height = Math.max(y + Canvas.SLOT + 2, ty);
        return canvas;
    }

    private static List<Box> shop(Font font, Library lib, List<Recipe> recipes, String id, int width) {
        List<List<String>> rows = new ArrayList<>();
        for (Recipe recipe : recipes.subList(0, Math.min(MORE, recipes.size()))) {
            Info npc = lib.items.get(recipe.source());
            String who = npc == null ? recipe.source() : "[[" + npc.id + "]]";
            rows.add(List.of(who, npc == null ? "" : Place.of(lib, npc), tokens(lib, recipe.in())));
        }
        return withTitle(font, "way.shop", L.t("way.shopHead"), List.of(L.t("way.seller"), L.t("way.where"), L.t("way.cost")), rows, width);
    }

    private static List<Box> drops(Font font, Library lib, List<Recipe> recipes, String id, int width) {
        List<List<String>> rows = new ArrayList<>();
        for (Recipe recipe : recipes.subList(0, Math.min(MORE, recipes.size()))) {
            Info mob = lib.items.get(recipe.source());
            String chance = "";
            for (int i = 0; i < recipe.out().size(); i++) if (Library.base(recipe.out().get(i)).equals(id)) chance = recipe.chances().get(i);
            String level = "";
            if (!recipe.lines().isEmpty()) {
                Matcher found = LEVEL.matcher(Info.plain(recipe.lines().get(0)));
                if (found.find()) level = found.group(1);
            }
            rows.add(List.of(mob == null ? recipe.source() : "[[" + mob.id + "]]", level.isEmpty() ? "-" : level, mob == null ? "" : Place.area(lib, mob.panorama), chance.isEmpty() ? "-" : chance));
        }
        return withTitle(font, "way.drop", L.t("way.dropHead"), List.of(L.t("way.mob"), L.t("way.level"), L.t("way.where"), L.t("way.chance")), rows, width);
    }

    private static List<Box> simple(Font font, Library lib, String title, List<String> heads, List<Recipe> recipes, int width) {
        List<List<String>> rows = new ArrayList<>();
        for (Recipe recipe : recipes.subList(0, Math.min(MORE, recipes.size()))) {
            String cost = tokens(lib, recipe.in());
            if (!recipe.lines().isEmpty()) cost += ", " + String.join(", ", recipe.lines());
            rows.add(List.of(cost, tokens(lib, recipe.out())));
        }
        return withTitle(font, title, L.t(title), heads.stream().map(L::t).toList(), rows, width);
    }

    private static List<Box> stars(Font font, Library lib, List<Recipe> recipes, int width) {
        List<List<String>> rows = new ArrayList<>();
        for (Recipe recipe : recipes) {
            String line = recipe.lines().isEmpty() ? "" : recipe.lines().get(0);
            rows.add(List.of(line.replace("Upgrade to star ", ""), tokens(lib, recipe.in())));
        }
        return withTitle(font, "way.stars", L.t("way.stars"), List.of(L.t("way.star"), L.t("way.cost")), rows, width);
    }

    private static List<Box> withTitle(Font font, String key, String title, List<String> head, List<List<String>> rows, int width) {
        List<Box> list = new ArrayList<>();
        list.add(new Flow(font, "**" + title + "**", width, Look.HEAD));
        list.add(new Table(font, head, rows, width));
        return list;
    }
}
