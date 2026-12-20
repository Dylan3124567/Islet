package dylan.islet.popups;

import dylan.islet.items.Entry;
import dylan.islet.items.Items;
import dylan.islet.textures.Icon;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

//a popup icon is a sprite, a vanilla item or the name of a skyblock item
public class Icons {
    private static final Map<String, ItemStack> BY_NAME = new HashMap<>();
    private static Collection<Entry> builtFrom;

    public static void draw(GuiGraphicsExtractor g, String icon, int x, int y) {
        if (icon.startsWith("islet:icon/")) {
            Icon.draw(g, icon.substring(11), x, y, 16);
            return;
        }
        ItemStack stack = stack(icon);
        if (!stack.isEmpty()) g.item(stack, x, y);
    }

    private static ItemStack stack(String icon) {
        if (icon.startsWith("minecraft:")) return BY_NAME.computeIfAbsent(icon, id -> new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(id))));
        if (builtFrom != Items.entries()) {
            builtFrom = Items.entries();
            for (Entry entry : builtFrom) BY_NAME.putIfAbsent(entry.name().toLowerCase(), entry.stack());
        }
        ItemStack found = BY_NAME.get(icon.toLowerCase());
        return found == null ? stack("minecraft:chest") : found;
    }
}
