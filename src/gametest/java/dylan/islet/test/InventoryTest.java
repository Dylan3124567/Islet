package dylan.islet.test;

import com.mojang.blaze3d.platform.InputConstants;
import dylan.islet.Islet;
import dylan.islet.Skyblock;
import dylan.islet.inventory.Bags;
import dylan.islet.inventory.Carry;
import dylan.islet.inventory.Commands;
import dylan.islet.inventory.CraftScreen;
import dylan.islet.inventory.Equipment;
import dylan.islet.inventory.Frame;
import dylan.islet.inventory.Inventories;
import dylan.islet.inventory.Locks;
import dylan.islet.inventory.Order;
import dylan.islet.inventory.Page;
import dylan.islet.inventory.Pickup;
import dylan.islet.inventory.Profile;
import dylan.islet.inventory.Saved;
import dylan.islet.inventory.StorageScreen;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.options.controls.KeyBindsScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.enchantment.Enchantments;

//the inventory with the crafting grid, the quick buttons, storage and sacks
public class InventoryTest implements FabricClientGameTest {
    private static final int LEFT = InputConstants.MOUSE_BUTTON_LEFT;
    private static final int RIGHT = InputConstants.MOUSE_BUTTON_RIGHT;
    private final int[] where = new int[4]; //left, top and the first inventory slot of the screen we left

    @Override
    public void runTest(ClientGameTestContext context) {
        if (!Replay.wanted(this)) return;
        Replay.inWorld(context, () -> {
            context.runOnClient(mc -> Profile.set("test-profile-a"));
            inventory(context);
            crafting(context);
            carrying(context);
            buttons(context);
            storage(context);
            sacks(context);
            persistence(context);
            staleStorage(context);
            transfer(context);
            keybinds(context);
        });
    }

    private void inventory(ClientGameTestContext context) {
        context.runOnClient(mc -> {
            give(mc);
            mc.gui.setScreen(new InventoryScreen(mc.player));
        });
        context.waitTicks(3);
        context.takeScreenshot("inv_unknown");
        hover(context, Frame.bauble(0));
        context.takeScreenshot("inv_unknown_tip");

        context.runOnClient(mc -> {
            Saved saved = Saved.current();
            List<ItemStack> menu = new ArrayList<>();
            for (int i = 0; i < 54; i++) menu.add(i % 9 == 1 && i > 9 && i < 45 ? Fake.named(Items.DIAMOND, "Gear " + i) : Fake.pane());
            menu.set(28, Fake.named(Items.STAINED_GLASS_PANE.red(), "Empty Gloves Slot"));
            Equipment.read("Your Equipment and Stats", menu, saved);
            check(saved.equipment[0].is(Items.DIAMOND) && saved.equipment[2].isEmpty(), "equipment slots shifted past an empty slot");
            menu.set(10, ItemStack.EMPTY);
            check(!Equipment.read("Stats & Equipment", menu, saved) && saved.equipment[0].is(Items.DIAMOND), "an incomplete menu cleared gear");
            menu.set(36, Fake.named(Items.DYE.lime(), "Slot 1: Equipped"));
            for (int i = 0; i < 4; i++) menu.set(9 * i, Fake.named(Items.EMERALD, "Worn " + i));
            check(Equipment.read("(1/2) Equipment Sets", menu, saved) && saved.equipment[3].is(Items.EMERALD), "the worn bracelet was not read");
            menu.set(36, Fake.named(Items.DYE.gray(), "Slot 1: Empty"));
            check(!Equipment.read("(2/2) Equipment Sets", menu, saved) && saved.equipment[3].is(Items.EMERALD), "a second wardrobe page erased the worn set");
            saved.pet = Fake.named(Items.BONE, "[Lvl 20] Iron Golem");
        });
        context.waitTicks(2);
        context.takeScreenshot("inv_gear");
        hover(context, Frame.pet());
        context.takeScreenshot("inv_pet_tip");
        hover(context, Frame.grid(4));
        context.takeScreenshot("inv_craft_tip");
        locks(context);

        context.runOnClient(mc -> {
            AbstractContainerScreen<?> screen = (AbstractContainerScreen<?>) mc.gui.screen();
            check(screen.leftPos + Frame.W <= mc.getWindow().getGuiScaledWidth(), "the panel is wider than the window");
        });
        context.getInput().resizeWindow(854, 480);
        context.waitTicks(3);
        context.takeScreenshot("inv_small");
        context.runOnClient(mc -> mc.options.guiScale().set(3));
        context.getInput().resizeWindow(1600, 900);
        context.waitTicks(3);
        context.takeScreenshot("inv_scale3");
        context.runOnClient(mc -> {
            mc.options.guiScale().set(2);
            Skyblock.set(false);
            mc.gui.setScreen(new InventoryScreen(mc.player));
        });
        context.waitTicks(3);
        context.takeScreenshot("inv_off");
        context.runOnClient(mc -> {
            Skyblock.set(true);
            mc.gui.setScreen(new InventoryScreen(mc.player));
        });
        context.waitTicks(2);
    }

