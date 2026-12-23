package dylan.islet.guide;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dylan.islet.SkyItem;
import dylan.islet.items.Recipe;
import dylan.islet.items.Recipe.Kind;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

//works out in which part of the game every item belongs: where it comes from, what its ingredients need, its rarity, and what its lore asks for
public class Stages {
    private static final Pattern NUMBER = Pattern.compile("(\\d+)\\s*$");
    private static final Pattern SKILL = Pattern.compile("(?i)requires?[^\\d]*(?:skill|level)\\D{0,3}(\\d+)");
    private static final int PASSES = 6;

    private record Keyword(Pattern re, int stage) {
    }

    public final List<String> order; //the journey chapters, first to last
    private final JsonObject rules;
    private final List<Keyword> keywords = new ArrayList<>();

    public Stages(List<String> order, JsonObject rules) {
        this.order = order;
        this.rules = rules;
        for (JsonElement each : rules.getAsJsonArray("keywords")) {
            JsonObject word = each.getAsJsonObject();
            keywords.add(new Keyword(Pattern.compile(word.get("re").getAsString()), at(word.get("stage").getAsString())));
        }
    }

    public static Stages load(List<String> order) {
        try (var in = new InputStreamReader(Stages.class.getResourceAsStream("/assets/islet/guide/stages.json"), StandardCharsets.UTF_8)) {
            return new Stages(order, JsonParser.parseReader(in).getAsJsonObject());
        } catch (java.io.IOException e) {
            throw new IllegalStateException(e);
        }
    }

    public int at(String stage) {
        int index = order.indexOf(stage);
        return index < 0 ? 0 : index;
    }

    //the stage an island belongs to
    public int island(String island) {
        JsonObject islands = rules.getAsJsonObject("islands");
        return islands.has(island) ? at(islands.get(island).getAsString()) : -1;
    }

    public void assign(Library library) {
        Map<String, Integer> own = new HashMap<>();
        for (Info info : library.items.values()) own.put(info.id, base(info));
        for (Info info : library.items.values()) info.stage = own.get(info.id);

        for (int pass = 0; pass < PASSES; pass++) {
            for (Info info : library.items.values()) {
                if (info.npc()) continue;
                int source = source(library, info);
                info.stage = Math.max(own.get(info.id), source < 0 ? info.keyword : source);
            }
        }
    }

    //what the item says about itself: the island it stands on, its rarity, its lore, its requirements
    private int base(Info info) {
        if (info.npc()) return Math.max(0, island(info.island));
        int stage = at(rules.getAsJsonObject("rarityFloor").get(SkyItem.Rarity.values()[info.rarity].name()).getAsString());
        if (!info.panorama.isEmpty() && island(info.panorama) >= 0) stage = Math.max(stage, island(info.panorama));
        String text = info.name + "\n" + String.join("\n", info.lore);
        info.keyword = 0;
        for (Keyword word : keywords) if (word.re.matcher(text).find()) info.keyword = Math.max(info.keyword, word.stage);
        stage = Math.max(stage, slayer(info.slayer));
        for (String line : info.lore) {
            var found = SKILL.matcher(line);
            if (found.find()) stage = Math.max(stage, skill(Integer.parseInt(found.group(1))));
        }
        return stage;
    }

    private int slayer(String requirement) {
        var level = NUMBER.matcher(requirement);
        if (requirement.isEmpty() || !level.find()) return 0;
        JsonArray list = rules.getAsJsonArray("slayerLevels");
        int index = Math.clamp(Integer.parseInt(level.group(1)) - 1, 0, list.size() - 1);
        return at(list.get(index).getAsString());
    }

    private int skill(int level) {
        int stage = 0;
        for (JsonElement each : rules.getAsJsonArray("skillLevels")) {
            JsonArray row = each.getAsJsonArray();
            if (level >= row.get(0).getAsInt()) stage = at(row.get(1).getAsString());
        }
        return stage;
    }

    //the earliest way to get the item: a shop, a drop, or crafting it from what is already in hand. -1 when it has none
    private int source(Library library, Info info) {
        int best = -1;
        for (Recipe recipe : library.made(info.id)) {
            int stage = switch (recipe.kind()) {
                case SHOP, DROPS -> {
                    Info from = library.items.get(recipe.source());
                    yield from == null ? -1 : from.stage;
                }
                case CRAFTING, FORGE, TRADE -> ingredients(library, recipe);
                case UPGRADE, ESSENCE -> -1; //these make a better copy of an item you already have
                case OBTAIN -> -1; //JEI summary, not a recipe
            };
            if (stage >= 0 && (best < 0 || stage < best)) best = stage;
        }
        return best;
    }

    private int ingredients(Library library, Recipe recipe) {
        int top = 0;
        for (String token : recipe.in()) {
            if (token.isEmpty()) continue;
            Info need = library.items.get(Library.base(token));
            if (need != null && !need.id.equals(recipe.out().isEmpty() ? "" : Library.base(recipe.out().get(0)))) top = Math.max(top, need.stage);
        }
        return top;
    }
}
