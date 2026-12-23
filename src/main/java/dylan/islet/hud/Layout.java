package dylan.islet.hud;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import dylan.islet.Islet;
import dylan.islet.Settings;
import java.nio.file.Path;
import java.util.List;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.util.Mth;

//where every widget is, saved in its own file so it never mixes with the settings
public class Layout {
    public static final float MIN_SCALE = 0.5f, MAX_SCALE = 3;

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path PATH = FabricLoader.getInstance().getConfigDir().resolve("islet_hud.json");
    private static JsonObject saved = new JsonObject();
    public static int version; //goes up when something is turned on or off

    public static void load(List<Widget> widgets) {
        saved = Settings.read(PATH);
        for (Widget widget : widgets) {
            if (!saved.has(widget.id)) continue;
            try {
                widget.place = GSON.fromJson(saved.get(widget.id), Place.class);
                if (widget.place.anchor == null || !Float.isFinite(widget.place.scale)) throw new IllegalArgumentException("invalid anchor or scale");
                widget.place.scale = Mth.clamp(widget.place.scale, MIN_SCALE, MAX_SCALE);
            } catch (RuntimeException e) {
                Islet.LOG.warn("couldnt read the place of " + widget.id + ", using the default", e);
                widget.place = widget.home.copy();
            }
        }
    }

    public static void save(List<Widget> widgets) {
        for (Widget widget : widgets) saved.add(widget.id, GSON.toJsonTree(widget.place));
        Settings.write(PATH, GSON.toJson(saved));
    }

    public static int width(Widget widget) {
        return Math.max(1, Math.round(widget.width() * widget.place.scale));
    }

    public static int height(Widget widget) {
        return Math.max(1, Math.round(widget.height() * widget.place.scale));
    }

    private static boolean besideHotbar(Widget widget) {
        return widget instanceof Defense && widget.place.anchor == Anchor.BOTTOM
            && widget.place.dx == widget.home.dx && widget.place.dy == widget.home.dy;
    }

    public static int x(Widget widget, int screenWidth) {
        Place place = widget.place;
        int x = Math.round(place.anchor.x * (screenWidth - width(widget))) + place.dx;
        if (besideHotbar(widget)) x = screenWidth / 2 + 96;
        return Mth.clamp(x, 0, Math.max(0, screenWidth - width(widget)));
    }

    public static int y(Widget widget, int screenHeight) {
        Place place = widget.place;
        int y = Math.round(place.anchor.y * (screenHeight - height(widget))) + place.dy + (place.anchor.y == 0 ? widget.lift() : 0);
        if (besideHotbar(widget) && net.minecraft.client.Minecraft.getInstance().getWindow().getGuiScaledWidth() / 2 < 96 + width(widget))
            y = screenHeight - 48 - height(widget);
        return Mth.clamp(y, 0, Math.max(0, screenHeight - height(widget)));
    }

    //pins the widget to the nearest anchor and keeps it where it is now
    public static void put(Widget widget, int x, int y, int screenWidth, int screenHeight) {
        int freeX = Math.max(0, screenWidth - width(widget)), freeY = Math.max(0, screenHeight - height(widget));
        x = Math.clamp(x, 0, freeX);
        y = Math.clamp(y, 0, freeY);
        Anchor anchor = Anchor.nearest((x + width(widget) / 2f) / screenWidth, (y + height(widget) / 2f) / screenHeight);
        widget.place.anchor = anchor;
        widget.place.dx = x - Math.round(anchor.x * freeX);
        widget.place.dy = y - Math.round(anchor.y * freeY) - (anchor.y == 0 ? widget.lift() : 0);
    }
}
