package dylan.islet.inventory;

import dylan.islet.Skyblock;
import java.util.List;
import java.util.regex.Pattern;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

//the necklace, cloak, belt and gloves. the server never sends them with the inventory, so we read them off the menus that show them
public class Equipment {
    private static final Pattern STATS = Pattern.compile("^(Stats & Equipment|Your Equipment and Stats|(\\(\\d+/\\d+\\) )?Loadouts)$");
    private static final Pattern SETS = Pattern.compile("^(\\(\\d+/\\d+\\) )?Equipment Sets$");
    private static final int STATS_COLUMN = 1;

    public static boolean wants(String title) {
        return STATS.matcher(title).matches() || SETS.matcher(title).matches();
    }

    //slots is the chest part of the menu. true when it was an equipment menu we understood
    public static boolean read(String title, List<ItemStack> slots, Saved saved) {
        int column;
        if (STATS.matcher(title).matches()) column = STATS_COLUMN;
        else if (SETS.matcher(title).matches()) column = selectedSet(slots);
        else return false;
        if (column < 0) return false;

        ItemStack[] found = new ItemStack[4];
        int count = 0;
        for (int i = column; i < slots.size() && count < 4; i += 9) {
            ItemStack stack = slots.get(i);
            if (stack.is(Items.STAINED_GLASS_PANE.black())) continue;
            found[count++] = isEmpty(stack) ? ItemStack.EMPTY : stack.copy();
        }
        if (count < 4) return false;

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
            if (slots.get(i).is(Items.DYE.lime())) return i % 9;
        }
        return -1;
    }

    //empty slots are shown as glass panes or dyes named Slot 1 or Empty something
    private static boolean isEmpty(ItemStack stack) {
        String name = Skyblock.plain(stack.getHoverName()).trim().toLowerCase();
        return stack.isEmpty() || name.startsWith("empty") || name.startsWith("slot ");
    }
}
