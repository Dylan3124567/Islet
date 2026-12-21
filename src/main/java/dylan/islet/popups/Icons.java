package dylan.islet.popups;

import dylan.islet.items.Items;
import dylan.islet.textures.Icon;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

//a popup icon is a sprite, a vanilla item or the name of a skyblock item
public class Icons {
    private static final Map<String, ItemStack> BY_NAME = new HashMap<>();

    public static void draw(GuiGraphicsExtractor g, String icon, int x, int y) {
        if (icon.startsWith("islet:icon/") && Identifier.tryParse(icon) != null) {
            Icon.draw(g, icon.substring(11), x, y, 16);
            return;
        }
        ItemStack stack = stack(icon);
        if (!stack.isEmpty()) g.item(stack, x, y);
    }

    private static ItemStack stack(String icon) {
        if (icon.startsWith("minecraft:") && Identifier.tryParse(icon) != null) return BY_NAME.computeIfAbsent(icon, id -> new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(id))));
        ItemStack found = Items.icon(icon);
        return found.isEmpty() ? stack("minecraft:chest") : Items.shown(found);
    }
}
