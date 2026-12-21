package dylan.islet.inventory;

import dylan.islet.Skyblock;
import dylan.islet.SkyItem;
import dylan.islet.items.Items;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

//the pet you have out. its icon comes from the pets menu, its name from the tab list
public class Pet {
    private static final Pattern NAME = Pattern.compile("^\\[Lvl \\d+\\]\\s*(.+?)\\s*$");
    private static String name = "";
    private static ItemStack icon = ItemStack.EMPTY; //for a pet you havent opened the menu with yet

    static void reset() {
        name = "";
        icon = ItemStack.EMPTY;
    }

    //the active pet in the pets menu is the one that says it can be despawned
    public static void read(String title, List<ItemStack> slots, Saved saved) {
        if (!title.equals("Pets")) return;
        ItemStack found = ItemStack.EMPTY;
        boolean pets = false;
        for (ItemStack stack : slots) {
            for (Component line : SkyItem.lore(stack)) {
                String text = Skyblock.plain(line);
                if (text.contains("Click to despawn")) found = stack;
                if (text.contains("Click to summon") || text.contains("Click to despawn")) pets = true;
            }
        }
        if (!pets || ItemStack.matches(saved.pet, found)) return;
        saved.pet = found.copy();
        saved.touch();
    }

    //the line under Pet: in the tab list, like [Lvl 20] Iron Golem. empty when there is none
    public static void readTab(Minecraft mc) {
        var tab = mc.gui.hud.getTabList();
        boolean next = false;
        String before = name;
        name = "";
        for (var info : tab.getPlayerInfos()) {
            String line = Skyblock.plain(tab.getNameForDisplay(info)).trim();
            if (next) {
                name = parse(line);
                if (icon.isEmpty() || !name.equals(before)) icon = Items.pet(name);
                return;
            }
            next = line.equals("Pet:");
        }
    }

    static String parse(String line) {
        Matcher match = NAME.matcher(line.replace("✦", "").trim());
        return match.find() ? match.group(1) : "";
    }

    public static String name() {
        return name;
    }

    //the remembered stack counts only while its name still matches what the tab list says
    public static ItemStack stack(Saved saved) {
        if (saved.pet.isEmpty()) return name.isEmpty() ? ItemStack.EMPTY : icon;
        String stackName = Skyblock.plain(saved.pet.getHoverName()).trim();
        Matcher match = NAME.matcher(stackName);
        String petName = match.find() ? match.group(1) : stackName;
        return name.isEmpty() || name.equals(petName) ? saved.pet : icon;
    }
}
