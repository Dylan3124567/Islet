package dylan.islet.coop;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

class EmojiTest {
    @Test
    void shortcuts() throws IOException {
        assertEquals("❤😂 👍 👎 :unknown:", Emoji.expand(":HEART::joy: :+1: :-1: :unknown:"));
        String link = "https://example.org/$1/:heart:";
        assertEquals(link + " 💎", Emoji.expand(link + " :diamond:"));
        StringBuilder symbols = new StringBuilder();
        for (Emoji entry : Emoji.ALL) {
            assertEquals(entry.symbol, Emoji.expand(":" + entry.alias + ":"));
            symbols.append(entry.symbol);
        }
        try (var file = getClass().getResourceAsStream("/assets/islet/font/coop_emoji.json")) {
            var bitmap = JsonParser.parseString(new String(file.readAllBytes(), StandardCharsets.UTF_8))
                .getAsJsonObject().getAsJsonArray("providers").get(0).getAsJsonObject();
            var rows = bitmap.getAsJsonArray("chars");
            assertEquals(symbols.toString(), rows.get(0).getAsString() + rows.get(1).getAsString());
        }
    }
}
