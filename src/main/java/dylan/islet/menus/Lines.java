package dylan.islet.menus;

import com.google.gson.JsonObject;
import dylan.islet.ui.Ui;
import java.util.ArrayList;
import java.util.List;

//the lore of one slot written out in a box, like the latest bank transactions. the box is still the slot, so hovering shows its tooltip
public class Lines implements Block {
    private static final int ROW = 10;
    private static final int HEADER = 12;

    private final Cell cell;
    private final String title;
    private final List<String> lines = new ArrayList<>();
    private int width = 80;

    private Lines(Cell cell, JsonObject spec) {
        this.cell = cell;
        title = Look.tr(spec.get("title").getAsString());
        int skip = spec.has("skip") ? spec.get("skip").getAsInt() : 0;
        int max = spec.has("max") ? spec.get("max").getAsInt() : 6;
        for (String line : cell.lore()) {
            if (skip > 0) {
                if (line.isBlank()) skip--;
                continue;
            }
            if (!line.isBlank() && lines.size() < max) lines.add(Look.server(line.trim()));
        }
    }

    //null when the slot is gone or has nothing to show
    public static Lines of(Builder builder, JsonObject spec) {
        List<Cell> found = builder.take(spec);
        if (found.isEmpty()) return null;
        Lines block = new Lines(found.get(0), spec);
        if (block.lines.isEmpty()) block.lines.add(Look.server(block.cell.name()));
        return block;
    }

    @Override
    public boolean flexible() {
        return true;
    }

    @Override
    public int width() {
        return width;
    }

    @Override
    public int height() {
        return HEADER + 6 + lines.size() * ROW;
    }

    @Override
    public void compact() {
        while (lines.size() > 3) lines.removeLast();
    }

    @Override
    public void stretch(int width) {
        this.width = width;
    }

    @Override
    public void place(Builder builder, int x, int y) {
        Rect box = new Rect(x, y + HEADER, width, height() - HEADER);
        Place place = new Place(x, y + HEADER).frame(Place.Frame.NONE).hit(box);
        place.hideItem = true;
        builder.out.places.put(cell.slot(), place);
        builder.out.under.add((g, font, mx, my) -> {
            Look.heading(g, font, title, x, y, width);
            Ui.inset(g, box.x(), box.y(), box.w(), box.h());
            g.fill(box.x() + 1, box.y() + 1, box.x() + box.w() - 1, box.y() + box.h() - 1, 0x77505050);
            for (int i = 0; i < lines.size(); i++) {
                String line = lines.get(i);
                int split = line.indexOf(' ');
                String first = split < 0 ? line : line.substring(0, split);
                int color = first.startsWith("+") ? 0xFF6CFF6C : first.startsWith("-") ? 0xFFFF7070 : 0xFFFFFFFF;
                int at = box.y() + 4 + i * ROW;
                g.text(font, Look.fit(font, first, width - 10), box.x() + 5, at, color, true);
                if (split >= 0) g.text(font, Look.fit(font, line.substring(split + 1), width - 14 - font.width(first)), box.x() + 5 + font.width(first) + 4, at, 0xFFECECEC, true);
            }
        });
    }
}
