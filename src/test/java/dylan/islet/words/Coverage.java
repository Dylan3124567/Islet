package dylan.islet.words;

import dylan.islet.Runs;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

//sends every text in ISLET_CORPUS through the words and writes what comes out to ISLET_OUT, one file per source and language
@EnabledIfEnvironmentVariable(named = "ISLET_CORPUS", matches = ".+")
class Coverage {
    @Test
    void measure() throws Exception {
        Words.settings = new WordsSettings();
        Words.reading(true);
        Path out = Path.of(System.getenv("ISLET_OUT"));
        Files.createDirectories(out);
        for (String language : System.getenv().getOrDefault("ISLET_LANGS", "pt_br").split(",")) {
            Words.use(Book.open(language));
            try (var files = Files.list(Path.of(System.getenv("ISLET_CORPUS")))) {
                for (Path file : files.filter(f -> f.toString().endsWith(".txt")).toList()) {
                    List<String> rows = new ArrayList<>();
                    for (String text : Files.readAllLines(file)) rows.addAll(run(text));
                    Files.write(out.resolve(language + "." + file.getFileName()), rows);
                }
            }
        }
        Words.use(null);
    }

    //a text with \u0001 in it is a tooltip, its paragraphs are done on their own
    private static List<String> run(String text) {
        List<Component> lines = new ArrayList<>();
        for (String line : text.split("\u0001", -1)) lines.add(Component.literal(line));
        List<String> rows = new ArrayList<>();
        for (List<Runs> part : Split.paragraphs(lines)) {
            Runs joined = Split.join(part);
            String english = joined.plain().strip();
            if (english.isEmpty()) continue;
            String done = Words.name(joined.text()).getString().strip();
            rows.add((done.equals(english) ? "same" : "done") + "\t" + english.replace("\t", " ") + "\t" + done.replace("\t", " "));
        }
        return rows;
    }
}
