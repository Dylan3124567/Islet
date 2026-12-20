import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dylan.islet.coop.local.Language;
import dylan.islet.coop.local.Terms;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;

//puts the faces and words into a language file from argos. the ones it already gets right stay out
//java -cp "build/classes/java/main;<gson.jar>" tools/chat/Pack.java <translate-pb_en-1_9.argosmodel> <out folder>
public class Pack {
    //at the end, at the start and in the middle
    private static final Map<String, List<String>> AROUND = Map.of(
        "en", List.of("i died again %s", "%s where are you?", "i think %s is here", "hi %s how are you?", "%s help me", "i lost everything %s"),
        "pb", List.of("morri de novo %s", "%s cadê você?", "acho que %s aqui", "oi %s tudo bem?", "%s me ajuda", "perdi tudo %s"));

    private record Term(String kind, String from, String to) {
    }

    public static void main(String[] args) throws Exception {
        PrintStream log = new PrintStream(System.out, true, StandardCharsets.UTF_8);
        Path file = Path.of(args[0]);
        String pair = file.getFileName().toString().split("-")[1];
        Language language = new Language(file);
        List<Term> terms = new ArrayList<>();
        for (String face : Files.readAllLines(Path.of("tools/chat/faces.txt"))) if (!face.isBlank()) terms.add(new Term("keep", face, ""));
        String kind = "";
        for (String line : Files.readAllLines(Path.of("tools/chat/" + pair + ".txt"))) {
            if (line.startsWith("[")) kind = line.substring(1, line.length() - 1);
            else if (line.contains(" = ")) terms.add(new Term(kind, line.split(" = ")[0], line.split(" = ")[1]));
            else if (!line.isBlank()) terms.add(new Term("keep", line, ""));
        }

        //the words go first, ;u; only breaks once u means you. the last round is for (owo), owo cuts that one up
        JsonObject list = new JsonObject();
        List<Term> left = terms;
        for (int round = 0; round < 3; round++) {
            boolean faces = round > 0;
            Terms sofar = new Terms(list.deepCopy());
            List<Term> broken = left.parallelStream().filter(term -> term.kind().equals("keep") == faces && breaks(language, term, sofar, AROUND.get(pair.substring(0, 2)))).toList();
            broken.forEach(term -> add(list, term));
            left = left.stream().filter(term -> !broken.contains(term)).toList();
        }
        left.forEach(term -> log.println("fine without: " + term.from()));
        Path out = Path.of(args[1]).resolve("translate-" + pair + "-1_9_islet.argosmodel");
        Files.createDirectories(out.getParent());
        try (ZipFile from = new ZipFile(file.toFile()); ZipOutputStream to = new ZipOutputStream(Files.newOutputStream(out))) {
            to.setLevel(9);
            String folder = "";
            for (ZipEntry entry : from.stream().toList()) {
                folder = entry.getName().substring(0, entry.getName().indexOf('/') + 1);
                if (entry.isDirectory() || entry.getName().contains("/stanza/")) continue; //only their own program uses that
                to.putNextEntry(new ZipEntry(entry.getName()));
                from.getInputStream(entry).transferTo(to);
            }
            to.putNextEntry(new ZipEntry(folder + "chat.json"));
            to.write(new Gson().toJson(list).getBytes(StandardCharsets.UTF_8));
        }
        log.println(pair + ": " + (terms.size() - left.size()) + " of " + terms.size() + " broke without, " + Files.size(out) + " bytes");
    }

    private static void add(JsonObject list, Term term) {
        if (term.kind().equals("keep")) {
            if (!list.has("keep")) list.add("keep", new JsonArray());
            list.getAsJsonArray("keep").add(term.from());
            return;
        }
        if (!list.has(term.kind())) list.add(term.kind(), new JsonObject());
        list.getAsJsonObject(term.kind()).addProperty(term.from(), term.to());
    }

    private static boolean breaks(Language language, Term term, Terms sofar, List<String> around) {
        if (term.kind().equals("keep")) {
            String from = term.from();
            String longer = from.length() == 3 ? from.substring(0, 2) + from.substring(1) : from; //;--;
            return around.stream().anyMatch(text -> !language.say(text.replace("%s", from), sofar).contains(from)) || !language.say(around.get(0).replace("%s", longer), sofar).contains(longer);
        }
        Terms without = new Terms(new JsonObject());
        JsonObject one = new JsonObject();
        add(one, term);
        Terms with = new Terms(one);
        List<String> texts = switch (term.kind()) {
            case "alone" -> List.of("%s");
            case "say" -> List.of("%s", around.get(0), around.get(1));
            case "read" -> List.of("%s", around.get(2));
            default -> List.of();
        };
        return texts.isEmpty() || texts.stream().map(text -> text.replace("%s", term.from())).anyMatch(text -> !same(language.say(text, with), language.say(text, without)));
    }

    private static boolean same(String a, String b) {
        return a.replaceAll("[\\s.,]", "").equalsIgnoreCase(b.replaceAll("[\\s.,]", ""));
    }
}