    private void locks(ClientGameTestContext context) {
        context.runOnClient(mc -> {
            ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
            CompoundTag tag = new CompoundTag();
            tag.putString("uuid", "11111111-2222-3333-4444-555555555555");
            sword.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
            mc.player.getInventory().setItem(9, sword);
            mc.player.getInventory().setItem(10, new ItemStack(Items.COAL, 5));
            mc.player.getInventory().setItem(11, new ItemStack(Items.COAL, 5));
            Saved.current().lockedIds.clear();
            Saved.current().lockedSlots.clear();
            Locks.toggle(ItemStack.EMPTY, 9);
            check(Locks.locked(sword, 9), "a UUID bypassed a positional lock");
            Locks.toggle(sword, 9);
            check(!Locks.locked(sword, 9), "the positional lock could not be removed");
            Locks.toggle(sword, 9);
            var chest = new net.minecraft.world.SimpleContainer(sword.copy());
            check(Locks.locked(new net.minecraft.world.inventory.Slot(chest, 0, 0, 0)), "a UUID lock did not follow the item into storage");
            Locks.toggle(new ItemStack(Items.COAL), 10);
        });
        context.waitTicks(2);
        context.takeScreenshot("inv_locked");
        hover(context, Frame.bag(0));
        check(context, 9, 1, "a locked item was dropped");
        hover(context, Frame.bag(1));
        check(context, 10, 5, "the slot lock didnt hold");
        hover(context, Frame.bag(2));
        check(context, 11, 4, "q didnt drop from a slot that isnt locked");
    }

    //presses q right now and looks at what the client predicted, the server hasnt had its say yet
    private void check(ClientGameTestContext context, int slot, int count, String message) {
        context.runOnClient(mc -> {
            mc.gui.screen().keyPressed(new KeyEvent(mc.options.keyDrop.getDefaultKey().getValue(), 0, 0));
            check(mc.player.getInventory().getItem(slot).getCount() == count, message);
        });
    }

    //a press on the grid sends /craft once, the server menu takes the place and nothing moves
    private void crafting(ClientGameTestContext context) {
        context.runOnClient(mc -> {
            var screen = (AbstractContainerScreen<?>) mc.gui.screen();
            where[0] = screen.leftPos;
            where[1] = screen.topPos;
            where[2] = screen.getMenu().getSlot(9).x;
            where[3] = screen.getMenu().getSlot(36).y;
            Commands.sent = "";
            Commands.count = 0;
        });
        hover(context, Frame.grid(1));
        context.getInput().pressMouse(LEFT);
        context.waitTicks(1);
        context.getInput().pressMouse(LEFT);
        context.runOnClient(mc -> check(Commands.sent.equals("/craft") && Commands.count == 1, "the grid sent " + Commands.sent + " " + Commands.count + " times"));
        context.waitTicks(10);

        context.runOnClient(mc -> {
            ItemStack[] items = Fake.filled(54);
            for (int i = 0; i < 54; i++) items[i] = Fake.pane();
            for (int slot : new int[] {10, 11, 12, 19, 20, 21, 28, 29, 30}) items[slot] = ItemStack.EMPTY;
            items[10] = Fake.named(Items.IRON_INGOT, "Iron Ingot");
            items[11] = Fake.named(Items.IRON_INGOT, "Iron Ingot");
            items[12] = Fake.named(Items.IRON_INGOT, "Iron Ingot");
            items[20] = Fake.named(Items.STICK, "Stick");
            items[29] = Fake.named(Items.STICK, "Stick");
            items[23] = Fake.named(Items.IRON_PICKAXE, "Iron Pickaxe", "Recipe found");
            for (int i = 45; i < 54; i++) items[i] = Fake.named(Items.STAINED_GLASS_PANE.lime(), "Recipe Found");
            for (int slot : new int[] {16, 25, 34}) items[slot] = Fake.named(Items.STAINED_GLASS_PANE.red(), "Quick Crafting Slot");
            items[25] = Fake.named(Items.OAK_PLANKS, "Oak Planks");
            items[48] = Fake.named(Items.ARROW, "Go Back");
            items[49] = Fake.named(Items.BARRIER, "Close");
            Fake.open(mc, 6, "Craft Item", items);
        });
        context.waitTicks(3);
        context.takeScreenshot("craft_live");
        context.runOnClient(mc -> {
            var screen = mc.gui.screen();
            check(screen instanceof CraftScreen, "the server menu didnt become our screen: " + screen);
            var craft = (CraftScreen) screen;
            check(craft.leftPos == where[0] && craft.topPos == where[1], "the panel moved when the menu came in");
            check(craft.getMenu().getSlot(54).x == where[2] && craft.getMenu().getSlot(54 + 27).y == where[3], "the inventory moved when the menu came in");
        });
        hover(context, Frame.output());
        context.takeScreenshot("craft_tip");
        hover(context, Frame.armor(1));
        context.takeScreenshot("craft_armor_tip");

        context.getInput().pressMouse(LEFT);
        context.waitTicks(3);
        context.runOnClient(mc -> {
            check(mc.gui.screen() instanceof InventoryScreen, "the armor press didnt go back to the inventory: " + mc.gui.screen());
            var screen = (AbstractContainerScreen<?>) mc.gui.screen();
            check(screen.leftPos == where[0] && screen.topPos == where[1], "the panel moved on the way back");
            check(!mc.mouseHandler.isMouseGrabbed(), "the mouse got grabbed and put back in the middle");
            check(mc.player.containerMenu == mc.player.inventoryMenu, "the server menu is still ours");
        });
        context.takeScreenshot("craft_back");
    }

