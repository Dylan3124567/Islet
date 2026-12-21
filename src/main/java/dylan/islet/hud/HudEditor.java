package dylan.islet.hud;

import com.mojang.blaze3d.platform.InputConstants;
import dylan.islet.ui.SettingsScreen;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

//widgets show up as boxes you can drag around
public class HudEditor extends Screen {
    private static final int SNAP = 4, TRAY = 220;
    private static final int NORMAL = 0x80FFFFFF, HOVER = 0xFFFFFF55, GRAB = 0xFF55FF55, GUIDE = 0x8855FFFF;

    private final Screen parent;
    private Widget grabbed, selected;
    private double rawX, rawY;
    private int guideX = -1, guideY = -1;
    private int trayBottom;
    private List<net.minecraft.util.FormattedCharSequence> helpLines = List.of();

    public HudEditor(Screen parent) {
        super(Component.translatable("islet.hud.editor"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        Hud.editing = true;
        grabbed = null;
        helpLines = font.split(Component.translatable("islet.hud.editor.help"), TRAY - 10);
        int y = 8 + helpLines.size() * 10 + 4;

        //widgets that are off wait here to be added back, a few to a row
        int rowWidth = 0;
        List<Button> row = new ArrayList<>();
        for (Widget widget : Hud.widgets) {
            if (widget.place.on) continue;
            Button chip = Button.builder(Component.literal("+ ").append(widget.name()), b -> turnOn(widget)).size(font.width(widget.name()) + 24, 16).build();
            if (rowWidth + chip.getWidth() > TRAY - 10 && !row.isEmpty()) {
                place(row, rowWidth, y);
                y += 20;
                row.clear();
                rowWidth = 0;
            }
            row.add(chip);
            rowWidth += chip.getWidth() + 4;
        }
        if (!row.isEmpty()) {
            place(row, rowWidth, y);
            y += 20;
        }

        int each = (TRAY - 10 - 8) / 3;
        int left = width / 2 - TRAY / 2 + 5;
        addRenderableWidget(Button.builder(Component.translatable("islet.hud.reset"), b -> reset()).bounds(left, y, each, 18).build());
        addRenderableWidget(Button.builder(Component.translatable("islet.hud.settings"), b -> minecraft.gui.setScreen(parent instanceof SettingsScreen ? parent : new SettingsScreen(this))).bounds(left + each + 4, y, each, 18).build());
        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, b -> onClose()).bounds(left + (each + 4) * 2, y, each, 18).build());
        trayBottom = y + 22;
    }

    //centers a row of buttons in the tray
    private void place(List<Button> row, int rowWidth, int y) {
        int x = (width - (rowWidth - 4)) / 2;
        for (Button chip : row) {
            chip.setPosition(x, y);
            addRenderableWidget(chip);
            x += chip.getWidth() + 4;
        }
    }

    private void turnOn(Widget widget) {
        widget.place.on = true;
        changed();
    }

    private void reset() {
        for (Widget widget : Hud.widgets) widget.place = widget.home.copy();
        changed();
    }

    private void changed() {
        Hud.layoutChanged();
        Layout.save(Hud.widgets);
        rebuildWidgets();
    }

    @Override
    public void removed() {
        Hud.editing = false;
        Layout.save(Hud.widgets);
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(parent);
    }

    @Override
    public boolean isInGameUi() {
        return true;
    }

