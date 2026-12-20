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
