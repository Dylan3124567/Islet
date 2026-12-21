package dylan.islet.guide;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dylan.islet.SkyItem;
import dylan.islet.items.Recipe;
import dylan.islet.items.Recipe.Kind;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.client.gui.Font;

//the page of one item, mob or npc: what it is, every way to get it, what it is for, where it goes next
public class ItemPage {
    private static final int USES = 60;
    private static final List<String> TRADED = List.of("SWORD", "LONGSWORD", "BOW", "WAND", "AXE", "PICKAXE", "DRILL", "HELMET", "CHESTPLATE", "LEGGINGS", "BOOTS", "ACCESSORY", "NECKLACE", "CLOAK", "BELT", "GLOVES", "BRACELET", "PET", "ROD");

    private final Font font;
    private final Book book;
    private final Library lib;
    private final Info info;
    private final int width;
    private final List<Box> boxes = new ArrayList<>();

    public static List<Box> build(Font font, Book book, String id, int width) {
        Info info = book.lib().items.get(id);
        if (info == null) return List.of(new Flow(font, L.t("item.unknown", id), width, Look.WARN));
        ItemPage page = new ItemPage(font, book, info, width);
        page.fill();
        return page.boxes;
    }

    private ItemPage(Font font, Book book, Info info, int width) {
        this.font = font;
        this.book = book;
        this.lib = book.lib();
        this.info = info;
        this.width = width;
    }

    private void fill() {
        boxes.add(trail());
        boxes.add(head());
        if (!info.npc()) boxes.add(new Lore(font, Icons.of(info.id), width, SkyItem.Rarity.values()[info.rarity].color));
        if (info.npc()) NpcPage.fill(font, book, info, width, boxes);
        else if (info.mob()) mob();
        else advice();
        if (!info.npc()) ways();
        uses();
        path();
        mentions();
        wiki();
    }

    private Box trail() {
        String stage = book.doc().order().get(Math.min(info.stage, book.doc().order().size() - 1));
        return new Flow(font, L.t("item.trail", "[[#items_" + stage + "|" + Markup.plain(L.t("stage.items", book.doc().chapters.get(stage).title())) + "]]"), width, Look.DIM);
    }

    private Box head() {
        List<Box> column = new ArrayList<>();
        int color = SkyItem.Rarity.values()[info.rarity].color | 0xFF000000;
        column.add(new Flow(font, "**" + info.name.replace("[", "(") + "**", width - Portrait.SIZE - 8, info.rarity == 0 ? Look.BOLD : color));
        String kind = info.npc() ? L.p("item.npc") : info.mob() ? L.p("item.mob") : SkyItem.Rarity.values()[info.rarity].name().replace('_', ' ') + " " + info.kind;
        column.add(new Flow(font, kind.trim(), width - Portrait.SIZE - 8, Look.DIM));
        String chapter = book.doc().order().get(Math.min(info.stage, book.doc().order().size() - 1));
        column.add(new Flow(font, L.t("item.stage", "[[#" + chapter + "|" + book.doc().chapters.get(chapter).title() + "]]"), width - Portrait.SIZE - 8, Look.TEXT));
        if (lib.bazaar.contains(info.id)) column.add(new Flow(font, L.t("item.bazaar"), width - Portrait.SIZE - 8, Look.GOOD));
        else if (TRADED.contains(info.kind)) column.add(new Flow(font, L.t("item.auction"), width - Portrait.SIZE - 8, Look.DIM));
        return new Beside(new Portrait(info.id), Portrait.SIZE, column, 8);
    }

    //one sentence of how a player at this stage would get it
    private void advice() {
        String text = adviceText();
        boxes.add(new Hint(font, "info", text, width));
    }

    private String adviceText() {
        List<Recipe> made = lib.made(info.id);
        for (Kind kind : List.of(Kind.SHOP, Kind.CRAFTING, Kind.FORGE, Kind.DROPS, Kind.TRADE)) {
            for (Recipe recipe : made) {
                if (recipe.kind() != kind) continue;
                switch (kind) {
                    case SHOP -> {
                        Info npc = lib.items.get(recipe.source());
                        if (npc != null && !recipe.in().isEmpty()) return L.t("advice.shop", "[[" + npc.id + "]]", Place.of(lib, npc), Ways.tokens(lib, recipe.in()));
                    }
                    case CRAFTING -> {
                        return L.t("advice.craft", ingredients(recipe));
                    }
                    case FORGE -> {
                        return L.t("advice.forge", ingredients(recipe));
                    }
                    case DROPS -> {
                        Info mob = lib.items.get(recipe.source());
                        if (mob != null) return L.t("advice.drop", "[[" + mob.id + "]]", Place.area(lib, mob.panorama));
                    }
                    default -> {
                        return L.t("advice.trade", ingredients(recipe));
                    }
                }
            }
        }
        if (made.stream().anyMatch(recipe -> recipe.kind() == Kind.ESSENCE || recipe.kind() == Kind.UPGRADE)) return L.t("advice.upgrade");
        return L.t("advice.none");
    }

    private String ingredients(Recipe recipe) {
        Set<String> ids = new LinkedHashSet<>();
        for (String token : recipe.in()) if (!token.isEmpty() && lib.items.containsKey(Library.base(token))) ids.add(Library.base(token));
        List<String> parts = new ArrayList<>();
        for (String id : ids) {
            if (parts.size() == 4) break;
            parts.add("[[" + id + "]]");
        }
        return String.join(", ", parts) + (ids.size() > 4 ? ", ..." : "");
    }

