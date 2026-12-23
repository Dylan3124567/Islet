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
import java.util.LinkedHashSet;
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
        public int objective = -1; //where to point, independent of completed steps
        public String lastCount = ""; //last counter Hypixel showed for this step
    }

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FOLDER = FabricLoader.getInstance().getConfigDir().resolve("islet").resolve("quests");
    private static final int SAVE_EVERY = 200;
    private static Progress current = new Progress();

    public Map<String, State> quests = new LinkedHashMap<>();
    public Set<String> talked = new HashSet<>();
    public String tracked = "", focus = "", lastQuest = "", lastCategory = "";
    private int stepLayout = 1;
    public LinkedHashSet<String> extraPins = new LinkedHashSet<>();
    transient Npc locating;
    private transient boolean dirty;
    private transient String id = "";

    public static void setup() {
        current = load(Profile.id());
        Profile.onChange(profile -> {
            current.save();
            use(load(profile));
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
        Current.reset();
    }

    private static Path file(String id) {
        return FOLDER.resolve(id + ".json");
    }

    private static Progress load(String id) {
        //Never mix unidentified sessions in the old shared default.json.
        if (id.isEmpty()) return new Progress();
        Progress progress;
        try {
            progress = read(Settings.read(file(id)));
        } catch (RuntimeException e) {
            Islet.LOG.warn("couldnt read the quest progress, starting fresh", e);
            Settings.backup(file(id));
            progress = new Progress();
        }
        progress.id = id;
        return progress;
    }

    static Progress read(JsonObject json) {
        Progress progress = GSON.fromJson(json, Progress.class);
        if (progress.quests == null) progress.quests = new LinkedHashMap<>();
        if (progress.talked == null) progress.talked = new HashSet<>();
        if (progress.extraPins == null) progress.extraPins = new LinkedHashSet<>();
        progress.quests.values().removeIf(java.util.Objects::isNull);
        progress.quests.forEach((id, state) -> {
            Quest quest = Catalog.quest(id);
            if (state.status == null) state.status = Status.UNKNOWN;
            if (state.steps == null) state.steps = new HashSet<>();
            if (quest == null) return;
            //Older logs combined the introduction and quota, and omitted the Keeper objective.
            if (!json.has("stepLayout") && id.equals("lone_adventurer")) {
                insertSteps(state, 1, 2);
                if (state.steps.contains(0)) {
                    state.steps.add(1);
                    if (state.objective == 3) state.objective = 2;
                }
                progress.dirty = true;
            }
            if (!json.has("stepLayout") && id.equals("shaggys_quest")) {
                insertSteps(state, 1, 1);
                if (state.steps.contains(2)) state.steps.add(1);
                else if (state.objective == 2) state.objective = 1;
                progress.dirty = true;
            }
            int count = quest.steps().size();
            state.steps.removeIf(i -> i == null || i < 0 || i >= count);
            if (state.objective < 0 || state.objective >= count || state.steps.contains(state.objective)) state.objective = -1;
            if (state.objective < 0 || state.lastCount == null || !state.lastCount.matches("\\d{1,6}/\\d{1,6}")) state.lastCount = "";
            if (state.inferred && !state.manual && quest.ordered()) {
                for (int i = 0; i < state.objective; i++) if (state.steps.add(i)) progress.dirty = true;
            }
        });
        progress.extraPins.removeIf(id -> !progress.available(id) || id.equals(progress.tracked));
        if (!progress.available(progress.tracked)) progress.tracked = progress.promote();
        if (!progress.available(progress.focus) || !progress.tracked.isEmpty()) progress.focus = "";
        if (Catalog.quest(progress.lastQuest) == null) progress.lastQuest = "";
        if (progress.lastCategory == null) progress.lastCategory = "";
        if (!json.has("stepLayout")) {
            for (String npc : progress.talked) if (npc != null) Learn.contact(progress, npc);
            progress.dirty = true;
        }
        return progress;
    }

    private static void insertSteps(State state, int at, int amount) {
        Set<Integer> remapped = new HashSet<>();
        for (Integer old : state.steps) if (old != null) remapped.add(old < at ? old : old + amount);
        state.steps = remapped;
        if (state.objective >= at) state.objective += amount;
    }

    public void touch() {
        dirty = true;
        if (this == current) Current.invalidate();
    }

    public void save() {
        if (!dirty || id.isEmpty()) return;
        dirty = !Settings.write(file(id), GSON.toJson(this));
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
        if (state.status == Status.DONE || state.status == Status.ACTIVE && (guessed || !state.inferred)) return;
        state.status = Status.ACTIVE;
        state.inferred = guessed;
        touch();
    }

    public void finish(String quest) {
        State state = state(quest);
        if (state.status == Status.DONE) return;
        state.status = Status.DONE;
        state.objective = -1;
        state.lastCount = "";
        state.inferred = false;
        if (tracked.equals(quest)) tracked = promote();
        extraPins.remove(quest);
        if (focus.equals(quest)) focus = "";
        touch();
    }

    public int next(Quest quest) {
        State state = quests.get(quest.id());
        if (state != null && state.objective >= 0 && !done(quest, state.objective)) return state.objective;
        for (int i = 0; i < quest.steps().size(); i++) if (!done(quest, i)) return i;
        return -1;
    }

    //Only linear chains make the earlier steps prerequisites. A counter is not a completion.
    void observe(Quest quest, int step, String count) {
        if (done(quest, step)) return;
        start(quest.id(), true);
        State state = state(quest.id());
        if (state.objective == step && (count.isEmpty() || count.equals(state.lastCount))) return;
        if (quest.ordered()) for (int i = 0; i < step; i++) state.steps.add(i);
        state.lastCount = count;
        state.objective = step;
        touch();
    }

    void complete(Quest quest, int step) {
        if (done(quest, step)) return;
        start(quest.id(), false);
        State state = state(quest.id());
        state.steps.add(step);
        if (state.objective == step || state.objective == -1) {
            state.objective = -1;
            state.lastCount = "";
            for (int i = step + 1; i < quest.steps().size(); i++) {
                if (!state.steps.contains(i)) {
                    state.objective = i;
                    break;
                }
            }
        }
        if (state.steps.size() == quest.steps().size()) finish(quest.id());
        touch();
    }

    //Only the player's checkboxes toggle. Duplicate server messages must be idempotent.
    public void tick(Quest quest, int step) {
        if (step < 0 || step >= quest.steps().size()) return;
        State state = state(quest.id());
        state.manual = true;
        if (!done(quest, step)) {
            complete(quest, step);
            return;
        }
        if (state.status == Status.DONE) for (int i = 0; i < quest.steps().size(); i++) state.steps.add(i);
        state.steps.remove(step);
        state.status = Status.ACTIVE;
        state.objective = step;
        state.lastCount = "";
        state.inferred = false;
        touch();
    }

    public void reset(String quest) {
        quests.remove(quest);
        if (focus.equals(quest)) focus = "";
        touch();
    }

    private boolean available(String quest) {
        return Catalog.quest(quest) != null && status(quest) != Status.DONE;
    }

    private String promote() {
        if (extraPins.isEmpty()) return "";
        String first = extraPins.iterator().next();
        extraPins.remove(first);
        return first;
    }

    public boolean pinned(String quest) {
        return tracked.equals(quest) || extraPins.contains(quest);
    }

    //A suggestion never starts a quest. Prefer a real unfinished task on this island.
    Quest recommend(String here) {
        Quest elsewhere = null;
        for (String id : quests.keySet()) {
            Quest quest = Catalog.quest(id);
            if (quest == null || pinned(id) || status(id) != Status.ACTIVE || next(quest) < 0) continue;
            if (quest.area(next(quest)).equals(here)) return quest;
            if (elsewhere == null) elsewhere = quest;
        }
        for (Quest quest : Catalog.quests()) {
            if (pinned(quest.id()) || !quest.island().equals(here) || status(quest.id()) != Status.UNKNOWN) continue;
            //Don't recommend gated, faction-specific or repeatable activities on a guess.
            if (quest.id().equals("getting_started") && quests.isEmpty()) return quest;
            if (quest.steps().getFirst().npc().isEmpty() || quest.category().equals("slayers")) continue;
            if (quest.requires().stream().allMatch(s -> s.startsWith("Visit ") || finishedRequirement(s))) return quest;
        }
        return elsewhere;
    }

    private boolean finishedRequirement(String text) {
        if (!text.startsWith("Finish ")) return false;
        Quest quest = Learn.byName(text.substring(7).replaceFirst("(?i)^the ", ""));
        return quest != null && status(quest.id()) == Status.DONE;
    }

    void suggest(Quest quest) {
        if (!tracked.isEmpty() || !focus.isEmpty() || !available(quest.id())) return;
        focus = quest.id();
        touch();
    }

    public void togglePin(String quest) {
        if (!available(quest)) return;
        locating = null;
        if (quest.equals(tracked)) tracked = promote();
        else if (tracked.isEmpty()) tracked = quest;
        else if (!extraPins.remove(quest)) extraPins.add(quest);
        focus = "";
        touch();
    }

    public void track(String quest) {
        if (!quest.isEmpty() && !available(quest)) return;
        locating = null;
        extraPins.clear();
        focus = "";
        tracked = quest;
        touch();
    }

    public int count(List<Quest> list, Status status) {
        int n = 0;
        for (Quest quest : list) n += status(quest.id()) == status ? 1 : 0;
        return n;
    }
}
