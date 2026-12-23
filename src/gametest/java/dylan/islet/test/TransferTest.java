package dylan.islet.test;

import com.mojang.blaze3d.platform.InputConstants;
import dylan.islet.inventory.Commands;
import dylan.islet.inventory.Frame;
import dylan.islet.inventory.Locks;
import dylan.islet.inventory.Page;
import dylan.islet.inventory.Pickup;
import dylan.islet.inventory.Profile;
import dylan.islet.inventory.Saved;
import dylan.islet.inventory.StorageScreen;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.network.protocol.game.ClientboundContainerClosePacket;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public class TransferTest implements FabricClientGameTest {
    private static final int LEFT = InputConstants.MOUSE_BUTTON_LEFT;
    private static final int RIGHT = InputConstants.MOUSE_BUTTON_RIGHT;
    private static final int SHIFT = InputConstants.MOD_SHIFT;

    public void runTest(ClientGameTestContext context) {
        if (!Replay.wanted(this)) return;
        Replay.inWorld(context, () -> {
            context.runOnClient(mc -> {
                Profile.set("first-press");
                inventory(mc);
                var screen = (InventoryScreen) mc.gui.screen();
                int n = Commands.count;
                shift(screen, 9);
                shift(screen, 9);
                shift(screen, 10);
                check(Commands.count == n + 1 && Commands.sent.equals("/craft"), "expected a single /craft");
                check(screen.getMenu().getSlot(9).hasItem(), "speculative inventory mutation");
                close(mc);
                check(mc.gui.screen() == screen, "crafting flashed closed");
                shift(screen, 36);
            });
            context.waitTicks(2);
            context.takeScreenshot("craft_first_shift");
            context.runOnClient(mc -> {
                Fake.openEmpty(mc, 6, "Craft Item");
                shift((AbstractContainerScreen<?>) mc.gui.screen(), 56);
                mc.player.getInventory().setItem(11, new ItemStack(Items.EMERALD));
                ItemStack[] table = Fake.filled(54);
                java.util.Arrays.setAll(table, i -> Fake.pane());
                for (int i : new int[]{10,11,12,19,20,21,28,29,30}) table[i] = ItemStack.EMPTY;
                Fake.fill(mc, 6, table);
                var menu = mc.player.containerMenu;
                check(menu.getSlot(10).getItem().is(Items.COAL) && menu.getSlot(11).getItem().is(Items.IRON_INGOT)
                    && menu.getSlot(12).getItem().is(Items.OAK_LOG), "first craft moves lost across close or during sync");
                check(menu.getSlot(56).getItem().is(Items.EMERALD) && !menu.getSlot(19).hasItem(), "changed source or duplicate moved");
                check(menu.getCarried().isEmpty(), "shift created cursor stack");
            });
            context.waitTicks(2);
            context.takeScreenshot("craft_shift_ready");
            for (boolean ender : List.of(true, false)) {
                context.runOnClient(mc -> {
                    inventory(mc);
                    String key = ender ? "ec1" : "bp1";
                    var saved = Saved.current();
                    saved.scroll = 0;
                    saved.layout = new java.util.ArrayList<>(List.of(new Page(key, ender ? "Ender Chest 1" : "Medium Backpack", 27, Page.OPEN)));
                    var cache = Fake.filled(27);
                    cache[4] = new ItemStack(Items.DIAMOND);
                    cache[5] = new ItemStack(Items.EMERALD);
                    saved.pages.put(key, List.of(cache));
                    Fake.openEmpty(mc, 6, "Storage");
                    var root = (StorageScreen) mc.gui.screen();
                    int n = Commands.count;
                    shift(root, 54);
                    shift(root, 55);
                    check(Commands.count == n + 1 && Commands.sent.equals(ender ? "/ec 1" : "/bp 1"), "wrong shift destination");
                    close(mc);
                    check(mc.gui.screen() instanceof StorageScreen.Waiting, "storage flashed closed");
                    click(mc.gui.screen(), root.leftPos + 9 + 4 * 18, root.topPos + 19 + 13, LEFT, SHIFT);
                    click(mc.gui.screen(), root.leftPos + 9 + 5 * 18, root.topPos + 19 + 13, LEFT, SHIFT);
                    var hotbar = root.getMenu().getSlot(81);
                    click(mc.gui.screen(), root.leftPos + hotbar.x, root.topPos + hotbar.y, LEFT, SHIFT);
                    Fake.openEmpty(mc, 4, ender ? "Ender Chest (1/1)" : "Medium Backpack (Slot #1)");
                    var page = (StorageScreen) mc.gui.screen();
                    shift(page, 38);
                    check(page.getMenu().getSlot(36).hasItem(), "sent before contents");
                    var items = Fake.filled(36);
                    for (int i = 0; i < 9; i++) items[i] = Fake.pane();
                    items[13] = new ItemStack(Items.DIAMOND);
                    items[14] = new ItemStack(Items.GOLD_INGOT);
                    Fake.fill(mc, 4, items);
                    var live = mc.player.containerMenu;
                    check(live.getSlot(9).getItem().is(Items.COAL) && live.getSlot(10).getItem().is(Items.IRON_INGOT)
                        && live.getSlot(11).getItem().is(Items.OAK_LOG) && live.getSlot(12).getItem().is(Items.STICK), "lost early deposit " + key);
                    check(!live.getSlot(13).hasItem() && live.getSlot(14).getItem().is(Items.GOLD_INGOT), "stale withdrawal " + key);
                    check(live.getCarried().isEmpty(), "storage used cursor");
                });
                context.waitTicks(2);
                context.takeScreenshot(ender ? "ender_shift" : "backpack_shift");
            }
            context.waitTicks(12);
            context.runOnClient(mc -> {
                inventory(mc);
                Saved.current().scroll = 0;
                Saved.current().layout.clear();
                var inv = (InventoryScreen) mc.gui.screen();
                check(inv.keyPressed(new net.minecraft.client.input.KeyEvent(InputConstants.KEY_B, 0, 0))
                    && Commands.sent.equals("/storage"), "B did not open storage");
                shift(inv, 9);
                close(mc);
                check(mc.gui.screen() == inv && Commands.sent.equals("/storage"), "early storage click opened crafting");
                shift(inv, 10);
                Fake.openEmpty(mc, 6, "Storage");
                shift((StorageScreen) mc.gui.screen(), 56);
                var index = Fake.filled(54);
                index[9] = Fake.named(Items.ENDER_CHEST, "Ender Chest Page 1");
                index[27] = Fake.named(Items.PLAYER_HEAD, "Medium Backpack", "This backpack has 27 slots");
                Fake.fill(mc, 6, index);
            });
            context.waitTicks(3);
            context.runOnClient(mc -> {
                check(Commands.sent.equals("/ec 1"), "first storage page was not selected");
                var page = Fake.filled(54);
                for (int i = 0; i < 9; i++) page[i] = Fake.pane();
                Fake.open(mc, 6, "Ender Chest (1/1)", page);
                var menu = mc.player.containerMenu;
                check(menu.getSlot(9).getItem().is(Items.COAL) && menu.getSlot(10).getItem().is(Items.IRON_INGOT)
                    && menu.getSlot(11).getItem().is(Items.STICK), "early storage clicks were discarded");
            });
            context.waitTicks(3);
            context.takeScreenshot("storage_key");
            context.runOnClient(mc -> {
                var screen = (StorageScreen) mc.gui.screen();
                screen.mouseScrolled(screen.leftPos + 48, screen.topPos + 45, 0, -20);
                shift(screen, 81);
                check(Commands.sent.equals("/bp 1"), "visible backpack not selected after scrolling");
                var items = Fake.filled(36);
                for (int i = 0; i < 9; i++) items[i] = Fake.pane();
                Fake.open(mc, 4, "Medium Backpack (Slot #1)", items);
                check(mc.player.containerMenu.getSlot(9).getItem().is(Items.OAK_LOG), "scroll transfer lost");
            });
            context.waitTicks(3);
            context.takeScreenshot("storage_scroll");
            context.runOnClient(mc -> {
                inventory(mc);
                InventoryScreen inv = (InventoryScreen) mc.gui.screen();
                var slot = inv.getMenu().getSlot(9);
                int x = inv.leftPos + Frame.col(4), y = inv.topPos + Frame.row(3);
                click(inv, inv.leftPos + slot.x, inv.topPos + slot.y, LEFT, 0);
                click(inv, x, y, LEFT, 0);
                check(Pickup.current(inv) == null && slot.hasItem(), "trash prematurely threw stack");
                click(inv, x, y, LEFT, 0);
                click(inv, x, y, RIGHT, SHIFT);
                check(slot.hasItem(), "undo failed");
                click(inv, inv.leftPos + slot.x, inv.topPos + slot.y, LEFT, 0);
                click(inv, x, y, LEFT, 0);
            });
            context.waitTicks(2);
            context.takeScreenshot("trash_review");
            context.runOnClient(mc -> {
                InventoryScreen inv = (InventoryScreen) mc.gui.screen();
                var slot = inv.getMenu().getSlot(9);
                Locks.toggle(slot.getItem(), 9);
                click(inv, inv.leftPos + Frame.col(4), inv.topPos + Frame.row(3), RIGHT, SHIFT);
                check(slot.hasItem(), "trash ignored lock");
                Locks.toggle(slot.getItem(), 9);
                click(inv, inv.leftPos + slot.x, inv.topPos + slot.y, LEFT, 0);
                click(inv, inv.leftPos + Frame.col(4), inv.topPos + Frame.row(3), LEFT, 0);
                click(inv, inv.leftPos + Frame.col(4), inv.topPos + Frame.row(3), RIGHT, SHIFT);
                check(!slot.hasItem(), "confirmed drop did not use the real slot");
                check(net.minecraft.client.KeyMapping.get("key.islet.storage").getDefaultKey().getValue() == InputConstants.KEY_B, "storage default");
                mc.gui.setScreen(null);
            });
        });
    }

    private static void inventory(Minecraft mc) {
        mc.gui.setScreen(null);
        mc.player.containerMenu = mc.player.inventoryMenu;
        mc.player.inventoryMenu.setCarried(ItemStack.EMPTY);
        var bag = mc.player.getInventory();
        for (int i = 0; i < 36; i++) bag.setItem(i, ItemStack.EMPTY);
        bag.setItem(9, new ItemStack(Items.COAL, 32));
        bag.setItem(10, new ItemStack(Items.IRON_INGOT, 2));
        bag.setItem(11, new ItemStack(Items.STICK, 12));
        bag.setItem(0, new ItemStack(Items.OAK_LOG, 64));
        mc.gui.setScreen(new InventoryScreen(mc.player));
    }

    private static void close(Minecraft mc) {
        mc.player.connection.handleContainerClose(new ClientboundContainerClosePacket(mc.player.containerMenu.containerId));
    }

    private static void shift(AbstractContainerScreen<?> screen, int i) {
        var slot = screen.getMenu().getSlot(i);
        click(screen, screen.leftPos + slot.x, screen.topPos + slot.y, LEFT, SHIFT);
    }

    private static void click(Screen screen, int x, int y, int button, int mods) {
        var event = new MouseButtonEvent(x + 8, y + 8, new MouseButtonInfo(button, mods));
        screen.mouseClicked(event, false);
        screen.mouseReleased(event);
    }

    private static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }
}