    private void mob() {
        boxes.add(new Heading(font, L.p("item.drops"), width, false));
        List<List<String>> rows = new ArrayList<>();
        for (Recipe recipe : info.own) {
            if (recipe.kind() != Kind.DROPS) continue;
            for (int i = 0; i < recipe.out().size(); i++) {
                String chance = recipe.chances().get(i);
                rows.add(List.of(Ways.token(lib, recipe.out().get(i)), chance.isEmpty() ? "-" : chance));
            }
            for (String line : recipe.lines()) if (!Info.plain(line).isBlank()) boxes.add(new Flow(font, Info.plain(line), width, Look.DIM));
        }
        if (!rows.isEmpty()) boxes.add(new Table(font, List.of(L.t("way.item"), L.t("way.chance")), rows, width));
        if (!info.slayer.isEmpty()) boxes.add(new Flow(font, L.t("item.slayer", slayer(info.slayer)), width, Look.WARN));
    }

    private void ways() {
        List<Box> ways = Ways.of(font, book, info.id, width);
        if (!info.craftText.isEmpty()) ways.add(0, new Flow(font, L.t("item.needs", info.craftText.replaceFirst("^Requires:? ", "")), width, Look.WARN));
        if (!info.slayer.isEmpty() && !info.mob()) ways.add(0, new Flow(font, L.t("item.slayer", slayer(info.slayer)), width, Look.WARN));
        if (ways.isEmpty()) {
            if (info.npc() || info.mob()) return;
            boxes.add(new Heading(font, L.p("item.howHead"), width, false));
            boxes.add(new Flow(font, L.t("item.nodata"), width, Look.TEXT));
            return;
        }
        boxes.add(new Heading(font, L.p("item.howHead"), width, false));
        for (Box way : ways) boxes.add(way);
    }

    //SPIDER_7 reads as Spider Slayer 7
    private static String slayer(String requirement) {
        int cut = requirement.lastIndexOf('_');
        return cut < 0 ? requirement : requirement.substring(0, cut).replace('_', ' ').toLowerCase(java.util.Locale.ROOT) + " " + requirement.substring(cut + 1);
    }

    private void uses() {
        Set<String> outputs = new LinkedHashSet<>();
        for (Recipe recipe : lib.used(info.id)) {
            for (String out : recipe.out()) {
                String id = Library.base(out);
                if (!id.equals(info.id) && lib.items.containsKey(id)) outputs.add(id);
            }
        }
        if (outputs.isEmpty()) return;
        List<String> ids = new ArrayList<>(outputs);
        ids.sort((a, b) -> Integer.compare(lib.items.get(a).stage, lib.items.get(b).stage));
        boxes.add(new Heading(font, L.p("item.usedHead"), width, false));
        boxes.add(new Flow(font, L.t("item.usedCount", ids.size()), width, Look.DIM));
        boxes.add(new Gallery(font, lib, ids.subList(0, Math.min(USES, ids.size())), width));
        if (ids.size() > USES) boxes.add(new Flow(font, L.t("item.usedMore", ids.size() - USES), width, Look.DIM));
    }

    //the next and the earlier tiers of the same thing, from constants/parents.json
    private void path() {
        JsonObject parents = lib.constant("parents");
        List<String> chain = new ArrayList<>(List.of(info.id));
        for (int i = 0; i < 8; i++) {
            String next = first(parents, chain.get(chain.size() - 1));
            if (next == null || chain.contains(next)) break;
            chain.add(next);
        }
        for (int i = 0; i < 8; i++) {
            String before = before(parents, chain.get(0));
            if (before == null || chain.contains(before)) break;
            chain.add(0, before);
        }
        if (chain.size() < 2) return;
        boxes.add(new Heading(font, L.p("item.pathHead"), width, false));
        List<String> parts = new ArrayList<>();
        for (String id : chain) parts.add(id.equals(info.id) ? "**" + info.name.replace("[", "(") + "**" : "[[" + id + "]]");
        boxes.add(new Flow(font, String.join(" \u2192 ", parts), width, Look.TEXT));
    }

    private String first(JsonObject parents, String id) {
        if (!parents.has(id)) return null;
        JsonArray list = parents.getAsJsonArray(id);
        for (JsonElement each : list) if (lib.items.containsKey(each.getAsString())) return each.getAsString();
        return null;
    }

    private String before(JsonObject parents, String id) {
        for (String key : parents.keySet()) {
            if (!lib.items.containsKey(key)) continue;
            for (JsonElement each : parents.getAsJsonArray(key)) if (each.getAsString().equals(id)) return key;
        }
        return null;
    }

    private void mentions() {
        List<Doc.Page> pages = book.doc().mentions.getOrDefault(info.id, List.of());
        if (pages.isEmpty()) return;
        boxes.add(new Heading(font, L.p("item.guideHead"), width, false));
        List<String> links = new ArrayList<>();
        for (Doc.Page page : pages) links.add("[[#" + page.id() + "]]");
        boxes.add(new Flow(font, String.join(", ", links.subList(0, Math.min(links.size(), 20))), width, Look.TEXT));
    }

    private void wiki() {
        String url = "https://hypixelskyblock.minecraft.wiki/w/" + URLEncoder.encode(info.name.replace(' ', '_'), StandardCharsets.UTF_8);
        try {
            URI link = URI.create(info.wiki);
            if ("https".equalsIgnoreCase(link.getScheme()) && link.getHost() != null) url = info.wiki;
        } catch (IllegalArgumentException ignored) { } //Use the item name when the repository link is malformed.
        Canvas canvas = new Canvas();
        Flow link = new Flow(font, L.t("item.wiki"), width, Look.LINK);
        canvas.put(0, 4, link);
        canvas.hot(0, 4, width, Flow.LINE, "url:" + url, "");
        canvas.height = Flow.LINE + 8;
        boxes.add(canvas);
    }
}
