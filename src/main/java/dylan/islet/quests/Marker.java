package dylan.islet.quests;

import dylan.islet.Islet;
import dylan.islet.hud.Hud;
import dylan.islet.hud.Layout;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector4f;

//the quest marker, drawn on the hud from the projected world position so it works with any renderer mod
public class Marker {
    public static final int GOLD = 0xFFFFC83A;
    private static final Identifier DIAMOND = Islet.id("quest/marker");
    private static final Identifier SMALL = Islet.id("quest/marker_small");
    private static final Matrix4f MATRIX = new Matrix4f();
    private static final Vector4f POINT = new Vector4f();
    private static final double LIFT = 2.7; //above the npc's feet
    private static final int EDGE = 14;
    private static final int RING_DOTS = 30;

    //where a world point lands on the gui, w is the depth in front of the camera. behind the camera x and y point toward it
    public record Spot(float x, float y, float w, boolean inFront) {
    }

    public static Spot project(Camera camera, double x, double y, double z, int width, int height) {
        Vec3 eye = camera.position();
        camera.getViewRotationProjectionMatrix(MATRIX);
        POINT.set((float) (x - eye.x), (float) (y - eye.y), (float) (z - eye.z), 1);
        MATRIX.transform(POINT);
        boolean front = POINT.w > 0.001f;
        float w = Math.max(Math.abs(POINT.w), 0.001f);
        float nx = POINT.x / w, ny = POINT.y / w;
        return new Spot((nx * 0.5f + 0.5f) * width, (0.5f - ny * 0.5f) * height, POINT.w, front);
    }

    public static void draw(GuiGraphicsExtractor g, float tick) {
        Minecraft mc = Minecraft.getInstance();
        if (!Current.live() || !Quests.settings.marker || mc.player == null || mc.gui.hud.isHidden() || mc.gui.screen() != null) return;
        Camera camera = mc.gameRenderer.mainCamera();
        boolean first = true;
        for (Goal goal : Current.goals()) {
            Target target = goal.target();
            if (target == null || !target.exact()) continue;
            one(g, camera, target, first);
            first = false;
        }
    }

    public static void one(GuiGraphicsExtractor g, Camera camera, Target target, boolean main) {
        int width = g.guiWidth(), height = g.guiHeight();
        double lift = target.via().isEmpty() ? LIFT : 1.6;
        Vec3 eye = camera.position();
        double dx = target.x() - eye.x, dy = target.y() - eye.y, dz = target.z() - eye.z;
        double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
        Spot top = project(camera, target.x(), target.y() + lift, target.z(), width, height);
        float bob = (float) Math.sin(Util.getMillis() / 380.0) * 1.2f;

        boolean visible = top.inFront() && top.x() > EDGE && top.x() < width - EDGE && top.y() > EDGE && top.y() < height - EDGE;
        if (!visible) {
            edge(g, top, width, height, distance, target.label());
            return;
        }
        float fade = Mth.clamp((float) (distance - 2.5) / 6f, 0.25f, 1f);
        float toCenter = (float) Math.hypot(top.x() - width / 2f, top.y() - height / 2f);
        if (toCenter < 26) fade *= 0.35f + 0.65f * toCenter / 26; //looking right at it, get out of the way
        int size = Math.round(Mth.clamp(22 - (float) distance / 30f, 12, 22)) / 2 * 2 + (main ? 2 : -2);

        Spot ground = project(camera, target.x(), target.y(), target.z(), width, height);
        beam(g, top, ground, size, fade, main);
        float y = top.y() + bob;
        glow(g, top.x(), y, size, fade);
        g.pose().pushMatrix();
        g.pose().translate(top.x() - size / 2f, y - size / 2f);
        g.blitSprite(RenderPipelines.GUI_TEXTURED, main ? DIAMOND : SMALL, 0, 0, size, size, ARGB.white(Math.round(fade * 255)));
        g.pose().popMatrix();
        label(g, top.x(), y + size / 2f + 2, distance, target, fade);
    }

    private static void glow(GuiGraphicsExtractor g, float x, float y, int size, float fade) {
        for (int i = 3; i >= 1; i--) {
            int r = size / 2 + i * 3;
            int alpha = Math.round(fade * 22 / i);
            g.fill(Math.round(x) - r, Math.round(y) - r / 3, Math.round(x) + r, Math.round(y) + r / 3 + 1, ARGB.color(alpha, GOLD));
            g.fill(Math.round(x) - r / 3, Math.round(y) - r, Math.round(x) + r / 3 + 1, Math.round(y) + r, ARGB.color(alpha, GOLD));
        }
    }