    //something on the mouse and no room: nothing is sent and the screen says why
    private void carrying(ClientGameTestContext context) {
        context.runOnClient(mc -> {
            for (int i = 0; i < 36; i++) mc.player.getInventory().setItem(i, new ItemStack(Items.COBBLESTONE, 64));
            mc.player.inventoryMenu.setCarried(new ItemStack(Items.DIAMOND, 3));
            Commands.sent = "";
        });
        context.waitTicks(10);
        hover(context, Frame.grid(0));
        context.getInput().pressMouse(LEFT);
        context.waitTicks(2);
        context.takeScreenshot("craft_noroom");
        hoverButton(context, "auction");
        context.getInput().pressMouse(LEFT);
        context.runOnClient(mc -> {
            check(Commands.sent.isEmpty(), "a command went out with a full hand and no room: " + Commands.sent);
            check(mc.player.inventoryMenu.getCarried().getCount() == 3, "releasing over the tab dropped the diamonds");
            mc.player.getInventory().setItem(20, new ItemStack(Items.COBBLESTONE, 63));
            mc.player.inventoryMenu.setCarried(new ItemStack(Items.COBBLESTONE, 10));
            check(!Carry.allows(mc), "one free position on a stack cannot fit ten");
            mc.player.getInventory().setItem(21, new ItemStack(Items.COBBLESTONE, 55));
            check(Carry.allows(mc), "ten items should fit across two partial stacks");
        });
        hover(context, Frame.grid(0));
        context.waitTicks(10);
        context.getInput().pressMouse(LEFT);
        context.runOnClient(mc -> {
            check(Commands.sent.equals("/craft"), "the item fits on a stack, /craft should go: " + Commands.sent);
            mc.player.inventoryMenu.setCarried(ItemStack.EMPTY);
            give(mc);
            mc.gui.setScreen(new InventoryScreen(mc.player));
        });
        context.waitTicks(25);
    }

    private void buttons(ClientGameTestContext context) {
        context.runOnClient(mc -> {
            Order.reset();
            mc.gui.setScreen(new InventoryScreen(mc.player));
        });
        context.waitTicks(2);
        context.takeScreenshot("buttons");
        context.runOnClient(mc -> {
            if (Order.hidden(Commands.find("guide"))) Order.toggle(Commands.find("guide"));
        });
        hoverButton(context, "guide");
        context.getInput().pressMouse(LEFT);
        context.runOnClient(mc -> {
            check(mc.gui.screen() instanceof dylan.islet.guide.GuideScreen, "guide did not open locally");
            mc.gui.screen().onClose();
            check(mc.gui.screen() instanceof InventoryScreen, "guide did not return to inventory");
        });
        hoverButton(context, "quests");
        context.getInput().pressMouse(LEFT);
        context.runOnClient(mc -> {
            check(mc.gui.screen() instanceof dylan.islet.quests.QuestScreen, "quests did not open locally");
            mc.gui.screen().onClose();
            check(mc.gui.screen() instanceof InventoryScreen, "closing quests did not restore the inventory");
        });
        context.runOnClient(mc -> {
            var sack = Bags.sacks(mc.player.getInventory());
            check(sack.size() == 3 && sack.get(0).slot() == 12 && sack.get(1).slot() == 10, "the sacks came out in the wrong order");
        });
        hoverButton(context, "sacks");
        context.takeScreenshot("buttons_sacks");
        context.getInput().pressMouse(LEFT);
        context.runOnClient(mc -> check(Commands.sent.equals("sack 12"), "the sacks button sent " + Commands.sent));
        context.waitTicks(10);

        hoverButton(context, "auction");
        context.takeScreenshot("buttons_tip");
        context.getInput().pressMouse(RIGHT);
        context.waitTicks(2);
        context.takeScreenshot("buttons_edit");

        //a drag moves a button, a click shows or hides it
        int before = Order.all().size();
        hoverButton(context, "bazaar");
        context.getInput().holdMouse(LEFT);
        hoverButton(context, "menu");
        context.getInput().releaseMouse(LEFT);
        context.runOnClient(mc -> check(Order.all().get(0).id().equals("bazaar") && Order.all().size() == before, "the drag didnt move the button"));
        hoverButton(context, "quiver");
        context.getInput().pressMouse(LEFT);
        context.runOnClient(mc -> check(Order.shown().stream().anyMatch(entry -> entry.id().equals("quiver")), "the click didnt show the quiver"));
        context.waitTicks(2);
        context.takeScreenshot("buttons_edit_changed");
        context.runOnClient(mc -> Order.reset());
        context.runOnClient(mc -> mc.gui.setScreen(null));
    }

