package dylan.islet.quests;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

public class ObjectivesTest {
    @BeforeAll
    static void load() {
        Catalog.load();
    }

    @BeforeEach
    void reset() {
        Progress.use(new Progress());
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
    void preservesCountsAndUnrelatedSidebarLines() {
        var lines = List.of("Objective ↗", "Kill Zombies", "(3/10)", "Purse: 88", "Bits: 7");
        var seen = Objectives.sidebar(lines);
        assertEquals(List.of(new Objectives.Seen("Kill Zombies (3/10)", 45)), seen);
        assertFalse(Objectives.lines(lines)[3]);
        assertEquals("time_to_strike", Objectives.match(seen.getFirst().text()).quest().id());
        assertNull(Objectives.match("Kill Zombies (3/50)"));
        assertNull(Objectives.match("Kill Zombies (30/10)"));
        assertEquals("first_harvest", Objectives.match("Harvest Wheat: 6/10").quest().id());
        assertEquals("cobblestone_quota", Objectives.match("Mine Cobblestone [7/16]").quest().id());
        assertEquals("foraging_tutorial", Objectives.match("Collect Oak Logs (4/20)").quest().id());
        assertEquals("smelter_sienna", Objectives.match("Travel to the \ue067 Golemforge.").quest().id());
        assertNull(Objectives.match("Mine Cobblestone [7/50]"));
        assertNull(Objectives.match("Kill Zombies in the Catacombs"));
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
        assertNull(Objectives.npcIn("Craft a Rusty Gear", "hub"));
        assertNull(Objectives.match("Talk to Maddox the Slayer and pick a tier"));
        assertEquals("cobblestone_quota", Objectives.match("Talk to the Lazy Miner").quest().id());
    }

    @Test
    void routesToAnotherIsland() {
        assertNotNull(Catalog.hop("hub", "mining_2"));
        assertEquals(-7.5, Catalog.hop("hub", "mining_2").get("x").getAsDouble());
        assertNull(Catalog.hop("hub", "hub"));
        assertEquals("deep", Catalog.warp("mining_2"));
        assertEquals("hub", Catalog.islandId("Hub"));
        assertEquals("hub", Catalog.warp("hub"));
        assertEquals("dynamic", Catalog.islandId("Your Island"));
        Target first = Current.toward(Catalog.npc("Elder Paige", "hub"), "hub", Double.NaN);
        assertEquals("Golemforge", first.via());
        assertEquals(-7.5, first.x());
        assertEquals(-240.5, first.z());
        assertEquals("deep", first.warp());
        Target noHop = Current.toward(Catalog.npc("Elder Paige", "hub"), "dynamic", Double.NaN);
        assertFalse(noHop.exact());
        assertTrue(Double.isNaN(noHop.arrow()));
        assertEquals("Deep Caverns", noHop.via());
        assertFalse(Current.toward(Catalog.npc("Elder Paige", "hub"), "", Double.NaN).exact());
    }

    @Test
    void hubMarkersUseCurrentNpcCoordinatesAndKeepFractionalOffsets() {
        for (var expected : java.util.Map.of(
            "auctioneer", new double[]{-39.5, 73, -12.5},
            "saving_up", new double[]{-29.5, 72, -38},
            "library_card", new double[]{-68.5, 70, -79.5},
            "fishing_tutorial", new double[]{41.5, 70, -22.25},
            "foraging_tutorial", new double[]{-123.5, 73, -29.5}
        ).entrySet()) {
            Progress.now().track(expected.getKey());
            Current.update("hub");
            Target target = Current.goals().getFirst().target();
            assertEquals(expected.getValue()[0], target.x());
            assertEquals(expected.getValue()[1], target.y());
            assertEquals(expected.getValue()[2], target.z());
        }
    }

    @Test
    void bearingsWrapOnEitherSideOfNorth() {
        assertEquals(0, Current.direction(0, -1));
        assertEquals(90, Current.direction(1, 0));
        assertEquals(180, Current.direction(0, 1));
        assertEquals(270, Current.direction(-1, 0));
        assertEquals(270, Current.bearing(-990));
        assertEquals(2, Current.wrap(1 - 359));
        assertEquals(-2, Current.wrap(359 - 1));
    }

    @Test
    void serverCounterSurvivesAnAreaChangeButNeverCompletesTheQuest() {
        Quest quest = Catalog.quest("time_to_strike");
        Progress p = Progress.now();
        p.track(quest.id());
        Learn.objective("Kill Zombies (3/10)");
        Learn.objective("Talk to Elder Paige");
        Learn.objective("Kill Zombies");
        assertEquals("3/10", p.state(quest.id()).lastCount);
        Learn.objective("Kill Zombies (10/10)");
        assertEquals("10/10", p.state(quest.id()).lastCount);
        assertFalse(p.done(quest, 1));
        Learn.chat("OBJECTIVE COMPLETE: Kill Zombies");
        assertEquals("", p.state(quest.id()).lastCount);
    }

    @Test
    void splitBartenderMessagesAdvanceOnlyConfirmedPrerequisites() {
        Progress progress = Progress.now();
        Quest strike = Catalog.quest("time_to_strike");
        progress.track(strike.id());
        Current.update("hub");
        assertEquals(-40.5, Current.goals().getFirst().target().x());
        Learn.chat("[NPC] Bartender: Hello");
        Learn.chat("[NPC] Bartender: Take this sword.");
        Learn.chat("  OBJECTIVE COMPLETE");
        Learn.chat("");
        Learn.chat("    REWARD");
        Learn.chat("    Undead Sword");
        Learn.chat("  NEW OBJECTIVE");
        Learn.chat("  Kill Zombies");
        Current.update("hub");
        Goal kill = Current.goals().getFirst();
        assertEquals("Kill Zombies", kill.step());
        assertEquals("Graveyard", kill.target().label());
        assertEquals(-98.5, kill.target().x());
        assertEquals(Set.of(0), progress.state(strike.id()).steps);
        assertFalse(progress.state(strike.id()).manual);
        Current.objectives(List.of(new Objectives.Seen("Talk to Rusty", 90)));
        Current.update("mining_1");
        assertEquals(strike, Current.goals().getFirst().quest());
        assertEquals("Hub", Current.goals().getFirst().target().via());
        Current.update("hub");
        assertEquals("Graveyard", Current.goals().getFirst().target().label());
        Learn.chat("  QUEST COMPLETE");
        Learn.chat("");
        Learn.chat("QUEST COMPLETE: Unrelated");
        assertEquals(Progress.Status.ACTIVE, progress.status(strike.id()));
        Learn.chat("OBJECTIVE COMPLETE: Kill Zombies");
        Learn.chat("OBJECTIVE COMPLETE: Kill Zombies");
        Current.update("hub");
        assertEquals(Set.of(0, 1), progress.state(strike.id()).steps);
        assertEquals("Bartender", Current.goals().getFirst().target().label());
        assertEquals(2, progress.next(strike));
        Learn.chat("QUEST COMPLETED! Time to Strike");
        Current.update("hub");
        assertEquals(Progress.Status.DONE, progress.status(strike.id()));
        assertEquals("", progress.tracked);
        assertEquals("Talk to Rusty", Current.goals().getFirst().text());
    }

    @Test
    void checklistChangesAndUnknownObjectivesNeverReuseThePreviousNpc() {
        Progress progress = Progress.now();
        Quest mine = Catalog.quest("cobblestone_quota");
        progress.track(mine.id());
        Current.update("hub");
        assertEquals("Lazy Miner", Current.goals().getFirst().target().label());
        progress.tick(mine, 0);
        Current.update("hub");
        assertEquals("Coal Mine", Current.goals().getFirst().target().label());
        progress.tick(mine, 0);
        Current.update("hub");
        assertEquals("Lazy Miner", Current.goals().getFirst().target().label());
        progress.track("getting_started");
        Current.update("dynamic");
        assertNull(Current.goals().getFirst().target());
        progress.track("");
        Current.objectives(List.of(new Objectives.Seen("Find a secret door", Double.NaN)));
        Current.update("hub");
        assertNull(Current.goals().getFirst().target());
        Current.objectives(List.of(new Objectives.Seen("Find a secret door", 270)));
        Current.update("hub");
        assertEquals(270, Current.goals().getFirst().target().arrow());
    }

    @Test
    void profileAndChatBoundariesClearPendingEvidence() {
        Learn.chat("  NEW OBJECTIVE");
        Progress.use(new Progress());
        Learn.chat("  Kill Zombies");
        Learn.chat("Player: NEW OBJECTIVE: Kill Zombies");
        Learn.chat("  NEW OBJECTIVE");
        Learn.chat("Player: Kill Zombies");
        Learn.chat("  Kill Zombies");
        Current.update("hub");
        assertFalse(Current.any());
        assertTrue(Progress.now().quests.isEmpty());
        Learn.chat("  NEW OBJECTIVE\n  Enchant a Pickaxe");
        Current.update("mining_2");
        assertEquals("Enchanted Cultgrounds", Current.goals().getFirst().target().label());
        Learn.chat("  NEW OBJECTIVE\n  Talk to Elder Paige");
        Current.update("mining_2");
        assertEquals("Elder Paige", Current.goals().getFirst().target().label());
        Progress.use(new Progress());
        Current.update("mining_2");
        assertFalse(Current.any());
        assertTrue(Progress.now().quests.isEmpty());
    }

    @Test
    void aNewChatQuestCanTakeAnEmptySlotBeforeTheFirstHudTick() {
        Learn.chat("NEW OBJECTIVE\nKill Zombies");
        Current.objectives(List.of(new Objectives.Seen("Collect Oak Logs (2/20)", 0)));
        Current.update("hub");
        assertEquals("time_to_strike", Current.goals().getFirst().quest().id());
        assertEquals("2/20", Progress.now().state("foraging_tutorial").lastCount);
        Progress.use(new Progress());
        Learn.chat("NEW QUEST: Saving Up");
        Current.update("hub");
        assertEquals("saving_up", Current.goals().getFirst().quest().id());
    }

    @Test
    void newObjectivesAreLearnedWithoutDisplacingTheCurrentQuest() {
        Progress p = Progress.now();
        Current.objectives(List.of(new Objectives.Seen("Kill Zombies (9/10)", 90)));
        Current.update("hub");
        Learn.chat("NEW OBJECTIVE\nCollect Oak Logs");
        Current.update("hub");
        assertEquals("time_to_strike", Current.goals().getFirst().quest().id());
        assertEquals("Kill Zombies (9/10)", Current.goals().getFirst().text());
        assertEquals(Set.of(0), p.state("foraging_tutorial").steps);
        Current.objectives(List.of(new Objectives.Seen("Collect Oak Logs (2/20)", 180), new Objectives.Seen("Kill Zombies (9/10)", 0)));
        Current.update("hub");
        assertEquals(1, Current.goals().size());
        assertEquals("Graveyard", Current.goals().getFirst().target().label());
        Learn.chat("OBJECTIVE COMPLETE\n");
        Learn.chat("");
        assertFalse(p.done(Catalog.quest("time_to_strike"), 1));
        Current.objectives(List.of(new Objectives.Seen("Kill Zombies (9/10)", 0)));
        Learn.chat("  OBJECTIVE COMPLETE");
        Learn.chat("+5 SkyBlock XP");
        Learn.chat("NEW OBJECTIVE\nTalk to the Bartender");
        Current.update("hub");
        assertEquals(2, p.next(Catalog.quest("time_to_strike")));
        assertEquals("Bartender", Current.goals().getFirst().target().label());
        Current.objectives(List.of(new Objectives.Seen("Talk to Elder Paige", 0)));
        Current.update("mining_2");
        assertEquals("time_to_strike", Current.goals().getFirst().quest().id());
        assertEquals("Golemforge", Current.goals().getFirst().target().via());
        p.finish("time_to_strike");
        Current.update("mining_2");
        assertEquals("enchant_pickaxe", Current.goals().getFirst().quest().id());
    }

    @Test
    void multiplePinsRequirePlayerChoiceAndPromoteInOrder() {
        Progress p = Progress.now();
        p.togglePin("time_to_strike");
        p.togglePin("cobblestone_quota");
        p.togglePin("foraging_tutorial");
        Current.update("hub");
        assertEquals(3, Current.goals().size());
        p.finish("time_to_strike");
        assertEquals("cobblestone_quota", p.tracked);
        p.togglePin("foraging_tutorial");
        assertFalse(p.pinned("foraging_tutorial"));
        Current.update("hub");
        assertEquals(1, Current.goals().size());
        assertEquals(3.5, Current.goals().getFirst().target().x());
        assertEquals(-119.5, Current.goals().getFirst().target().z());
        p.togglePin("cobblestone_quota");
        Current.update("hub");
        assertFalse(Current.any());
        Progress saved = Progress.read(JsonParser.parseString("""
            {"tracked":"bad","extraPins":["missing","auctioneer","saving_up","auctioneer",null,"time_to_strike"],
             "quests":{"saving_up":{"status":"DONE"},"time_to_strike":{"status":"ACTIVE","inferred":true,"objective":2}}}
            """).getAsJsonObject());
        assertEquals("auctioneer", saved.tracked);
        assertEquals(Set.of("time_to_strike"), saved.extraPins);
        assertEquals(Set.of(0, 1), saved.state("time_to_strike").steps);
    }

    @Test
    void anUnrelatedBannerCannotCompleteAQuotaOrAQuest() {
        Progress p = Progress.now();
        Current.objectives(List.of(new Objectives.Seen("Kill Zombies (2/10)", 0)));
        Learn.chat("OBJECTIVE COMPLETE\n+5 SkyBlock XP");
        assertFalse(p.done(Catalog.quest("time_to_strike"), 1));
        Learn.chat("NEW OBJECTIVE\nGive Lumber Jack Oak Logs");
        Learn.chat("QUEST COMPLETE\n  Some other quest");
        assertEquals(Progress.Status.ACTIVE, p.status("foraging_tutorial"));
    }

    @Test
    void completionUsesTheLiveGoalAndNeverThePin() {
        Progress p = Progress.now();
        p.track("time_to_strike");
        Learn.chat("NEW OBJECTIVE\nGive Lumber Jack Oak Logs");
        Learn.chat("QUEST COMPLETE");
        Learn.chat("Promising Axe");
        assertEquals(Progress.Status.DONE, p.status("foraging_tutorial"));
        assertEquals(Progress.Status.UNKNOWN, p.status("time_to_strike"));
        assertEquals("time_to_strike", p.tracked);
    }

    @Test
    void theServerLogAndPostQuestDialogueBackfillPastCompletions() {
        Progress p = Progress.now();
        Learn.entry("Chest", "✔ Cobblestone Quota", List.of("Completed!"));
        Learn.chat("[NPC] Lazy Miner: Hey there!");
        assertEquals(Progress.Status.UNKNOWN, p.status("cobblestone_quota"));
        Learn.entry("Quest Log", "Cobblestone Quota", List.of("Status: In progress", "✔ Talk to the Lazy Miner"));
        assertEquals(Set.of(0), p.state("cobblestone_quota").steps);
        Learn.entry("Completed Quests (1/3)", "Cobblestone Quota", List.of());
        assertEquals(Progress.Status.DONE, p.status("cobblestone_quota"));
        p.reset("cobblestone_quota");
        Learn.chat("[NPC] Lazy Miner: Gotten your hands on any \ue053 Mining Fortune yet?");
        assertEquals(Progress.Status.DONE, p.status("cobblestone_quota"));
        Learn.entry("Quest Log", "✔ Time to Strike", List.of());
        assertEquals(Progress.Status.DONE, p.status("time_to_strike"));
    }

    @Test
    void theBossCounterAndSidebarArrowSurviveMerging() {
        var found = new java.util.ArrayList<>(List.of(new Objectives.Seen("Kill Zombies", 90)));
        Objectives.merge(found, new Objectives.Seen("Kill Zombies (3/10)", Double.NaN));
        assertEquals(List.of(new Objectives.Seen("Kill Zombies (3/10)", 90)), found);
    }

    @Test
    void onlyWholeQuestStatusLinesCount() {
        assertEquals(Progress.Status.UNKNOWN, Learn.status("Not completed"));
        assertEquals(Progress.Status.UNKNOWN, Learn.status("✔ Talk to the Bartender"));
        assertEquals(Progress.Status.UNKNOWN, Learn.status("Inactive"));
        assertEquals(Progress.Status.ACTIVE, Learn.status("Status: In progress"));
        assertEquals(Progress.Status.DONE, Learn.status("✔ Quest Completed!"));
    }

    @Test
    void repairsMalformedProgressWithoutLosingValidChecks() {
        Progress progress = Progress.read(JsonParser.parseString("""
            {"tracked":"unknown", "lastQuest":null, "lastCategory":null, "talked":null,
             "quests":{"time_to_strike":{"steps":[-1,0,999,null],"objective":999,"status":"invalid"},
                       "saving_up":{"steps":null,"status":null}, "getting_started":null}}
            """).getAsJsonObject());
        assertEquals("", progress.tracked);
        assertEquals("", progress.lastCategory);
        assertEquals("", progress.lastQuest);
        assertEquals(Set.of(0), progress.state("time_to_strike").steps);
        assertEquals(1, progress.next(Catalog.quest("time_to_strike")));
        assertEquals(Progress.Status.UNKNOWN, progress.status("saving_up"));
        assertFalse(progress.done(Catalog.quest("saving_up"), 0));
        assertFalse(progress.quests.containsKey("getting_started"));
    }

    @Test
    void everyQuestHasWhatItNeeds() {
        assertTrue(Catalog.quests().size() > 70);
        for (Quest quest : Catalog.quests()) {
            assertFalse(quest.name().isBlank());
            assertTrue(Catalog.categories().contains(quest.category()), quest.id());
            assertTrue(quest.island().isEmpty() || !Catalog.islandName(quest.island()).equals(quest.island()), quest.id());
            for (Quest.Step step : quest.steps()) {
                if (step.at() != null) {
                    assertEquals(3, step.at().length);
                    assertFalse(step.destination(quest.island()).name().isBlank(), quest.id());
                }
                if (step.island() != null) assertFalse(Catalog.islandId(Catalog.islandName(step.island())).isEmpty(), quest.id());
                if (step.objectives() != null) for (String label : step.objectives()) assertEquals(step, Objectives.match(label).stop());
            }
        }
    }

    @Test
    void endermenAndReusedGreetingFromTheLiveSessionAdvanceWithoutAnExtraClick() {
        Progress progress = Progress.now();
        Quest lone = Catalog.quest("lone_adventurer");
        Learn.chat("NEW OBJECTIVE\nKill nearby Endermen");
        Current.objectives(Objectives.sidebar(List.of("Objective", "Kill nearby Endermen", "(4/5)")));
        assertEquals("4/5", progress.state(lone.id()).lastCount);
        Learn.chat("NEW OBJECTIVE\nTalk to Lone Adventurer");
        Current.update("combat_3");
        assertEquals(Set.of(0, 1), progress.state(lone.id()).steps);
        assertEquals(2, progress.next(lone));
        assertEquals(101, Current.goals().getFirst().target().y());
        Learn.objective("Wear a full set of Ender Armor");
        Current.update("combat_3");
        assertEquals(22, Current.goals().getFirst().target().y());
        assertFalse(progress.state(lone.id()).manual);
        assertNull(Objectives.match("Kill nearby Endermen (5/50)"));
    }

    @Test
    void oldChecksAndConfirmedConversationsSurviveNewSteps() {
        Progress progress = Progress.read(JsonParser.parseString("""
            {"talked":["Smelter Sienna","Lone Adventurer","Lazy Miner"],
             "quests":{"shaggys_quest":{"status":"ACTIVE","manual":true,"steps":[0],"objective":1},
             "lone_adventurer":{"status":"ACTIVE","manual":true,"steps":[0],"objective":1}}}
            """).getAsJsonObject());
        assertEquals(2, progress.next(Catalog.quest("lone_adventurer")));
        assertEquals(Set.of(0, 1), progress.state("lone_adventurer").steps);
        assertEquals(1, progress.next(Catalog.quest("shaggys_quest")));
        assertEquals(Set.of(0), progress.state("smelter_sienna").steps);
        assertEquals(Progress.Status.UNKNOWN, progress.status("cobblestone_quota"));
    }

    @Test
    void questLogArrowsAndAreaTravelHaveSpecificTargets() {
        Progress p = Progress.now();
        Learn.entry("Quest Log » Active Quests [1/2]", "Shaggy’s Quest", List.of("➜ Kill an Arachne's Keeper"));
        assertEquals(Set.of(0), p.state("shaggys_quest").steps);
        p.track("shaggys_quest");
        Current.update("combat_1");
        assertEquals("Arachne's Sanctuary", Current.goals().getFirst().target().label());
        Learn.entry("Quest Log » Completed Quests (1 / 3)", "Shaggy's Quest", List.of());
        assertEquals(Progress.Status.DONE, p.status("shaggys_quest"));
        assertEquals("fishing_1", Objectives.destination("Travel to the \ue067 Backwater Bayou."));
        p.track("helpful_farmer");
        Learn.objective("Bring 25 Wheat to Sam");
        Current.update("hub");
        assertFalse(Current.goals().getFirst().target().via().isEmpty());
        Current.update("garden");
        assertEquals("The Garden", Current.location(Current.goals().getFirst()));
    }

    @Test
    void npcFinderKeepsTheQuestAndPinAndClearsAtDialogue() {
        Progress p = Progress.now();
        p.track("time_to_strike");
        Npc jax = NpcSearch.find("archer", "hub", null).getFirst();
        assertEquals("Jax", jax.name());
        Current.locate(jax);
        Current.update("hub");
        assertEquals("Jax", Current.goals().getFirst().target().label());
        assertEquals("time_to_strike", p.tracked);
        Learn.chat("[NPC] Jax: Hello");
        Current.update("hub");
        assertNull(Current.located());
        assertEquals("Bartender", Current.goals().getFirst().target().label());
        Current.locate(jax);
        Current.locate(jax);
        assertNull(Current.located());
    }

    @Test
    void tipsAreReadOnlyAndPreferLocalProgress() {
        Progress p = Progress.now();
        assertNotNull(p.recommend("hub"));
        assertTrue(p.quests.isEmpty());
        Learn.objective("Kill nearby Endermen (1/5)");
        Learn.objective("Kill an Arachne's Keeper");
        assertEquals("shaggys_quest", p.recommend("combat_1").id());
        assertEquals("lone_adventurer", p.recommend("combat_3").id());
        assertEquals("", p.focus);
        assertEquals("", p.tracked);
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
