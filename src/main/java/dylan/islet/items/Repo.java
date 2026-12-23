package dylan.islet.items;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dylan.islet.Islet;
import dylan.islet.Settings;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

//the NotEnoughUpdates item repo, read straight out of the zip so nothing gets unpacked
public class Repo implements AutoCloseable {
    private static final String ZIP_URL = "https://codeload.github.com/NotEnoughUpdates/NotEnoughUpdates-REPO/zip/refs/heads/master";
    private static final String SHA_URL = "https://api.github.com/repos/NotEnoughUpdates/NotEnoughUpdates-REPO/commits/master";
    private static final long CHECK_EVERY = Duration.ofDays(1).toMillis();

    private final ZipFile zip;
    private final Map<String, ZipEntry> items = new TreeMap<>();
    private final Map<String, ZipEntry> constants = new HashMap<>();
    private final Map<String, ZipEntry> overlays = new HashMap<>();
    private final Map<String, Integer> overlayVersions = new HashMap<>();

    public Repo(Path path) throws IOException {
        zip = new ZipFile(path.toFile());
        zip.stream().forEach(this::index);
    }

    //the paths are <top folder>/items/NAME.json, <top>/constants/NAME.json and <top>/itemsOverlay/<data version>/NAME.snbt
    private void index(ZipEntry entry) {
        String[] parts = entry.getName().split("/");
        if (entry.isDirectory() || parts.length < 3) return;
        String name = parts[parts.length - 1];
        String base = name.substring(0, Math.max(0, name.lastIndexOf('.')));
        if (parts[1].equals("items") && parts.length == 3 && name.endsWith(".json")) items.put(base, entry);
        if (parts[1].equals("constants") && parts.length == 3 && name.endsWith(".json")) constants.put(base, entry);
        if (parts[1].equals("itemsOverlay") && parts.length == 4 && name.endsWith(".snbt")) {
            int version;
            try {
                version = Integer.parseInt(parts[2]);
            } catch (NumberFormatException ignored) {
                return;
            }
            if (version > overlayVersions.getOrDefault(base, 0)) {
                overlayVersions.put(base, version); //the newest data version wins
                overlays.put(base, entry);
            }
        }
    }

    public Iterable<String> names() {
        return items.keySet();
    }

    public JsonObject item(String name) throws IOException {
        return json(items.get(name));
    }

    public JsonObject constant(String name) throws IOException {
        return constants.containsKey(name) ? json(constants.get(name)) : new JsonObject();
    }

    public Set<String> bazaar() throws IOException {
        Set<String> ids = new HashSet<>();
        //NEU lists stock aliases only. The bundled IDs that match directly are from
        //https://api.hypixel.net/v2/skyblock/bazaar (2026-12-22 UTC), without orders or prices.
        try (var in = new InputStreamReader(Repo.class.getResourceAsStream("/assets/islet/skyblock/bazaar.json"), StandardCharsets.UTF_8)) {
            for (var id : JsonParser.parseReader(in).getAsJsonArray()) if (items.containsKey(id.getAsString())) ids.add(id.getAsString());
        }
        ZipEntry entry = constants.get("bazaarstocks");
        if (entry == null) return ids;
        try (var in = new InputStreamReader(zip.getInputStream(entry), StandardCharsets.UTF_8)) {
            for (var stock : JsonParser.parseReader(in).getAsJsonArray()) ids.add(stock.getAsJsonObject().get("id").getAsString());
        }
        return ids;
    }

    //null when the item has no overlay
    public String overlay(String name) throws IOException {
        ZipEntry entry = overlays.get(name);
        if (entry == null) return null;
        try (var in = zip.getInputStream(entry)) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private JsonObject json(ZipEntry entry) throws IOException {
        try (var in = new InputStreamReader(zip.getInputStream(entry), StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(in).getAsJsonObject();
        }
    }

    @Override
    public void close() throws IOException {
        zip.close();
    }

    //downloads the repo when there is none and looks for a newer one once a day. never throws, the old zip stays when anything fails
    public static synchronized void update(Path path, Path state) {
        JsonObject saved = Settings.read(state);
        long checked = 0;
        String sha = "";
        if (saved.has("checked") && saved.get("checked").isJsonPrimitive() && saved.getAsJsonPrimitive("checked").isNumber()) checked = saved.get("checked").getAsLong();
        if (saved.has("sha") && saved.get("sha").isJsonPrimitive()) sha = saved.get("sha").getAsString();
        boolean have = usable(path);
        long age = System.currentTimeMillis() - checked;
        if (have && age >= 0 && age < CHECK_EVERY) return;

        HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).followRedirects(HttpClient.Redirect.NORMAL).build();
        try {
            String latest = JsonParser.parseString(get(http, SHA_URL)).getAsJsonObject().get("sha").getAsString();
            if (!have || !latest.equals(sha)) download(http, path);
            JsonObject now = new JsonObject();
            now.addProperty("sha", latest);
            now.addProperty("checked", System.currentTimeMillis());
            Settings.write(state, now.toString());
            return;
        } catch (IOException | RuntimeException | InterruptedException e) {
            Islet.LOG.info("couldnt check the item repo: " + e);
        }
        //the sha check can fail on its own (rate limit) while the zip still downloads
        if (have) return;
        try {
            download(http, path);
        } catch (IOException | RuntimeException | InterruptedException e) {
            Islet.LOG.info("couldnt download the item repo, no skyblock items this time: " + e);
        }
    }

    private static String get(HttpClient http, String url) throws IOException, InterruptedException {
        return http.send(request(url), HttpResponse.BodyHandlers.ofString()).body();
    }

    private static HttpRequest request(String url) {
        return HttpRequest.newBuilder(URI.create(url)).header("User-Agent", "Islet").timeout(Duration.ofSeconds(120)).build();
    }

    public static boolean usable(Path path) {
        if (!Files.isRegularFile(path)) return false;
        try (ZipFile zip = new ZipFile(path.toFile())) {
            return zip.stream().anyMatch(e -> e.getName().contains("/items/") && e.getName().endsWith(".json"));
        } catch (IOException e) {
            return false;
        }
    }

    //a full item repo must be present before replacing the local copy
    private static void download(HttpClient http, Path path) throws IOException, InterruptedException {
        Files.createDirectories(path.getParent());
        Path temp = path.resolveSibling(path.getFileName() + ".tmp");
        try {
            HttpResponse<Path> response = http.send(request(ZIP_URL), HttpResponse.BodyHandlers.ofFile(temp));
            if (response.statusCode() != 200) throw new IOException("status " + response.statusCode());
            if (!usable(temp)) throw new IOException("no items in the downloaded repo");
            Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temp);
        }
    }
}
