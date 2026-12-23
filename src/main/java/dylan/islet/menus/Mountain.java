package dylan.islet.menus;

import java.util.List;

//The five rows are a moving window on the tree. Keep every perk in its server column.
final class Mountain implements Block {
    private final List<Cell> cells;
    private int width = 540;
    private int row = 50;
    private List<String> tip = List.of();

    Mountain(List<Cell> cells) { this.cells = cells; }

    @Override public int width() { return width; }
    @Override public int height() { return row * 5 + 6 + tip.size() * 10; }
    @Override public void stretch(int width) {
        this.width = width;
        tip = Look.wrap(Look.tr("islet.menus.hotm.xp"), width - 8);
    }

    @Override public int shrink(int excess) {
        int old = row;
        row = Math.max(23, row - (excess + 4) / 5);
        return (old - row) * 5;
    }

    @Override public void compact() { row = 20; }

    private int color(Cell cell) {
        return switch (cell.item()) {
            case "minecraft:emerald", "minecraft:emerald_block" -> 0xff75e2a2;
            case "minecraft:diamond", "minecraft:diamond_block" -> 0xff66dce4;
            case "minecraft:redstone_block" -> 0xfff49082;
            case "minecraft:coal", "minecraft:coal_block" -> 0xff8497a7;
            default -> cell.pane() ? Look.dye(cell.color()) : 0xffdab76b;
        };
    }

    @Override public void place(Builder builder, int x, int y) {
        boolean sides = cells.stream().anyMatch(cell -> cell.col() == 0 || cell.col() == 8);
        int pitch = width / (sides ? 9 : 7);
        int left = x + (width - pitch * 9) / 2;
        boolean labels = row >= 38 && pitch >= 42;
        int w = labels ? pitch - 6 : Math.min(20, pitch);
        int h = labels ? row - 6 : 20;
        int bottom = y + 5 * row;
        builder.out.under.add((g, font, mx, my) -> {
            g.fill(x, y, x + width, bottom, 0xff182633);
            for (int i = 1; i < 5; i += 2)
                g.fill(x, y + i * row, x + width, y + (i + 1) * row, 0xff1e303d);
            for (int i = 0; i < tip.size(); i++)
                Look.text(g, font, tip.get(i), x + 4, bottom + 6 + 10 * i, width - 8);
        });

        //The outer columns hold tier indicators and navigation. Only join neighbouring perks.
        boolean[] perks = new boolean[45];
        for (Cell cell : cells) perks[cell.slot()] = cell.col() > 0 && cell.col() < 8 && !cell.pane();
        for (Cell cell : cells) {
            int cx = left + cell.col() * pitch + pitch / 2;
            int cy = y + cell.row() * row + row / 2;
            int i = cell.slot();
            if (perks[i]) {
                boolean above = cell.row() > 0 && perks[i - 9];
                boolean beside = perks[i - 1];
                boolean isolated = !above && !beside && !perks[i + 1] && !(cell.row() < 4 && perks[i + 9]);
                int inward = cell.col() < 4 ? 1 : -1;
                builder.out.under.add((g, font, mx, my) -> {
                    if (above) g.fill(cx - 1, cy - row, cx + 1, cy, 0xff739eaa);
                    if (beside) g.fill(cx - pitch, cy - 1, cx, cy + 1, 0xff739eaa);
                    //A broken line distinguishes a gap in a sparse page from actual adjacency.
                    if (isolated && perks[i + inward * 2]) {
                        int start = inward > 0 ? cx : cx - 2 * pitch;
                        for (int at = start; at < start + pitch * 2; at += 5) g.fill(at, cy - 1, at + 3, cy + 1, 0xff53798d);
                    }
                });
            }
        }
        for (Cell cell : cells) {
            int cx = left + cell.col() * pitch + pitch / 2;
            int cy = y + cell.row() * row + row / 2;
            Rect r = new Rect(cx - w / 2, cy - h / 2, w, h);
            Place place = new Place(cx - 8, labels ? r.y() + 3 : cy - 8).frame(Place.Frame.NONE).hit(r);
            place.search(cell);
            builder.out.places.put(cell.slot(), place);
            int color = color(cell);
            String text = Look.server(cell.name());
            builder.out.under.add((g, font, mx, my) -> {
                g.fill(r.x(), r.y(), r.x() + w, r.y() + h, r.has(mx, my) ? 0xff466673 : 0xff2d414f);
                g.outline(r.x(), r.y(), w, h, color);
                if (!labels) return;
                List<String> lines = h >= 41 ? Look.two(font, text, w - 4) : List.of(Look.fit(font, text, w - 4));
                int top = r.y() + 20 + (h - 20 - lines.size() * 9) / 2;
                for (String line : lines) {
                    g.text(font, line, cx - font.width(line) / 2, top, 0xfff4f9fc, false);
                    top += 9;
                }
            });
        }
    }
}
