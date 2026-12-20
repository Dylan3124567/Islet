package dylan.islet.ui;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ChestMenu;

//swaps the plain chest screen for one of ours. the menu behind it stays the servers own
public class Screens {
    public interface Maker {
        AbstractContainerScreen<ChestMenu> make(ChestMenu menu, Inventory inventory, Component title);
    }

    private record Entry(Predicate<String> title, Maker maker) {
    }

    private static final List<Entry> ENTRIES = new ArrayList<>();

    //first match wins, titles come in without color codes
    public static void add(Predicate<String> title, Maker maker) {
        ENTRIES.add(new Entry(title, maker));
    }

    //null means leave it alone
    public static Maker find(String title) {
        for (Entry entry : ENTRIES) {
            if (entry.title.test(title)) return entry.maker;
        }
        return null;
    }
}
