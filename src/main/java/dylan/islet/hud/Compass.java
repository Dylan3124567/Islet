package dylan.islet.hud;

import dylan.islet.quests.Current;
import dylan.islet.quests.Goal;
import dylan.islet.quests.Marker;
import dylan.islet.quests.Quests;
import dylan.islet.quests.Target;
import dylan.islet.words.Words;
import java.util.List;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;

//the compass strip at the top with the quest marker on it, and the objective under it
public class Compass extends Widget {
    private static final int WIDTH = 188, STRIP = 13, SPAN = 130; //degrees you can see
    private static final String[] LETTERS = {"N", "NE", "E", "SE", "S", "SW", "W", "NW"};
    private static final Identifier SMALL = Draw.own("quest/marker_small");

    public Compass(Anchor anchor, int dx, int dy) {
        super("compass", anchor, dx, dy);
    }

    private static List<Goal> goals() {
        return Hud.editing ? List.of(new Goal("Talk to Smelter Sienna", "", Target.at("Smelter Sienna", "hub", 0, 0, 0, "", ""), null)) : Current.goals();
    }

    @Override
    public boolean shows() {
        return Current.live() && Quests.settings.compass && !goals().isEmpty();
    }

    @Override
    public int lift() {
        return Quests.topClearance();
    }

    @Override
    public int width() {
        return WIDTH;
    }

    @Override
    public int height() {
        return STRIP + 3 + Draw.LINE * (extraLine() ? 2 : 1) + 1;
    }

    private boolean extraLine() {
        List<Goal> goals = goals();
        if (goals.isEmpty()) return false;
        Goal goal = goals.getFirst();
        return Current.showingTip() || !goal.step().isEmpty() || goal.target() == null || !goal.target().via().isEmpty() ||
            goal.target().exact() && !goal.text().contains(goal.target().label());
    }

    @Override
    public void draw(GuiGraphicsExtractor g, float tick) {
        Minecraft mc = Minecraft.getInstance();
        Camera camera = mc.gameRenderer.mainCamera();
        double heading = Hud.editing || mc.player == null ? 0 : Current.bearing(camera.yRot());
        strip(g, heading);
        List<Goal> goals = goals();
        for (int i = goals.size() - 1; i >= 0; i--) marker(g, goals.get(i), heading, i == 0);
        text(g, goals);
    }

    private void strip(GuiGraphicsExtractor g, double heading) {
        g.fill(0, 0, WIDTH, STRIP, 0x99100C08);
        g.fill(0, 0, WIDTH, 1, 0xAA8A6A2A);
        g.fill(0, STRIP - 1, WIDTH, STRIP, 0xAA8A6A2A);
        g.fill(0, 1, 1, STRIP - 1, 0x558A6A2A);
        g.fill(WIDTH - 1, 1, WIDTH, STRIP - 1, 0x558A6A2A);
        for (int deg = 0; deg < 360; deg += 5) {
            float x = x(deg, heading);
            if (x < 3 || x > WIDTH - 3) continue;
            int alpha = edgeAlpha(x);
            boolean card = deg % 45 == 0, mid = deg % 15 == 0;
            int top = card ? 2 : mid ? 7 : 9;
            if (!card) g.fill(Math.round(x), top, Math.round(x) + 1, STRIP - 2, ARGB.color(alpha * (mid ? 230 : 130) / 255, 0xEAD9B0));
            if (card) letter(g, LETTERS[deg / 45], x, alpha, deg % 90 == 0);
        }
        int mid = WIDTH / 2;
        g.fill(mid - 1, STRIP - 3, mid + 1, STRIP, Marker.GOLD);
        g.fill(mid, STRIP - 5, mid + 1, STRIP - 3, Marker.GOLD);
    }

    private void letter(GuiGraphicsExtractor g, String letter, float x, int alpha, boolean main) {
        float scale = main ? 1 : 0.7f;
        int color = ARGB.color(alpha, main ? (letter.equals("N") ? 0xFF6A5A : 0xFFFFFF) : 0xB8B8B8);
        g.pose().pushMatrix();
        g.pose().translate(x, STRIP / 2f);
        g.pose().scale(scale, scale);
        g.centeredText(Draw.font(), letter, 0, -4, color);
        g.pose().popMatrix();
    }

    //where a bearing sits on the strip, turning left moves things right
    private static float x(double bearing, double heading) {
        return WIDTH / 2f + (float) Current.wrap(bearing - heading) * (WIDTH / (float) SPAN);
    }

    private static int edgeAlpha(float x) {
        float middle = Math.abs(x - WIDTH / 2f) / (WIDTH / 2f);
        return Math.round(255 * Mth.clamp(1.4f - middle * 1.2f, 0.1f, 1f));
    }

