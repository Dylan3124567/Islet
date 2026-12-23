package dylan.islet.coop;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dylan.islet.Islet;
import dylan.islet.coop.local.Languages;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;

//Only the recipient translates. Either player can keep the text away from MyMemory.
public class Translate {
    //Some translation memory hits contain fragments of XLIFF from unrelated documents.
    private static final Pattern XLIFF = Pattern.compile("(?i)(?:<|&(?:amp;)?lt;)/?(?:g|ph|x|bpt|ept|it|bx|ex|mrk)(?:\\s|/?>|/?&(?:amp;)?gt;)");
    public static String url = "https://api.mymemory.translated.net/get"; //the test has its own
    private static final long REST = 3_600_000; //ms, when todays 5000 letters are used up
    private static long until;

    public static boolean out() {
        return System.currentTimeMillis() < until;
    }

    //the language minecraft is set to, the way the translator calls it
    public static String mine() {
        return code(Minecraft.getInstance().getLanguageManager().getSelected());
    }

    static String code(String minecraft) {
        String[] parts = minecraft.split("_");
        if (parts[0].length() != 2) return "en"; //pirate and lolcat
        return parts.length > 1 && (parts[0].equals("pt") || parts[0].equals("zh")) ? parts[0] + "-" + parts[1].toUpperCase(java.util.Locale.ROOT) : parts[0];
    }

    public static boolean foreign(Line line) {
        return !base(code(line.lang)).equals(base(mine()));
    }

    private static String base(String code) {
        return code.substring(0, 2);
    }

    //in its own words, like Português (Brasil)
    static String name(String minecraft) {
        var info = Minecraft.getInstance().getLanguageManager().getLanguage(minecraft);
        return info == null ? minecraft : info.name() + " (" + info.region() + ")";
    }

    //then runs on the game thread, also when nothing came back
    public static void ask(Line line, Runnable then) {
        boolean local = Coop.offline(line);
        if (!Coop.settings.translate || line.translating || line.text.codePoints().noneMatch(Character::isLetter)) {
            then.run();
            return;
        }
        Room room = Coop.room();
        String to = mine();
        if (local) {
            if (!foreign(line)) { //offline packs cannot autodetect
                then.run();
                return;
            }
            line.translating = true;
            Languages.say(code(line.lang), to, name(line.lang), line.text).whenComplete((text, error) -> Minecraft.getInstance().execute(() -> {
                line.translating = false;
                if (error != null) Islet.LOG.warn("couldnt translate a message", error);
                else if (room == Coop.room() && Coop.settings.translate && to.equals(mine())) put(line, text);
                then.run();
            }));
            return;
        }
        if (out()) {
            then.run();
            return;
        }
        line.translating = true;
        String pair = (foreign(line) ? code(line.lang) : "autodetect") + "|" + to;
        String query = url + "?q=" + URLEncoder.encode(line.text, StandardCharsets.UTF_8) + "&langpair=" + URLEncoder.encode(pair, StandardCharsets.UTF_8);
        Relay.HTTP.sendAsync(HttpRequest.newBuilder(URI.create(query)).timeout(Duration.ofSeconds(6)).build(), HttpResponse.BodyHandlers.ofString())
            .whenComplete((answer, error) -> Minecraft.getInstance().execute(() -> {
                line.translating = false;
                if (error == null && room == Coop.room() && Coop.settings.translate && !Coop.offline(line) && to.equals(mine())) read(line, answer);
                then.run();
            }));
    }

    private static void read(Line line, HttpResponse<String> answer) {
        if (answer.statusCode() == 429) until = System.currentTimeMillis() + REST;
        if (answer.statusCode() != 200) return;
        try {
            JsonObject json = JsonParser.parseString(answer.body()).getAsJsonObject();
            String text = json.getAsJsonObject("responseData").get("translatedText").getAsString();
            if (text.startsWith("MYMEMORY WARNING")) until = System.currentTimeMillis() + REST;
            if (out() || json.get("responseStatus").getAsInt() != 200) return;
            accept(line, json, text, mine());
        } catch (RuntimeException e) {
            Islet.LOG.warn("the translator said something odd", e);
        }
    }

    static void accept(Line line, JsonObject json, String text, String target) {
        put(line, decode(text));
        if (!line.translated.isEmpty() || !(json.get("matches") instanceof com.google.gson.JsonArray matches)) return;
        // Only use alternatives for this exact message and target, never a similar sentence.
        for (var value : matches) {
            if (!(value instanceof JsonObject hit) || !hit.has("segment") || !hit.has("target") || !hit.has("translation")) continue;
            if (!line.text.equalsIgnoreCase(hit.get("segment").getAsString()) || !target.equalsIgnoreCase(hit.get("target").getAsString())) continue;
            put(line, decode(hit.get("translation").getAsString()));
            if (!line.translated.isEmpty()) return;
        }
    }

    private static String decode(String text) {
        return text.replace("&#39;", "'").replace("&quot;", "\"").replace("&lt;", "<").replace("&gt;", ">").replace("&amp;", "&");
    }

    static void put(Line line, String text) {
        String clean = XLIFF.matcher(text).find() ? "" : Line.clean(text);
        line.translated = clean.equalsIgnoreCase(line.text) ? "" : clean;
    }
}
