package dylan.islet.inventory;

import dylan.islet.Skyblock;
import java.util.List;
import java.util.regex.Pattern;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

//the necklace, cloak, belt and gloves. the server never sends them with the inventory, so we read them off the menus that show them
public class Equipment {
    private static final Pattern STATS = Pattern.compile("^(?:(?:Your )?(?:Stats (?:&|and) Equipment|Equipment (?:&|and) Stats)|(?:\\(\\d+/\\d+\\) )?Loadouts)$");
    private static final Pattern SETS = Pattern.compile("^(\\(\\d+/\\d+\\) )?Equipment Sets$");

    public static boolean wants(String title) {
        return STATS.matcher(title).matches() || SETS.matcher(title).matches();
    }

    //slots is the chest part of the menu. true when it was an equipment menu we understood
    public static boolean read(String title, List<ItemStack> slots, Saved saved) {
        int first;
        if (STATS.matcher(title).matches()) first = 10;
        else if (SETS.matcher(title).matches()) first = selectedSet(slots);
        else return false;
        if (first < 0 || slots.size() <= first + 27) return false;

        ItemStack[] found = new ItemStack[4];
        for (int i = 0; i < found.length; i++) {
            ItemStack stack = slots.get(first + i * 9);
            //Empty positions have named placeholders. Air and filler indicate an incomplete snapshot.
            if (stack.isEmpty() || Filler.is(stack)) return false;
            found[i] = isEmpty(stack) ? ItemStack.EMPTY : stack.copy();
        }

        for (int i = 0; i < 4; i++) {
            if (!ItemStack.matches(saved.equipment[i], found[i])) saved.touch();
            saved.equipment[i] = found[i];
        }
        if (!saved.equipmentKnown) saved.touch();
        saved.equipmentKnown = true;
        return true;
    }

    //the set with the lime dye under it is the one you wear
    private static int selectedSet(List<ItemStack> slots) {
        for (int i = 36; i < 45 && i < slots.size(); i++) {
            ItemStack marker = slots.get(i);
            if (marker.is(Items.DYE.lime()) || Skyblock.plain(marker.getHoverName()).trim().endsWith(": Equipped")) return i % 9;
        }
        return -1;
    }

    //empty slots are shown as glass panes or dyes named Slot 1 or Empty something
    private static boolean isEmpty(ItemStack stack) {
        String name = Skyblock.plain(stack.getHoverName()).trim().toLowerCase(java.util.Locale.ROOT);
        return stack.isEmpty() || name.startsWith("empty") || name.startsWith("slot ");
    }
}
