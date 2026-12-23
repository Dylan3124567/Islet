package dylan.islet.hud;

import dylan.islet.SkyItem;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

//a log of what came into your inventory. it only counts while no menu is open, so moving items around doesnt count
public class Pickups {
    public record Entry(Component name, int count, long until) {
    }

    private static final int SHOW = 80, MAX = 6;
    private static final List<Entry> LOG = new ArrayList<>();
    private static Map<String, Integer> before = null;
    private static final Map<String, Long> missing = new HashMap<>();

    public static boolean reusable(String id) {
        return switch (id) {
            case "INFINI_TORCH", "INFINIDIRT_WAND", "MAGICAL_WATER_BUCKET", "MAGICAL_LAVA_BUCKET",
                 "INFINITE_SUPERBOOM_TNT", "INFINITE_SPIRIT_LEAP" -> true;
            default -> false;
        };
    }

    public static List<Entry> log() {
        return LOG;
    }

    public static void clear() {
        LOG.clear();
        missing.clear();
        before = null;
    }

    //returns true when the log changed
    public static boolean tick(Minecraft mc, long now) {
        boolean changed = LOG.removeIf(entry -> entry.until < now);
        if (mc.player == null || now % 2 != 0) return changed;

        Map<String, Integer> counts = new HashMap<>();
        Map<String, Component> names = new HashMap<>();
        Inventory inventory = mc.player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (stack.isEmpty()) continue;
            String key = key(stack);
            counts.merge(key, stack.getCount(), Integer::sum);
            names.putIfAbsent(key, stack.getHoverName());
        }
        Map<String, Integer> old = before;
        before = counts;
        if (old == null || mc.gui.screen() != null) {
            missing.clear();
            return changed;
        }

        // A temporary slot clear and correction is not a pickup. Keep the old baseline for half a second.
        missing.keySet().removeIf(key -> counts.getOrDefault(key, 0) >= old.getOrDefault(key, 0));
        old.forEach((key, count) -> {
            if (counts.getOrDefault(key, 0) >= count || !key.contains("#")) return;
            if (now < missing.computeIfAbsent(key, k -> now + 10)) counts.put(key, count);
            else missing.remove(key);
        });

        for (var item : counts.entrySet()) {
            int gained = item.getValue() - old.getOrDefault(item.getKey(), 0);
            if (gained > 0) {
                add(names.get(item.getKey()), gained, now);
                changed = true;
            }
        }
        return changed;
    }

    //custom items share a model but have their own id, plain ones are told apart by the item
    private static String key(ItemStack stack) {
        String id = SkyItem.id(stack);
        if (reusable(id)) return id + "#" + SkyItem.uuid(stack);
        return id.isEmpty() ? BuiltInRegistries.ITEM.getKey(stack.getItem()).toString() : id;
    }

    private static void add(Component name, int count, long now) {
        for (int i = 0; i < LOG.size(); i++) {
            if (!LOG.get(i).name.getString().equals(name.getString())) continue;
            count += LOG.remove(i).count;
            break;
        }
        LOG.add(new Entry(name, count, now + SHOW));
        if (LOG.size() > MAX) LOG.remove(0);
    }
}
