package dylan.islet.words;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertNull;

import dylan.islet.Runs;
import java.io.StringReader;
import java.util.List;
import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.Test;

class BookTest {
    private static Runs runs(String text) {
        return Runs.of(Component.literal(text));
    }

    private static String key(String text) {
        return Key.of(runs(text)).text();
    }

    @Test
    void commaEndsAnAmountAndMissingBulletsStayAbsent() {
        assertEquals("Tier #, upgrade at #.", key("Tier 5, upgrade at 1,250."));
        Book book = Book.read("pt", new StringReader("{\"* §1Honeyhives §2refill §3#% §4faster.\":\"* §1Colmeias §2reabastecem §3#% §4mais rápido.\"}"));
        assertEquals("Colmeias reabastecem 10% mais rápido.", book.find(runs("Honeyhives refill 10% faster.")).plain());
    }

    @Test
    void sameKeyForEveryAmountAndColor() {
        assertEquals("Grants §1+#* Strength §2for #s.", key("§7Grants §a+5❁ Strength §7for 10s."));
        assertEquals(key("§7Grants §a+5❁ Strength §7for 10s."), key("§8Grants§c +1,250.5\ue00d Strength§8 for 3s."));
        assertEquals("Wheat Minion #", key("§9Wheat Minion XI"));
        assertEquals("I love it", key("I love it"));
        assertEquals("Requires Combat Skill #.", key("Requires Combat Skill 22."));
        assertEquals("* x #", key("# x 3"));
    }

    @Test
    void putsEverythingBack() {
        Book ru = Book.read("ru", new StringReader("{\"Grants §1+#* Strength §2for # coins.\": \"Даёт §1+#* к силе §2за # {монету|монеты|монет}.\", \"#x §1Wheat\": \"§1Пшеница §0(#)\"}"));
        Runs found = ru.find(runs("§7Grants §a+5❁ Strength §7for 21 coins."));
        assertEquals("Даёт +5❁ к силе за 21 монету.", found.plain());
        assertEquals("+5❁ к силе ", found.runs().stream().filter(run -> run.style().getColor() != null && run.style().getColor().getValue() == 0x55FF55).map(Runs.Run::text).reduce("", String::concat));
        assertEquals("Даёт +5❁ к силе за 13 монет.", ru.find(runs("§7Grants §a+5❁ Strength §7for 13 coins.")).plain());
        assertEquals("Даёт +5❁ к силе за 3 монеты.", ru.find(runs("§7Grants +5❁ Strength for 3 coins.")).plain());
        assertEquals("Пшеница (64)", ru.find(runs("§764x §aWheat")).plain());
        assertNull(ru.find(runs("Something else")));
    }

    @Test
    void literalNumbersAndMissingCaptures() {
        Book book = Book.read("pt", new StringReader("{\"100% renewable energy!\":\"Energia 100% renovável!\", \"Get {1}!\":\"Pegue {2}!\"}"));
        assertEquals("Energia 100% renovável!", book.find(runs("100% renewable energy!")).plain());
        assertNull(book.shape(runs("Get Wheat!"), name -> name));
        assertNull(book.find(runs("")));
    }

    @Test
    void takesNamesApart() {
        Words.settings = new WordsSettings();
        Words.reading(true);
        Words.use(Book.read("ru", new StringReader("{\"Requires\": \"Требуется\", \"Ender Pearl\": \"Эндер-жемчуг\", \"VIII\": \"VIII\", \"HotM #\": \"Сердце горы #\", \"Sadan\": \"Садан\", \"Master Mode\": \"Мастер-режим\", \"Lvl #\": \"Ур. #\", \"Fierce\": \"Свирепый\", \"Boots\": \"Сапоги\", \"Wheat\": \"Пшеница\", \"Oh, darn it :(\": \"Ох, чёрт :(\", \"Hi, {1=}\\\\. Got a minute\\\\?\": \"Привет, {1=}. Есть минутка?\", \"You sold {1} x{2=} for {3=} Coins!\": \"Продано: {1} x{2=}, монет: {3=}!\", \"Use (?:the |an? )?{1}\": \"Используйте: {1}\"}")));
        assertEquals("Требуется: Эндер-жемчуг VIII", Words.name(Component.literal("Requires: Ender Pearl VIII")).getString());
        assertEquals("Эндер-жемчуг X & Сердце горы 5", Words.name(Component.literal("Ender Pearl X & HotM 5")).getString());
        assertEquals("Садан (Мастер-режим) Ур. 7", Words.name(Component.literal("Sadan (Master Mode) Lvl 7")).getString());
        assertEquals("Сапоги (Свирепый)", Words.name(Component.literal("Fierce Boots")).getString());
        assertEquals("Продано: Пшеница x64, монет: 1,200!", Words.name(Component.literal("§aYou sold §fWheat §8x64 §afor §61,200 Coins§a!")).getString());
        assertEquals("Ох, чёрт :(", Words.name(Component.literal("Oh, darn it :(")).getString());
        assertEquals("✆ Привет, Steve. Есть минутка?", Words.name(Component.literal("✆ Hi, Steve. Got a minute?")).getString());
        assertEquals("[NPC] Dr. Stone: Пшеница", Words.name(Component.literal("[NPC] Dr. Stone: Wheat")).getString());
        assertEquals("﴾ [Lv30] Садан 2,000/2,000❤ ﴿", Words.name(Component.literal("﴾ [Lv30] Sadan 2,000/2,000❤ ﴿")).getString());
        for (String player : new String[] {"Steve: hi", "[MVP+] Steve: hi", "[123] [VIP] Steve: hi", "Party > Steve: hi", "Party > Steve", "From Alice", "To Alex"}) assertTrue(Words.said(player), player);
        for (String server : new String[] {"[BOSS] Storm: hi", "[NPC] Jerry: hi", "Wheat: 3"}) assertFalse(Words.said(server), server);
        assertEquals("Используйте: Садан", Words.name(Component.literal("Use the Sadan")).getString());
        assertEquals("Use in the crafting grid.", Words.name(Component.literal("Use in the crafting grid.")).getString());
        Words.use(null);
    }

