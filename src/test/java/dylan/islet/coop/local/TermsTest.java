package dylan.islet.coop.local;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class TermsTest {
    private static final Terms ENGLISH = terms("en_pb");
    private static final Terms PORTUGUESE = terms("pb_en");

    private static Terms terms(String pair) {
        try {
            JsonObject list = new JsonObject();
            JsonArray keep = new JsonArray();
            list.add("keep", keep);
            Files.readAllLines(Path.of("tools/chat/faces.txt")).forEach(keep::add);
            JsonObject kind = null;
            for (String line : Files.readAllLines(Path.of("tools/chat/" + pair + ".txt"))) {
                if (line.startsWith("[")) list.add(line.substring(1, line.length() - 1), kind = new JsonObject());
                else if (line.contains(" = ")) kind.addProperty(line.split(" = ")[0], line.split(" = ")[1]);
                else keep.add(line);
            }
            return new Terms(list);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    //the translator is played by something that puts a # on every letter it gets
    private static void says(Terms terms, String text, String said) {
        assertEquals(said, terms.say(text, part -> terms.alone(part, rest -> rest.replaceAll("\\p{L}", "#"))), text);
    }

    @Test
    void everyFaceStays() throws IOException {
        for (String face : Files.readAllLines(Path.of("tools/chat/faces.txt"))) {
            says(ENGLISH, "hi " + face + " hi", "## " + face + " ##");
            says(PORTUGUESE, face, face);
        }
    }

    @Test
    void stretchedFaces() {
        for (String face : new String[] {"OwO", "owo", ";-;", ";--;", ";----;", "-w-", ":3", ":33", "T___T", "xDDDD", ":)))", "^^^", "UWU"}) says(ENGLISH, "hi " + face, "## " + face);
        says(ENGLISH, "hi:3", "##:3");
    }

    @Test
    void laughs() {
        says(ENGLISH, "lmao hi", "kkkk ##");
        says(ENGLISH, "LMAOOO", "KKKK");
        says(PORTUGUESE, "oi kkkkkkkkk", "## lmao");
        says(PORTUGUESE, "KKKKK", "LMAO");
        says(PORTUGUESE, "rsrsrs", "hehe");
        says(ENGLISH, "hahahaha hi", "hahahaha ##");
    }

    @Test
    void wordsThatMeanMoreOnTheirOwn() {
        says(PORTUGUESE, "nossa!", "wow!");
        says(PORTUGUESE, "Nossa, ilha", "Wow, ####");
        says(PORTUGUESE, "nossa ilha", "##### ####");
        says(ENGLISH, "bet", "fechou");
        says(ENGLISH, "i bet", "# ###");
    }

    @Test
    void otherThingsArentFaces() {
        for (String text : new String[] {"12:30", "1.3.5", "x:3 y:70", "10-3-2", "rock-n-roll", "0.5", "(5)", "well-known", "3 > 2", "note: hi"}) says(ENGLISH, text, text.replaceAll("\\p{L}", "#"));
    }
}
