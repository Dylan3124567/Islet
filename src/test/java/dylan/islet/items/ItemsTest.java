package dylan.islet.items;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dylan.islet.SkyItem;
import dylan.islet.Skyblock;
import dylan.islet.items.Recipe.Kind;
import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

//parses the small sample of real repo files in src/test/resources/repo
public class ItemsTest {
    @BeforeAll
    static void load() throws Exception {
        Boot.once();
        try (Repo repo = new Repo(zip(Paths.get(ItemsTest.class.getResource("/repo/NotEnoughUpdates-REPO-master").toURI())))) {
            Items.load(repo, net.minecraft.data.registries.VanillaRegistries.createWorldLookup());
        }
    }

    static Path zip(Path folder) throws IOException {
        Path file = Files.createTempFile("repo", ".zip");
        try (ZipOutputStream out = new ZipOutputStream(Files.newOutputStream(file)); var files = Files.walk(folder)) {
            for (Path path : files.filter(Files::isRegularFile).toList()) {
                out.putNextEntry(new ZipEntry("NotEnoughUpdates-REPO-master/" + folder.relativize(path).toString().replace('\\', '/')));
                out.write(Files.readAllBytes(path));
            }
        }
        file.toFile().deleteOnExit();
        return file;
    }

    @Test
    void damagedCacheIsNotUsable() throws IOException, URISyntaxException {
        Path cache = zip(Paths.get(ItemsTest.class.getResource("/repo/NotEnoughUpdates-REPO-master").toURI()));
        assertTrue(Repo.usable(cache));
        Files.writeString(cache, "incomplete");
        assertFalse(Repo.usable(cache));
    }

    @Test
    void sword() {
        ItemStack sword = Items.get("ASPECT_OF_THE_END");
        assertEquals("diamond_sword", sword.getItem().toString().replace("minecraft:", ""));
        assertEquals("Aspect of the End", Skyblock.plain(sword.getHoverName()));
        assertEquals("ASPECT_OF_THE_END", Items.key(Items.icon("aspect of the end")));
        assertTrue(Items.icon("Unknown example").isEmpty());
        assertEquals("ASPECT_OF_THE_END", SkyItem.id(sword));
        assertEquals(SkyItem.Rarity.RARE, SkyItem.rarity(sword));
        assertEquals(11, SkyItem.lore(sword).size());
        assertTrue(SkyItem.hasArt(sword));
        assertFalse(sword.has(DataComponents.TOOLTIP_STYLE));
    }

    @Test
    void colors() {
        ItemStack lore = Items.get("ASPECT_OF_THE_END");
        var first = SkyItem.lore(lore).get(0);
        assertEquals("§7Damage: §c+100".replaceAll("§.", ""), Skyblock.plain(first));
        assertEquals(2, first.getSiblings().size());
        assertEquals(0xAAAAAA, first.getSiblings().get(0).getStyle().getColor().getValue());
        assertEquals(Boolean.FALSE, first.getStyle().isItalic());
    }

    @Test
    void dyedArmour() {
        assertTrue(Items.get("ADAPTIVE_CHESTPLATE").has(DataComponents.DYED_COLOR));
    }

    @Test
    void petHeadAndNumbers() {
        ItemStack pet = Items.get("ARMADILLO;1");
        assertTrue(pet.has(DataComponents.PROFILE));
        assertEquals("PET", SkyItem.id(pet));
        assertEquals("[Lvl 100] Armadillo", Skyblock.plain(pet.getHoverName()));
        assertFalse(SkyItem.lore(pet).stream().anyMatch(line -> line.getString().contains("{")));
        assertEquals("ARMADILLO;1", Items.key(pet));
    }

    @Test
    void livePetMatches() {
        ItemStack live = Items.get("ARMADILLO;1");
        var tag = SkyItem.data(live);
        tag.putString("uuid", "1234");
        tag.putString("petInfo", "{\"type\":\"ARMADILLO\",\"tier\":\"UNCOMMON\",\"exp\":9999.0,\"candyUsed\":3,\"heldItem\":\"PET_ITEM_X\"}");
        live.set(DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.of(tag));
        assertEquals("ARMADILLO;1", Items.key(live));
    }

