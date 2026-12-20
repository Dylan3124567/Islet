package dylan.islet.items;

import net.minecraft.world.item.ItemStack;

//listed is false for npcs and mobs, they only show up inside recipes
public record Entry(String id, ItemStack stack, boolean listed, int category, int rarity, String name) {
}
