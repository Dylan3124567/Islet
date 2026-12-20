package dylan.islet.words;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dylan.islet.guide.Book;
import dylan.islet.guide.Doc;
import dylan.islet.guide.Library;
import dylan.islet.guide.Markup;
import dylan.islet.guide.Stages;
import dylan.islet.Runs;
import com.mojang.serialization.JsonOps;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipFile;
import net.minecraft.SharedConstants;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

//writes every piece of text there is to translate to a file, with how often it shows up. run it with ISLET_REPO and ISLET_WORDS set
@EnabledIfEnvironmentVariable(named = "ISLET_WORDS", matches = ".+")
class WordList {
    private static final List<String> GUIDE_IDS = List.of("id", "ids", "t", "kind", "icon", "part", "what", "mark", "re", "systems", "go", "npc");
    private static final String[] CONSTANTS = {"abiphone", "attribute_shards", "bestiary", "carnivalshops", "essenceshops", "garden", "gemstones", "hotflayout", "hotmlayout",
        "islands", "leveling", "pets", "reforges", "reforgestones", "rift_guide", "sacks", "skymart"};

    private final Map<String, Integer> names = new LinkedHashMap<>();
    private final Map<String, Integer> texts = new LinkedHashMap<>();

    @Test
    void write() throws Exception {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        try (ZipFile zip = new ZipFile(System.getenv("ISLET_REPO"))) {
            for (var entry : zip.stream().filter(e -> e.getName().contains("/items/") && e.getName().endsWith(".json")).toList()) {
                JsonObject json = JsonParser.parseReader(new InputStreamReader(zip.getInputStream(entry), StandardCharsets.UTF_8)).getAsJsonObject();
                name(json.get("displayname").getAsString());
                List<Component> lore = new ArrayList<>();
                for (JsonElement line : json.getAsJsonArray("lore")) lore.add(Component.literal(line.getAsString()));
                lore(lore);
            }
            for (String name : CONSTANTS) {
                var entry = zip.stream().filter(e -> e.getName().endsWith("/constants/" + name + ".json")).findFirst().orElseThrow();
                strings(JsonParser.parseReader(new InputStreamReader(zip.getInputStream(entry), StandardCharsets.UTF_8)));
            }
        }
        joined = false;
        for (String folder : new String[] {"src/gametest/resources/menus", "src/main/resources/assets/islet/quests"}) {
            if (!Files.isDirectory(Path.of(folder))) continue;
            try (var files = Files.walk(Path.of(folder))) {
                for (Path file : files.filter(f -> f.toString().endsWith(".json")).sorted().toList()) {
                    JsonElement json = JsonParser.parseString(Files.readString(file));
                    if (folder.endsWith("menus")) menu(json.getAsJsonObject());
                    else strings(json);
                }
            }
        }
        Doc doc = new Doc();
        Library library = new Library(Path.of(System.getenv("ISLET_REPO")), Stages.load(doc.order()));
        book = new Book(doc, library, null);
        try (var files = Files.walk(Path.of("src/main/resources/assets/islet/guide"))) {
            for (Path file : files.filter(f -> f.toString().endsWith(".json")).sorted().toList()) guide(JsonParser.parseString(Files.readString(file)), "");
        }
        Path extra = Path.of(System.getenv("ISLET_WORDS")).resolve("extra.txt");
        if (Files.exists(extra)) Files.readAllLines(extra).forEach(line -> lore(List.of(Component.literal(line))));
        Path out = Path.of(System.getenv("ISLET_WORDS"));
        Files.createDirectories(out);
        save(out.resolve("names.tsv"), names);
        save(out.resolve("texts.tsv"), texts);
    }

