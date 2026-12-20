package dylan.islet;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.function.DoubleConsumer;

//the files on our releases page, new versions and the languages for the translator
public class GitHub {
    public record Download(String name, long size, String sha, String url) {
    }

    public static String url = "https://api.github.com/repos/Dylan3124567/Islet/releases/"; //the test has its own
    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).followRedirects(HttpClient.Redirect.NORMAL).build();

    //release is latest, or tags/ and a name
    public static List<Download> files(String release) throws IOException, InterruptedException {
        var answer = HTTP.send(HttpRequest.newBuilder(URI.create(url + release)).timeout(Duration.ofSeconds(20)).build(), HttpResponse.BodyHandlers.ofString());
        if (answer.statusCode() != 200) throw new IOException("github answered " + answer.statusCode());
        List<Download> files = new ArrayList<>();
        try {
            for (JsonElement one : JsonParser.parseString(answer.body()).getAsJsonObject().getAsJsonArray("assets")) {
                JsonObject file = one.getAsJsonObject();
                files.add(new Download(file.get("name").getAsString(), file.get("size").getAsLong(), file.get("digest").getAsString(), file.get("browser_download_url").getAsString()));
            }
        } catch (RuntimeException e) {
            throw new IOException("github said something odd", e);
        }
        return files;
    }

    //it only lands at to when every byte is right. done goes from 0 to 1
    public static void get(Download file, Path to, DoubleConsumer done) throws IOException, InterruptedException {
        Files.createDirectories(to.getParent());
        Path part = to.resolveSibling(to.getFileName() + ".part");
        try {
            var answer = HTTP.send(HttpRequest.newBuilder(URI.create(file.url())).timeout(Duration.ofSeconds(30)).build(), HttpResponse.BodyHandlers.ofInputStream());
            MessageDigest sha = MessageDigest.getInstance("SHA-256");
            try (var in = answer.body(); var out = Files.newOutputStream(part)) {
                if (answer.statusCode() != 200) throw new IOException("github answered " + answer.statusCode());
                byte[] some = new byte[1 << 16];
                long got = 0;
                for (int count = in.read(some); count >= 0 && got <= file.size(); count = in.read(some)) {
                    out.write(some, 0, count);
                    sha.update(some, 0, count);
                    got += count;
                    done.accept((double) got / file.size());
                }
            }
            if (!file.sha().equals("sha256:" + HexFormat.of().formatHex(sha.digest()))) throw new IOException(file.name() + " came out broken");
            Files.move(part, to, StandardCopyOption.REPLACE_EXISTING);
        } catch (NoSuchAlgorithmException e) {
            throw new IOException(e);
        } finally {
            Files.deleteIfExists(part);
        }
    }
}
