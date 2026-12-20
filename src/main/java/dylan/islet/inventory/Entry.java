package dylan.islet.inventory;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;
import net.minecraft.network.chat.Component;

//one line of commands.json. a group puts it on the quick buttons, every line gets a key
public record Entry(String id, String command, String title, String group, boolean show, boolean cookie, boolean bag, int count) {
    private static final Map<String, Pattern> PATTERNS = new ConcurrentHashMap<>(); //compiled once, buttons ask every frame

    public boolean shows(String screenTitle) {
        return title != null && PATTERNS.computeIfAbsent(title, Pattern::compile).matcher(screenTitle).matches();
    }

    public boolean button() {
        return group != null;
    }

    public Component name() {
        return Component.translatable("islet.inventory.button." + id);
    }
}
