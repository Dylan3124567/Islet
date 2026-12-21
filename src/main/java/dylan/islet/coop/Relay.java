package dylan.islet.coop;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dylan.islet.Islet;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.function.IntConsumer;

//a line to an ntfy server that stays open while the game runs. it only ever sees scrambled text
public class Relay {
    public interface Ear {
        void hear(String id, long time, String sealed, String file);
    }

    public static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    private static final long QUIET = 120_000; //ms, it says something every 45 seconds even when nobody writes
    private static final long LONGEST_WAIT = 60_000;

    private final String url;
    private final Ear ear;
    private volatile String last; //where to go on after the line was cut
    private volatile boolean closed;
    private volatile boolean online;
    private volatile long heard;
    private volatile InputStream stream;

    public Relay(String server, String topic, String last, Ear ear) {
        this.url = server.replaceAll("/+$", "") + "/" + topic;
        this.last = last;
        this.ear = ear;
        Thread thread = new Thread(this::listen, "islet chat");
        thread.setDaemon(true);
        thread.start();
    }

    public boolean online() {
        return online;
    }

    static boolean valid(String server) {
        try {
            URI uri = URI.create(server);
            return ("https".equalsIgnoreCase(uri.getScheme()) || "http".equalsIgnoreCase(uri.getScheme()))
                && uri.getHost() != null && uri.getPort() <= 65535 && uri.getPort() != 0
                && uri.getUserInfo() == null && uri.getQuery() == null && uri.getFragment() == null;
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    private void listen() {
        long wait = 1000;
        while (!closed) {
            try {
                var request = HttpRequest.newBuilder(URI.create(url + "/json?since=" + (last.isEmpty() ? "all" : last))).timeout(Duration.ofSeconds(30)).build();
                var answer = HTTP.send(request, HttpResponse.BodyHandlers.ofInputStream());
                stream = answer.body();
                if (closed) {
                    hangUp();
                    return;
                }
                heard = System.currentTimeMillis();
                if (answer.statusCode() == 200) {
                    online = true;
                    wait = 1000;
                    read();
                }
            } catch (IOException | RuntimeException e) {
                Islet.LOG.debug("the co-op chat lost its relay", e);
            } catch (InterruptedException e) {
                return;
            }
            online = false;
            hangUp();
            if (closed) return;
            try {
                Thread.sleep(wait);
            } catch (InterruptedException e) {
                return;
            }
            wait = Math.min(LONGEST_WAIT, wait * 2);
        }
    }

    private void read() throws IOException {
        var reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8));
        for (String line = reader.readLine(); line != null && !closed; line = reader.readLine()) {
            heard = System.currentTimeMillis();
            if (line.isBlank()) continue;
            try {
                JsonObject json = JsonParser.parseString(line).getAsJsonObject();
                if (!json.get("event").getAsString().equals("message")) continue;
                String id = json.get("id").getAsString();
                if (!id.matches("[A-Za-z0-9_-]{1,128}")) continue;
                last = id;
                ear.hear(id, json.get("time").getAsLong() * 1000, json.get("message").getAsString(), file(json));
            } catch (RuntimeException e) {
                Islet.LOG.debug("skipped an invalid relay message", e);
            }
        }
    }

    //where a picture waits. only on the same server, so nobody can send us somewhere else
    private String file(JsonObject json) {
        if (!json.has("attachment")) return "";
        String file = json.getAsJsonObject("attachment").get("url").getAsString();
        return sameServer(url, file) ? file : "";
    }

    static boolean sameServer(String server, String file) {
        if (!valid(server) || file == null || file.isEmpty()) return false;
        try {
            URI base = URI.create(server), target = URI.create(file);
            return base.getScheme().equalsIgnoreCase(target.getScheme()) && base.getAuthority().equalsIgnoreCase(target.getAuthority());
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    //a line can be dead without anybody telling us
    public void check() {
        if (online && System.currentTimeMillis() - heard > QUIET) hangUp();
    }

    public void close() {
        closed = true;
        hangUp();
    }

    private void hangUp() {
        InputStream open = stream;
        if (open == null) return;
        try {
            open.close();
        } catch (IOException e) {
            Islet.LOG.debug("the line was already closed", e);
        }
    }

    //gives back what the server answered, 0 when it never did. file is null without a picture
    public void send(String sealed, byte[] file, IntConsumer answer) {
        var request = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(file == null ? 15 : 90)).header("Firebase", "no");
        if (file == null) request.POST(HttpRequest.BodyPublishers.ofString(sealed));
        else request.header("Filename", "picture.bin").header("Message", sealed).PUT(HttpRequest.BodyPublishers.ofByteArray(file));
        HTTP.sendAsync(request.build(), HttpResponse.BodyHandlers.discarding()).whenComplete((done, error) -> answer.accept(error == null ? done.statusCode() : 0));
    }
}
