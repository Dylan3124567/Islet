package dylan.islet;

import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;

public class SkyItem {
    public enum Rarity {
        COMMON(0xFFFFFF), UNCOMMON(0x55FF55), RARE(0x5555FF), EPIC(0xAA00AA), LEGENDARY(0xFFAA00),
        MYTHIC(0xFF55FF), DIVINE(0x55FFFF), SPECIAL(0xFF5555), VERY_SPECIAL(0xFF5555), ULTIMATE(0xAA0000), ADMIN(0xAA0000);

        public final int color;

        Rarity(int color) {
            this.color = color;
        }
    }

    public static CompoundTag data(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data == null ? new CompoundTag() : data.copyTag();
    }

    //the skyblock id, like ASPECT_OF_THE_END. empty when its not a skyblock item
    public static String id(ItemStack stack) {
        return stack.has(DataComponents.CUSTOM_DATA) ? data(stack).getStringOr("id", "") : "";
    }

    //stays the same when the item moves, empty on things that stack
    public static String uuid(ItemStack stack) {
        return stack.has(DataComponents.CUSTOM_DATA) ? data(stack).getStringOr("uuid", "") : "";
    }

    public static List<Component> lore(ItemStack stack) {
        ItemLore lore = stack.get(DataComponents.LORE);
        return lore == null ? List.of() : lore.lines();
    }

    //hypixel sends its own model for items it has drawn, the rest keep a vanilla one
    public static boolean hasArt(ItemStack stack) {
        Identifier model = stack.get(DataComponents.ITEM_MODEL);
        return model != null && !model.getNamespace().equals("minecraft");
    }

    //its the last line that starts with a rarity, null when there isnt one
    public static Rarity rarity(ItemStack stack) {
        List<Component> lore = lore(stack);
        for (int i = lore.size() - 1; i >= 0; i--) {
            Rarity rarity = rarity(Skyblock.plain(lore.get(i)));
            if (rarity != null) return rarity;
        }
        return null;
    }

    public static Rarity rarity(String line) {
        line = line.trim();
        if (line.startsWith("a ")) line = line.substring(2); //recombobulated items have a glitchy letter on each side
        Rarity best = null;
        for (Rarity rarity : Rarity.values()) {
            if (line.startsWith(rarity.name().replace('_', ' '))) best = rarity;
        }
        return best;
    }
}