    private void storage(ClientGameTestContext context) {
        context.runOnClient(mc -> mc.gui.setScreen(null));
        Replay.open(context, "storage");
        context.takeScreenshot("storage_menu");
        Replay.open(context, "ender_chest");
        context.takeScreenshot("ender_live");
        context.runOnClient(mc -> backpack(mc));
        context.waitTicks(10);
        context.takeScreenshot("backpack_live");
        Replay.open(context, "ender_chest");
        context.takeScreenshot("ender_with_backpack");
        hover(context, 90, 100);
        context.getInput().scroll(-14);
        context.waitTicks(2);
        context.takeScreenshot("ender_scrolled");

        //a press anywhere on a page that isnt open opens it, once
        context.runOnClient(mc -> Commands.sent = "");
        hover(context, 9 + 60, 19 + 58 + 13 + 40);
        context.takeScreenshot("ender_saved_tip");
        context.waitTicks(10);
        ItemStack[] wanted = new ItemStack[1];
        context.runOnClient(mc -> {
            wanted[0] = ((StorageScreen) mc.gui.screen()).hoveredStack().copy();
            Commands.count = 0;
        });
        context.getInput().pressMouse(LEFT);
        context.getInput().pressMouse(LEFT);
        context.runOnClient(mc -> {
            check(Commands.sent.equals("/bp 1") && Commands.count == 1, "pressing a saved page sent " + Commands.count + " " + Commands.sent);
            check(!wanted[0].isEmpty(), "the test points at nothing");
            var storage = (StorageScreen) mc.gui.screen();
            check(ItemStack.matches(storage.cursorPreview(ItemStack.EMPTY), wanted[0]) && storage.getMenu().getCarried().isEmpty(),
                "preview must be immediate and leave real slots alone");
            double mx = mc.mouseHandler.xpos(), my = mc.mouseHandler.ypos();
            mc.player.connection.handleContainerClose(new net.minecraft.network.protocol.game.ClientboundContainerClosePacket(storage.getMenu().containerId));
            check(StorageScreen.shown(mc.gui.screen()) == storage, "lost the storage view between packets");
            check(mc.mouseHandler.xpos() == mx && mc.mouseHandler.ypos() == my, "server close recentered the mouse");
        });
        context.waitTicks(2);
        context.takeScreenshot("storage_waiting");

        //the page we pressed comes in empty first, what we remember of it stays visible
        context.runOnClient(mc -> {
            Fake.openEmpty(mc, 4, "Medium Backpack (Slot #1)");
        });
        hover(context, 130, 150);
        context.waitTicks(10);
        context.runOnClient(mc -> check(Saved.current().pages.get("bp1").stream().anyMatch(stack -> ItemStack.matches(stack, wanted[0])), "a delayed menu erased the saved page"));
        context.takeScreenshot("storage_arriving");
        context.runOnClient(mc -> {
            Fake.fill(mc, 4, backpackItems());
            check(!mc.mouseHandler.isMouseGrabbed(), "the mouse jumped while a page opened");
        });
        context.waitTicks(3);
        context.takeScreenshot("storage_arrived");
        //The first press takes the item as soon as it arrives. Repeated presses do not replace it.
        context.runOnClient(mc -> {
            ItemStack carried = mc.player.containerMenu.getCarried();
            check(ItemStack.matches(carried, wanted[0]), "wanted " + wanted[0] + " on the mouse, got " + carried);
            mc.player.containerMenu.setCarried(ItemStack.EMPTY);
        });

        pointing(context);
        Replay.open(context, "ender_chest");
        hover(context, 118 + 30, 10);
        context.getInput().pressMouse(LEFT);
        context.getInput().typeChars("dia");
        context.waitTicks(2);
        context.takeScreenshot("ender_search");
        wardrobe(context);
        small(context);
        context.runOnClient(mc -> mc.gui.setScreen(null));
    }

    //pointing is off until the player turns it on. the wheel never opens anything
    private void pointing(ClientGameTestContext context) {
        Replay.open(context, "ender_chest");
        context.runOnClient(mc -> Commands.sent = "");
        hover(context, 9 + 60, 19 + 58 + 13 + 40);
        context.waitTicks(20);
        context.runOnClient(mc -> check(Commands.sent.isEmpty(), "resting the mouse sent " + Commands.sent + " with the setting off"));

        context.runOnClient(mc -> Inventories.storage.openByPointing = true);
        context.getInput().scroll(-1);
        context.waitTicks(20);
        context.runOnClient(mc -> check(Commands.sent.isEmpty(), "the wheel sent " + Commands.sent));
        context.getInput().moveCursor(6, 0);
        context.waitTicks(3);
        context.takeScreenshot("storage_pointing");
        context.waitTicks(12);
        context.runOnClient(mc -> {
            check(!Commands.sent.isEmpty(), "pointing didnt open the page");
            Inventories.storage.openByPointing = false;
        });
        context.waitTicks(10);
    }

    //a small window and gui scale 3, where things are tightest
    private void small(ClientGameTestContext context) {
        context.getInput().resizeWindow(854, 480);
        Replay.open(context, "ender_chest");
        context.takeScreenshot("ender_small");
        context.runOnClient(mc -> mc.gui.setScreen(null));
        context.runOnClient(mc -> mc.options.guiScale().set(3));
        context.getInput().resizeWindow(1600, 900);
        Replay.open(context, "ender_chest");
        context.takeScreenshot("ender_scale3");
        context.runOnClient(mc -> {
            mc.gui.setScreen(null);
            mc.options.guiScale().set(2);
        });
        context.getInput().resizeWindow(1600, 900);
    }

    //the number keys of the wardrobe click the button of that set
    private void wardrobe(ClientGameTestContext context) {
        Replay.open(context, "equipment_sets");
        context.takeScreenshot("wearing_equipment");
        context.runOnClient(mc -> check(dylan.islet.inventory.Tabs.areas((AbstractContainerScreen<?>) mc.gui.screen()).size() > 1, "missing worn gear panel"));
        Replay.open(context, "armor_sets");
        context.runOnClient(mc -> {
            var screen = mc.gui.screen();
            check(screen.keyPressed(new KeyEvent(InputConstants.KEY_3, 0, 0)), "key 3 wasnt taken by the wardrobe");
            check(screen.keyPressed(new KeyEvent(InputConstants.KEY_NUMPAD3, 0, 0)), "keypad 3 wasnt taken by the wardrobe");
            check(mc.player.containerMenu.getCarried().isEmpty(), "wardrobe picked up the button");
            mc.player.getInventory().setItem(11, new ItemStack(Items.COAL));
            Fake.open(mc, 4, "(1/3) Armor Sets", Fake.filled(36));
            mc.gui.screen().keyPressed(new KeyEvent(InputConstants.KEY_3, 0, 0));
            check(mc.player.containerMenu.getCarried().isEmpty(), "a short wardrobe clicked the inventory");
        });
    }

