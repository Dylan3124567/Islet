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
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

//one libretranslate file that goes from one language to another
public class Language {
    //emojis, links, commands and laughing stay how they are
    private static final Pattern KEEP = Pattern.compile("[\\p{IsExtended_Pictographic}\\p{IsEmoji_Modifier}\\x{1F1E6}-\\x{1F1FF}\\x{FE0F}\\x{200D}]+|https?://\\S+|(?<!\\S)/\\w.*|haha[,.!]*");
    private static final Pattern LAUGH = Pattern.compile("(?i)(?<![\\p{L}/.=-])(?:(?:ha|he|ja|rs){2,}h?|k{3,}|lo+l|lmf?ao)(?!\\p{L})");
    private static final Pattern SENTENCE = Pattern.compile("[^.!?…]+(?:[.!?…]+(?!\\s|$)[^.!?…]+)*[.!?…]*\\s*");
    private static final Pattern WORD = Pattern.compile("\\p{L}+");
    private static final JsonObject SLANG = slang();

    private final Pieces pieces;
    private final Brain brain;
    private final List<String> words = new ArrayList<>();
    private final Map<String, Integer> ids = new HashMap<>();
    private final Map<String, String> before;
    private final Map<String, String> after;

    public Language(Path file, String from, String to) throws IOException {
        try (ZipFile zip = new ZipFile(file.toFile())) {
            pieces = new Pieces(read(zip, "sentencepiece.model"));
            JsonArray list = JsonParser.parseString(new String(read(zip, "shared_vocabulary.json"), StandardCharsets.UTF_8)).getAsJsonArray();
            for (int i = 0; i < list.size(); i++) {
                words.add(list.get(i).getAsString());
                ids.put(words.get(i), i);
            }
            brain = new Brain(ByteBuffer.wrap(read(zip, "model.bin")));
        }
        before = map(SLANG.getAsJsonObject("before"), from);
        after = map(SLANG.getAsJsonObject("after"), to);
    }

    private static byte[] read(ZipFile zip, String name) throws IOException {
        ZipEntry entry = zip.stream().filter(one -> one.getName().endsWith("/" + name)).findFirst().orElseThrow(() -> new IOException("theres no " + name + " in it"));
        try (var in = zip.getInputStream(entry)) {
            return in.readAllBytes();
        }
    }

    private static JsonObject slang() {
        try (var reader = new InputStreamReader(Language.class.getResourceAsStream("/assets/islet/coop/slang.json"), StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private static Map<String, String> map(JsonObject all, String language) {
        Map<String, String> out = new HashMap<>();
        if (all.has(language)) all.getAsJsonObject(language).entrySet().forEach(one -> out.put(one.getKey(), one.getValue().getAsString()));
        return out;
    }

    public String say(String chat) {
        String text = LAUGH.matcher(chat).replaceAll("haha");
        StringBuilder out = new StringBuilder();
        Matcher keep = KEEP.matcher(text);
        int at = 0;
        while (keep.find()) {
            out.append(sentences(text.substring(at, keep.start()))).append(keep.group());
            at = keep.end();
        }
        return out.append(sentences(text.substring(at))).toString();
    }

    //it only knows how to do one at a time
    private String sentences(String text) {
        return SENTENCE.matcher(text).replaceAll(found -> {
            String plain = found.group().strip();
            boolean says = plain.codePoints().anyMatch(Character::isLetter) && !plain.equalsIgnoreCase(before.get(plain.toLowerCase(Locale.ROOT)));
            return Matcher.quoteReplacement(says ? found.group().replace(plain, sentence(plain)) : found.group());
        });
    }

    private String sentence(String text) {
        List<String> cut = pieces.cut(swap(text, before));
        int end = ids.get("</s>");
        int unknown = ids.get("<unk>");
        int[] in = new int[cut.size() + 1];
        for (int i = 0; i < cut.size(); i++) in[i] = ids.getOrDefault(cut.get(i), unknown);
        in[cut.size()] = end;
        List<String> out = new ArrayList<>();
        for (int id : brain.translate(in, ids.getOrDefault("<s>", 0), end, unknown)) out.add(words.get(id));
        String said = swap(Pieces.join(out), after);
        return text.startsWith("-") ? said : said.replaceFirst("^- ", ""); //it learned from subtitles
    }

    private static String swap(String text, Map<String, String> words) {
        if (words.isEmpty()) return text;
        return WORD.matcher(text).replaceAll(found -> {
            String word = found.group();
            String other = words.get(word.toLowerCase(Locale.ROOT));
            if (other == null) return Matcher.quoteReplacement(word);
            return Matcher.quoteReplacement(Character.isUpperCase(word.charAt(0)) ? Character.toUpperCase(other.charAt(0)) + other.substring(1) : other);
        });
    }
}
