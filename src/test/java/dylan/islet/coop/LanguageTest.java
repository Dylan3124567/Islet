package dylan.islet.coop;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import dylan.islet.coop.local.Language;
import java.io.IOException;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

//needs the real files, put the folder theyre in into ISLET_LANGUAGES
class LanguageTest {
    private static Language open(String pair, String from, String to) throws IOException {
        String folder = System.getenv("ISLET_LANGUAGES");
        assumeTrue(folder != null);
        return new Language(Path.of(folder, "translate-" + pair + "-1_9.argosmodel"), from, to);
    }

    @Test
    void portuguese() throws IOException {
        Language language = open("pb_en", "pt", "en");
        assertEquals("Can you help me kill the dragon tonight?", language.say("Você pode me ajudar a matar o dragão hoje à noite?"));
        assertEquals("Did you see how much the pickaxe is costing?", language.say("vc viu quanto ta custando a picareta?"));
        assertEquals("Get Hyperion from the treasure chest. I'm on the island! Are you coming?", language.say("Pega o Hyperion no baú do tesouro. Eu estou na ilha! Você vem?"));
        assertEquals("I don't know. https://example.com/lol /warp hub", language.say("nao sei https://example.com/lol /warp hub"));
        assertEquals("gg", language.say("gg"));
        assertEquals("1.5M", language.say("1.5M"));
    }

    @Test
    void english() throws IOException {
        Language language = open("en_pb", "en", "pt");
        assertEquals("Preciso de 5 milhões de moedas", language.say("I need 5 million coins"));
        assertEquals("Verifique o baú", language.say("check the chest"));
        assertEquals("haha 😂 Eu morri de novo", language.say("lol 😂 I died again"));
    }
}
