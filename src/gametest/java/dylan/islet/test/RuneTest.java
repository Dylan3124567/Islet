package dylan.islet.test;

import com.mojang.blaze3d.platform.InputConstants;
import dylan.islet.Skyblock;
import dylan.islet.hud.Hud;
import dylan.islet.menus.MenuScreen;
import dylan.islet.quests.Catalog;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;

public class RuneTest implements FabricClientGameTest {
    @Override public void runTest(ClientGameTestContext context) {
        if (!Replay.wanted(this)) return;
        try (var world = context.worldBuilder().create()) {
            context.getInput().resizeWindow(1600, 900);
            var server = world.getServer();
            server.runCommand("gamemode spectator @a");
            server.runCommand("tp @a 21.9 64.3 -132.4 146 42");
            context.waitTicks(30);
            server.runCommand("fill 17 63 -138 23 69 -130 air");
            server.runCommand("fill 17 62 -138 23 62 -130 polished_deepslate");
            server.runCommand("setblock 20 63 -135 end_portal_frame");
            context.runOnClient(mc -> {
                mc.options.guiScale().set(2);
                Skyblock.set(true);
                Hud.fake = true;
                Hud.stats.area = "Hub Island";
                if (Catalog.npc("Dusk", "hub") == null) throw new AssertionError("Missing Dusk");
            });
            context.waitTicks(15);
            world.getConnection().waitForChunksRender();
            context.takeScreenshot("rune_station");
            server.runCommand("gamemode survival @a");
            context.waitTicks(7);
            context.getInput().setCursorPos(5, 5);
            context.runOnClient(mc -> {
                var slots = Fake.filled(54);
                java.util.Arrays.setAll(slots, i -> Fake.pane());
                for (int i = 10; i <= 16; i++) slots[i] = Fake.named(Items.STAINED_GLASS_PANE.white(), "Runic Pedestal");
                slots[13] = Fake.named(Items.END_PORTAL_FRAME, "Apply A Rune Or Fuse Two Runes");
                slots[19] = slots[25] = ItemStack.EMPTY;
                slots[31] = Fake.named(Items.BARRIER, "Runic Pedestal");
                slots[49] = Fake.named(Items.BARRIER, "Close");
                slots[40] = Fake.named(Items.CAULDRON, "Rune Removal");
                Fake.open(mc, 6, "Runic Pedestal", slots);
                var screen = new Probe(mc);
                mc.gui.setScreen(screen);
                screen.getMenu().getSlot(54).set(snow(1).copyWithCount(2));
            });
            context.waitTicks(5);
            context.takeScreenshot("rune_empty");
            context.runOnClient(mc -> {
                Probe screen = (Probe) mc.gui.screen();
                var menu = screen.getMenu();
                screen.checkLayout();
                screen.press(54, InputConstants.MOUSE_BUTTON_LEFT, false);
                screen.press(25, InputConstants.MOUSE_BUTTON_RIGHT, true);
                if (menu.getCarried().getCount() != 1 || menu.getSlot(25).getItem().getCount() != 1)
                    throw new AssertionError("Right drag should place one rune");
            });
            context.waitTicks(3);
            context.runOnClient(mc -> {
                Probe screen = (Probe) mc.gui.screen();
                screen.press(19, InputConstants.MOUSE_BUTTON_LEFT, true);
                if (!screen.getMenu().getCarried().isEmpty() || !screen.getMenu().getSlot(19).hasItem() || screen.placements != 2)
                    throw new AssertionError("Both inputs must receive normal placements on the first attempt");
            });
            context.waitTicks(4);
            context.takeScreenshot("rune_ready");
            context.runOnClient(mc -> {
                Probe screen = (Probe) mc.gui.screen();
                screen.press(13, InputConstants.MOUSE_BUTTON_LEFT, false);
                if (!screen.getMenu().getCarried().isEmpty()) throw new AssertionError("Picked up combine button");
                screen.getMenu().getSlot(13).set(Fake.named(Items.END_PORTAL_FRAME, "Combining..."));
            });
            context.waitTicks(8);
            context.takeScreenshot("rune_fusing");
            context.runOnClient(mc -> {
                var menu = mc.player.containerMenu;
                menu.getSlot(19).set(ItemStack.EMPTY);
                menu.getSlot(25).set(ItemStack.EMPTY);
                menu.getSlot(31).set(snow(2));
            });
            context.getInput().resizeWindow(854, 480);
            context.waitTicks(6);
            context.takeScreenshot("rune_result");
            context.runOnClient(mc -> {
                Probe screen = (Probe) mc.gui.screen();
                screen.checkLayout();
                screen.press(31, InputConstants.MOUSE_BUTTON_LEFT, false);
                if (!ItemStack.matches(snow(2), screen.getMenu().getCarried())) throw new AssertionError("Result unavailable");
                screen.press(54, InputConstants.MOUSE_BUTTON_LEFT, true);
                if (!ItemStack.matches(snow(2), screen.getMenu().getSlot(54).getItem())) throw new AssertionError("Result lost");
                Hud.fake = false;
                Skyblock.set(false);
            });
        }
    }

    private static ItemStack snow(int level) {
        var item = Fake.named(Items.PAPER, "◆ Snow Rune " + (level == 1 ? "I" : "II"));
        var runes = new CompoundTag();
        runes.putInt("SNOW", level);
        var tag = new CompoundTag();
        tag.putString("id", "RUNE");
        tag.put("runes", runes);
        item.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        return item;
    }

    // Fieldnotes saw QUICK_CRAFT on a single input, followed by repeated attempts in the same slot.
    static class Probe extends MenuScreen {
        int placements;
        Probe(Minecraft mc) {
            super((ChestMenu) mc.player.containerMenu, mc.player.getInventory(), Component.literal("Runic Pedestal"));
        }
        @Override protected void slotClicked(Slot slot, int id, int button, ContainerInput input) {
            if ((id == 19 || id == 25) && input == ContainerInput.PICKUP) placements++;
            super.slotClicked(slot, id, button, input);
        }
        void checkLayout() {
            if (getMenu().getSlot(10).x >= 0 || getMenu().getSlot(31).y >= getMenu().getSlot(19).y
                    || getMenu().getSlot(40).y <= getMenu().getSlot(13).y)
                throw new AssertionError("Missing custom pedestal or removal button");
        }
        void press(int id, int button, boolean drag) {
            Slot slot = getMenu().getSlot(id);
            if (slot.x < 0 || slot.y < 0) throw new AssertionError("Hidden slot " + id);
            var click = new MouseButtonEvent(leftPos + slot.x + 8, topPos + slot.y + 8, new MouseButtonInfo(button, 0));
            mouseClicked(click, false);
            if (drag) {
                mouseDragged(click, 1, 0);
                if (!quickCraftSlots.contains(slot)) throw new AssertionError("Did not exercise single-slot drag " + id);
            }
            mouseReleased(click);
        }
    }
}
