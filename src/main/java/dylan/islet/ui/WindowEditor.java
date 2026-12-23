package dylan.islet.ui;

import com.google.gson.Gson;
import com.mojang.blaze3d.platform.InputConstants;
import dylan.islet.Islet;
import dylan.islet.Settings;
import dylan.islet.Skyblock;
import dylan.islet.coop.CoopScreen;
import dylan.islet.guide.GuideScreen;
import dylan.islet.inventory.*;
import dylan.islet.menus.MenuScreen;
import dylan.islet.menus.SkiffScreen;
import dylan.islet.quests.QuestScreen;
import dylan.islet.talk.ChoiceScreen;
import java.nio.file.Path;
import java.util.EnumMap;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.AbstractSignEditScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

public class WindowEditor extends Screen {
    private enum Group {
        MENUS("islet.settings.menus"), INVENTORY("islet.settings.inventory"), STORAGE("key.islet.storage"),
        QUESTS("key.islet.quests"), CHAT("key.islet.chat"), GUIDE("key.islet.guide"),
        ANSWERS("islet.talk.choose"), SKIFF("islet.skiff.title");
        final String key;
        Group(String key) { this.key = key; }
    }

    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("islet-windows.json");
    private static final Gson GSON = new Gson();
    private static final EnumMap<Group, Position> saved = new EnumMap<>(Group.class);
    private static final Position DEFAULT = new Position(0, 0, 100);
    public static MenuScreen auction;
    public static double[] transitionCursor;

    static {
        var json = Settings.read(FILE);
        for (Group group : Group.values()) {
            if (!json.has(group.name())) continue;
            try {
                var p = GSON.fromJson(json.get(group.name()), Position.class);
                if (p != null) saved.put(group, p);
            } catch (RuntimeException ex) {
                Islet.LOG.warn("Invalid Islet window placement for " + group, ex);
                Settings.backup(FILE);
            }
        }
    }

    //Offsets are fractions of the available margin. This also keeps the panel reachable after a resize.
    private record Position(float x, float y, int percent) {
        Position {
            x = Float.isFinite(x) ? Math.clamp(x, -1, 1) : 0;
            y = Float.isFinite(y) ? Math.clamp(y, -1, 1) : 0;
            percent = Math.clamp(percent, 60, 175);
        }

        Transform fit(int w, int h, Rect2i box) {
            int bw = Math.max(1, box.getWidth()), bh = Math.max(1, box.getHeight());
            float scale = Math.min(percent / 100f, Math.min((float) w / bw, (float) h / bh));
            float left = Math.clamp((box.getX() + bw / 2f) * (1 - scale) + x * (w - bw * scale) / 2,
                -box.getX() * scale, Math.max(-box.getX() * scale, w - (box.getX() + bw) * scale));
            float top = Math.clamp((box.getY() + bh / 2f) * (1 - scale) + y * (h - bh * scale) / 2,
                -box.getY() * scale, Math.max(-box.getY() * scale, h - (box.getY() + bh) * scale));
            return new Transform(Math.round(left), Math.round(top), scale);
        }
    }

    public record Transform(int x, int y, float scale) {
        public static final Transform NONE = new Transform(0, 0, 1);
        public double mouseX(double raw) { return (raw - x) / scale; }
        public double mouseY(double raw) { return (raw - y) / scale; }
    }

    public static AbstractContainerScreen<?> shown(Screen screen) {
        if (screen instanceof AbstractSignEditScreen) return auction;
        if (screen instanceof MenuScreen.SearchWait wait) return wait.browser();
        return screen instanceof AbstractContainerScreen<?> container ? container : StorageScreen.shown(screen);
    }

    public static Transform transform(Screen screen) {
        if (screen == null || saved.isEmpty() || screen.width <= 0 || screen.height <= 0) return Transform.NONE;
        var container = shown(screen);
        if (container != null) screen = container;
        Group group = screen instanceof MenuScreen ? Group.MENUS
            : screen instanceof InventoryScreen && Skyblock.on() && Inventories.inventory.revamp || screen instanceof CraftScreen ? Group.INVENTORY
            : screen instanceof StorageScreen || screen instanceof SackScreen ? Group.STORAGE
            : screen instanceof QuestScreen ? Group.QUESTS : screen instanceof GuideScreen ? Group.GUIDE
            : screen instanceof CoopScreen ? Group.CHAT : screen instanceof ChoiceScreen ? Group.ANSWERS
            : screen instanceof SkiffScreen ? Group.SKIFF : null;
        Position pos = saved.get(group);
        if (pos == null || pos.equals(DEFAULT)) return Transform.NONE;
        int w = screen.width, h = screen.height;
        if (screen instanceof AbstractContainerScreen<?> c) {
            int l = c.leftPos, r = l + c.imageWidth, t = c.topPos, b = t + c.imageHeight;
            for (Rect2i extra : Tabs.areas(c)) {
                l = Math.min(l, extra.getX());
                t = Math.min(t, extra.getY());
                r = Math.max(r, extra.getX() + extra.getWidth());
                b = Math.max(b, extra.getY() + extra.getHeight());
            }
            return pos.fit(w, h, new Rect2i(l, t, r - l, b - t));
        }
        if (screen instanceof ChoiceScreen choices) return pos.fit(w, h, choices.bounds());
        return pos.fit(w, h, preview(group, w, h));
    }

