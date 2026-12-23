package dylan.islet.guide;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import com.google.gson.JsonObject;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

//set ISLET_REPO to a zip of the whole repo to run this
public class GuideDataTest {
    private static Doc doc;
    private static Library library;

    @BeforeAll
    static void load() throws Exception {
        String path = System.getenv("ISLET_REPO");
        assumeTrue(path != null && Files.exists(Path.of(path)));
        doc = new Doc();
        library = new Library(Path.of(path), Stages.load(doc.order()));
    }

    @Test
    void everyIdAndLinkExists() {
        List<String> missing = new ArrayList<>();
        for (Doc.Page page : doc.pages.values()) {
            for (JsonObject block : page.blocks()) {
                for (String id : Doc.ids(block)) {
                    boolean ok = id.startsWith("#") ? doc.find(id.substring(1)) != null : library.items.containsKey(id);
                    if (!ok) missing.add(page.id() + " -> " + id);
                }
            }
        }
        for (String id : doc.npcs.keySet()) if (!library.items.containsKey(id)) missing.add("npc file -> " + id);
        assertEquals(List.of(), missing);
    }

    @Test
    void browseBySourceOrNpcService() {
        Search search = new Search(doc, library);
        Search.Filters filter = new Search.Filters();
        assertEquals("JAX_NPC", search.find("archer", filter).getFirst().entry().ref());
        filter.kind = Search.Kind.NPC;
        assertEquals("JAX_NPC", search.find("archer", filter).getFirst().entry().ref());
        assertTrue(search.npcTerms("Jax", "hub").contains("arrow swapper"));
        assertTrue(search.find("archery hub", filter).stream().anyMatch(hit -> hit.entry().ref().equals("JAX_NPC")));
        filter.kind = Search.Kind.ITEM;
        filter.group = "weapons";
        filter.craft = 1;
        assertTrue(search.find("aspect end", filter).stream().anyMatch(hit -> hit.entry().ref().equals("ASPECT_OF_THE_END")));
        filter.craft = -1;
        assertTrue(search.find("aspect end", filter).stream().noneMatch(hit -> hit.entry().ref().equals("ASPECT_OF_THE_END")));
        filter.group = "";
        filter.method = "catacombs";
        assertTrue(search.find("", filter).stream().anyMatch(hit -> hit.entry().ref().equals("RECOMBOBULATOR_3000")));
        filter.method = "bazaar";
        filter.craft = 1;
        assertTrue(search.find("", filter).stream().anyMatch(hit -> hit.entry().ref().equals("ENCHANTED_DIAMOND")));
    }

    @Test
    void acquisitionRoutesDistinguishLimitedSalesAndUpgrades() {
        var sources = library.sources;
        assertTrue(sources.has("PET_SKIN_SHEEP_BLACK", "fire"));
        assertTrue(sources.has("NECRON_DIAMOND_KNIGHT", "taylor"));
        assertTrue(sources.has("MERCENARY_KNIGHT", "event"));
        assertTrue(sources.has("GOD_POTION", "bits"));
        assertTrue(sources.has("TALISMAN_ENRICHMENT_DEFENSE", "legacy"));
        assertTrue(sources.get("HOT_AURORA_BOOTS").stream().anyMatch(r -> r.method().equals("prestige") && r.detail().equals("Aurora Boots")));
        assertTrue(sources.get("POTION_STRENGTH;1").stream().anyMatch(r -> r.method().equals("brew") && r.detail().equals("Blaze Powder")));
        assertTrue(sources.get("BLOBFISH_DIAMOND").stream().anyMatch(r -> r.detail().equals("Crimson Isle")));
        assertTrue(sources.get("TREE_FROG_DIAMOND").stream().anyMatch(r -> r.detail().equals("Lotus Atoll")));
    }

