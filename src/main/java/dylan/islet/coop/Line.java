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
            if (json.has("wide")) {
                line.wide = Math.clamp(json.get("wide").getAsInt(), 1, Pictures.WIDEST);
                line.high = Math.clamp(json.get("high").getAsInt(), 1, Pictures.WIDEST);
            }
            //the id is the name of the pictures file too
            return line.name.matches("\\w{1,16}") && line.lang.matches("[a-z_]{1,10}") && line.id.matches("[0-9a-f-]{36}") ? line : null;
        } catch (RuntimeException e) {
            return null;
        }
    }

    public static String clean(String text) {
        String clean = text.replaceAll("[\\p{Cntrl}§]", " ").strip();
        return clean.length() > LONGEST ? clean.substring(0, LONGEST) : clean;
    }

    public boolean joined() {
        return text.isEmpty() && !picture();
    }

    public boolean picture() {
        return wide > 0;
    }
}
