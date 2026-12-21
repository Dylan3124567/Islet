package dylan.islet.guide;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dylan.islet.Settings;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;

//which pages you have read and where you were, remembered between sessions, and a guess of where in the game you are
public class Progress {
    private static final Path FILE = FabricLoader.getInstance().getGameDir().resolve("islet/guide.json");
    private static final Pattern LEVEL = Pattern.compile("SB Level: \\[(\\d{1,5})]");

    public final Set<String> visited = new HashSet<>();
    public String last = "home";
    public int scroll, level;

    public static Progress load() {
        Progress progress = new Progress();
        JsonObject saved = Settings.read(FILE);
        try {
            if (saved.has("last")) progress.last = saved.get("last").getAsString();
            if (saved.has("scroll")) progress.scroll = saved.get("scroll").getAsInt();
            if (saved.has("level")) progress.level = saved.get("level").getAsInt();
            if (saved.has("visited")) saved.getAsJsonArray("visited").forEach(each -> progress.visited.add(each.getAsString()));
        } catch (RuntimeException e) {
            Settings.backup(FILE);
            dylan.islet.Islet.LOG.warn("Couldn't read guide progress", e);
        }
        return progress;
    }

    public void save() {
        JsonObject json = new JsonObject();
        json.addProperty("last", last);
        json.addProperty("scroll", scroll);
        json.addProperty("level", level);
        JsonArray array = new JsonArray();
        visited.forEach(array::add);
        json.add("visited", array);
        Settings.write(FILE, json.toString());
    }

    //the SkyBlock level the tab list shows, kept from last time when it isnt there
    public void look(Minecraft mc) {
        if (!dylan.islet.Skyblock.on() || mc.getConnection() == null) return;
        for (PlayerInfo info : mc.getConnection().getOnlinePlayers()) {
            if (info.getTabListDisplayName() == null) continue;
            Matcher found = LEVEL.matcher(dylan.islet.Skyblock.plain(info.getTabListDisplayName()));
            if (found.find()) level = Integer.parseInt(found.group(1));
        }
    }

    public float ratio(Doc.Chapter chapter) {
        if (chapter.pages().isEmpty()) return 0;
        int seen = 0;
        for (Doc.Page page : chapter.pages()) if (visited.contains(page.id())) seen++;
        return seen / (float) chapter.pages().size();
    }

    //the journey chapter that fits the level best, -1 when the level isnt known
    public int here(Doc doc) {
        if (level <= 0) return -1;
        int best = -1, started = 0;
        for (int i = 0; i < doc.journey.size(); i++) {
            Doc.Chapter chapter = doc.journey.get(i);
            if (chapter.from() <= level) started = i;
            if (chapter.from() <= level && level <= chapter.to()) best = i;
        }
        return best >= 0 ? best : started;
    }

    //the next chapter you have not read much of, as long as the level is near
    public int next(Doc doc) {
        int here = here(doc);
        if (here < 0) return -1;
        for (int i = here + 1; i < doc.journey.size(); i++) {
            if (doc.journey.get(i).from() > level + 12) break;
            if (ratio(doc.journey.get(i)) < 0.5f) return i;
        }
        return here + 1 < doc.journey.size() ? here + 1 : here;
    }
}
