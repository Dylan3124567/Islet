package dylan.islet.quests;

import com.google.gson.JsonObject;
import dylan.islet.Skyblock;
import dylan.islet.hud.Hud;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;

//A pin belongs to the profile. A sidebar arrow belongs only to the current server objective.
public class Current {
    private static final int DISAGREE_TICKS = 60;
    private static final double DISAGREE_DEGREES = 100;
    private static final int FAR = 15;

    private static List<Objectives.Seen> seen = List.of();
    private static List<Goal> goals = List.of();
    private static boolean showingTip, tipsEnabled;
    private static String announced = "", builtIsland;
    private static int wrongFor, remaining;

    public static List<Goal> goals() {
        return goals;
    }

    public static boolean any() {
        return !goals.isEmpty();
    }

    //NPC directions temporarily take the compass without editing the player's pins.
    public static Npc located() {
        return Progress.now().locating;
    }

    public static void locate(Npc npc) {
        Progress.now().locating = java.util.Objects.equals(located(), npc) ? null : npc;
        invalidate();
    }

    public static boolean showingTip() {
        return showingTip;
    }

    static void invalidate() {
        builtIsland = null;
    }

    //A chat announcement can precede the scoreboard. Don't let an unchanged old board undo it.
    static void announce(String text) {
        Learn.objective(text);
        Objectives.Match match = Objectives.current(text);
        if (match != null) Progress.now().suggest(match.quest());
        announced = text;
        remaining = 200;
        builtIsland = null;
    }

    public static void objectives(List<Objectives.Seen> now) {
        if (now.equals(seen)) return;
        boolean changed = !now.isEmpty() && !now.stream().map(Objectives.Seen::text).toList()
            .equals(seen.stream().map(Objectives.Seen::text).toList());
        seen = List.copyOf(now);
        if (changed) {
            announced = "";
            remaining = 0;
            for (Objectives.Seen one : now) Learn.objective(one.text());
        }
        builtIsland = null;
    }

    public static List<Objectives.Seen> seen() {
        return announced.isEmpty() ? seen : List.of(new Objectives.Seen(announced, Double.NaN));
    }

    public static String island() {
        return Catalog.islandId(Hud.stats.area);
    }

    public static void tick(Minecraft mc) {
        if (mc.player == null) return;
        update(island());
        if (mc.level != null && mc.player.tickCount % 10 == 0) alignMarkers(mc);
        checkArrow(mc.player);
    }

    static void update(String here) {
        if (remaining > 0 && --remaining == 0) {
            announced = "";
            builtIsland = null;
        }
        boolean tips = Quests.settings != null && Quests.settings.recommendations;
        if (here.equals(builtIsland) && tips == tipsEnabled) return;
        tipsEnabled = tips;
        showingTip = false;
        wrongFor = 0;
        Progress progress = Progress.now();
        Quest pinned = Catalog.quest(progress.tracked);
        Npc npc = located();
        if (npc != null) {
            goals = List.of(new Goal(npc.name(), "", toward(npc, here, Double.NaN), null));
        } else if (pinned != null) {
            List<Goal> out = new ArrayList<>();
            out.add(tracked(pinned, here, true));
            for (String id : progress.extraPins) out.add(tracked(Catalog.quest(id), here, true));
            goals = List.copyOf(out);
        } else {
            Goal goal = automatic(progress, here);
            if (goal == null && tips) {
                Quest next = progress.recommend(here);
                if (next != null) {
                    goal = tracked(next, here, false);
                    showingTip = true;
                }
            }
            goals = goal == null ? List.of() : List.of(goal);
        }
        builtIsland = here;
    }