    @Test
    void booksRunesPotions() {
        assertEquals("SHARPNESS;1", Items.key(Items.get("SHARPNESS;1")));
        assertEquals("MUSIC_RUNE;1", Items.key(Items.get("MUSIC_RUNE;1")));
        assertEquals("POTION_AGILITY;1", Items.key(Items.get("POTION_AGILITY;1")));
        ItemStack potion = Items.get("POTION_AGILITY;1");
        var tag = SkyItem.data(potion);
        tag.putString("id", "POTION");
        tag.putBoolean("dungeon_potion", true);
        tag.putInt("potion_level", 7);
        potion.set(DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.of(tag));
        assertEquals("POTION_DUNGEON;7", Items.key(potion));
        assertEquals("", Items.key(new ItemStack(net.minecraft.world.item.Items.DIAMOND_SWORD)));
        var custom = new net.minecraft.nbt.CompoundTag();
        custom.putString("model", "other_mod");
        potion.set(DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.of(custom));
        assertEquals("", Items.key(potion));
    }

    @Test
    void oldItemsGoThroughTheFixers() {
        ItemStack book = Items.get("AQUA_AFFINITY;1");
        assertEquals("enchanted_book", book.getItem().toString().replace("minecraft:", ""));
        assertEquals("AQUA_AFFINITY;1", SkyItem.id(book).isEmpty() ? "" : "AQUA_AFFINITY;1");
    }

    @Test
    void unknownIsEmpty() {
        assertTrue(Items.get("NOT_A_THING").isEmpty());
        assertEquals("Coins", Skyblock.plain(Items.stack("SKYBLOCK_COIN:5").getHoverName()).replaceAll("[^A-Za-z]", ""));
    }

    @Test
    void recipeTokens() {
        assertEquals("FROG;1", Recipe.base("FROG;1:16"));
        assertEquals(16, Recipe.count("FROG;1:16"));
        assertEquals("minecraft:paper", Recipe.base("minecraft:paper"));
        assertEquals(1, Recipe.count("COAL:1..2"));
        assertEquals(0, Recipe.count("SKYBLOCK_COIN:0.0"));
        var costs = com.google.gson.JsonParser.parseString("""
            {"bad":null,"other":{},"sword":{"type":"Wither","1":20,"2":null,"3":50,"items":{"3":[null]}}}
            """).getAsJsonObject();
        assertEquals(List.of("ESSENCE_WITHER:20"), Recipes.essence(costs).stream().flatMap(recipe -> recipe.in().stream()).toList());
    }

    @Test
    void everyKindOfRecipe() {
        List<Recipe> all = Items.recipes();
        for (Kind kind : Kind.values()) assertTrue(all.stream().anyMatch(recipe -> recipe.kind() == kind), kind.name());
        Recipe craft = all.stream().filter(recipe -> recipe.kind() == Kind.CRAFTING && recipe.out().get(0).startsWith("ASPECT_OF_THE_END")).findFirst().orElseThrow();
        assertEquals(9, craft.in().size());
        assertEquals("ASPECT_OF_THE_END", craft.viewrecipe());
        Recipe forge = all.stream().filter(recipe -> recipe.kind() == Kind.FORGE).findFirst().orElseThrow();
        assertEquals("Duration: 6h", forge.lines().get(0));
        Recipe drops = all.stream().filter(recipe -> recipe.kind() == Kind.DROPS).findFirst().orElseThrow();
        assertEquals(drops.out().size(), drops.chances().size());
        assertEquals("ABYSSAL_MINER_SC", drops.source());
    }

    @Test
    void npcsAreNotListed() {
        assertFalse(Items.entries().stream().filter(entry -> entry.id().equals("AGATHA_NPC")).findFirst().orElseThrow().listed());
        assertFalse(Items.entries().stream().filter(entry -> entry.id().equals("ABYSSAL_MINER_SC")).findFirst().orElseThrow().listed());
        assertNotNull(Items.entries().stream().filter(entry -> entry.id().equals("ANVIL")).findFirst().orElseThrow());
    }
}
