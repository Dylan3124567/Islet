package dylan.islet.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

public class ParseTest {
    private static final Set<ActionBar.Kind> ALL = Set.of(ActionBar.Kind.values());

    private static String plain(String coded) {
        return new Plain(coded).text;
    }

    @Test
    void realActionBar() {
        Stats s = new Stats();
        ActionBar bar = new ActionBar("§c172/172\ue010     §a446§a\ue008 Defense     §b107/107\ue003 Mana     ", s, 0);
        assertEquals(172, s.health);
        assertEquals(172, s.maxHealth);
        assertEquals(446, s.defense);
        assertEquals(107, s.mana);
        assertEquals(107, s.maxMana);
        assertTrue(s.seenBars);
        assertEquals("", bar.rest(ALL::contains));
    }

    @Test
    void onlyTheShownPartsAreCut() {
        ActionBar bar = new ActionBar("§c172/172\ue010     §a446§a\ue008 Defense     §b107/107\ue003 Mana", new Stats(), 0);
        String rest = bar.rest(kind -> kind == ActionBar.Kind.MANA);
        assertEquals("172/172\ue010     446\ue008 Defense", plain(rest));
        assertEquals("172/172\ue010", plain(bar.rest(kind -> kind != ActionBar.Kind.HEALTH)));
    }

    @Test
    void unknownTextStays() {
        ActionBar bar = new ActionBar("§c172/172❤     §6§lSomething New 5     §b107/107✎ Mana", new Stats(), 0);
        String rest = bar.rest(ALL::contains);
        assertEquals("Something New 5", plain(rest));
        assertTrue(rest.contains("§6§l"));
    }

    @Test
    void oldSymbolsAndAbsorption() {
        Stats s = new Stats();
        new ActionBar("§6350/300❤     §a120❈ Defense     §b80/100✎ Mana", s, 0);
        assertEquals(300, s.health);
        assertEquals(50, s.absorption);
        assertEquals(120, s.defense);
        assertEquals(80, s.mana);
    }

    @Test
    void overflowMana() {
        Stats s = new Stats();
        new ActionBar("§b1,000/1,000\ue003 §31,200\ue017", s, 0);
        assertEquals(1000, s.mana);
        assertEquals(1200, s.overflow);
        assertEquals("", new ActionBar("§b1,000/1,000\ue003 §31,200\ue017", s, 0).rest(ALL::contains));
    }

    @Test
    void skillXp() {
        Stats s = new Stats();
        ActionBar bar = new ActionBar("§3+5 Mining (1,234/5,000)     §c172/172\ue010", s, 7);
        assertEquals("Mining", s.skill);
        assertEquals(5, s.skillGain);
        assertEquals(7, s.skillTick);
        assertEquals(24.68, s.skillPercent, 0.01);
        new ActionBar("§3+10.5 Farming (45.2%)", s, 9);
        assertEquals(45.2, s.skillPercent, 0.01);
        assertEquals("172/172\ue010", plain(bar.rest(kind -> kind == ActionBar.Kind.SKILL)));
        new ActionBar("+5 Mining (250,000,000/1B)", s, 10);
        assertEquals(25, s.skillPercent, 0.01);
        assertEquals("+2..5 Mining (45.2%)", new ActionBar("+2..5 Mining (45.2%)", s, 11).rest(ALL::contains));
        assertEquals(10, s.skillTick);
    }

    @Test
    void abilityDrillSecretsRift() {
        Stats s = new Stats();
        new ActionBar("§b-50 Mana (§6Instant Transmission§b)", s, 3);
        assertEquals("Instant Transmission", s.ability);
        assertEquals(3, s.abilityTick);
        new ActionBar("§2§l3,000/3k Drill Fuel", s, 0);
        assertEquals("3,000/3k", s.drillFuel);
        new ActionBar("§7[§a4§7/§a9§7] §a4/9 Secrets", s, 0);
        assertEquals("4/9", s.secrets);
        new ActionBar("§a2m 30s ф Left", s, 0);
        assertEquals("2m 30s", s.riftTime);
    }

    @Test
    void realSidebar() {
        Stats s = new Stats();
        List<String> lines = List.of("12/18/26 m92BM", "  ", " Early Winter 1st", " 10:20am", " \ue067 Your Island", "      ", "Flight Duration: 29:01", "Purse: 17,798", "         ", "www.hypixel.net");
        boolean[] keep = Sidebar.read(lines, s);
        assertEquals("m92BM", s.server);
        assertEquals("Early Winter 1st", s.date);
        assertEquals("10:20am", s.time);
        assertEquals("Your Island", s.location);
        assertEquals("17,798", s.purse);
        for (int i = 0; i < keep.length; i++) assertEquals(i == 6, keep[i], "line " + i);
        Sidebar.read(List.of("ф Wizard Tower", "Motes: 300"), s);
        assertTrue(s.rift);
        assertEquals("", s.purse + s.server + s.time + s.date);
        assertEquals(17798, Purse.parse("17,798.9"));
        assertEquals(-1, Purse.parse("99999999999999999999999"));
    }

    @Test
    void realTabList() {
        Stats s = new Stats();
        List<String> lines = List.of(
            "          Coop (2)", "[6] Steve", "Robin (Offline 22h)", "", "",
            "               Info", "Area: Private Island", " Server: mini92BM", " Gems: 0", "", "Profile: Watermelon", " SB Level: [6] 96/100 XP",
            " Bank: 0 / 279.1k", " Interest: 30 Hours (5.6k)", "", "Pet:", " [Lvl 20] Iron Golem", " 561.7/600 XP (93.6%)", "",
            "Fire Sales: (1)", " Starts in: 13h", "", "               Info", "Election: 2d", " Paul: |||||||||| (62%)", " Diana: |||||||||| (25%)", " Diaz: |||||||||| (5%)",
            "", "Event: Traveling Zoo", " Ends In: 51m", "", "Minions: 5/6", " 4x Wheat II [FULL]", " 1x Wheat III [FULL]");
        TabList.read(lines, s);
        assertEquals("Private Island", s.area);
        assertEquals("Watermelon", s.profile);
        assertEquals("6", s.level);
        assertEquals("96/100", s.levelXp);
        assertEquals("0 / 279.1k", s.bank);
        assertEquals("Iron Golem", s.petName);
        assertEquals("20", s.petLevel);
        assertEquals("561.7/600", s.petXp);
        assertEquals(93.6, s.petPercent, 0.01);
        assertEquals("5/6", s.minionCount);
        assertEquals(List.of("4x Wheat II [FULL]", "1x Wheat III [FULL]"), s.minions);
        assertEquals(List.of("Traveling Zoo", "Ends In: 51m"), s.sections.get("Event"));
        assertEquals(3, s.sections.get("Election").size());
        assertTrue(s.sections.containsKey("Fire Sales"));
    }

    @Test
    void madeUpTabList() {
        Stats s = new Stats();
        TabList.read(List.of("Pet:", " [Lvl 100] Ender Dragon", " MAX LEVEL", "", "Active Effects: (2)", " God Potion 23:10", " Cookie Buff 3d"), s);
        assertEquals("Ender Dragon", s.petName);
        assertEquals(100, s.petPercent);
        assertEquals(3, s.sections.get("Active Effects").size());
    }
}
