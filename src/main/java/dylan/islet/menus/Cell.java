package dylan.islet.menus;

import dylan.islet.SkyItem;
import dylan.islet.Skyblock;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;

//what a layout needs to know about one slot, nothing in here touches the real stack
public record Cell(int slot, boolean air, String item, String name, List<String> lore, boolean real) {
    private static final List<String> NEUTRAL = List.of("black", "gray", "light_gray", "white");

    public Cell(int slot, boolean air, String item, String name, List<String> lore) {
        this(slot, air, item, name, lore, false);
    }

    //real is an item the player owns, they carry an id from the skyblock item list
    public static Cell of(int slot, ItemStack stack) {
        if (stack.isEmpty()) return new Cell(slot, true, "", "", List.of());
        String name = Skyblock.plain(stack.getHoverName()).trim();
        List<String> lore = SkyItem.lore(stack).stream().map(Skyblock::plain).toList();
        String id = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
        return new Cell(slot, false, id, name, lore, !SkyItem.id(stack).isEmpty());
    }

    public boolean pane() {
        return item.endsWith("glass_pane");
    }

    public boolean blank() {
        return name.isEmpty();
    }

    //red for red_stained_glass_pane
    public String color() {
        int end = item.indexOf("_stained");
        return end < 0 ? "" : item.substring(item.indexOf(':') + 1, end);
    }

    public boolean neutral() {
        return color().isEmpty() || NEUTRAL.contains(color());
    }

    public int row() {
        return slot / 9;
    }

    public int col() {
        return slot % 9;
    }
}
