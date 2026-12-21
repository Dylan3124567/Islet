package dylan.islet.menus;

import com.google.gson.JsonObject;
import dylan.islet.ui.Ui;
import java.util.List;
import java.util.regex.Pattern;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

//slots kept in the same grid they had in the chest, just without the empty rows and columns around them
public class Grid implements Block {
    private static final int PITCH = 18;
    private static final int LABEL_W = 50;
    private static final int LABEL_H = 40;
    private static final Identifier CHECK = Identifier.withDefaultNamespace("icon/checkmark");

    private final List<Cell> cells;
    private final List<Rule> rules;
    private final int gapX;
    private final int gapY;
    private final int minCol;
    private final int minRow;
    private final int cols;
    private final int rows;
    private final boolean panels;
    private final boolean real;
    private final boolean labels;
    private int cw;
    private int ch;
    private boolean compact;
    private final String title;
    private final Pattern active;
    private final Pattern mark;
    private final int markColor;

    public Grid(JsonObject spec, List<Cell> cells) {
        this.cells = cells;
        rules = Rule.read(spec);
        gapX = spec.has("gap") ? spec.getAsJsonArray("gap").get(0).getAsInt() : 0;
        gapY = spec.has("gap") ? spec.getAsJsonArray("gap").get(1).getAsInt() : 0;
        panels = spec.has("columnPanels");
        real = spec.has("real");
        labels = spec.has("labels");
        cw = labels ? LABEL_W : PITCH;
        ch = labels ? LABEL_H : PITCH;
        title = spec.has("title") ? Look.tr(spec.get("title").getAsString()) : "";
        active = pattern(spec, "active");
        mark = pattern(spec, "mark");
        markColor = spec.has("markColor") ? Integer.parseUnsignedInt(spec.get("markColor").getAsString(), 16) | 0xFF000000 : 0xFF55FF55;

        int lowCol = 9, lowRow = 99, highCol = 0, highRow = 0;
        for (Cell cell : cells) {
            lowCol = Math.min(lowCol, cell.col());
            highCol = Math.max(highCol, cell.col());
            lowRow = Math.min(lowRow, cell.row());
            highRow = Math.max(highRow, cell.row());
        }
        minCol = lowCol;
        minRow = lowRow;
        cols = highCol - lowCol + 1;
        rows = highRow - lowRow + 1;
    }

    private static Pattern pattern(JsonObject spec, String key) {
        return spec.has(key) ? Pattern.compile(spec.get(key).getAsString()) : null;
    }

    @Override
    public void stretch(int width) {
        if (labels) cw = Math.min(cw, width / cols);
    }

    @Override
    public void compact() {
        compact = true;
        if (labels) ch = 35;
    }

    @Override
    public int width() {
        return cols * (cw + gapX) - gapX;
    }

    @Override
    public int height() {
        return header() + rows * (ch + gapY) - gapY;
    }

    private int header() {
        return compact || title.isEmpty() ? 0 : 12;
    }

    @Override
    public void place(Builder builder, int x0, int top) {
        int x = x0;
        int y = top + header();
        if (header() > 0) builder.out.under.add((g, font, mx, my) -> Look.heading(g, font, title, x0, top, width()));
        if (panels) {
            for (int col = 0; col < cols; col++) {
                int px = x + col * (cw + gapX);
                builder.out.under.add((g, font, mx, my) -> Ui.inset(g, px - 1, y - 2, cw + 2, height() - header() + 4));
            }
        }
        for (Cell cell : cells) {
            int fx = x + (cell.col() - minCol) * (cw + gapX);
            int fy = y + (cell.row() - minRow) * (ch + gapY);
            Place place = labels ? new Place(fx + (cw - 16) / 2, fy + 2).hit(new Rect(fx, fy, cw, ch)) : new Place(fx + 1, fy + 1);
            Rule.apply(rules, cell, place);
            place.real = real;
            place.search(cell);
            builder.out.places.put(cell.slot(), place);
            decorate(builder, cell, fx, fy);
            if (labels && !cell.air()) builder.out.under.add(label(cell, fx, fy));
        }
    }

    //the name under the icon, cut to fit, the tooltip has the rest
    private Piece label(Cell cell, int fx, int fy) {
        String name = Look.server(cell.name());
        return (g, font, mx, my) -> {
            List<String> lines = Look.two(font, name, cw - 2);
            for (int i = 0; i < lines.size(); i++) g.text(font, lines.get(i), fx + (cw - font.width(lines.get(i))) / 2, fy + (compact ? 18 : 21) + i * 9, Ui.TEXT, false);
        };
    }

    private void decorate(Builder builder, Cell cell, int fx, int fy) {
        if (mark != null && mark.matcher(cell.name()).find()) {
            builder.out.under.add((g, font, mx, my) -> g.outline(fx - 1, fy - 1, cw + 2, ch + 2, markColor));
        }
        if (active != null && cell.lore().stream().anyMatch(line -> active.matcher(line).find())) {
            builder.out.over.add((g, font, mx, my) -> g.blitSprite(RenderPipelines.GUI_TEXTURED, CHECK, fx + 9, fy + 10, 9, 8));
        }
    }
}
