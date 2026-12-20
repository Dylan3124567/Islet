package dylan.islet.quests;

import com.google.gson.JsonObject;
import dylan.islet.Skyblock;
import dylan.islet.hud.Hud;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;

//what the marker and the compass point at: the tracked quest, or what the server asks for
public class Current {
    private static final int DISAGREE_TICKS = 60; //the server arrow lags, so a wrong looking target has to stay wrong for a while
    private static final double DISAGREE_DEGREES = 100;
    private static final int FAR = 15;

    private static List<Objectives.Seen> seen = List.of();
    private static List<Goal> goals = List.of();
    private static int wrongFor;
    private static String builtFor = "";

    public static List<Goal> goals() {
        return goals;
    }

    public static boolean any() {
        return !goals.isEmpty();
    }

    public static void objectives(List<Objectives.Seen> now) {
        if (now.equals(seen)) return;
        seen = now;
        for (Objectives.Seen one : now) Learn.objective(one.text());
        builtFor = "";
    }

    public static List<Objectives.Seen> seen() {
        return seen;
    }

    public static String island() {
        return Catalog.islandId(Hud.stats.area);
    }

    public static void tick(Minecraft mc) {
        if (mc.player == null) return;
        String key = Progress.now().tracked + "|" + seen + "|" + island();
        if (!key.equals(builtFor)) {
            builtFor = key;
            goals = build();
            wrongFor = 0;
        }
        checkArrow(mc.player);
    }

    public static void reset() {
        seen = List.of();
        goals = List.of();
        builtFor = "";
    }

    private static List<Goal> build() {
        List<Goal> out = new ArrayList<>();
        Quest quest = Catalog.quest(Progress.now().tracked);
        if (quest != null) {
            out.add(tracked(quest));
            return out;
        }
        for (Objectives.Seen one : seen) out.add(new Goal(one.text(), "", resolve(one.text(), absolute(one.arrow())), Learn.questFor(one.text())));
        return out;
    }

    private static Goal tracked(Quest quest) {
        int step = nextStep(quest);
        String text = step >= 0 ? quest.steps().get(step).text() : "";
        if (step >= 0 && quest.steps().get(step).at() != null) {
            Quest.Step stop = quest.steps().get(step);
            return new Goal(quest.name(), text, toward(new Npc(stop.npc(), stop.island(), stop.at()[0], stop.at()[1], stop.at()[2]), Double.NaN), quest);
        }
        Target target = null;
        for (String name : candidates(quest, step)) {
            if ((target = resolve(name, Double.NaN)) != null && target.exact()) break;
        }
        return new Goal(quest.name(), text, target, quest);
    }

    //the npc of this step, else the one from the last step that had one, else whoever starts the quest
    private static List<String> candidates(Quest quest, int step) {
        List<String> names = new ArrayList<>();
        for (int i = Math.max(step, 0); i >= 0 && !quest.steps().isEmpty(); i--) {
            String npc = quest.steps().get(i).npc();
            if (npc != null && !npc.isEmpty()) names.add(npc);
        }
        if (!quest.npc().isEmpty()) names.add(quest.npc());
        names.addAll(quest.npcs());
        return names;
    }

    public static int nextStep(Quest quest) {
        for (int i = 0; i < quest.steps().size(); i++) {
            if (!Progress.now().done(quest, i)) return i;
        }
        return -1;
    }

    //the server arrow is relative to where you look, the compass needs a bearing where 0 is north
    private static double absolute(double relative) {
        Player player = Minecraft.getInstance().player;
        return Double.isNaN(relative) || player == null ? Double.NaN : bearing(player.getYRot() + relative);
    }

    public static double bearing(double yaw) {
        return (yaw + 180 + 360) % 360;
    }

    //the npc in the text if there is one, else just the server arrow
    static Target resolve(String text, double arrow) {
        Npc npc = Objectives.npcIn(text, island());
        if (npc == null) return Double.isNaN(arrow) ? null : Target.arrow(text, arrow);
        return toward(npc, arrow);
    }

    //straight to the npc, or to the way off this island
    private static Target toward(Npc npc, double arrow) {
        String here = island();
        if (here.isEmpty() || npc.island().equals(here)) return Target.at(npc.name(), npc.island(), npc.x(), npc.y(), npc.z(), "", "");
        JsonObject hop = Catalog.hop(here, npc.island());
        String via = Catalog.islandName(npc.island()), warp = Catalog.warp(npc.island());
        if (hop == null) return Double.isNaN(arrow) ? Target.arrow(npc.name(), 0) : Target.arrow(npc.name(), arrow);
        return Target.at(npc.name(), here, hop.get("x").getAsDouble(), hop.get("y").getAsDouble(), hop.get("z").getAsDouble(), via, warp);
    }

    //when hypixel picked the objective and the arrow it shows disagrees with where we think it is for long enough, trust the arrow
    private static void checkArrow(Player player) {
        if (Progress.now().tracked.length() > 0 || goals.size() != 1 || seen.size() != 1) return;
        Goal goal = goals.get(0);
        if (goal.target() == null) return; //some objectives have no npc and no arrow
        double arrow = seen.get(0).arrow();
        if (!goal.target().exact() || Double.isNaN(arrow) || !goal.target().via().isEmpty()) return;
        double dx = goal.target().x() + 0.5 - player.getX(), dz = goal.target().z() + 0.5 - player.getZ();
        if (Math.hypot(dx, dz) < FAR) return;
        double toward = bearing(Math.toDegrees(Math.atan2(-dx, dz))); //minecraft yaw 0 faces +z
        double off = Math.abs(wrap(toward - arrow));
        wrongFor = off > DISAGREE_DEGREES ? wrongFor + 1 : 0;
        if (wrongFor > DISAGREE_TICKS) goals = List.of(new Goal(goal.text(), goal.step(), Target.arrow(goal.text(), arrow), goal.quest()));
    }

    public static double wrap(double degrees) {
        double d = degrees % 360;
        return d > 180 ? d - 360 : d < -180 ? d + 360 : d;
    }

    public static boolean live() {
        return Skyblock.on() && Quests.settings.enabled;
    }
}
