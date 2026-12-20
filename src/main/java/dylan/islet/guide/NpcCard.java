package dylan.islet.guide;

import com.google.gson.JsonObject;
import dylan.islet.items.Recipe.Kind;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;

//an npc with where they are, and whether you must talk to them, should, or can skip them
public class NpcCard extends Box {
    private static final int PAD = 8;

    private final List<Flow> flows = new ArrayList<>();
    private final List<Integer> ys = new ArrayList<>();
    private final String id;
    private final Component pill;
    private final int color, width;
    private final int pillWidth;

    //entry is the written mark, null when nobody wrote one and it is worked out from the shop
    public NpcCard(Font font, Book book, String id, JsonObject entry, int width) {
        this.id = id;
        this.width = width;
        Library lib = book.lib();
        Info info = lib.items.get(id);
        String mark = entry == null ? (shopSize(info) > 0 ? "worth" : "flavor") : entry.get("mark").getAsString();
        color = switch (mark) {
            case "required" -> Look.WARN;
            case "worth" -> Look.GOOD;
            default -> Look.DIM;
        };
        pill = L.c("mark." + mark);
        pillWidth = font.width(pill) + 10;
        int inner = width - 2 * PAD;
        int y = PAD;
        y = add(font, "**" + info.name.replace(" (NPC)", "") + "**", inner - pillWidth - 28, Look.BOLD, 30, y);
        y = add(font, Place.of(lib, info), inner - 28, Look.DIM, 30, y) + 2;
        String why = entry == null ? auto(info) : entry.get("why").getAsString();
        y = add(font, why, inner, Look.TEXT, PAD, y) + 2;
        if (entry != null) {
            y = labelled(font, "wants", entry, inner, y);
            y = labelled(font, "reward", entry, inner, y);
            y = labelled(font, "tip", entry, inner, y);
        }
        height = y + PAD - 2;
        hots.add(new Hot(0, 0, width, 30, "item:" + id, id));
    }

    private int labelled(Font font, String key, JsonObject entry, int inner, int y) {
        if (!entry.has(key)) return y;
        return add(font, "**" + L.t("npc." + key) + "** " + entry.get(key).getAsString(), inner, Look.TEXT, PAD, y);
    }

    private int add(Font font, String text, int width, int color, int x, int y) {
        Flow flow = new Flow(font, text, width, color);
        flows.add(flow);
        ys.add(y);
        xs.add(x);
        for (Hot hot : flow.hots) hots.add(new Hot(x + hot.x(), y + hot.y(), hot.w(), hot.h(), hot.go(), hot.tip()));
        return y + flow.height;
    }

    private final List<Integer> xs = new ArrayList<>();

    private static int shopSize(Info info) {
        return (int) info.own.stream().filter(recipe -> recipe.kind() == Kind.SHOP).count();
    }

    //what the data shows when nobody wrote a reason
    static String auto(Info info) {
        int shop = shopSize(info);
        return shop > 0 ? L.t("npc.autoShop", shop) : L.t("npc.autoNone");
    }

    @Override
    public void draw(Paint p, int x, int y) {
        boolean hover = p.over(x, y, width, 30);
        p.g.fill(x, y, x + width, y + height, hover ? Look.RAISED_HOVER : Look.RAISED);
        p.g.fill(x, y, x + 3, y + height, color);
        p.g.fill(x + 8, y + 6, x + 26, y + 24, Look.SLOT);
        Icons.draw(p.g, id, x + 9, y + 7, 16);
        p.g.fill(x + width - pillWidth - PAD, y + 7, x + width - PAD, y + 19, color & 0x33FFFFFF | 0x33000000);
        p.g.outline(x + width - pillWidth - PAD, y + 7, pillWidth, 12, color);
        p.g.text(p.font, pill, x + width - pillWidth - PAD + 5, y + 9, color, false);
        for (int i = 0; i < flows.size(); i++) flows.get(i).draw(p, x + xs.get(i), y + ys.get(i));
    }
}
