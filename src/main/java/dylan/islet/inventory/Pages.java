package dylan.islet.inventory;

import dylan.islet.SkyItem;
import dylan.islet.Skyblock;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

//works out which ender chest pages and backpacks there are, from the Storage menu and the titles of the pages
public class Pages {
    public static final Pattern STORAGE = Pattern.compile("^Storage$");
    public static final Pattern ENDER = Pattern.compile("^Ender Chest.*\\(([1-9])/([1-9])\\)$");
    public static final Pattern BACKPACK = Pattern.compile("^.*Backpack.*\\(Slot #([1-9]|1[0-8])\\)$");
    private static final Pattern SIZE = Pattern.compile("has (\\d{1,2}) slots");
    private static final int ENDER_FIRST = 9; //ender chest pages sit in the second row of the Storage menu
    private static final int ENDER_LAST = 17;
    private static final int BACKPACK_FIRST = 27;
    private static final int BACKPACK_LAST = 44;
    public static final int ENDER_SLOTS = 45;

    public static List<Page> fromStorage(List<ItemStack> slots) {
        List<Page> pages = new ArrayList<>();
        for (int i = ENDER_FIRST; i <= ENDER_LAST && i < slots.size(); i++) {
            ItemStack stack = slots.get(i);
            if (stack.isEmpty() || Filler.is(stack)) continue;
            boolean locked = stack.is(Items.STAINED_GLASS_PANE.red()) || name(stack).startsWith("Locked");
            pages.add(new Page("ec" + (i - ENDER_FIRST + 1), "Ender Chest " + (i - ENDER_FIRST + 1), ENDER_SLOTS, locked ? Page.LOCKED : Page.OPEN));
        }
        for (int i = BACKPACK_FIRST; i <= BACKPACK_LAST && i < slots.size(); i++) {
            ItemStack stack = slots.get(i);
            if (stack.isEmpty() || Filler.is(stack)) continue;
            int number = i - BACKPACK_FIRST + 1;
            String name = name(stack);
            if (name.startsWith("Empty Backpack")) pages.add(new Page("bp" + number, "Backpack " + number, 0, Page.EMPTY));
            else if (name.startsWith("Locked Backpack")) pages.add(new Page("bp" + number, "Backpack " + number, 0, Page.LOCKED));
            else pages.add(new Page("bp" + number, name, size(stack), Page.OPEN));
        }
        return pages;
    }

    //the page a title belongs to, null when its neither. slots is the size of what the menu shows
    public static Page fromTitle(String title, int slots) {
        Matcher ender = ENDER.matcher(title);
        if (ender.matches()) return new Page("ec" + ender.group(1), "Ender Chest " + ender.group(1), slots, Page.OPEN);
        Matcher backpack = BACKPACK.matcher(title);
        if (backpack.matches()) return new Page("bp" + backpack.group(1), title.replaceAll("\\s*\\(Slot #\\d+\\)$", ""), slots, Page.OPEN);
        return null;
    }

    //what we show: what the Storage menu told us last, plus the page thats open, plus every ender chest page the title says exists
    public static List<Page> merge(List<Page> known, Page open, int enderTotal) {
        List<Page> pages = new ArrayList<>(known);
        for (int i = 1; i <= enderTotal; i++) add(pages, new Page("ec" + i, "Ender Chest " + i, ENDER_SLOTS, Page.OPEN));
        if (open != null) {
            pages.removeIf(page -> page.key().equals(open.key()));
            pages.add(open);
        }
        pages.sort(Comparator.comparing((Page page) -> !page.isEnder()).thenComparingInt(page -> Integer.parseInt(page.key().substring(2))));
        return pages;
    }

    private static void add(List<Page> pages, Page page) {
        if (pages.stream().noneMatch(other -> other.key().equals(page.key()))) pages.add(page);
    }

    public static int enderTotal(String title) {
        Matcher ender = ENDER.matcher(title);
        return ender.matches() ? Integer.parseInt(ender.group(2)) : 0;
    }

    private static String name(ItemStack stack) {
        return Skyblock.plain(stack.getHoverName()).trim();
    }

    private static int size(ItemStack stack) {
        for (Component line : SkyItem.lore(stack)) {
            Matcher match = SIZE.matcher(Skyblock.plain(line));
            if (match.find()) return Math.min(ENDER_SLOTS, Integer.parseInt(match.group(1)));
        }
        return 0;
    }
}
