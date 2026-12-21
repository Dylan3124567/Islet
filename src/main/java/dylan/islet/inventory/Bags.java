package dylan.islet.inventory;

import dylan.islet.SkyItem;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.network.HashedStack;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundContainerClickPacket;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

//the sacks in your inventory. /sacks needs the Sack of Sacks, a sack in the inventory opens with a right click
public class Bags {
    private static final Pattern CAPACITY = Pattern.compile("Capacity: ([0-9][0-9,]*)");
    private static final int RIGHT = 1; //the server counts buttons from 0

    public record Sack(int slot, ItemStack stack, long capacity) {
    }

    //the ink sac and the pocket upgrade have sack in their id too
    public static boolean isSack(ItemStack stack) {
        String id = SkyItem.id(stack);
        return id.endsWith("_SACK") && !id.contains("INK") && !id.contains("POCKET");
    }

    //the biggest first, a tie goes to the lower slot
    public static List<Sack> sacks(Inventory inventory) {
        List<Sack> list = new ArrayList<>();
        for (int i = 0; i < 36; i++) {
            ItemStack stack = inventory.getItem(i);
            if (isSack(stack)) list.add(new Sack(i, stack, capacity(stack)));
        }
        list.sort(Comparator.comparingLong(Sack::capacity).reversed().thenComparingInt(Sack::slot));
        return list;
    }

    public static long capacity(ItemStack stack) {
        for (Component line : SkyItem.lore(stack)) {
            Matcher match = CAPACITY.matcher(dylan.islet.Skyblock.plain(line));
            if (match.find()) return dylan.islet.inventory.Sack.amount(match.group(1));
        }
        return 0;
    }

    //true when there is a sack in the inventory, so the caller doesnt send /sacks as well
    public static boolean open() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return false;
        List<Sack> list = sacks(mc.player.getInventory());
        if (list.isEmpty()) return false;
        click(list.get(0));
        return true;
    }

    //one right click on the slot, sent as it is so nothing gets picked up on our side while we wait
    public static void click(Sack sack) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !Carry.empty(mc)) return;
        var menu = mc.player.containerMenu;
        for (Slot slot : menu.slots) {
            if (slot.container != mc.player.getInventory() || slot.getContainerSlot() != sack.slot()) continue;
            if (!isSack(slot.getItem()) || !ItemStack.matches(slot.getItem(), sack.stack()) || !Commands.ready(Commands.COOLDOWN)) return;
            mc.player.connection.send(new ServerboundContainerClickPacket(menu.containerId, menu.getStateId(), (short) slot.index, (byte) RIGHT, ContainerInput.PICKUP, new Int2ObjectOpenHashMap<>(), HashedStack.EMPTY));
            Commands.sent = "sack " + sack.slot();
            return;
        }
    }
}
