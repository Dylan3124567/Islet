package dylan.islet.inventory;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

//Until explicit confirmation the stack stays in its real inventory slot. Closing is always undo.
final class Trash {
    private static Pickup staged;
    private static InventoryScreen screen;

    static void clear(InventoryScreen from) {
        if (screen != from) return;
        screen = null;
        staged = null;
    }

    private static Slot source(InventoryScreen inv) {
        if (screen != inv || staged == null) return null;
        int i = staged.origin();
        Slot slot = inv.getMenu().getSlot(i < 9 ? 36 + i : i);
        if (staged.owner() != Saved.current() || !ItemStack.matches(slot.getItem(), staged.source()) || Locks.locked(slot)) {
            clear(inv);
            return null;
        }
        return slot;
    }

    static void click(InventoryScreen inv, MouseButtonEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.gameMode == null || mc.player.isSpectator() || mc.gui.screen() != inv
            || mc.player.containerMenu != inv.getMenu() || !Carry.empty(mc)) return;
        Slot slot = source(inv);
        Pickup pick = Pickup.current(inv);
        if (pick != null) {
            if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) return;
            if (Locks.locked(pick.source(), pick.origin()) || pick.carried().getCount() != pick.source().getCount()) {
                Hint.show(Component.translatable("islet.inventory.trash.protected"));
                return;
            }
            staged = pick;
            screen = inv;
            Pickup.clear(inv);
            Hint.show(Component.translatable("islet.inventory.trash.undo"));
        } else if (slot != null) {
            clear(inv);
            if (event.hasShiftDown() && event.button() == InputConstants.MOUSE_BUTTON_RIGHT
                && slot.container == mc.player.getInventory() && slot.mayPickup(mc.player))
                mc.gameMode.handleContainerInput(inv.getMenu().containerId, slot.index, 1, ContainerInput.THROW, mc.player);
        }
    }

    static void draw(InventoryScreen inv, GuiGraphicsExtractor g, int x, int y) {
        Slot slot = source(inv);
        if (slot != null) {
            g.item(staged.source(), x, y);
            g.itemDecorations(inv.getFont(), staged.source(), x, y);
            g.outline(x - 1, y - 1, 18, 18, 0xFFFF755E);
            g.outline(slot.x - 1, slot.y - 1, 18, 18, 0xFFFF755E);
            return;
        }
        g.fill(x + 4, y + 6, x + 12, y + 14, 0xFF684D4C);
        g.fill(x + 5, y + 6, x + 11, y + 13, 0xFFAD7872);
        g.fill(x + 6, y + 7, x + 7, y + 12, 0xFF684D4C);
        g.fill(x + 9, y + 7, x + 10, y + 12, 0xFF684D4C);
        g.fill(x + 3, y + 3, x + 13, y + 5, 0xFF684D4C);
        g.fill(x + 6, y + 2, x + 10, y + 3, 0xFF684D4C);
    }

    static void tooltip(InventoryScreen inv, GuiGraphicsExtractor g, int x, int y) {
        Slot slot = source(inv);
        Component title = Component.translatable("islet.inventory.trash");
        List<Component> tip = slot == null ? List.of(title, Component.translatable("islet.inventory.trash.stage").withStyle(ChatFormatting.GRAY))
            : List.of(title, staged.source().getHoverName(), Component.translatable("islet.inventory.trash.undo").withStyle(ChatFormatting.GRAY),
                Component.translatable("islet.inventory.trash.confirm").withStyle(ChatFormatting.RED));
        g.setComponentTooltipForNextFrame(inv.getFont(), tip, x, y);
    }
}
