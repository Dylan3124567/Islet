package dylan.islet.guide;

import com.google.gson.JsonObject;

//where things are, in words
public class Place {
    public static String area(Library lib, String island) {
        JsonObject names = lib.constant("islands").has("area_names") ? lib.constant("islands").getAsJsonObject("area_names") : new JsonObject();
        return names.has(island) ? names.get(island).getAsString() : island.replace('_', ' ');
    }

    //Hub (12, 70, -4), or just the area when the repo has no coordinates
    public static String of(Library lib, Info info) {
        String area = area(lib, info.island.isEmpty() ? info.panorama : info.island);
        if (area.isEmpty()) return "";
        return info.placed() ? L.t("place", area, info.x, info.y, info.z) : area;
    }
}
