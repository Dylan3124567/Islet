package dylan.islet.inventory;

import dylan.islet.Skyblock;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.input.MouseButtonEvent;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;

//the skyblock inventory. the slots stay the real ones, we only move them and draw around them
public class InventoryLook {
    private static final int OFF = -10000;
    private static final int[][] CRAFT = {{154, 28}, {98, 18}, {116, 18}, {98, 36}, {116, 36}}; //vanilla spots of the grid and its result
    private static final int[] OFFHAND = {77, 62};
    private static final int TITLE_X = 97; //where vanilla puts the word Crafting

    //only when skyblock is on, its wanted, and the grid has nothing in it we would hide
    public static boolean active(InventoryMenu menu) {
        if (!Skyblock.on() || !Inventories.inventory.revamp || !Inventories.inventory.bigCrafting) return false;
        for (int i = 0; i < 5; i++) {
            if (menu.slots.get(i).hasItem()) return false;
        }
        return true;
    }

    //puts the slots and the size where the current look wants them, vanilla when its off
    public static void place(InventoryScreen screen, boolean wanted) {
        boolean active = wanted && active(screen.getMenu());
        if (!active) Trash.clear(screen);
        var slots = screen.getMenu().slots;
        for (int i = 0; i < 5; i++) {
            slots.get(i).x = active ? OFF : CRAFT[i][0];
            slots.get(i).y = active ? OFF : CRAFT[i][1];
        }
        for (int i = 0; i < 4; i++) {
            int[] spot = active ? Frame.armor(i) : new int[] {8, 8 + i * 18};
            slots.get(InventoryMenu.ARMOR_SLOT_START + i).x = spot[0];
            slots.get(InventoryMenu.ARMOR_SLOT_START + i).y = spot[1];
        }
        for (int i = 0; i < 36; i++) {
            int[] spot = active ? Frame.bag(i) : new int[] {8 + i % 9 * 18, i < 27 ? 84 + i / 9 * 18 : 142};
            Slot slot = slots.get(InventoryMenu.INV_SLOT_START + i);
            slot.x = spot[0];
            slot.y = spot[1];
        }
        int[] offhand = active ? Frame.offhand() : OFFHAND;
        Slot shield = slots.get(InventoryMenu.SHIELD_SLOT);
        shield.x = offhand[0];
        shield.y = offhand[1];
        screen.titleLabelX = active ? OFF : TITLE_X;
        resize(screen, active ? Frame.W : 176, active ? Frame.H : 166);
    }

    private static void resize(InventoryScreen screen, int width, int height) {
        if (screen.imageWidth == width && screen.imageHeight == height) return;
        screen.imageWidth = width;
        screen.imageHeight = height;
        screen.leftPos = (screen.width - width) / 2;
        screen.topPos = (screen.height - height) / 2;
    }

    public static void background(InventoryScreen screen, GuiGraphicsExtractor g) {
        place(screen, true); //this draws before the slots do, the old grid would flash for a frame
        Frame.background(g, Minecraft.getInstance().font, screen.leftPos, screen.topPos, 0xFF8B8B8B);
    }

    //items and pictures on top of the slot frames
    public static void slots(InventoryScreen screen, GuiGraphicsExtractor g, int mouseX, int mouseY) {
        if (!active(screen.getMenu())) return;
        Frame.gear(g, Minecraft.getInstance().font, screen.leftPos, screen.topPos, mouseX, mouseY, false);
        QuickMoves storage = Commands.opening(screen);
        if (storage != null) storage.draw(g, screen, false);
        else Craft.draw(screen, g);
        Trash.draw(screen, g, Frame.col(4), Frame.row(3));
    }

    public static void tooltip(InventoryScreen screen, GuiGraphicsExtractor g, int mouseX, int mouseY) {
        if (!active(screen.getMenu()) || screen.hoveredSlot != null || !screen.getMenu().getCarried().isEmpty() || Pickup.current(screen) != null) return;
        var spot = Frame.at(screen.leftPos, screen.topPos, mouseX, mouseY, false);
        if (spot != null && spot.kind().equals("trash")) Trash.tooltip(screen, g, mouseX, mouseY);
        else if (spot != null) Frame.tooltip(g, Minecraft.getInstance().font, spot, mouseX, mouseY);
    }

    //a press on the grid, the equipment or the pet
    public static boolean click(InventoryScreen screen, MouseButtonEvent event) {
        if (!active(screen.getMenu())) return false;
        if (dylan.islet.menus.AccessoryBag.open(screen, event)) return true;
        if (QuickMoves.shift(event) && !event.hasControlDown()) {
            Slot slot = QuickMoves.playerSlot(screen, event);
            var player = Minecraft.getInstance().player;
            if (slot != null && player != null && !player.isSpectator()) {
                QuickMoves storage = Commands.opening(screen);
                if (storage != null) {
                    storage.deposit(slot);
                    return true;
                }
                var gear = slot.getItem().get(net.minecraft.core.component.DataComponents.EQUIPPABLE);
                if (gear == null || !player.getItemBySlot(gear.slot()).isEmpty()) {
                    Craft.shift(screen, slot);
                    return true;
                }
            }
        }
        var spot = Frame.at(screen.leftPos, screen.topPos, event.x(), event.y(), false);
        if (spot == null) {
            Craft.cancel();
            return false;
        }
        if (spot.kind().equals("trash")) {
            Craft.cancel();
            Trash.click(screen, event);
            return true;
        }
        boolean left = event.button() == InputConstants.MOUSE_BUTTON_LEFT;
        if (spot.kind().equals("craft") && spot.index() >= 0 && (left || event.button() == InputConstants.MOUSE_BUTTON_RIGHT)) {
            Craft.open(screen, spot.index(), left ? 0 : 1);
            return true;
        }
        return left && Frame.click(spot);
    }
}