    private static Rect2i preview(Group group, int w, int h) {
        int skiff = Math.max(1, Math.min((w - 8) / 280, (h - 8) / 212));
        int bw = switch (group) {
            case MENUS -> 340;
            case INVENTORY -> Frame.W;
            case STORAGE -> 186;
            case CHAT -> 300;
            case QUESTS -> Math.clamp(w * 4 / 5, Math.min(w - 8, 340), 640);
            case GUIDE -> Math.min(680, w - (w < 480 ? 6 : 16));
            case ANSWERS -> 180;
            case SKIFF -> skiff * 280;
        };
        int bh = switch (group) {
            case MENUS -> 244;
            case INVENTORY -> Frame.H;
            case STORAGE -> Math.clamp(h - 10, 190, 300);
            case CHAT -> Math.clamp(h - 24, 150, 260);
            case QUESTS -> Math.clamp(h * 4 / 5, Math.min(h - 8, 200), 360);
            case GUIDE -> h - (w < 480 ? 6 : 16);
            case ANSWERS -> 70;
            case SKIFF -> skiff * 212;
        };
        return new Rect2i((w - bw) / 2, (h - bh) / 2, bw, bh);
    }

    private final Screen parent;
    private Group group = Group.MENUS;
    private boolean moving, sizing;
    private int x, y, w, h;
    private float factor, startSize;
    private double anchorX, anchorY;
    private Position initial;

    public WindowEditor(Screen parent) {
        super(Component.translatable("islet.ui.windows"));
        this.parent = parent;
    }

    private Position position() { return saved.getOrDefault(group, DEFAULT); }

    private void select(int by) {
        group = Group.values()[Math.floorMod(group.ordinal() + by, Group.values().length)];
        moving = sizing = false;
        rebuildWidgets();
    }

    @Override protected void init() {
        int mid = width / 2;
        addRenderableWidget(Button.builder(Component.literal("<"), b -> select(-1)).bounds(mid - 125, 5, 20, 18).build());
        addRenderableWidget(Button.builder(Component.translatable(group.key), b -> select(1)).bounds(mid - 101, 5, 202, 18).build());
        addRenderableWidget(Button.builder(Component.literal(">"), b -> select(1)).bounds(mid + 105, 5, 20, 18).build());
        addRenderableWidget(Button.builder(Component.translatable("islet.ui.reset"), b -> saved.remove(group)).bounds(mid - 102, height - 25, 100, 20).build());
        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, b -> onClose()).bounds(mid + 2, height - 25, 100, 20).build());
    }

    @Override public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float a) {
        super.extractRenderState(g, mx, my, a);
        factor = (height - 82f) / height;
        int dx = Math.round(width * (1 - factor) / 2), dy = 42;
        Rect2i box = preview(group, width, height);
        Transform t = position().fit(width, height, box);
        x = dx + Math.round((t.x + box.getX() * t.scale) * factor);
        y = dy + Math.round((t.y + box.getY() * t.scale) * factor);
        w = Math.round(box.getWidth() * t.scale * factor);
        h = Math.round(box.getHeight() * t.scale * factor);
        g.fill(dx, dy, width - dx, height - 40, 0xB011161F);
        g.outline(dx - 1, dy - 1, width - dx * 2 + 2, height - 80, 0xFF8092A8);
        g.fill(width / 2, dy, width / 2 + 1, height - 40, 0x505888B4);
        g.fill(dx, height / 2, width - dx, height / 2 + 1, 0x505888B4);
        Ui.panel(g, x, y, w, h);
        Ui.inset(g, x + 6, y + 6, w - 12, h - 12);
        for (int u : new int[]{x, x + w - 7}) for (int v : new int[]{y, y + h - 7})
            g.fill(u, v, u + 7, v + 7, 0xFF56CDB9);
        int percent = Math.round(t.scale * 100);
        g.centeredText(font, percent + "%" + (percent == position().percent ? "" : " / " + position().percent + "%"), x + w / 2, y + h / 2 - 4, -1);
        g.centeredText(font, Component.translatable("islet.ui.windowHelp"), width / 2, 28, -1);
    }

    @Override public boolean mouseClicked(MouseButtonEvent e, boolean doubled) {
        if (e.button() != InputConstants.MOUSE_BUTTON_LEFT || e.x() < x || e.y() < y || e.x() > x + w || e.y() > y + h)
            return super.mouseClicked(e, doubled);
        initial = position();
        anchorX = e.x();
        anchorY = e.y();
        sizing = Math.min(e.x() - x, x + w - e.x()) <= 9 && Math.min(e.y() - y, y + h - e.y()) <= 9;
        moving = !sizing;
        startSize = initial.fit(width, height, preview(group, width, height)).scale * 100;
        return true;
    }

    @Override public boolean mouseDragged(MouseButtonEvent e, double dx, double dy) {
        if (!moving && !sizing) return super.mouseDragged(e, dx, dy);
        if (sizing) {
            Rect2i box = preview(group, width, height);
            double step = (e.x() - anchorX) * (anchorX < x + w / 2 ? -1 : 1) / box.getWidth()
                + (e.y() - anchorY) * (anchorY < y + h / 2 ? -1 : 1) / box.getHeight();
            saved.put(group, new Position(initial.x, initial.y, (int) Math.round(startSize + step * 100 / factor)));
        } else {
            saved.put(group, new Position(initial.x + (float) (e.x() - anchorX) * 2 / Math.max(1, width * factor - w),
                initial.y + (float) (e.y() - anchorY) * 2 / Math.max(1, height * factor - h), initial.percent));
        }
        return true;
    }

    @Override public boolean mouseReleased(MouseButtonEvent e) {
        moving = sizing = false;
        return super.mouseReleased(e);
    }

    @Override public boolean mouseScrolled(double x, double y, double sx, double sy) {
        Position p = position();
        saved.put(group, new Position(p.x, p.y, p.percent + 5 * (int) Math.signum(sy)));
        return true;
    }

    @Override public void onClose() {
        Settings.write(FILE, GSON.toJson(saved));
        minecraft.gui.setScreen(parent);
    }
}