    //Changing zones changes Hypixel's suggestions, not the quest the player is working on.
    private static Goal automatic(Progress progress, String here) {
        Quest focus = Catalog.quest(progress.focus);
        if (focus != null) return tracked(focus, here, false);
        Objectives.Seen other = null;
        for (Objectives.Seen one : seen()) {
            Objectives.Match match = Objectives.current(one.text());
            if (match == null) {
                if (other == null) other = one;
                continue;
            }
            if (progress.done(match.quest(), match.step())) continue;
            progress.suggest(match.quest());
            return tracked(match.quest(), here, false);
        }
        if (other == null) return null;
        String island = Objectives.destination(other.text());
        if (!island.isEmpty() && !island.equals(here))
            return new Goal(other.text(), "", route(Catalog.islandName(island), island, here, other.arrow()), null);
        Npc npc = Objectives.npcIn(other.text(), here);
        Target target = npc == null ? arrow(other.text(), other.arrow()) : toward(npc, here, other.arrow());
        return new Goal(other.text(), "", target, null);
    }

    public static void reset() {
        Learn.reset();
        seen = List.of();
        goals = List.of();
        showingTip = false;
        announced = "";
        builtIsland = null;
        remaining = wrongFor = 0;
    }

    private static Goal tracked(Quest quest, String here, boolean pin) {
        int step = Progress.now().next(quest);
        Quest.Step stop = step < 0 ? null : quest.steps().get(step);
        String text = stop == null ? "" : stop.objectives() == null ? stop.text() : stop.objectives().getFirst();
        double arrow = Double.NaN;
        for (Objectives.Seen one : seen()) {
            Objectives.Match match = Objectives.current(one.text());
            if (match != null && match.quest() == quest && match.step() == step) {
                text = one.text();
                arrow = one.arrow();
                break;
            }
        }
        Npc npc = stop == null ? Catalog.npc(quest.npc(), quest.island()) : stop.destination(quest.island());
        Target target = npc == null ? travel(quest, step, here, arrow) : toward(npc, here, arrow);
        Progress.State state = Progress.now().quests.get(quest.id());
        if (state != null && state.objective == step && !state.lastCount.isEmpty() && !text.contains("/"))
            text += " (" + state.lastCount + ")";
        return pin || text.isEmpty() ? new Goal(quest.name(), text, target, quest) : new Goal(text, "", target, quest);
    }

    private static Target arrow(String text, double arrow) {
        return Double.isFinite(arrow) ? Target.arrow(text, arrow) : null;
    }

    //A travel step needs a portal until arrival, then no further position.
    private static Target travel(Quest quest, int step, String here, double arrow) {
        if (step < 0) return null;
        Quest.Step stop = quest.steps().get(step);
        String to = quest.area(step);
        //Levels, crafting and roaming collectibles have no fixed island requirement.
        boolean anywhere = stop.island() == null && (stop.text().startsWith("Reach ") || stop.text().startsWith("Craft ")
            || quest.id().equals("fairy_souls") || stop.text().equals("Defeat the boss"));
        if (!anywhere && !to.equals(here) && !to.isEmpty()) return route(Catalog.islandName(to), to, here, arrow);
        return arrow(stop.text(), arrow);
    }

    public static String location(Goal goal) {
        Quest quest = goal.quest();
        int step = quest == null ? -1 : Progress.now().next(quest);
        if (step >= 0) return quest.location(step);
        String destination = Objectives.destination(goal.text());
        return destination.isEmpty() ? Hud.stats.location : Catalog.islandName(destination);
    }

    static Target toward(Npc npc, String here, double arrow) {
        if (npc.island().equals(here)) return Target.at(npc.name(), here, npc.x() + 0.5 + npc.dx(), npc.y(), npc.z() + 0.5 + npc.dz(), "", "");
        return route(npc.name(), npc.island(), here, arrow);
    }

