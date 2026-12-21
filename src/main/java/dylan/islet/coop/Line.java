package dylan.islet.coop;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.UUID;

//one message. without any text or picture its somebody who just joined
public class Line {
    public static final int LONGEST = 240; //the translator takes 500 bytes at once

    public String id;
    public UUID who;
    public String name;
    public String lang;
    public String text;
    public long time; //ms
    public boolean local; //sender's request, also on retries
    boolean receivedLocal; //keep a manual retry private after a settings change
    public transient boolean translating;
    public String translated = "";
    public int wide; //of the picture, 0 without one
    public int high;
    public String url = ""; //where it waits on the relay
    public boolean gone; //nobody has it any more
    public boolean sent;
    public boolean failed;

    public Line() {
    }

    public Line(UUID who, String name, String lang, String text) {
        this.id = UUID.randomUUID().toString();
        this.who = who;
        this.name = name;
        this.lang = lang;
        this.text = text;
        this.time = System.currentTimeMillis();
    }

    public String pack() {
        JsonObject json = new JsonObject();
        json.addProperty("id", id);
        json.addProperty("who", who.toString());
        json.addProperty("name", name);
        json.addProperty("lang", lang);
        json.addProperty("text", text);
        json.addProperty("local", local);
        if (picture()) {
            json.addProperty("wide", wide);
            json.addProperty("high", high);
        }
        return json.toString();
    }

    //null when its broken. a friend wrote it, but their game could be anything
    public static Line unpack(String packed, long time) {
        try {
            JsonObject json = JsonParser.parseString(packed).getAsJsonObject();
            Line line = new Line(UUID.fromString(json.get("who").getAsString()), json.get("name").getAsString(), json.get("lang").getAsString(), clean(json.get("text").getAsString()));
            line.id = json.get("id").getAsString();
            line.time = time;
            line.sent = true;
            if (json.has("local")) {
                if (!json.getAsJsonPrimitive("local").isBoolean()) return null;
                line.local = json.get("local").getAsBoolean();
            }
            if (json.has("wide")) {
                line.wide = Math.clamp(json.get("wide").getAsInt(), 1, Pictures.WIDEST);
                line.high = Math.clamp(json.get("high").getAsInt(), 1, Pictures.WIDEST);
            }
            //the id is the name of the pictures file too
            return line.valid() ? line : null;
        } catch (RuntimeException e) {
            return null;
        }
    }

    boolean valid() {
        return who != null && text != null && translated != null && name != null && name.matches("\\w{1,16}")
            && lang != null && lang.matches("[a-z]{2,3}(?:_[a-z0-9]{1,8})?")
            && id != null && id.matches("[0-9a-f-]{36}")
            && (wide == 0 && high == 0 || wide > 0 && high > 0 && wide <= Pictures.WIDEST && high <= Pictures.WIDEST);
    }

    public static String clean(String text) {
        String clean = text.replaceAll("[\\p{Cntrl}§]", " ").strip();
        if (clean.length() <= LONGEST) return clean;
        return clean.substring(0, Character.isHighSurrogate(clean.charAt(LONGEST - 1)) ? LONGEST - 1 : LONGEST);
    }

    public boolean joined() {
        return text.isEmpty() && !picture();
    }

    public boolean picture() {
        return wide > 0;
    }
}
