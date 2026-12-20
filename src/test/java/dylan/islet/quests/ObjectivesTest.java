package dylan.islet.quests;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

public class ObjectivesTest {
    @BeforeAll
    static void load() {
        Catalog.load();
    }

    @Test
    void readsTheSidebarBlock() {
        List<String> lines = List.of("12/18/26 m92BM", "", "Objective ←", "Talk to Smelter Sienna", "Give Coal to Rusty", "", "Purse: 5");
        List<Objectives.Seen> seen = Objectives.sidebar(lines);
        assertEquals(2, seen.size());
        assertEquals("Talk to Smelter Sienna", seen.get(0).text());
        assertEquals(270.0, seen.get(0).arrow());
        boolean[] hide = Objectives.lines(lines);
        assertTrue(hide[2] && hide[3] && hide[4]);
        assertFalse(hide[0] || hide[6]);
    }

    @Test
    void noObjectiveNoBlock() {
        assertTrue(Objectives.sidebar(List.of("Purse: 5", "Objective: nothing here")).isEmpty());
    }

    @Test
    void bossBarObjective() {
        assertEquals("Talk to Smelter Sienna", Objectives.bar("Objective: Talk to Smelter Sienna").text());
        assertNull(Objectives.bar("Wither King"));
    }

    @Test
    void findsTheNpcInTheText() {
        assertEquals("Smelter Sienna", Objectives.npcIn("Talk to Smelter Sienna", "hub").name());
        assertEquals("Rusty", Objectives.npcIn("Give 3 Coal to Rusty", "mining_1").name());
        assertNull(Objectives.npcIn("Find the secret door", "hub"));
    }

    @Test
    void routesToAnotherIsland() {
        assertNotNull(Catalog.hop("hub", "mining_2"));
        assertEquals(-7.5, Catalog.hop("hub", "mining_2").get("x").getAsDouble());
        assertNull(Catalog.hop("hub", "hub"));
        assertEquals("deep", Catalog.warp("mining_2"));
        assertEquals("hub", Catalog.islandId("Hub"));
    }

    @Test
    void everyQuestHasWhatItNeeds() {
        assertTrue(Catalog.quests().size() > 70);
        for (Quest quest : Catalog.quests()) {
            assertFalse(quest.name().isBlank());
            assertTrue(Catalog.categories().contains(quest.category()), quest.id());
            assertTrue(quest.island().isEmpty() || !Catalog.islandName(quest.island()).equals(quest.island()), quest.id());
        }
    }

    @Test
    void progressAddsUp() {
        Progress progress = new Progress();
        Quest quest = Catalog.quest("slayer_revenant");
        progress.tick(quest, 0);
        assertEquals(Progress.Status.ACTIVE, progress.status(quest.id()));
        assertEquals(1f / 3, progress.fraction(quest), 0.001);
        progress.tick(quest, 1);
        progress.tick(quest, 2);
        assertEquals(Progress.Status.DONE, progress.status(quest.id()));
        progress.reset(quest.id());
        assertEquals(Progress.Status.UNKNOWN, progress.status(quest.id()));
    }
}