    private Widget at(double mx, double my) {
        for (int i = Hud.widgets.size() - 1; i >= 0; i--) {
            Widget widget = Hud.widgets.get(i);
            if (!widget.place.on) continue;
            int x = Layout.x(widget, width), y = Layout.y(widget, height);
            if (mx >= x && mx < x + Layout.width(widget) && my >= y && my < y + Layout.height(widget)) return widget;
        }
        return null;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float a) {
        g.fill(0, 0, width, height, 0x50000000);
        g.fill(width / 2, 0, width / 2 + 1, height, 0x18FFFFFF);
        Widget hovered = grabbed != null ? grabbed : at(mx, my);
        for (Widget widget : Hud.widgets) {
            if (!widget.place.on) continue;
            Hud.drawOne(g, widget, a);
            int x = Layout.x(widget, width), y = Layout.y(widget, height), w = Layout.width(widget), h = Layout.height(widget);
            int color = widget == grabbed ? GRAB : widget == hovered || widget == selected ? HOVER : NORMAL;
            g.outline(x - 1, y - 1, w + 2, h + 2, color);
            if (widget == hovered || widget == selected) g.text(font, widget.name(), x, y > 10 ? y - 10 : y + h + 2, color, true);
        }
        if (grabbed != null && guideX >= 0) g.fill(guideX, 0, guideX + 1, height, GUIDE);
        if (grabbed != null && guideY >= 0) g.fill(0, guideY, width, guideY + 1, GUIDE);
        g.fill(width / 2 - TRAY / 2, 4, width / 2 + TRAY / 2, trayBottom, 0x90000000);
        for (int i = 0; i < helpLines.size(); i++) g.centeredText(font, helpLines.get(i), width / 2, 8 + i * 10, 0xFFBBBBBB);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (super.mouseClicked(event, doubleClick)) return true;
        Widget hit = at(event.x(), event.y());
        selected = hit;
        if (hit == null) return false;
        if (event.button() == InputConstants.MOUSE_BUTTON_RIGHT) {
            hit.place.on = false;
            selected = null;
            changed();
            return true;
        }
        grabbed = hit;
        rawX = Layout.x(hit, width);
        rawY = Layout.y(hit, height);
        return true;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (grabbed == null) return super.mouseDragged(event, dx, dy);
        rawX += dx;
        rawY += dy;
        int w = Layout.width(grabbed), h = Layout.height(grabbed);
        int x = (int) Math.round(Math.clamp(rawX, 0, Math.max(0, width - w)));
        int y = (int) Math.round(Math.clamp(rawY, 0, Math.max(0, height - h)));
        int[] sx = snap(x, w, true), sy = snap(y, h, false);
        guideX = sx[1];
        guideY = sy[1];
        Layout.put(grabbed, sx[0], sy[0], width, height);
        return true;
    }

    //moves the box so an edge or the middle lands on the screen edges, the middle, or another widget. returns the new position and the line it snapped to
    private int[] snap(int pos, int size, boolean horizontal) {
        int limit = horizontal ? width : height;
        List<Integer> lines = new ArrayList<>(List.of(0, limit / 2, limit));
        for (Widget other : Hud.widgets) {
            if (other == grabbed || !other.place.on) continue;
            int start = horizontal ? Layout.x(other, width) : Layout.y(other, height);
            int length = horizontal ? Layout.width(other) : Layout.height(other);
            lines.addAll(List.of(start, start + length / 2, start + length));
        }
        int best = SNAP + 1, bestPos = pos, bestLine = -1;
        for (int line : lines) {
            for (int edge : new int[] {0, size / 2, size}) {
                int gap = Math.abs(pos + edge - line);
                if (gap >= best) continue;
                best = gap;
                bestPos = line - edge;
                bestLine = line;
            }
        }
        return new int[] {Math.clamp(bestPos, 0, Math.max(0, limit - size)), bestLine};
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (grabbed != null) {
            grabbed = null;
            guideX = guideY = -1;
            Layout.save(Hud.widgets);
            return true;
        }
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double scrollX, double scrollY) {
        Widget hit = at(mx, my);
        if (hit == null) return super.mouseScrolled(mx, my, scrollX, scrollY);
        int x = Layout.x(hit, width), y = Layout.y(hit, height);
        float scale = Math.round((hit.place.scale + Math.signum((float) scrollY) * 0.1f) * 10) / 10f;
        hit.place.scale = Math.clamp(scale, Layout.MIN_SCALE, Layout.MAX_SCALE);
        Layout.put(hit, x, y, width, height);
        Layout.save(Hud.widgets);
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (selected != null && selected.place.on) {
            int step = event.hasShiftDown() ? 10 : 1;
            int dx = event.input() == InputConstants.KEY_LEFT ? -step : event.input() == InputConstants.KEY_RIGHT ? step : 0;
            int dy = event.input() == InputConstants.KEY_UP ? -step : event.input() == InputConstants.KEY_DOWN ? step : 0;
            if (dx != 0 || dy != 0) {
                Layout.put(selected, Layout.x(selected, width) + dx, Layout.y(selected, height) + dy, width, height);
                Layout.save(Hud.widgets);
                return true;
            }
        }
        return super.keyPressed(event);
    }
}
