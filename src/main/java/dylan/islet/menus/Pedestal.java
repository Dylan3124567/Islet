package dylan.islet.menus;

import dylan.islet.Islet;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.component.DataComponents;
import net.minecraft.util.Util;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

// The inputs and the result stay in the same places through every server animation frame.
final class Pedestal implements Block {
    private static final int LEFT = 19, RIGHT = 25, ACTION = 13, RESULT = 31;
    private static final int TEAL = 0xff65e2d9, VIOLET = 0xffc6a2ff, GOLD = 0xffffd589;
    private static ItemStack model;

    private int width = 332, height = 138;
    private final boolean ready, finished;
    private final String action;
    long started;

    Pedestal(Builder builder) {
        builder.out.pedestal = this;
        builder.stateUsed = true;
        for (int slot : new int[]{ LEFT, RIGHT, ACTION, RESULT }) builder.claim(slot);
        // The pedestal animates named glass panes around the inputs. They are lights, not extra cards.
        for (int slot = 0; slot < 54; slot++) {
            Cell cell = builder.cell(slot);
            if (!cell.pane() || cell.blank() || cell.real() || cell.lore().stream().anyMatch(line -> line.toLowerCase(java.util.Locale.ROOT).contains("click"))) continue;
            if (builder.claim(slot)) builder.out.hidden.add(slot);
        }
        var left = builder.cell(LEFT);
        var right = builder.cell(RIGHT);
        ready = !left.air() && !left.pane() && !right.air() && !right.pane();
        finished = !ready && builder.cell(RESULT).real();
        action = label(!ready ? "combine" : left.name().contains("Rune") ? "fuse" : "apply");
    }

    @Override public int width() { return width; }
    @Override public int height() { return height; }
    @Override public void stretch(int width) { this.width = width; }
    @Override public int shrink(int excess) {
        int used = Math.min(height - 85, excess);
        height -= used;
        return used;
    }

    void click(int slot) {
        if (slot == ACTION && ready) started = Util.getMillis();
        if (slot == RESULT || slot == LEFT || slot == RIGHT) started = 0;
    }

    private static String label(String key) { return Look.tr("islet.menus.pedestal." + key); }

    @Override public void place(Builder builder, int x, int y) {
        int cx = x + width / 2, cy = y + (height - 26) / 2;
        int offset = width / 3;
        int buttonWidth = Math.min(width - 16, 146);
        Rect button = new Rect(cx - buttonWidth / 2, y + height - 23, buttonWidth, 18);
        Place combine = new Place(cx - 8, button.y() + 1).hit(button).frame(Place.Frame.NONE);
        combine.hideItem = true;
        builder.out.places.put(ACTION, combine);
        builder.out.under.add((g, font, mx, my) -> {
            long elapsed = Util.getMillis() - started;
            boolean working = !finished && started != 0 && elapsed < 1950;
            g.fill(x, y, x + width, y + height, 0xff151428);
            g.fill(x + 2, y + 2, x + width - 2, y + height - 2, 0xff22203e);
            g.outline(x + 2, y + 2, width - 4, height - 4, 0xff524574);
            for (int side = -1; side <= 1; side += 2) {
                int edge = cx + side * (width / 2 - 8);
                int color = side < 0 ? TEAL : VIOLET;
                star(g, edge, y + 8, color);
                star(g, edge, y + height - 9, color);
                int from = cx + side * (offset - 15);
                int to = cx + side * 18;
                g.fill(Math.min(from, to), cy, Math.max(from, to), cy + 1, 0xff61527a);
                for (int i = 0; i < (working ? 5 : 1); i++) {
                    double t = working ? ((elapsed + 85 * i) % 650) / 650.0 : 0.5;
                    int px = from + (int) ((to - from) * t);
                    double lift = Math.max(0, (t - .45) / .55);
                    int py = cy - (working ? (int) ((cy - y - 21) * lift + 8 * Math.sin(lift * Math.PI)) : 0);
                    star(g, px, py, color);
                }
            }
            int size = Math.min(Math.min(height - 55, offset - 4), 72);
            g.pose().pushMatrix();
            g.pose().translate(cx - size / 2, button.y() - size - 1);
            g.pose().scale(size / 16f, size / 16f);
            if (model == null) {
                model = new ItemStack(Items.END_PORTAL_FRAME);
                model.set(DataComponents.ITEM_MODEL, Islet.id("menu/runic_pedestal"));
            }
            g.item(model, 0, 0);
            g.pose().popMatrix();
            if (working) {
                for (int i = 0; i < 8; i++) {
                    double angle = elapsed * .006 + i * Math.PI / 4;
                    star(g, cx + (int) (Math.cos(angle) * 20), y + 21 + (int) (Math.sin(angle) * 18), i % 2 == 0 ? TEAL : GOLD);
                }
            }
            boolean hover = button.has(mx, my);
            g.fill(button.x(), button.y(), button.x() + button.w(), button.y() + button.h(),
                hover ? 0xff60528b : ready ? 0xff493570 : 0xff322c50);
            g.outline(button.x(), button.y(), button.w(), button.h(), working ? TEAL : ready ? GOLD : 0xff83729f);
            centered(g, font, working ? label("working") : action, cx, button.y() + 5, button.w() - 6, 0xfff7f2ff);
        });
        socket(builder, LEFT, cx - offset, cy, TEAL, label("target"));
        socket(builder, RIGHT, cx + offset, cy, VIOLET, label("rune"));
        socket(builder, RESULT, cx, y + 21, GOLD, "");
    }

    private void socket(Builder builder, int slot, int cx, int cy, int color, String label) {
        Cell cell = builder.cell(slot);
        Place place = new Place(cx - 8, cy - 8).hit(new Rect(cx - 13, cy - 13, 26, 26)).frame(Place.Frame.NONE);
        place.real = !cell.pane() && (slot != RESULT || finished);
        place.hideItem = cell.pane() || slot == RESULT && !cell.real() && (cell.item().endsWith(":barrier") || cell.item().endsWith(":bedrock"));
        builder.out.places.put(slot, place);
        String name = Look.server(cell.name());
        builder.out.under.add((g, font, mx, my) -> {
            g.fill(cx - 13, cy - 13, cx + 13, cy + 13, 0xff100f23);
            g.outline(cx - 13, cy - 13, 26, 26, color);
            g.outline(cx - 11, cy - 11, 22, 22, 0xff504364);
            if (slot == RESULT) return;
            int max = width / 3 - 8;
            centered(g, font, label, cx, cy - 25, max, color);
            if (height >= 102 && !place.hideItem) centered(g, font, name, cx, cy + 18, max, 0xfff7f2ff);
        });
    }

    private static void star(GuiGraphicsExtractor g, int x, int y, int color) {
        g.fill(x - 2, y, x + 3, y + 1, color);
        g.fill(x, y - 2, x + 1, y + 3, color);
        g.fill(x, y, x + 1, y + 1, 0xffffffff);
    }

    private static void centered(GuiGraphicsExtractor g, Font font, String label, int x, int y, int limit, int color) {
        String line = Look.fit(font, label, limit);
        g.text(font, line, x - font.width(line) / 2, y, color, false);
    }
}
