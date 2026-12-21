package dylan.islet.coop;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.Gson;
import com.google.gson.JsonParser;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class RelayTest {
    @Test
    void offlinePreference() {
        Line line = new Line(UUID.randomUUID(), "Robin", "pt_br", "oi");
        assertFalse(Line.unpack(line.pack(), 0).local);
        line.local = true;
        line.wide = line.high = 24;
        Line copy = Line.unpack(line.pack(), 0);
        assertTrue(copy.local && copy.picture());
        var json = JsonParser.parseString(line.pack()).getAsJsonObject();
        json.remove("local");
        assertFalse(Line.unpack(json.toString(), 0).local);
        json.addProperty("local", "maybe");
        assertNull(Line.unpack(json.toString(), 0));
        line.receivedLocal = line.translating = true;
        Gson gson = new Gson();
        Line saved = gson.fromJson(gson.toJson(line), Line.class);
        assertTrue(saved.local && saved.receivedLocal);
        assertFalse(saved.translating);
        assertFalse(saved.pack().contains("receivedLocal"));
    }

    @Test
    void relayAndHistory() {
        String server = "https://ntfy.sh";
        assertTrue(Relay.sameServer(server, server + "/file/abc"));
        assertFalse(Relay.sameServer(server, "http://ntfy.sh/file/abc"));
        assertFalse(Relay.sameServer(server, "https://other.example/file/abc"));
        assertFalse(Relay.valid("https://"));
        Line line = new Line(UUID.randomUUID(), "Robin", "pt_br", "oi");
        assertTrue(line.valid());
        line.id = "../outside";
        assertFalse(line.valid());
        String prefix = "a".repeat(Line.LONGEST - 1);
        assertEquals(prefix, Line.clean(prefix + "😀"));
    }
}
