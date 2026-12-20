package dylan.islet.hud;

import dylan.islet.textures.Icon;
import java.util.List;
import java.util.function.Function;
import net.minecraft.client.gui.GuiGraphicsExtractor;

//a panel of aligned rows: names on the left, bars in the middle, numbers on the right
public class Rows extends Widget {
    private static final int BAR = 34, GAP = 6, ICON = 9;
    private final Function<Stats, List<Row>> build;
    private List<Row> rows = List.of();
    private int labelWidth, valueWidth, builtFor = -1;
    private boolean builtSample, bars;

    public Rows(String id, Anchor anchor, int dx, int dy, Function<Stats, List<Row>> build) {
        super(id, anchor, dx, dy);
        this.build = build;
    }

    private List<Row> rows() {
        if (builtFor == Hud.version && builtSample == Hud.editing) return rows;
        builtFor = Hud.version;
        builtSample = Hud.editing;
        rows = build.apply(Hud.view());
        labelWidth = valueWidth = 0;
        bars = false;
        for (Row row : rows) {
            int icon = row.header() && !row.icon().isEmpty() ? ICON + 2 : 0;
            labelWidth = Math.max(labelWidth, Draw.font().width(row.label()) + icon);
            valueWidth = Math.max(valueWidth, Draw.font().width(row.value()));
            bars |= row.fraction() >= 0;
        }
        return rows;
    }

    @Override
    public boolean shows() {
        return !rows().isEmpty();
    }

    @Override
    public int width() {
        return rows().isEmpty() ? 0 : Draw.PAD * 2 + inner();
    }

    private int inner() {
        return Math.max(labelWidth + (bars ? GAP + BAR : 0) + (valueWidth > 0 ? GAP + valueWidth : 0), 40);
    }

    @Override
    public int height() {
        return rows().isEmpty() ? 0 : rows().size() * Draw.LINE - 1 + Draw.PAD * 2;
    }

    @Override
    public void draw(GuiGraphicsExtractor g, float tick) {
        Draw.panel(g, width(), height());
        int y = Draw.PAD, right = Draw.PAD + inner();
        for (Row row : rows()) {
            if (row.header()) {
                int x = Draw.PAD;
                if (!row.icon().isEmpty()) {
                    Icon.draw(g, row.icon(), x, y, ICON);
                    x += ICON + 2;
                }
                g.text(Draw.font(), row.label(), x, y, row.color(), true);
            } else {
                g.text(Draw.font(), row.label(), Draw.PAD, y, 0xFFAAAAAA, true);
                if (row.fraction() >= 0) Draw.bar(g, right - valueWidth - (valueWidth > 0 ? GAP : 0) - BAR, y + 2, BAR, 5, row.fraction(), 0, row.color(), 0);
                if (valueWidth > 0) g.text(Draw.font(), row.value(), right - Draw.font().width(row.value()), y, 0xFFFFFFFF, true);
            }
            y += Draw.LINE;
        }
    }
}