    private void marker(GuiGraphicsExtractor g, Goal goal, double heading, boolean main) {
        Double bearing = bearingTo(goal.target());
        if (bearing == null) return;
        float x = x(bearing, heading);
        boolean out = x < 8 || x > WIDTH - 8;
        x = Mth.clamp(x, 8, WIDTH - 8);
        float pulse = out ? 0.7f + 0.3f * (float) Math.sin(net.minecraft.util.Util.getMillis() / 250.0) : 1;
        int size = main ? 11 : 9;
        g.blitSprite(RenderPipelines.GUI_TEXTURED, main ? Draw.own("quest/marker") : SMALL, Math.round(x) - size / 2, STRIP / 2 - size / 2, size, size, ARGB.white(Math.round(255 * pulse)));
        if (out) g.text(Draw.font(), x < WIDTH / 2f ? "‹" : "›", x < WIDTH / 2f ? 0 : WIDTH - 5, 3, Marker.GOLD, false);
    }

    private static Double bearingTo(Target target) {
        Minecraft mc = Minecraft.getInstance();
        if (target == null) return null;
        if (!target.exact()) return Double.isNaN(target.arrow()) || mc.player == null ? null : Current.bearing(mc.player.getYRot() + target.arrow());
        if (Hud.editing || mc.player == null) return 50.0;
        double dx = target.x() - mc.player.getX(), dz = target.z() - mc.player.getZ();
        return Current.direction(dx, dz);
    }

    private void text(GuiGraphicsExtractor g, List<Goal> goals) {
        Goal goal = goals.get(0);
        int y = STRIP + 3;
        boolean pinned = !goal.step().isEmpty();
        Component line = pinned ? Component.literal("◆ " + Words.text(goal.step())) : Words.line(Component.literal(goal.text()));
        Component more = goals.size() > 1 ? Component.translatable("islet.quests.more", goals.size() - 1) : null;
        Component away = away(goal.target());
        int free = WIDTH - 4 - (away == null ? 0 : Draw.font().width(away) + 6) - (more == null ? 0 : Draw.font().width(more) + 6);
        if (Draw.font().width(line) > free) line = Component.literal(Draw.font().plainSubstrByWidth(line.getString(), free - 6) + "…");
        int total = Draw.font().width(line) + (away == null ? 0 : Draw.font().width(away) + 6) + (more == null ? 0 : Draw.font().width(more) + 6);
        int x = (WIDTH - total) / 2;
        g.fill(x - 3, y - 1, x + total + 3, y + Draw.LINE - 1, 0x88100C08);
        g.text(Draw.font(), line, x, y, 0xFFFFF0C8, true);
        x += Draw.font().width(line) + 6;
        if (away != null) {
            g.text(Draw.font(), away, x, y, 0xFFC8C8C8, true);
            x += Draw.font().width(away) + 6;
        }
        if (more != null) g.text(Draw.font(), more, x, y, 0xFF9A9A9A, true);
        if (extraLine()) {
            Target t = goal.target();
            Component route;
            if (t == null) {
                String place = Current.location(goal);
                route = place.isEmpty() ? Component.translatable("islet.quests.serverObjective") : Component.literal(Words.text(place));
            }
            else if (!t.via().isEmpty()) route = t.route();
            else if (t.exact() && !goal.step().contains(t.label())) route = Component.literal(Words.text(t.label()));
            else route = Component.literal(Words.text(goal.text()));
            if (Current.showingTip()) {
                if (t != null && t.via().isEmpty() && goal.quest() != null)
                    route = Component.literal(Words.text(goal.quest().name()));
                route = Component.translatable("islet.quests.tip", route);
            }
            String shown = Draw.font().plainSubstrByWidth(route.getString(), WIDTH - 6);
            g.fill(WIDTH / 2 - Draw.font().width(shown) / 2 - 3, y + Draw.LINE - 1, WIDTH / 2 + (Draw.font().width(shown) + 1) / 2 + 3, y + 2 * Draw.LINE - 1, 0x55000000);
            g.centeredText(Draw.font(), shown, WIDTH / 2, y + Draw.LINE, 0xFF9FD8FF);
        }
    }

    //distance and whether it is up or down
    private static Component away(Target target) {
        Minecraft mc = Minecraft.getInstance();
        if (target == null || !target.exact()) return null;
        if (Hud.editing || mc.player == null) return Component.translatable("islet.quests.meters", 42).append(" ▲");
        double dx = target.x() - mc.player.getX(), dz = target.z() - mc.player.getZ(), dy = target.y() - mc.player.getY();
        String arrow = dy > 4 ? " ▲" : dy < -4 ? " ▼" : "";
        return Component.translatable("islet.quests.meters", Math.round(Math.sqrt(dx * dx + dy * dy + dz * dz))).append(arrow);
    }
}
