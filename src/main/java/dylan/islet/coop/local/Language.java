package dylan.islet.coop.local;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

//one libretranslate file that goes from one language to another
public class Language {
    private static final Pattern SENTENCE = Pattern.compile("[^.!?…]+(?:[.!?…]+(?!\\s|$)[^.!?…]+)*[.!?…]*\\s*");
    private static final Pattern LONG = Pattern.compile("\\p{L}*(\\p{L})\\1\\1\\p{L}*");

    private final Pieces pieces;
    private final Brain brain;
    private final List<String> words = new ArrayList<>();
    private final Map<String, Integer> ids = new HashMap<>();
    private final Terms terms;

    public Language(Path file) throws IOException {
        try (ZipFile zip = new ZipFile(file.toFile())) {
            pieces = new Pieces(read(zip, "sentencepiece.model"));
            JsonArray list = JsonParser.parseString(new String(read(zip, "shared_vocabulary.json"), StandardCharsets.UTF_8)).getAsJsonArray();
            for (int i = 0; i < list.size(); i++) {
                words.add(list.get(i).getAsString());
                ids.put(words.get(i), i);
            }
            brain = new Brain(ByteBuffer.wrap(read(zip, "model.bin")));
            boolean has = zip.stream().anyMatch(one -> one.getName().endsWith("/chat.json")); //ours, the ones from argos dont have it
            terms = new Terms(has ? JsonParser.parseString(new String(read(zip, "chat.json"), StandardCharsets.UTF_8)).getAsJsonObject() : new JsonObject());
        }
    }

    private static byte[] read(ZipFile zip, String name) throws IOException {
        ZipEntry entry = zip.stream().filter(one -> one.getName().endsWith("/" + name)).findFirst().orElseThrow(() -> new IOException("theres no " + name + " in it"));
        try (var in = zip.getInputStream(entry)) {
            return in.readAllBytes();
        }
    }

    public String say(String text) {
        return say(text, terms);
    }

    public String say(String text, Terms terms) {
        return terms.say(text, part -> sentences(part, terms));
    }

    //it only knows how to do one at a time
    private String sentences(String text, Terms terms) {
        return SENTENCE.matcher(text).replaceAll(found -> {
            String plain = found.group().strip();
            boolean says = plain.codePoints().anyMatch(Character::isLetter);
            return Matcher.quoteReplacement(says ? found.group().replace(plain, terms.alone(plain, part -> sentence(part, terms))) : found.group());
        });
    }

    private String sentence(String text, Terms terms) {
        String clean = LONG.matcher(terms.before(text)).replaceAll(found -> Matcher.quoteReplacement(shorter(found.group())));
        List<String> cut = pieces.cut(clean);
        int end = ids.get("</s>");
        int unknown = ids.get("<unk>");
        int[] in = new int[cut.size() + 1];
        for (int i = 0; i < cut.size(); i++) in[i] = ids.getOrDefault(cut.get(i), unknown);
        in[cut.size()] = end;
        List<String> out = new ArrayList<>();
        for (int id : brain.translate(in, ids.getOrDefault("<s>", 0), end, unknown)) out.add(words.get(id));
        String said = terms.after(Pieces.join(out));
        if (!text.startsWith("-")) said = said.replaceFirst("^- ?", ""); //it learned from subtitles
        if (Character.isLowerCase(text.charAt(0)) && !said.isEmpty() && !said.matches("I\\b.*")) said = Character.toLowerCase(said.charAt(0)) + said.substring(1);
        return text.endsWith(".") ? said : said.replaceFirst("(?<!\\.)\\.$", ""); //nobody types those in chat
    }

    //sooooo is so and coooool is cool, whichever it knows better
    private String shorter(String word) {
        String one = word.replaceAll("(\\p{L})\\1\\1+", "$1");
        String two = word.replaceAll("(\\p{L})\\1\\1+", "$1$1");
        return pieces.common(two) > pieces.common(one) ? two : one;
    }
}