    //the saved menus have the title, names and lore as text components
    private void menu(JsonObject json) {
        if (json.has("title")) lore(List.of(Component.literal(json.get("title").getAsString())));
        for (JsonElement slot : json.getAsJsonArray("slots")) {
            JsonObject parts = slot.getAsJsonObject().getAsJsonObject("stack").getAsJsonObject("components");
            if (parts == null) continue;
            for (String name : new String[] {"minecraft:custom_name", "minecraft:item_name"}) {
                if (parts.has(name)) lore(List.of(read(parts.get(name))));
            }
            List<Component> lore = new ArrayList<>();
            if (parts.has("minecraft:lore")) parts.getAsJsonArray("minecraft:lore").forEach(line -> lore.add(read(line)));
            lore(lore);
        }
    }

    private static Component read(JsonElement json) {
        return ComponentSerialization.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
    }

    //constants break lore into lines, our own files dont
    private boolean joined = true;

    //any text in a data file that isnt an id, a link or a formula
    private void strings(JsonElement json) {
        if (json.isJsonObject()) {
            json.getAsJsonObject().entrySet().forEach(entry -> {
                if (entry.getKey().matches("[A-Z].*[a-z].* .*|[A-Z][a-z]+")) lore(List.of(Component.literal(entry.getKey())));
                strings(entry.getValue());
            });
        } else if (json.isJsonArray()) {
            List<Component> lines = new ArrayList<>();
            for (JsonElement part : json.getAsJsonArray()) {
                if (part.isJsonPrimitive() && joined && text(part.getAsString())) lines.add(Component.literal(part.getAsString().replaceAll("\\{[A-Za-z]+}", "1")));
                else strings(part);
            }
            lore(lines);
        } else if (json.isJsonPrimitive() && text(json.getAsString())) {
            for (String line : json.getAsString().replaceAll("\\{[A-Za-z]+}", "1").split("\n")) lore(List.of(Component.literal(line)));
        }
    }

    private Book book;

    //the guide texts as they are drawn, links are their label there
    private void guide(JsonElement json, String key) {
        if (json.isJsonObject()) json.getAsJsonObject().entrySet().forEach(entry -> guide(entry.getValue(), entry.getKey()));
        else if (json.isJsonArray()) json.getAsJsonArray().forEach(part -> guide(part, key));
        else if (!GUIDE_IDS.contains(key) && json.getAsString().matches("(?s).*[A-Za-z].*")) lore(List.of(Markup.read(json.getAsString(), book)));
    }

    private static boolean text(String value) {
        return !value.matches("(?s)[A-Z0-9_;:\\-.+]+|[a-z0-9_:/.\\-]+|[A-Za-z0-9+/=]{30,}|[\\d\\W]*|https?:.*|\\(.*|.*automatically generated.*");
    }

    private static void save(Path path, Map<String, Integer> found) throws Exception {
        StringBuilder out = new StringBuilder();
        found.forEach((key, count) -> out.append(count).append('\t').append(key).append('\n'));
        Files.writeString(path, out);
        System.out.println(path.getFileName() + ": " + found.size() + " pieces, " + found.keySet().stream().mapToInt(String::length).sum() + " letters");
    }

    private void name(String text) {
        Split.Piece core = Split.core(Runs.of(Component.literal(text)));
        if (core != null) names.merge(Key.of(core.runs()).text(), 1, Integer::sum);
    }

    private void lore(List<Component> lines) {
        for (List<Runs> part : Split.paragraphs(lines)) {
            for (Split.Piece sentence : Split.sentences(Split.join(part))) piece(sentence.runs());
        }
    }

    //the same steps Words takes, but it always takes apart what can be
    private void piece(Runs runs) {
        Split.Piece core = Split.core(runs);
        if (core == null) return;
        Runs text = core.runs();
        int[] label = Split.label(text);
        String plain = text.plain();
        if (label != null && Split.shortValue(plain.substring(label[1]))) {
            piece(text.cut(0, label[0]));
            piece(text.cut(label[1], plain.length()));
            return;
        }
        List<Split.Piece> list = Split.list(text);
        if (!list.isEmpty()) {
            for (Split.Piece part : list) piece(part.runs());
            return;
        }
        texts.merge(Key.of(text).text(), 1, Integer::sum);
    }
}
