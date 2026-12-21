package dylan.islet.menus;

import com.google.gson.JsonObject;
import dylan.islet.ui.Ui;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

//one big number read from another slots lore, like the balance in the bank
public class Stat implements Block {
    private final String label;
    private final String number;
    private final boolean coins;
    private int width = 80;

    private Stat(String label, String number, boolean coins) {
        this.label = label;
        this.number = number;
        this.coins = coins;
    }

    //null when the slot or the line isnt there
    public static Stat of(Builder builder, JsonObject spec) {
        Cell from = builder.find(Pattern.compile(spec.get("from").getAsString()));
        if (from == null) return null;
        Pattern line = Pattern.compile(spec.get("line").getAsString());
        for (String text : from.lore()) {
            Matcher match = line.matcher(text.trim());
            if (match.find()) return new Stat(Look.tr(spec.get("label").getAsString()), match.group(1), spec.has("coins"));
        }
        return null;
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
        return 32;
    }

    @Override
    public void stretch(int width) {
        this.width = width;
    }

    @Override
    public void place(Builder builder, int x, int y) {
        builder.out.under.add((g, font, mx, my) -> {
            Ui.inset(g, x, y, width, 32);
            g.text(font, Look.fit(font, label, width - 12), x + 6, y + 4, 0xFFE8E8E8, true);
            String shown = Look.server(number);
            int pixels = Math.max(1, font.width(shown));
            float scale = Math.min(2f, (width - (coins ? 33f : 14f)) / pixels);
            int left = x + width - 8 - Math.round(pixels * scale);
            g.pose().pushMatrix();
            g.pose().translate(left, y + 21 - Math.round(4 * scale));
            g.pose().scale(scale, scale);
            g.text(font, shown, 0, 0, coins ? 0xFFFFD34A : 0xFFFFFFFF, true);
            g.pose().popMatrix();
            if (coins) Look.purse(g, left - 19, y + 13);
        });
    }
}
