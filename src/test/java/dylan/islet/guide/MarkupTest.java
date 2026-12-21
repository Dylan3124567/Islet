package dylan.islet.guide;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dylan.islet.Skyblock;
import dylan.islet.words.Book;
import dylan.islet.words.Words;
import dylan.islet.words.WordsSettings;
import java.io.StringReader;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.network.chat.Style;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

public class MarkupTest {
    @AfterEach
    void off() {
        Words.use(null);
        Skyblock.set(false);
    }

    @Test
    void aWideCellCannotPushTheLastColumnOffThePage() {
        int[] widths = Table.share(new int[] { 1100, 100, 90, 65 }, 290);
        assertTrue(java.util.Arrays.stream(widths).sum() <= 290);
        assertEquals(65, widths[3]);
    }

    @Test
    void linksAndBoldMoveWithTheirWords() {
        Words.settings = new WordsSettings();
        Skyblock.set(true);
        Words.use(Book.read("es", new StringReader("{\"Buy §1# §2of §3Enchanted Diamond §4for # coins.\": \"Por #2 monedas, compra §1#1 §3Diamante encantado§4.\"}")));
        List<String> runs = new ArrayList<>();
        Markup.read("Buy **16** of [[ENCHANTED_DIAMOND|Enchanted Diamond]] for 2,000 coins.", null).visit((style, text) -> {
            runs.add(text + "|" + style.isBold() + "|" + style.getInsertion());
            return Optional.empty();
        }, Style.EMPTY);
        assertEquals(List.of("Por 2,000 monedas, compra |false|null", "16 |true|null", "Diamante encantado|false|ENCHANTED_DIAMOND", ".|false|null"), runs);
    }
}
