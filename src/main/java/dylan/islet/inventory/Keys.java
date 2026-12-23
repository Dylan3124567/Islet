package dylan.islet.inventory;

import com.mojang.blaze3d.platform.InputConstants;
import dylan.islet.Islet;
import dylan.islet.SkyItem;
import dylan.islet.Skyblock;
import dylan.islet.items.Items;
import dylan.islet.menus.Ghost;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

//Minecraft applies the player's saved bindings after registration.
public class Keys {
    private static final Pattern WARDROBE = Pattern.compile("^\\(\\d+/\\d+\\) (Armor|Equipment) Sets$");
    private static final int EQUIP_ROW = 36; //the buttons that put a set on are the last row of the menu
    private static final Map<KeyMapping, Entry> COMMANDS = new LinkedHashMap<>();
    private static KeyMapping recipe;
    private static KeyMapping lock;

    public static void setup() {
        for (Entry entry : Commands.keys()) COMMANDS.put(register("key.islet." + entry.id()), entry);
        recipe = register("key.islet.recipe");
        lock = register("key.islet.lock");
        ClientTickEvents.END_CLIENT_TICK.register(Keys::tick);
    }

    private static KeyMapping register(String name) {
        return KeyMappingHelper.registerKeyMapping(new KeyMapping(name, switch (name) {
            case "key.islet.chat" -> InputConstants.KEY_APOSTROPHE;
            case "key.islet.storage" -> InputConstants.KEY_B;
            default -> InputConstants.UNKNOWN.getValue();
        }, Islet.KEYS));
    }

    //keys pressed in the world, the screens get theirs from screenKey
    private static void tick(Minecraft mc) {
        if (mc.player == null || mc.gui.screen() != null || !Skyblock.on()) return;
        for (var entry : COMMANDS.entrySet()) {
            while (entry.getKey().consumeClick()) {
                if (Inventories.keys.commandKeys) Commands.run(entry.getValue());
            }
        }
        while (recipe.consumeClick()) {
            ItemStack held = mc.player.getMainHandItem();
            if (Inventories.keys.commandKeys && !SkyItem.id(held).isEmpty()) Commands.run("/viewrecipe " + SkyItem.id(held));
        }
        while (lock.consumeClick()) {
            if (!Locks.on()) continue;
            int slot = mc.player.getInventory().getSelectedSlot();
            Locks.toggle(mc.player.getInventory().getItem(slot), slot);
        }
    }

    //true when the key was ours and the screen should leave it alone
    public static boolean screenKey(AbstractContainerScreen<?> screen, KeyEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (!Skyblock.on() || mc.player == null) return false;
        if (screen.getFocused() instanceof EditBox box && box.isFocused() || Items.typing()) return false;

        if (wardrobe(screen, event, mc)) return true;
        if (Inventories.keys.commandKeys) {
            for (var entry : COMMANDS.entrySet()) {
                if (!entry.getKey().matches(event)) continue;
                Commands.run(entry.getValue());
                return true;
            }
            if (recipe.matches(event)) {
                ItemStack hovered = hovered(screen);
                if (!SkyItem.id(hovered).isEmpty()) Commands.run("/viewrecipe " + SkyItem.id(hovered));
                return true;
            }
        }
        if (lock.matches(event) && Locks.on()) {
            Slot slot = screen.hoveredSlot;
            if (slot != null && slot.container instanceof Inventory) Locks.toggle(slot.getItem(), slot.getContainerSlot());
            return true;
        }
        return false;
    }

    //1 to 9 clicks the equip button of that set
    private static boolean wardrobe(AbstractContainerScreen<?> screen, KeyEvent event, Minecraft mc) {
        if (!Inventories.keys.wardrobeNumbers || !(screen.getMenu() instanceof ChestMenu menu)) return false;
        int set = event.key() - InputConstants.KEY_1;
        if (set < 0 || set > 8) set = event.key() - InputConstants.KEY_NUMPAD1;
        if (set < 0 || set > 8 || !WARDROBE.matcher(Skyblock.plain(screen.getTitle()).trim()).matches()) return false;
        if (menu.getRowCount() * 9 <= EQUIP_ROW + set || mc.player.containerMenu != menu || !Carry.empty(mc)) return true;
        Slot button = menu.slots.get(EQUIP_ROW + set);
        if (button.getItem().isEmpty()) return true;
        new Ghost(menu).click(true, ContainerInput.PICKUP, 0, () -> mc.gameMode.handleContainerInput(menu.containerId, button.index, 0, ContainerInput.PICKUP, mc.player));
        return true;
    }

    private static ItemStack hovered(AbstractContainerScreen<?> screen) {
        if (screen instanceof StorageScreen storage) return storage.hoveredStack();
        return screen.hoveredSlot == null ? ItemStack.EMPTY : screen.hoveredSlot.getItem();
    }
}
