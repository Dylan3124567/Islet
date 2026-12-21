package dylan.islet.inventory;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dylan.islet.words.Book;
import dylan.islet.words.Words;
import dylan.islet.words.WordsSettings;
import java.util.List;
import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.Test;

public class InventoryParseTest {
    @Test
    void storageSearchAcceptsBothLanguages() {
        Words.settings = new WordsSettings();
        Words.reading(true);
        Words.use(Book.open("pt_br"));
        try {
            Component wheat = Component.literal("§6Wheat");
            assertTrue(StorageScreen.contains(wheat, "wheat"));
            assertTrue(StorageScreen.contains(wheat, "trigo"));
        } finally {
            Words.use(null);
            Words.reading(false);
        }
    }

    @Test
    void sackAmounts() {
        assertEquals(28183, Sack.amount("28,183"));
        assertEquals(60500, Sack.amount("60.5k"));
        assertEquals(2_200_000, Sack.amount("2.2M"));
        assertEquals(0, Sack.amount("0"));
    }

    @Test
    void sackCompact() {
        assertEquals("950", Sack.compact(950));
        assertEquals("1.2k", Sack.compact(1234));
        assertEquals("28k", Sack.compact(28183));
        assertEquals("1.2M", Sack.compact(1_234_567));
        assertEquals("2k", Sack.compact(2000));
    }

    @Test
    void sackTitles() {
        assertTrue(Sack.TITLE.matcher("Fishing Sack").matches());
        assertTrue(Sack.TITLE.matcher("Enchanted Agronomy Sack").matches());
        assertTrue(Sack.TITLE.matcher("Sack of Sacks").matches());
        assertTrue(!Sack.TITLE.matcher("Sacks and things").matches());
    }

    @Test
    void storageTitles() {
        assertEquals("ec2", Pages.fromTitle("Ender Chest (2/9)", 45).key());
        assertEquals("bp3", Pages.fromTitle("Large Backpack (Slot #3)", 36).key());
        assertEquals("Large Backpack", Pages.fromTitle("Large Backpack (Slot #3)", 36).name());
        assertNull(Pages.fromTitle("Chest", 27));
        assertEquals(9, Pages.enderTotal("Ender Chest (1/9)"));
        assertEquals(0, Pages.enderTotal("Ender Chest (1/9999999999999)"));
        assertNull(Pages.fromTitle("Large Backpack (Slot #9999999999999)", 36));
        assertEquals("bp18", Pages.fromTitle("Large Backpack (Slot #18)", 45).key());
    }

    @Test
    void mergeKeepsOrderAndOpenPage() {
        List<Page> known = List.of(new Page("bp2", "Backpack 2", 18, Page.OPEN), new Page("ec1", "Ender Chest 1", 45, Page.OPEN));
        Page open = new Page("bp1", "Small Backpack", 9, Page.OPEN);
        List<Page> pages = Pages.merge(known, open, 2);
        assertEquals(List.of("ec1", "ec2", "bp1", "bp2"), pages.stream().map(Page::key).toList());
    }

    @Test
    void pageCommands() {
        assertEquals("/ec 4", new Page("ec4", "", 45, Page.OPEN).command());
        assertEquals("/bp 12", new Page("bp12", "", 9, Page.OPEN).command());
    }

    @Test
    void profileLine() {
        Profile.read("Profile ID: 1b6f8cd9-3a5e-4f6a-9c2d-0a1b2c3d4e5f");
        assertEquals("1b6f8cd9-3a5e-4f6a-9c2d-0a1b2c3d4e5f", Profile.id());
        Profile.read("CLICK THIS TO SUGGEST IT IN CHAT [CLICK HERE!]");
        Profile.read("Profile ID: ------------------------------------");
        Profile.read("Profile ID: 1234567890abcdef1234567890abcdef0");
        assertEquals("1b6f8cd9-3a5e-4f6a-9c2d-0a1b2c3d4e5f", Profile.id());
    }

    @Test
    void petNames() {
        assertEquals("Iron Golem", Pet.parse("[Lvl 20] Iron Golem"));
        assertEquals("Wolf", Pet.parse("[Lvl 100] \u2726 Wolf"));
        assertEquals("", Pet.parse("No pet"));
    }

    @Test
    void commandData() {
        assertNotNull(Commands.all());
        assertEquals(28, Commands.buttons().size());
        assertTrue(Commands.keys().stream().anyMatch(entry -> entry.command().equals("/bp 9")));
        assertTrue(Commands.buttons().stream().anyMatch(entry -> entry.shows("(1/3) Armor Sets")));
    }

    @Test
    void sackLore() {
        Sack.Amount stored = Sack.parse(List.of("Stored: 28,183/60.5k"));
        assertEquals(28183, stored.stored());
        assertEquals(60500, stored.capacity());

        Sack.Amount gem = Sack.parse(List.of("Rough: 78,999 (78,999)", "Flawed: 604 (48,320)", "Fine: 35 (224,000)"));
        assertEquals(3, gem.parts().size());
        assertEquals("Flawed", gem.parts().get(1).label());
        assertEquals(78999 + 604 + 35, gem.stored());

        Sack.Amount rune = Sack.parse(List.of("I: 12/1,000", "II: 3/1,000"));
        assertEquals(2, rune.parts().size());

        assertEquals(5968, Sack.parse(List.of("Amount: 5,968")).stored());
        assertNull(Sack.parse(List.of("Stored: 1..2/12k", "Fine: 1.2.3")));
        assertNull(Sack.parse(List.of("Click to open")));
    }
}
