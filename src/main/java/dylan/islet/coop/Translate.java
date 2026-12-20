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
import net.minecraft.client.Minecraft;

//does it here when you have the language file. else it asks mymemory, thats free and needs no account. only the text goes there, never who wrote it
public class Translate {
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
        return parts.length > 1 && (parts[0].equals("pt") || parts[0].equals("zh")) ? parts[0] + "-" + parts[1].toUpperCase() : parts[0];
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
        boolean words = line.text.codePoints().anyMatch(Character::isLetter);
        if (words && Coop.settings.local && Languages.ready(code(line.lang), mine())) {
            Languages.say(code(line.lang), mine(), line.text).whenComplete((text, error) -> Minecraft.getInstance().execute(() -> {
                if (error == null) put(line, text);
                else Islet.LOG.warn("couldnt translate a message", error);
                then.run();
            }));
            return;
        }
        if (out() || !words) {
            then.run();
            return;
        }
        String pair = (foreign(line) ? code(line.lang) : "autodetect") + "|" + mine();
        String query = url + "?q=" + URLEncoder.encode(line.text, StandardCharsets.UTF_8) + "&langpair=" + URLEncoder.encode(pair, StandardCharsets.UTF_8);
        Relay.HTTP.sendAsync(HttpRequest.newBuilder(URI.create(query)).timeout(Duration.ofSeconds(6)).build(), HttpResponse.BodyHandlers.ofString())
            .whenComplete((answer, error) -> Minecraft.getInstance().execute(() -> {
                if (error == null) read(line, answer);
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
            put(line, text.replace("&#39;", "'").replace("&quot;", "\"").replace("&lt;", "<").replace("&gt;", ">").replace("&amp;", "&"));
        } catch (RuntimeException e) {
            Islet.LOG.warn("the translator said something odd", e);
        }
    }

    private static void put(Line line, String text) {
        String clean = Line.clean(text);
        if (!clean.equalsIgnoreCase(line.text)) line.translated = clean;
    }
}
