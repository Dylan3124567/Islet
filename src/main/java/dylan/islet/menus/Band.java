package dylan.islet.menus;

import com.google.gson.JsonObject;
import dylan.islet.popups.Icons;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

//the top of a menu: its icon, its name and one useful value in the color of the place. it replaces the title row
public class Band implements Block {
    private static final int HEIGHT = 24;

    private final String title;
    private final String icon;
    private final int color;
    private final String value;
    private final boolean coins;
    private final Cell cell;
    private final Layout out;
    private int width = 100;
    public Rect rect;

    public Band(Builder builder, JsonObject spec, String menuTitle, Cell cell) {
        String named = spec.has("title") ? spec.get("title").getAsString() : "$title";
        title = named.equals("$title") ? Look.server(menuTitle) : Look.tr(named);
        icon = spec.get("icon").getAsString();
        color = Look.mute(Look.dye(spec.get("color").getAsString()));
        this.cell = cell;
        out = builder.out;
        coins = spec.has("purse");
        value = coins ? purse() : cell == null ? "" : fromCell(builder, spec, cell);
    }

    private static String purse() {
        double purse = Money.purse();
        return purse < 0 ? "" : String.format("%,.0f", purse);
    }

    private static String fromCell(Builder builder, JsonObject spec, Cell cell) {
        if (spec.has("percent")) {
            Progress progress = Progress.of(cell.lore());
            return progress == null ? "" : progress.text();
        }
        if (!spec.has("line")) return "";
        Pattern line = Pattern.compile(spec.get("line").getAsString());
        for (String text : cell.lore()) {
            Matcher match = line.matcher(text.trim());
            if (match.find()) return match.groupCount() > 0 ? match.group(1) : match.group();
        }
        return "";
    }

    //how much room the value takes on the right, 0 when there is none
    public int valueWidth() {
        return value.isEmpty() ? 0 : Look.width(Look.server(value)) + (coins ? 18 : 0) + 8;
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
        return HEIGHT;
    }

    @Override
    public void stretch(int width) {
        this.width = width;
    }

    @Override
    public void place(Builder builder, int x, int y) {
        rect = new Rect(x, y, width, HEIGHT);
        if (cell != null) {
            Place place = new Place(x, y).frame(Place.Frame.NONE).hit(rect);
            place.hideItem = true;
            builder.out.places.put(cell.slot(), place);
        }
        String shown = Look.server(value);
        builder.out.texts.add(new Rect(x + 26, y + 8, Math.min(Look.width(title), width - 26 - valueWidth()), 8));
        if (!value.isEmpty()) builder.out.texts.add(new Rect(x + width - valueWidth() + 4, y + 8, valueWidth() - 8, 8));
        builder.out.under.add((g, font, mx, my) -> {
            boolean hover = cell != null && rect.has(mx, my);
            g.fill(x, y, x + width, y + HEIGHT, color);
            g.fill(x, y, x + width, y + 1, 0x55FFFFFF);
            g.fill(x, y + HEIGHT - 2, x + width, y + HEIGHT, 0x55000000);
            if (hover) g.fill(x, y, x + width, y + HEIGHT, 0x22FFFFFF);
            Icons.draw(g, icon, x + 5, y + 4);
            int room = (out.search != null ? out.search.x() - 6 : x + width - valueWidth()) - (x + 26);
            g.text(font, Look.fit(font, title, room), x + 26, y + 8, 0xFFFFFFFF, true);
            if (value.isEmpty()) return;
            int right = x + width - 7;
            g.text(font, shown, right - font.width(shown), y + 8, coins ? 0xFFFFE070 : 0xFFFFFFFF, true);
            if (coins) Look.purse(g, right - font.width(shown) - 18, y + 4);
        });
    }
}
