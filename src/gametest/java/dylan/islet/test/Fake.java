package dylan.islet.test;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;

//menus made up from the formats of other mods, for things the real account cant show yet
public class Fake {
    private static final MenuType<?>[] CHESTS = {
        MenuType.GENERIC_9x1, MenuType.GENERIC_9x2, MenuType.GENERIC_9x3, MenuType.GENERIC_9x4, MenuType.GENERIC_9x5, MenuType.GENERIC_9x6
    };
    private static int id = 500;

    public static void open(Minecraft mc, int rows, String title, ItemStack[] chest) {
        openEmpty(mc, rows, title);
        fill(mc, rows, chest);
    }

    //the window opens first and the items come a moment later, like on the server
    public static void openEmpty(Minecraft mc, int rows, String title) {
        MenuScreens.create(CHESTS[rows - 1], mc, ++id, Component.literal(title));
    }

    //the inventory part keeps what the player has, the server would send it again anyway
    public static void fill(Minecraft mc, int rows, ItemStack[] chest) {
        var items = NonNullList.withSize(rows * 9 + 36, ItemStack.EMPTY);
        for (int i = 0; i < chest.length && i < rows * 9; i++) {
            if (chest[i] != null) items.set(i, chest[i]);
        }
        for (int i = 0; i < 36; i++) items.set(rows * 9 + i, mc.player.getInventory().getItem(i < 27 ? 9 + i : i - 27).copy());
        mc.player.containerMenu.initializeContents(0, items, ItemStack.EMPTY);
    }

    public static ItemStack named(Item item, String name, String... lore) {
        ItemStack stack = new ItemStack(item);
        stack.set(DataComponents.CUSTOM_NAME, Component.literal(name));
        List<Component> lines = new ArrayList<>();
        for (String line : lore) lines.add(Component.literal(line));
        if (!lines.isEmpty()) stack.set(DataComponents.LORE, new ItemLore(lines));
        return stack;
    }

    public static ItemStack pane() {
        ItemStack pane = named(Items.STAINED_GLASS_PANE.black(), " ");
        pane.set(DataComponents.CUSTOM_NAME, Component.literal(" "));
        return pane;
    }

    public static ItemStack[] filled(int size) {
        ItemStack[] items = new ItemStack[size];
        java.util.Arrays.fill(items, ItemStack.EMPTY);
        return items;
    }
}
