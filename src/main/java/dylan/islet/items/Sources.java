package dylan.islet.items;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dylan.islet.words.Words;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Pattern;
import net.minecraft.network.chat.Component;

//Indexed by the result, including recipes stored on a different item (shops and drops).
//Keep the data in English until draw time, so changing language also updates JEI.
public final class Sources {
    public record Route(String method, String detail) {
        public Component label() {
            return switch (method) {
                case "mining" -> Component.translatable("islet.ore.source." + detail);
                case "lore" -> Component.literal(Words.text(detail));
                case "activity" -> Component.literal(translate(detail, " · "));
                case "brew" -> Component.translatable("islet.guide.source.brew", translate(detail, " + "));
                default -> Component.translatable("islet.guide.source." + method, detail.isEmpty() ? "" : Words.text(detail));
            };
        }

        private static String translate(String text, String separator) {
            return String.join(separator, java.util.Arrays.stream(text.split(Pattern.quote(separator))).map(Words::text).toList());
        }
    }

    private static final Pattern ORIGIN = Pattern.compile("(?i)\\b(?:Obtained (?:from|by|at|very rarely)|(?:can be )?found (?:in|at)|Dropped by|Rewarded (?:from|by|for)|Purchased (?:from|at)) [^.!?]{3,160}[.!?]");
    private final Map<String, List<Route>> routes = new HashMap<>();

    public Sources(Repo repo, Set<String> bazaar) throws IOException {
        JsonObject rng = repo.constant("rngscore");
        for (String group : List.of("catacombs", "slayer")) {
            if (!rng.has(group)) continue;
            Map<String, List<String>> places = new HashMap<>();
            rng.getAsJsonObject(group).entrySet().forEach(entry -> {
                for (String id : entry.getValue().getAsJsonObject().keySet())
                    places.computeIfAbsent(id, ignored -> new ArrayList<>()).add(entry.getKey());
            });
            places.forEach((id, names) -> add(id, group, String.join(", ", names)));
        }
        for (String id : repo.constant("skymart").keySet()) add(id, "skymart", "");
        //Names, origins and prestige paths from Hypixel's /v2/resources/skyblock/items.
        //Cosmetic, brewing and event IDs were matched to the aggregate acquisition
        //tables at hypixelskyblock.minecraft.wiki/w/ (Pet_Skins, Helmet_Skins,
        //Minion_Skins, Furniture, Elizabeth, Dyes, Runes, Potions, Portals,
        //Trophy_Fishes, Trophy_Frogs, Enrichments). Historical rotations aren't live stock.
        try (var in = new InputStreamReader(Sources.class.getResourceAsStream("/assets/islet/skyblock/acquisition.json"), StandardCharsets.UTF_8)) {
            JsonParser.parseReader(in).getAsJsonObject().entrySet().forEach(method -> {
                for (var group : method.getValue().getAsJsonObject().entrySet())
                    for (var id : group.getValue().getAsJsonArray()) add(id.getAsString(), method.getKey(), group.getKey());
            });
        }
        add("MITHRIL_ORE", "mining", "mines");
        add("TITANIUM_ORE", "mining", "spawn");
        for (String id : List.of("UMBER", "TUNGSTEN", "GLACITE")) add(id, "mining", "tunnels");
        for (String id : repo.names()) if (id.startsWith("ROUGH_") && id.endsWith("_GEM"))
            add(id, "mining", switch (id) {
                case "ROUGH_OPAL_GEM" -> "opal";
                case "ROUGH_PERIDOT_GEM", "ROUGH_AQUAMARINE_GEM", "ROUGH_ONYX_GEM", "ROUGH_CITRINE_GEM" -> "tunnels";
                default -> "crystal";
            });
        for (String id : bazaar) add(id, "bazaar", "");
    }

    public void lore(String id, String description) {
        var matcher = ORIGIN.matcher(description);
        if (matcher.find()) add(id, "lore", matcher.group());
    }

    //Essence stars modify an existing item. They cannot give the player the base item.
    public void recipes(Iterable<Recipe> recipes, Function<String, String> name) {
        for (Recipe recipe : recipes) {
            if (recipe.kind() == Recipe.Kind.ESSENCE || recipe.kind() == Recipe.Kind.OBTAIN) continue;
            String method = recipe.kind().name().toLowerCase(java.util.Locale.ROOT);
            String source = recipe.source().isEmpty() ? "" : name.apply(recipe.source()).replace(" (NPC)", "").replace(" (Monster)", "");
            for (String out : recipe.out()) add(Recipe.base(out), method, source);
        }
    }

    private void add(String id, String method, String detail) {
        Route route = new Route(method, detail);
        List<Route> list = routes.computeIfAbsent(id, ignored -> new ArrayList<>());
        if (!list.contains(route)) list.add(route);
    }

    public List<Route> get(String id) {
        return routes.getOrDefault(id, List.of());
    }

    public boolean has(String id, String method) {
        for (Route route : get(id)) if (route.method.equals(method)) return true;
        return false;
    }
}