    //The catalogue identifies the intended NPC. Use its actual feet once its nameplate loads.
    private static void alignMarkers(Minecraft mc) {
        List<Goal> aligned = null;
        for (int i = 0; i < goals.size(); i++) {
            Goal goal = goals.get(i);
            Target t = goal.target();
            if (t == null || !t.exact() || !t.via().isEmpty() || !Catalog.npcs().containsKey(Catalog.key(t.label()))) continue;
            if (mc.player.distanceToSqr(t.x(), t.y(), t.z()) > 96 * 96) continue;
            Entity tag = null;
            double closest = 24 * 24;
            for (Entity entity : mc.level.entitiesForRendering()) {
                if (!entity.hasCustomName() || entity == mc.player) continue;
                double distance = entity.distanceToSqr(t.x(), t.y(), t.z());
                if (distance >= closest || !Skyblock.plain(entity.getCustomName()).trim().equalsIgnoreCase(t.label())) continue;
                closest = distance;
                tag = entity;
            }
            if (tag == null) continue;
            double x = tag.getX(), y = tag.getY(), z = tag.getZ();
            if (tag instanceof ArmorStand) {
                y = t.y(); //a hologram alone doesn't identify the ground height
                double best = 0.6 * 0.6;
                for (Entity body : mc.level.entitiesForRendering()) {
                    if (!(body instanceof LivingEntity) || body instanceof ArmorStand || body == mc.player) continue;
                    if (body.getY() > tag.getY() || tag.getY() - body.getY() > 4) continue;
                    double dx = tag.getX() - body.getX(), dz = tag.getZ() - body.getZ();
                    if (dx * dx + dz * dz >= best) continue;
                    best = dx * dx + dz * dz;
                    x = body.getX();
                    y = body.getY();
                    z = body.getZ();
                }
            }
            if (x == t.x() && y == t.y() && z == t.z()) continue;
            if (aligned == null) aligned = new ArrayList<>(goals);
            aligned.set(i, new Goal(goal.text(), goal.step(), Target.at(t.label(), t.island(), x, y, z, "", ""), goal.quest()));
        }
        if (aligned != null) goals = List.copyOf(aligned);
    }

    //The first portal can lead to an intermediate island. A direct warp is only a suggestion.
    private static Target route(String name, String to, String here, double arrow) {
        JsonObject hop = Catalog.hop(here, to);
        String warp = Catalog.warp(to);
        if (hop == null) return new Target(name, "", 0, 0, 0, false, Catalog.islandName(to), warp, arrow);
        return Target.at(name, here, hop.get("x").getAsDouble(), hop.get("y").getAsDouble(), hop.get("z").getAsDouble(),
            Catalog.islandName(hop.get("to").getAsString()), warp);
    }

    public static double bearing(double yaw) {
        return ((yaw + 180) % 360 + 360) % 360;
    }

    public static double direction(double dx, double dz) {
        return bearing(Math.toDegrees(Math.atan2(-dx, dz)));
    }

    //Only override an unpinned, exact guess after sustained disagreement with the same live arrow.
    private static void checkArrow(Player player) {
        if (!Progress.now().tracked.isEmpty() || goals.size() != 1 || !announced.isEmpty() || seen.size() != 1) return;
        Goal goal = goals.getFirst();
        if (!goal.text().equals(seen.getFirst().text())) return;
        Target target = goal.target();
        double arrow = seen.getFirst().arrow();
        if (target == null || !target.exact() || Double.isNaN(arrow) || !target.via().isEmpty()) return;
        double dx = target.x() - player.getX(), dz = target.z() - player.getZ();
        double off = Math.abs(wrap(direction(dx, dz) - bearing(player.getYRot() + arrow)));
        wrongFor = Math.hypot(dx, dz) >= FAR && off > DISAGREE_DEGREES ? wrongFor + 1 : 0;
        if (wrongFor >= DISAGREE_TICKS) goals = List.of(new Goal(goal.text(), goal.step(), Target.arrow(goal.text(), arrow), goal.quest()));
    }

    public static double wrap(double degrees) {
        double d = degrees % 360;
        return d > 180 ? d - 360 : d < -180 ? d + 360 : d;
    }

    public static boolean live() {
        return Skyblock.on() && Quests.settings.enabled;
    }
}
