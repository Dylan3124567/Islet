package dylan.islet.quests;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import dylan.islet.Islet;
import dylan.islet.Settings;
import dylan.islet.inventory.Profile;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.loader.api.FabricLoader;

//what we know about each quest on this profile. only what the server showed us or the player ticked
public class Progress {
    public enum Status { UNKNOWN, ACTIVE, DONE }

    public static class State {
        public Status status = Status.UNKNOWN;
        public Set<Integer> steps = new HashSet<>();
        public boolean inferred; //active because an objective looked like it, not because anything said so
        public boolean manual; //the player ticked something by hand
    }

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FOLDER = FabricLoader.getInstance().getConfigDir().resolve("islet").resolve("quests");
    private static final int SAVE_EVERY = 200;
    private static Progress current = new Progress();

    public Map<String, State> quests = new LinkedHashMap<>();
    public Set<String> talked = new HashSet<>();
    public String tracked = "", lastQuest = "", lastCategory = "";
    private transient boolean dirty;
    private transient String id = "";

    public static void setup() {
        current = load(Profile.id());
        Profile.onChange(profile -> {
            current.save();
            current = load(profile);
        });
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (mc.player != null && mc.player.tickCount % SAVE_EVERY == 0) current.save();
        });
        ClientPlayConnectionEvents.DISCONNECT.register((listener, mc) -> current.save());
        ClientLifecycleEvents.CLIENT_STOPPING.register(mc -> current.save());
    }

    public static Progress now() {
        return current;
    }

    public static void use(Progress progress) {
        current = progress;
    }

    private static Path file(String id) {
        return FOLDER.resolve((id.isEmpty() ? "default" : id) + ".json");
    }

    private static Progress load(String id) {
        Progress progress = new Progress();
        JsonObject json = Settings.read(file(id));
        try {
            Progress read = GSON.fromJson(json, Progress.class);
            if (read != null) progress = read;
        } catch (RuntimeException e) {
            Islet.LOG.warn("couldnt read the quest progress, starting fresh", e);
        }
        if (progress.quests == null) progress.quests = new LinkedHashMap<>();
        if (progress.talked == null) progress.talked = new HashSet<>();
        progress.id = id;
        return progress;
    }

    public void touch() {
        dirty = true;
    }

    public void save() {
        if (!dirty) return;
        dirty = false;
        Settings.write(file(id), GSON.toJson(this));
    }

    public State state(String quest) {
        return quests.computeIfAbsent(quest, k -> new State());
    }

    public Status status(String quest) {
        State state = quests.get(quest);
        return state == null ? Status.UNKNOWN : state.status;
    }

    //how far a quest is, 0 to 1. a quest with no known steps is 0 or 1
    public float fraction(Quest quest) {
        State state = quests.get(quest.id());
        if (state == null) return 0;
        if (state.status == Status.DONE) return 1;
        return quest.steps().isEmpty() ? 0 : (float) state.steps.size() / quest.steps().size();
    }

    public boolean done(Quest quest, int step) {
        State state = quests.get(quest.id());
        return state != null && (state.status == Status.DONE || state.steps.contains(step));
    }

    public void start(String quest, boolean guessed) {
        State state = state(quest);
        if (state.status != Status.UNKNOWN) return;
        state.status = Status.ACTIVE;
        state.inferred = guessed;
        touch();
    }

    public void finish(String quest) {
        State state = state(quest);
        state.status = Status.DONE;
        state.inferred = false;
        if (tracked.equals(quest)) tracked = "";
        touch();
    }

    //the player ticking a step on or off, finishing the last one finishes the quest
    public void tick(Quest quest, int step) {
        State state = state(quest.id());
        state.manual = true;
        if (state.status == Status.DONE) {
            state.status = Status.ACTIVE;
            state.steps.addAll(java.util.stream.IntStream.range(0, quest.steps().size()).boxed().toList());
        }
        if (!state.steps.remove(step)) state.steps.add(step);
        if (state.status == Status.UNKNOWN && !state.steps.isEmpty()) state.status = Status.ACTIVE;
        if (!quest.steps().isEmpty() && state.steps.size() == quest.steps().size()) finish(quest.id());
        state.inferred = false;
        touch();
    }

    public void reset(String quest) {
        quests.remove(quest);
        touch();
    }

    public void track(String quest) {
        tracked = quest;
        touch();
    }

    public int count(List<Quest> list, Status status) {
        int n = 0;
        for (Quest quest : list) n += status(quest.id()) == status ? 1 : 0;
        return n;
    }
}
