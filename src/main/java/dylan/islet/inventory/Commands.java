package dylan.islet.inventory;

import com.google.gson.Gson;
import dylan.islet.Islet;
import dylan.islet.quests.QuestScreen;
import dylan.islet.quests.Quests;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;

//the commands our buttons and keys send, one at a time
public class Commands {
    public static final long COOLDOWN = 400; //ms, so a held key doesnt spam
    private static final List<Entry> ALL = read();
    private static long last;
    public static String sent = ""; //the last one and how many, for tests
    public static int count;

    public static List<Entry> all() {
        return ALL;
    }

    //the ones that can be a quick button
    public static List<Entry> buttons() {
        return ALL.stream().filter(Entry::button).toList();
    }

    public static Entry find(String id) {
        return ALL.stream().filter(entry -> entry.id().equals(id)).findFirst().orElse(null);
    }

    //the entries that get a key, backpack 1 to 9 come out as nine
    public static List<Entry> keys() {
        List<Entry> keys = new ArrayList<>();
        for (Entry entry : ALL) {
            if (entry.count() == 0) {
                keys.add(entry);
                continue;
            }
            for (int i = 1; i <= entry.count(); i++) {
                keys.add(new Entry(entry.id() + i, entry.command().formatted(i), null, null, false, false, false, 0));
            }
        }
        return keys;
    }

    //what a button or key does. the sack button opens the biggest sack in the inventory first
    public static boolean run(Entry entry) {
        if (entry.id().equals("quests")) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || !Carry.empty(mc)) return false;
            if (!Quests.settings.enabled) {
                Hint.show(net.minecraft.network.chat.Component.translatable("islet.quests.disabled"));
                return false;
            }
            mc.gui.setScreen(new QuestScreen(mc.gui.screen()));
            return true;
        }
        if (entry.bag() && Inventories.sacks.openFromInventory && Bags.open()) return true;
        return run(entry.command());
    }

    //false when it was too soon, we arent in a world or an item on the mouse has no room to go back
    public static boolean run(String command) {
        return run(command, COOLDOWN);
    }

    public static boolean run(String command, long cooldown) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !ready(cooldown) || !Carry.allows(mc)) return false;
        sent = command;
        count++;
        mc.player.connection.sendCommand(command.startsWith("/") ? command.substring(1) : command);
        return true;
    }

    //true once per cooldown, and takes the turn
    public static boolean ready(long cooldown) {
        long now = System.currentTimeMillis();
        if (now - last < cooldown) return false;
        last = now;
        return true;
    }

    private static List<Entry> read() {
        try (var reader = new InputStreamReader(Commands.class.getResourceAsStream("/assets/islet/inventory/commands.json"), StandardCharsets.UTF_8)) {
            return List.of(new Gson().fromJson(reader, Entry[].class));
        } catch (Exception e) {
            Islet.LOG.error("couldnt read commands.json, no buttons or keys", e);
            return List.of();
        }
    }
}
