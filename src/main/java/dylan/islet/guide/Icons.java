package dylan.islet.guide;

import dylan.islet.items.Items;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.ItemStack;

//item stacks to draw, kept so the guide doesnt build one per frame. render thread only
public class Icons {
    private static final Map<String, ItemStack> CACHE = new HashMap<>();

    public static ItemStack of(String id) {
        ItemStack stack = CACHE.get(id);
        if (stack != null) return stack;
        stack = Items.stack(id);
        if (Items.loaded()) CACHE.put(id, stack);
        return stack;
    }

    //drawn smaller than 16 by scaling, so it fits inside a line of text
    public static void draw(GuiGraphicsExtractor g, String id, int x, int y, int size) {
        ItemStack stack = of(id);
        if (size == 16) {
            g.item(stack, x, y);
            return;
        }
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(size / 16f, size / 16f);
        g.item(stack, 0, 0);
        g.pose().popMatrix();
    }
}
