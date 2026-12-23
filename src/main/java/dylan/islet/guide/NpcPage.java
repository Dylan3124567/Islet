package dylan.islet.guide;

import com.google.gson.JsonObject;
import dylan.islet.items.Recipe;
import dylan.islet.items.Recipe.Kind;
import dylan.islet.quests.Catalog;
import dylan.islet.quests.Current;
import dylan.islet.quests.Npc;
import dylan.islet.quests.Quests;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.Font;

//the npc part of an item page
public class NpcPage {
    static Npc target(Info info) {
        String name = info.name.replace(" (NPC)", "");
        Npc npc = Catalog.npc(name, info.island);
        if (npc != null && npc.island().equals(info.island)) return npc;
        return info.placed() ? new Npc(name, info.island, info.x, info.y, info.z) : null;
    }

    static void fill(Font font, Book book, Info info, int width, List<Box> boxes) {
        Library lib = book.lib();
        boxes.add(new NpcCard(font, book, info.id, book.doc().npcs.get(info.id), width));
        Npc npc = target(info);
        if (npc != null && Quests.settings.enabled) {
            Canvas action = new Canvas();
            var label = new Flow(font, "→ " + L.t(npc.equals(Current.located()) ? "npc.stop" : "npc.locate"), width, Look.LINK);
            action.put(0, 2, label);
            action.height = label.height + 4;
            action.hot(0, 0, width, action.height, "locate:" + info.id, "");
            boxes.add(action);
        }
        List<List<String>> rows = new ArrayList<>();
        for (Recipe recipe : info.own) {
            if (recipe.kind() != Kind.SHOP) continue;
            rows.add(List.of(Ways.token(lib, recipe.out().get(0)), cost(lib, recipe)));
        }
        if (!rows.isEmpty()) {
            boxes.add(new Heading(font, L.p("npc.sells", rows.size()), width, false));
            boxes.add(new Table(font, List.of(L.t("way.item"), L.t("way.cost")), rows, width));
        }
        JsonObject phone = lib.constant("abiphone");
        for (String name : phone.keySet()) {
            JsonObject contact = phone.getAsJsonObject(name);
            if (contact.has("id") && contact.get("id").getAsString().equals(info.id)) boxes.add(new Flow(font, L.t("npc.abiphone"), width, Look.INFO));
        }
        List<String> lore = info.lore.stream().filter(line -> !line.isBlank()).toList();
        if (!lore.isEmpty()) {
            boxes.add(new Heading(font, L.p("npc.lore"), width, false));
            boxes.add(new Flow(font, String.join(" ", lore), width, Look.DIM));
        }
    }

    private static String cost(Library lib, Recipe recipe) {
        List<String> parts = new ArrayList<>();
        for (String token : recipe.in()) parts.add(Ways.token(lib, token));
        return String.join(", ", parts);
    }
}
