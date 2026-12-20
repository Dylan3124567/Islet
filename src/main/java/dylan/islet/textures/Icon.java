package dylan.islet.textures;

import com.google.gson.JsonObject;
import dylan.islet.Islet;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

//the small pictures for menus, tabs and popups. some are real skyblock items, hypixels pack has those
public class Icon {
    private static Map<String, Identifier> items = Map.of();
    private static final Map<String, ItemStack> STACKS = new HashMap<>();

    static void load(ResourceManager manager, JsonObject json) {
        Map<String, Identifier> found = new HashMap<>();
        for (var entry : json.entrySet()) {
            Identifier model = Identifier.parse(entry.getValue().getAsString());
            //without the pack our own picture stays
            if (manager.getResource(model.withPath(path -> "items/" + path + ".json")).isPresent()) found.put(entry.getKey(), model);
        }
        items = found;
        STACKS.clear();
    }

    static Identifier model(Identifier button) {
        return items.getOrDefault(button.getPath().replace("menu/", ""), button);
    }

    public static void draw(GuiGraphicsExtractor g, String name, int x, int y, int size) {
        Identifier model = items.get(name);
        if (model == null) {
            g.blitSprite(RenderPipelines.GUI_TEXTURED, Islet.id("icon/" + name), x, y, size, size);
            return;
        }
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(size / 16f, size / 16f);
        g.item(STACKS.computeIfAbsent(name, key -> stack(model)), 0, 0);
        g.pose().popMatrix();
    }

    private static ItemStack stack(Identifier model) {
        ItemStack stack = new ItemStack(Items.PAPER);
        stack.set(DataComponents.ITEM_MODEL, model);
        return stack;
    }
}
