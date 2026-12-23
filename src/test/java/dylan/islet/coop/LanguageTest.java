package dylan.islet.coop;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import dylan.islet.coop.local.Language;
import java.io.IOException;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

//needs the real files, put the folder theyre in into ISLET_LANGUAGES
class LanguageTest {
    @Test
    void translatorMarkupFallsBackToOriginal() {
        Line line = new Line();
        line.text = "love you";
        for (String text : new String[]{"- <g id=\"11\">Love </g>you.", "&lt;g id=11&gt;love", "<ph/>", "Love You"}) {
            line.translated = text;
            Translate.put(line, line.translated);
            assertEquals("", line.translated);
            assertEquals("love you", line.text);
        }
        Translate.put(line, "te amo <3");
        assertEquals("te amo <3", line.translated);
        var result = com.google.gson.JsonParser.parseString("""
                {"matches":[{"target":"pt-BR","segment":"love soup","translation":"irrelevant"},
                            {"target":"pt-BR","segment":"love you","translation":"Te amo"}]}
                """).getAsJsonObject();
        Translate.accept(line, result, "<g id=1>love</g> you", "pt-BR");
        assertEquals("Te amo", line.translated);
    }

    private static Language open(String pair) throws IOException {
        String folder = System.getenv("ISLET_LANGUAGES");
        assumeTrue(folder != null);
        return new Language(Path.of(folder, "translate-" + pair + "-1_9_islet.argosmodel"));
    }

    @Test
    void portuguese() throws IOException {
        Language language = open("pb_en");
        assertEquals("Can you help me kill the dragon tonight?", language.say("Você pode me ajudar a matar o dragão hoje à noite?"));
        assertEquals("did you see how much the pickaxe is costing?", language.say("vc viu quanto ta custando a picareta?"));
        assertEquals("Get Hyperion from the treasure chest. I'm on the island! Are you coming?", language.say("Pega o Hyperion no baú do tesouro. Eu estou na ilha! Você vem?"));
        assertEquals("I don't know https://example.com/lol /warp hub", language.say("nao sei https://example.com/lol /warp hub"));
        assertEquals("gg", language.say("gg"));
        assertEquals("1.5M", language.say("1.5M"));
        assertEquals("I died again lmao", language.say("morri de novo kkkkkk"));
        assertEquals("wow", language.say("nossa"));
        assertEquals("our island", language.say("nossa ilha"));
        faces(language, "morri de novo", "I died again");
    }

    @Test
    void english() throws IOException {
        Language language = open("en_pb");
        assertEquals("Preciso de 5 milhões de moedas", language.say("I need 5 million coins"));
        assertEquals("verifique o baú", language.say("check the chest"));
        assertEquals("kkk 😂 Eu morri de novo", language.say("lol 😂 I died again"));
        assertEquals("eu morri de novo kkkk", language.say("i died again lmao"));
        faces(language, "i died again", "eu morri de novo");
    }

    private static void faces(Language language, String text, String said) {
        for (String face : new String[] {"OwO", "owo", ";-;", ";--;", "-w-", ":3", ":D", ";u;", "(owo)", "¯\\_(ツ)_/¯"}) {
            assertEquals(said + " " + face, language.say(text + " " + face));
            assertEquals(face, language.say(face));
        }
    }
}