    private void backpack(Minecraft mc) {
        Fake.open(mc, 4, "Medium Backpack (Slot #1)", backpackItems());
    }

    private ItemStack[] backpackItems() {
        ItemStack[] items = Fake.filled(36);
        for (int i = 0; i < 9; i++) items[i] = Fake.pane();
        items[0] = Fake.named(Items.BARRIER, "Close");
        items[1] = Fake.named(Items.ARROW, "Back");
        items[9] = Fake.named(Items.DIAMOND, "Diamond");
        items[10] = new ItemStack(Items.IRON_INGOT, 12);
        items[12] = Fake.named(Items.COD, "Raw Fish");
        return items;
    }

    private void sacks(ClientGameTestContext context) {
        context.runOnClient(mc -> {
            give(mc);
            ItemStack[] items = Fake.filled(54);
            for (int i = 0; i < 54; i++) items[i] = Fake.pane();
            String[] names = {"Cobblestone", "Coal", "Iron Ingot", "Gold Ingot", "Diamond", "Emerald", "Lapis Lazuli", "Redstone Dust", "Obsidian", "Sand", "Gravel", "End Stone", "Flint", "Copper Ingot"};
            Item[] things = {Items.COBBLESTONE, Items.COAL, Items.IRON_INGOT, Items.GOLD_INGOT, Items.DIAMOND, Items.EMERALD, Items.LAPIS_LAZULI, Items.REDSTONE, Items.OBSIDIAN, Items.SAND, Items.GRAVEL, Items.END_STONE, Items.FLINT, Items.COPPER_INGOT};
            long[] stored = {28183, 0, 1_234_567, 950, 20160, 20000, 640, 18500, 3, 77, 5600, 0, 12, 20159};
            for (int i = 0; i < names.length; i++) {
                int slot = 10 + i + (i > 6 ? 2 : 0);
                items[slot] = Fake.named(things[i], names[i], "Stored: " + String.format("%,d", stored[i]) + "/" + (i == 2 ? "2.2M" : "20,160"));
            }
            items[48] = Fake.named(Items.ARROW, "Go Back");
            items[49] = Fake.named(Items.BARRIER, "Close");
            items[53] = Fake.named(Items.ARROW, "Next Page");
            items[45] = Fake.named(Items.ARROW, "Previous Page");
            Fake.open(mc, 6, "Mining Sack", items);
        });
        context.waitTicks(10);
        context.takeScreenshot("sack_mining");
        hover(context, 10 + 5 + 26, 46 + 10 + 40);
        context.takeScreenshot("sack_hover");

        context.runOnClient(mc -> {
            ItemStack[] items = Fake.filled(54);
            for (int i = 0; i < 54; i++) items[i] = Fake.pane();
            String[] gems = {"Ruby", "Amber", "Sapphire", "Jade", "Amethyst", "Topaz", "Jasper", "Opal", "Onyx", "Aquamarine"};
            for (int i = 0; i < gems.length; i++) {
                items[10 + i + (i > 6 ? 2 : 0)] = Fake.named(i % 2 == 0 ? Items.EMERALD : Items.DIAMOND, gems[i] + " Gemstones", "Rough: " + (78_999 - i * 7000) + " (78,999)", "Flawed: " + (604 + i * 913) + " (48,320)", "Fine: " + (35 + i * 4) + " (224,000)");
            }
            items[49] = Fake.named(Items.BARRIER, "Close");
            Fake.open(mc, 6, "Gemstone Sack", items);
        });
        context.waitTicks(10);
        context.takeScreenshot("sack_gemstone");

        context.runOnClient(mc -> {
            ItemStack[] items = Fake.filled(54);
            for (int i = 0; i < 54; i++) items[i] = Fake.pane();
            String[] runes = {"Bite Rune", "Spark Rune", "Snow Rune", "Zap Rune"};
            for (int i = 0; i < runes.length; i++) items[11 + i * 2] = Fake.named(Items.MUSIC_DISC_CAT, runes[i], "I: " + (12 + i) + "/1,000", "II: " + (3 + i) + "/1,000", "III: " + i + "/1,000");
            items[49] = Fake.named(Items.BARRIER, "Close");
            Fake.open(mc, 6, "Runes Sack", items);
        });
        context.waitTicks(10);
        context.takeScreenshot("sack_runes");

        context.runOnClient(mc -> {
            ItemStack[] items = Fake.filled(36);
            for (int i = 0; i < 36; i++) items[i] = Fake.pane();
            items[10] = Fake.named(Items.CHEST, "Mining Sack", "Click to open");
            items[11] = Fake.named(Items.CHEST, "Farming Sack", "Click to open");
            items[31] = Fake.named(Items.BARRIER, "Close");
            Fake.open(mc, 4, "Sack of Sacks", items);
        });
        context.waitTicks(10);
        context.takeScreenshot("sack_of_sacks");

        //the beginner sack on its own, no row to pick from
        context.runOnClient(mc -> {
            for (int i = 0; i < 36; i++) mc.player.getInventory().setItem(i, ItemStack.EMPTY);
            mc.player.getInventory().setItem(9, sack("BEGINNER_MINING_SACK", "Beginner Mining Sack", "20,160"));
            ItemStack[] items = Fake.filled(54);
            for (int i = 0; i < 54; i++) items[i] = Fake.pane();
            items[10] = Fake.named(Items.LAPIS_LAZULI, "Lapis Lazuli", "Stored: 640/20,160");
            items[11] = Fake.named(Items.COAL, "Coal", "Stored: 0/20,160");
            items[12] = Fake.named(Items.COBBLESTONE, "Cobblestone", "Stored: 20,160/20,160");
            items[49] = Fake.named(Items.BARRIER, "Close");
            Fake.open(mc, 6, "Mining Sack", items);
        });
        context.waitTicks(10);
        context.takeScreenshot("sack_beginner");
        context.getInput().resizeWindow(854, 480);
        context.waitTicks(3);
        context.takeScreenshot("sack_small");
        context.getInput().resizeWindow(1600, 900);
        context.runOnClient(mc -> mc.gui.setScreen(null));
    }