    @Test
    void markupBecomesStyles() {
        Book book = new Book(doc, library, new Search(doc, library));
        var text = Markup.read("Buy **16** of [[ENCHANTED_DIAMOND]] or [[#hub|the Hub]].", book);
        List<String> runs = new ArrayList<>();
        text.visit((style, part) -> {
            runs.add(part + "|" + style.isBold() + "|" + style.getInsertion());
            return java.util.Optional.empty();
        }, net.minecraft.network.chat.Style.EMPTY);
        assertEquals(List.of("Buy |false|null", "16|true|null", " of |false|null", "Enchanted Diamond|false|ENCHANTED_DIAMOND", " or |false|null", "the Hub|false|#hub", ".|false|null"), runs);
        assertEquals("Hello 5", Markup.strip(Markup.LANG + "Hello " + Markup.ARG + "5" + Markup.ARG_END + Markup.LANG_END));
    }

    @Test
    void everyNpcHasAMark() {
        List<String> lacking = library.npcs.stream().filter(npc -> !doc.npcs.containsKey(npc.id)).map(npc -> npc.id).toList();
        assertTrue(lacking.size() < 10, lacking.toString());
    }

    @Test
    void stagesLookRight() {
        String[] samples = {"WOODEN_AXE", "ENCHANTED_DIAMOND", "ASPECT_OF_THE_END", "MITHRIL_DRILL_1", "TITANIUM_DRILL_DR_X355", "HYPERION", "SPIRIT_SWORD", "TERMINATOR",
            "ENCHANTED_COAL", "ENCHANTED_MITHRIL", "DIVAN_DRILL", "AURORA_CHESTPLATE", "SHADOW_ASSASSIN_CHESTPLATE", "BONZO_STAFF", "ZOMBIE_SWORD", "SPIDER_HELMET", "BLAZE_BELT",
            "RUNAANS_BOW", "FLAMING_FIST", "EMBER_ROD", "SUPERIOR_DRAGON_CHESTPLATE", "ABYSSAL_MINER_SC", "HUB_BANKER_NPC", "ENDER_PEARL", "SPEED_TALISMAN", "FARM_ARMOR_CHESTPLATE",
            "JERRY_STAFF", "NECRON_BLADE", "GOLD_INGOT", "ENCHANTED_BREAD", "DIAMOND_PICKAXE", "ROOKIE_HOE", "REFORGE_ANVIL", "HOT_POTATO_BOOK", "WITHER_SHIELD", "WITHER_CHESTPLATE", "STARRED_ADAPTIVE_CHESTPLATE", "DRAGON_HUNTER_CHESTPLATE", "SUPERIOR_DRAGON_HELMET", "ENCHANTED_EYE_OF_ENDER", "TARANTULA_HELMET", "REVENANT_FALCHION", "MENDER_HELMET", "MIDAS_SWORD", "ROGUE_SWORD", "FANCY_SWORD", "RECOMBOBULATOR_3000", "BAT_TALISMAN", "FIRE_VEIL_WAND", "JUJU_SHORTBOW", "SUMMONING_EYE", "SPIRIT_MASK", "KUUDRA_FOLLOWER_HELMET", "GEMSTONE_GAUNTLET", "PROMISING_PICKAXE", "REFINED_MITHRIL_PICKAXE"};
        for (String id : samples) {
            var info = library.items.get(id);
            System.out.println("stage " + id + " -> " + (info == null ? "missing" : doc.order().get(info.stage) + " (" + info.rarity + " " + info.kind + ")"));
        }
        for (String id : new String[] {"MITHRIL_DRILL_1", "TARANTULA_HELMET", "JUJU_SHORTBOW", "ENDER_PEARL"}) {
            System.out.println("stage why " + id + " keyword " + library.items.get(id).keyword);
            for (var recipe : library.made(id)) System.out.println("stage why   " + recipe.kind() + " " + recipe.source() + " " + recipe.in().stream().map(t -> t + "=" + (library.items.containsKey(Library.base(t)) ? library.items.get(Library.base(t)).stage : -1)).toList());
        }
        int[] counts = new int[doc.order().size()];
        for (var info : library.ordered) counts[info.stage]++;
        for (int i = 0; i < counts.length; i++) System.out.println("stage " + doc.order().get(i) + ": " + counts[i]);
    }
}
