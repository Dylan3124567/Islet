package dylan.islet.popups;

import java.util.List;
import net.minecraft.network.chat.Component;

//one thing to show. key is what it adds up with, empty when its always its own
public record Popup(String group, boolean banner, String icon, Component title, List<Component> lines, int count, String key) {
    public Popup with(int total) {
        return new Popup(group, banner, icon, title, lines, total, key);
    }
}