    //three sacks, an ink sac that isnt one, a pet, tools and a few things
    private void give(Minecraft mc) {
        var inventory = mc.player.getInventory();
        for (int i = 0; i < 36; i++) inventory.setItem(i, ItemStack.EMPTY);
        inventory.setItem(0, Fake.named(Items.IRON_SWORD, "Iron Sword"));
        inventory.setItem(1, Fake.named(Items.IRON_PICKAXE, "Iron Pickaxe"));
        inventory.setItem(2, Fake.named(Items.BOW, "Bow"));
        inventory.setItem(8, Fake.named(Items.NETHER_STAR, "SkyBlock Menu"));
        inventory.setItem(9, new ItemStack(Items.COAL, 32));
        inventory.setItem(10, sack("MEDIUM_MINING_SACK", "Medium Mining Sack", "10,080"));
        inventory.setItem(11, Fake.named(Items.INK_SAC, "Ink Sac").copyWithCount(5));
        inventory.setItem(12, sack("LARGE_MINING_SACK", "Large Mining Sack", "30,240"));
        inventory.setItem(13, sack("BEGINNER_MINING_SACK", "Beginner Mining Sack", "5,040"));
        inventory.setItem(14, new ItemStack(Items.OAK_LOG, 64));
        inventory.setItem(20, new ItemStack(Items.IRON_INGOT, 17));
        inventory.setItem(22, new ItemStack(Items.STICK, 6));
        mc.player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new ItemStack(Items.DIAMOND_HELMET));
        mc.player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, new ItemStack(Items.DIAMOND_CHESTPLATE));
        mc.player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.LEGS, new ItemStack(Items.IRON_LEGGINGS));
        mc.player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.FEET, new ItemStack(Items.GOLDEN_BOOTS));
    }

    private static ItemStack sack(String id, String name, String capacity) {
        ItemStack stack = Fake.named(Items.PLAYER_HEAD, name, "Capacity: " + capacity + " of each item", "", "Right Click to open!");
        CompoundTag tag = new CompoundTag();
        tag.putString("id", id);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        return stack;
    }

    //the Islet group at the end of the controls screen
    private void keybinds(ClientGameTestContext context) {
        context.runOnClient(mc -> {
            check(net.minecraft.client.KeyMapping.get("key.islet.chat").getDefaultKey().getValue() == InputConstants.KEY_APOSTROPHE, "chat key missing");
            var key = net.minecraft.client.KeyMapping.get("key.islet.backpack9");
            check(key != null && key.isUnbound() && key.getCategory().equals(Islet.KEYS), "the backpack 9 key is missing or bound");
            check(net.minecraft.client.KeyMapping.get("key.islet.recipe") != null && net.minecraft.client.KeyMapping.get("key.islet.lock") != null, "recipe or lock key missing");
            for (var entry : Commands.all()) check(entry.count() > 0 || net.minecraft.client.KeyMapping.get("key.islet." + entry.id()) != null, "no key for " + entry.id());
            mc.gui.setScreen(new KeyBindsScreen(null, mc.options));
        });
        context.waitTicks(3);
        context.getInput().setCursorPos(800, 400);
        for (int i = 0; i < 12; i++) context.getInput().scroll(-100);
        context.waitTicks(3);
        context.takeScreenshot("keybinds");
        context.runOnClient(mc -> mc.gui.setScreen(null));
    }

    private void persistence(ClientGameTestContext context) {
        context.runOnClient(mc -> {
            //a popup hides this line, the profile still has to hear it
            mc.gui.chatListener().handleSystemMessage(net.minecraft.network.chat.Component.literal("§7Profile ID: 00000000-aaaa-bbbb-cccc-000000000000"), true);
            check(Profile.id().startsWith("00000000-aaaa"), "the profile never heard its id");
            Profile.set("test-profile-a");
            Saved first = Saved.current();
            check(first.pages.containsKey("ec1") && first.sacks.containsKey("Mining Sack"), "nothing was remembered");
            first.touch();
            first.save();

            Saved again = Saved.load("test-profile-a");
            Saved partial = new Saved("");
            var data = com.google.gson.JsonParser.parseString("""
                {"equipment":false, "pages":{"ec1":null,"ec2":[{}]}, "sacks":{"Bad":null},
                 "layout":[{},{"key":"x","name":"Bad","slots":18,"state":"open"},{"key":"bp2","name":"Bag","slots":18,"state":"open"}],
                 "lockedSlots":[null,-1,40,9,4294967306],"lockedIds":[null,"sword"],"scroll":1e99999999999}
                """).getAsJsonObject();
            partial.fromJson(data, mc.level.registryAccess().createSerializationContext(com.mojang.serialization.JsonOps.INSTANCE));
            check(partial.layout.size() == 1 && partial.layout.getFirst().key().equals("bp2") && partial.pages.containsKey("ec2"), "corruption spread to valid storage entries");
            check(partial.lockedSlots.equals(java.util.Set.of(9, 40)) && partial.lockedIds.contains("sword"), "damaged metadata disabled valid locks");
            check(again.pages.get("ec1").size() == first.pages.get("ec1").size(), "pages came back different");
            check(again.sacks.get("Mining Sack").get("Cobblestone") == 20160 || again.sacks.get("Mining Sack").get("Cobblestone") == 28183, "sack amount lost");
            check(again.equipmentKnown && !again.equipment[0].isEmpty(), "equipment lost");

            Profile.set("test-profile-b");
            check(Saved.current().pages.isEmpty() && !Saved.current().equipmentKnown, "profile b saw profile a");
            Profile.set("test-profile-a");

            java.nio.file.Path file = Saved.file("test-profile-a");
            dylan.islet.Settings.write(file, "{ this is not json");
            Saved broken = Saved.load("test-profile-a");
            check(broken.pages.isEmpty(), "corrupt file gave data");
            check(java.nio.file.Files.exists(file.resolveSibling("test-profile-a.json.bak")), "no backup of the corrupt file");
            Saved.use(again);
            again.touch();
            again.save();

            //the next server has other enchantments, saving an item from the last one used to crash
            var other = net.minecraft.data.registries.VanillaRegistries.createWorldLookup();
            ItemStack pick = new ItemStack(Items.DIAMOND_PICKAXE);
            pick.enchant(mc.level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.EFFICIENCY), 5);
            again.pages.put("old", List.of(pick));
            ItemStack after = again.moved(other).pages.get("old").get(0);
            check(after.getEnchantments().getLevel(other.lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.EFFICIENCY)) == 5, "an item got lost between servers");
            again.pages.put("old", List.of(after));
            again.touch();
            again.save();
            again.pages.remove("old");
        });
    }

    private void staleStorage(ClientGameTestContext context) {
        context.waitTicks(10);
        context.runOnClient(mc -> {
            Profile.set("");
            Saved saved = Saved.current();
            saved.layout.add(new Page("bp1", "Backpack", 27, Page.OPEN));
            var old = Fake.filled(27);
            old[20] = new ItemStack(Items.DIAMOND);
            saved.pages.put("bp1", List.of(old));
            mc.player.getInventory().setItem(20, old[20].copy());
            Fake.openEmpty(mc, 6, "Storage");
            var screen = (StorageScreen) mc.gui.screen();
            var click = new MouseButtonEvent(screen.leftPos + 9 + 2 * 18 + 8, screen.topPos + 19 + 13 + 2 * 18 + 8, new MouseButtonInfo(LEFT, 0));
            Commands.sent = "";
            screen.mouseClicked(click, false);
            screen.mouseClicked(click, true);
            check(Commands.sent.equals("/bp 1"), "saved page did not open");
            //The old index now addresses inventory slot 20, which holds an identical item.
            var smaller = Fake.filled(18);
            smaller[0] = Fake.named(Items.BARRIER, "Close");
            Fake.open(mc, 2, "Small Backpack (Slot #1)", smaller);
        });
        context.waitTicks(2);
        context.runOnClient(mc -> {
            check(mc.player.containerMenu.getCarried().isEmpty() && mc.player.getInventory().getItem(20).is(Items.DIAMOND), "a queued click escaped a smaller backpack");
            Profile.set("");
            mc.gui.setScreen(null);
            check(Saved.current().pages.isEmpty(), "closing the old menu copied pages into another session");
        });
    }

    private static void click(AbstractContainerScreen<?> screen, int x, int y, int button) {
        var event = new MouseButtonEvent(screen.leftPos + x + 8, screen.topPos + y + 8, new MouseButtonInfo(button, 0));
        screen.mouseClicked(event, false);
        screen.mouseReleased(event);
    }

    private void transfer(ClientGameTestContext context) {
        context.waitTicks(10);
        context.runOnClient(mc -> {
            mc.player.containerMenu = mc.player.inventoryMenu;
            mc.player.inventoryMenu.setCarried(ItemStack.EMPTY);
            give(mc);
            var inv = new InventoryScreen(mc.player);
            mc.gui.setScreen(inv);
            dylan.islet.inventory.InventoryLook.place(inv, true);
            for (int i = 0; i < 9; i++) {
                int[] p = Frame.grid(i);
                check(Frame.at(0, 0, p[0], p[1], false).index() == i, "incorrect grid cell " + i);
            }
            click(inv, Frame.bag(5)[0], Frame.bag(5)[1], RIGHT);
            click(inv, Frame.bag(6)[0], Frame.bag(6)[1], LEFT);
            check(mc.player.getInventory().getItem(14).getCount() == 32 && mc.player.getInventory().getItem(15).getCount() == 32
                && inv.getMenu().getCarried().isEmpty(), "ordinary split-stack inventory movement changed");
            click(inv, Frame.bag(0)[0], Frame.bag(0)[1], LEFT);
            check(Pickup.current(inv) != null && mc.player.getInventory().getItem(9).getCount() == 32, "pickup left its slot before destination was known");
            click(inv, Frame.grid(7)[0], Frame.grid(7)[1], RIGHT);
            mc.player.connection.handleContainerClose(new net.minecraft.network.protocol.game.ClientboundContainerClosePacket(inv.getMenu().containerId));
            check(mc.gui.screen() == inv && Pickup.current(inv) != null, "crafting lost the selection across a server close");
            Fake.openEmpty(mc, 6, "Craft Item");
            var craft = mc.player.containerMenu;
            check(craft.getCarried().isEmpty(), "pickup ran before the live crafting sync");
            var contents = Fake.filled(54);
            contents[45] = Fake.named(Items.STAINED_GLASS_PANE.red(), "Recipe");
            Fake.fill(mc, 6, contents);
            check(craft.getSlot(29).getItem().is(Items.COAL) && craft.getSlot(29).getItem().getCount() == 1
                && craft.getCarried().getCount() == 31, "right click did not put one coal into the correct grid cell");
            craft.setCarried(ItemStack.EMPTY);
            mc.gui.setScreen(null);
        });
        context.waitTicks(10);
        context.runOnClient(mc -> {
            mc.player.containerMenu = mc.player.inventoryMenu;
            mc.player.inventoryMenu.setCarried(ItemStack.EMPTY);
            give(mc);
            var inv = new InventoryScreen(mc.player);
            mc.gui.setScreen(inv);
            dylan.islet.inventory.InventoryLook.place(inv, true);
            click(inv, Frame.bag(0)[0], Frame.bag(0)[1], LEFT);
            check(Commands.run(Commands.find("storage")), "selected stack blocked the storage shortcut");
            mc.player.connection.handleContainerClose(new net.minecraft.network.protocol.game.ClientboundContainerClosePacket(inv.getMenu().containerId));
            Fake.openEmpty(mc, 6, "Storage");
            var storage = (StorageScreen) mc.gui.screen();
            check(Pickup.current(storage) != null && mc.player.containerMenu.getCarried().isEmpty(), "local selection lost entering storage");
            storage.getMenu().setCarried(new ItemStack(Items.DIAMOND));
            check(!Commands.run(Commands.find("enderchest")) && storage.getMenu().getCarried().is(Items.DIAMOND), "changed page with a real cursor stack");
            storage.getMenu().setCarried(ItemStack.EMPTY);
            mc.gui.setScreen(null);
        });
        for (String change : List.of("none", "destination", "source", "during gap", "before fill")) {
            context.waitTicks(10);
            context.runOnClient(mc -> {
                Profile.set("");
                Saved.current().layout.add(new Page("bp1", "Backpack", 27, Page.OPEN));
                give(mc);
                Fake.openEmpty(mc, 6, "Storage");
                var page = (StorageScreen) mc.gui.screen();
                var slot = page.getMenu().getSlot(54);
                click(page, slot.x, slot.y, LEFT);
                boolean delayed = change.equals("during gap") || change.equals("before fill");
                click(page, 9 + 2 * 18, delayed ? 19 : 19 + 13, LEFT);
                mc.player.connection.handleContainerClose(new net.minecraft.network.protocol.game.ClientboundContainerClosePacket(page.getMenu().containerId));
                check(mc.gui.screen() != null, "storage flashed closed during page change");
                if (change.equals("during gap")) mc.gui.screen().mouseClicked(new MouseButtonEvent(page.leftPos + 9 + 2 * 18 + 8,
                    page.topPos + 19 + 13 + 8, new MouseButtonInfo(LEFT, 0)), false);
                Fake.openEmpty(mc, 4, "Medium Backpack (Slot #1)");
                if (change.equals("before fill")) click((StorageScreen) mc.gui.screen(), 9 + 2 * 18, 19 + 13, LEFT);
                var items = backpackItems();
                if (change.equals("destination")) items[11] = new ItemStack(Items.DIAMOND);
                if (change.equals("source")) mc.player.getInventory().setItem(9, new ItemStack(Items.COAL, 31));
                Fake.fill(mc, 4, items);
                var live = mc.player.containerMenu;
                check(live.getCarried().isEmpty(), "deposit left an unexpected stack on the cursor");
                if (change.equals("destination")) check(live.getSlot(11).getItem().is(Items.DIAMOND) && mc.player.getInventory().getItem(9).getCount() == 32, "changed destination was overwritten");
                else if (change.equals("source")) check(!live.getSlot(11).hasItem() && mc.player.getInventory().getItem(9).getCount() == 31, "changed source was moved");
                else check(live.getSlot(11).getItem().getCount() == 32 && mc.player.getInventory().getItem(9).isEmpty(), "deposit needed another click after server close");
                mc.gui.setScreen(null);
            });
        }
    }

    private static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }

    private void hover(ClientGameTestContext context, int[] spot) {
        hover(context, spot[0] + 8, spot[1] + 8);
    }

    private void hover(ClientGameTestContext context, int x, int y) {
        double[] spot = new double[2];
        context.runOnClient(mc -> {
            var screen = (AbstractContainerScreen<?>) mc.gui.screen();
            double scale = mc.getWindow().getGuiScale();
            spot[0] = (screen.leftPos + x) * scale;
            spot[1] = (screen.topPos + y) * scale;
        });
        context.getInput().setCursorPos(spot[0], spot[1]);
        context.waitTicks(2);
    }

    //the middle of a quick button, found the same way the screen lays them out
    private void hoverButton(ClientGameTestContext context, String id) {
        double[] spot = new double[2];
        context.runOnClient(mc -> {
            var screen = (AbstractContainerScreen<?>) mc.gui.screen();
            var found = dylan.islet.inventory.Tabs.center(screen, id);
            check(found != null, "no button " + id);
            double scale = mc.getWindow().getGuiScale();
            spot[0] = found[0] * scale;
            spot[1] = found[1] * scale;
        });
        context.getInput().setCursorPos(spot[0], spot[1]);
        context.waitTicks(2);
    }
}