    //a thin line from the diamond down to the spot on the ground, with a flat ring there
    private static void beam(GuiGraphicsExtractor g, Spot top, Spot ground, int size, float fade, boolean main) {
        if (!ground.inFront() || ground.y() < top.y()) return;
        int x = Math.round(top.x());
        int from = Math.round(top.y() + size / 2f), to = Math.round(Math.min(ground.y(), top.y() + 160));
        if (to > from) g.fillGradient(x, from, x + 1, to, ARGB.color(Math.round(fade * 230), GOLD), ARGB.color(Math.round(fade * 30), GOLD));
        float ppb = (ground.y() - top.y()) / (float) (LIFT);
        float rx = Mth.clamp(0.9f * ppb, 4, 70), ry = Math.max(1.5f, rx * 0.3f);
        if (!main) return;
        for (int i = 0; i < RING_DOTS; i++) {
            double a = i * Math.PI * 2 / RING_DOTS;
            int px = Math.round(ground.x() + (float) Math.cos(a) * rx), py = Math.round(ground.y() + (float) Math.sin(a) * ry);
            g.fill(px, py, px + 2, py + 1, ARGB.color(Math.round(fade * 230), GOLD));
        }
    }

    private static void label(GuiGraphicsExtractor g, float cx, float y, double distance, Target target, float fade) {
        Font font = Minecraft.getInstance().font;
        Component name = dylan.islet.words.Words.line(Component.literal(target.label()));
        Component far = Component.translatable("islet.quests.meters", Math.round(distance));
        Component via = target.via().isEmpty() ? null : Component.translatable("islet.quests.via", dylan.islet.words.Words.text(target.via()));
        int lines = via == null ? 2 : 3, widest = Math.max(font.width(name), Math.max(font.width(far), via == null ? 0 : font.width(via)));
        int x = Math.clamp(Math.round(cx), widest / 2 + 4, Math.max(widest / 2 + 4, g.guiWidth() - widest / 2 - 4));
        int top = Math.min(Math.round(y), g.guiHeight() - lines * 9 - 3);
        g.fill(x - widest / 2 - 3, top - 1, x + (widest + 1) / 2 + 3, top + lines * 9 + 1, ARGB.color(Math.round(Math.max(fade, 0.7f) * 150), 0x14100A));
        g.centeredText(font, name, x, top, ARGB.color(Math.round(Math.max(fade, 0.7f) * 255), 0xFFE9A8));
        g.centeredText(font, far, x, top + 9, ARGB.color(Math.round(Math.max(fade, 0.7f) * 255), 0xD8D8D8));
        if (via != null) g.centeredText(font, via, x, top + 18, ARGB.color(Math.round(Math.max(fade, 0.7f) * 255), 0x9FD8FF));
    }

    //behind you or off to the side: a small marker on the screen edge and an arrow pointing the way
    private static void edge(GuiGraphicsExtractor g, Spot spot, int width, int height, double distance, String name) {
        float cx = width / 2f, cy = height / 2f;
        float dx = spot.x() - cx, dy = spot.y() - cy;
        if (Math.abs(dx) < 0.01f && Math.abs(dy) < 0.01f) dy = 1;
        int pad = EDGE + 6;
        float t = Math.min((cx - pad) / Math.max(0.01f, Math.abs(dx)), (cy - pad) / Math.max(0.01f, Math.abs(dy)));
        float x = cx + dx * t, y = cy + dy * t;
        // The compass already shows this direction and distance. Don't print a second marker over its text.
        var compass = Hud.widget("compass");
        if (Hud.active() && compass.place.on && compass.shows()) {
            int left = Layout.x(compass, width), top = Layout.y(compass, height);
            if (x >= left - 16 && x <= left + Layout.width(compass) + 16
                    && y >= top - 18 && y <= top + Layout.height(compass) + 18) return;
        }
        float pulse = 0.8f + 0.2f * (float) Math.sin(Util.getMillis() / 300.0);
        int alpha = Math.round(255 * pulse);
        g.blitSprite(RenderPipelines.GUI_TEXTURED, SMALL, Math.round(x) - 5, Math.round(y) - 5, 10, 10, ARGB.white(alpha));
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().rotate((float) Math.atan2(dy, dx));
        for (int i = 0; i < 5; i++) g.fill(8 + i, -(4 - i), 9 + i, 5 - i, ARGB.color(alpha, GOLD));
        g.pose().popMatrix();
        Font font = Minecraft.getInstance().font;
        Component far = Component.translatable("islet.quests.meters", Math.round(distance));
        int textY = y > cy ? Math.round(y) - 18 : Math.round(y) + 8;
        int textX = Mth.clamp(Math.round(x), font.width(far) / 2 + 2, width - font.width(far) / 2 - 2);
        g.centeredText(font, far, textX, textY, ARGB.color(alpha, 0xE0E0E0));
    }
}