    @Test
    void splitsShouts() {
        Words.settings = new WordsSettings();
        Words.reading(true);
        Words.use(Book.read("es", new StringReader("{\"SOUL!\": \"¡ALMA!\", \"RARE DROP!\": \"¡BOTÍN RARO!\", \"Fairy Soul\": \"Alma de hada\", \"Pets\": \"Mascotas\", \"Bazaar\": \"Bazar\", \"You found (?:an? )?{1}!\": \"¡Has encontrado: {1}!\"}")));
        assertEquals("¡ALMA! ¡Has encontrado: Alma de hada!", Words.name(Component.literal("SOUL! You found a Fairy Soul!")).getString());
        assertEquals("¡BOTÍN RARO! Alma de hada", Words.name(Component.literal("RARE DROP! Fairy Soul")).getString());
        assertEquals("[Bazar] ¡Has encontrado: Alma de hada!", Words.name(Component.literal("[Bazaar] You found a Fairy Soul!")).getString());
        assertEquals("(1/2) Mascotas", Words.name(Component.literal("(1/2) Pets")).getString());
        assertEquals("⏣ Mascotas", Words.name(Component.literal("⏣ Pets")).getString());
        Words.use(null);
    }

    //a pattern made from a line that is only a name would take every other text
    @Test
    void noPatternTakesEverything() {
        for (String language : new String[] {"pt_br", "es_es", "mk_mk", "ru_ru"}) {
            Book book = Book.open(language);
            for (String text : new String[] {"Zorp", "Zorp!", "Zorp.", "Zorp blim", "Zorp: +100", "Zorp blim, quop and vex", "Hey everyone come here!"}) {
                assertNull(book.shape(runs(text), name -> name), language + " " + text);
            }
        }
    }

    @Test
    void partialWrappedDescriptionKeepsKnownSentences() {
        Words.settings = new WordsSettings();
        Words.reading(true);
        Words.use(Book.read("pt", new StringReader("{\"Follow the path to the nearest village.\":\"Siga o caminho até a aldeia mais próxima.\"}")));
        try {
            var part = Split.paragraphs(List.of(Component.literal("Follow the path to the nearest"), Component.literal("village. New text here.")));
            assertEquals(1, part.size());
            assertEquals("Siga o caminho até a aldeia mais próxima. New text here.", Words.name(Split.join(part.getFirst()).text()).getString());
        } finally {
            Words.use(null);
        }
    }

    @Test
    void areaNameAfterWrappedIcon() {
        List<Component> lines = List.of(Component.literal("§6This item will vanish from your"), Component.literal("§6inventory after leaving the §7\uE067"), Component.literal("§2Critter Safari§6!"));
        var parts = Split.paragraphs(lines);
        assertEquals(1, parts.size());
        for (String language : List.of("pt_br", "es_es", "mk_mk", "ru_ru")) {
            Runs translated = Book.open(language).find(Split.join(parts.getFirst()));
            assertTrue(translated.plain().contains("\uE067"), language);
            assertFalse(translated.plain().contains("will vanish"), language);
        }
    }

    @Test
    void putsWrappedLinesTogether() {
        List<Component> lore = List.of(Component.literal("§7Damage: §c+20"), Component.literal("§7Strength: §c+20"), Component.literal(""),
            Component.literal("§6Ability: Echo §e§lRIGHT CLICK"), Component.literal("§7Show the way to the next or nearby §6Griffin"), Component.literal("§6Burrow§7."), Component.literal("§8Cooldown: §a2s"));
        var parts = Split.paragraphs(lore);
        assertEquals(6, parts.size());
        assertEquals("Show the way to the next or nearby Griffin Burrow.", Split.join(parts.get(4)).plain());
    }
}
