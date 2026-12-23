package dylan.islet.test;

import com.mojang.blaze3d.platform.InputConstants;
import dylan.islet.Skyblock;
import dylan.islet.menus.MenuScreen;
import dylan.islet.menus.SkiffScreen;
import dylan.islet.quests.QuestScreen;
import dylan.islet.quests.Quests;
import dylan.islet.ui.WindowEditor;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.AbstractSignEditScreen;
import net.minecraft.client.gui.screens.inventory.SignEditScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundContainerClosePacket;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.block.entity.SignTextSlot;

//pictures of every saved and made up menu in the revamped screens, big window and small one
public class MenusTest implements FabricClientGameTest {
    private static final List<String> MENUS = List.of(
        "skyblock_menu", "craft_item", "pets", "armor_sets", "equipment_sets", "your_skills", "collections", "recipe_book", "storage", "wheat_minion",
        "auction_house", "auction_browser", "auction_browser_last", "auction_view", "auction_bids", "auction_manage", "auction_create", "confirm_purchase",
        "bazaar", "bazaar_category", "bazaar_product", "bazaar_order", "bazaar_orders", "bazaar_confirm",
        "bank", "bank_choice", "personal_bank", "shop_farm", "shop_weapons", "shop_alchemist", "trades", "loadouts", "fast_travel", "lift", "chapter", "anvil", "reforge", "enchant",
        "slayer", "slayer_boss", "bestiary", "skyblock_levels", "calendar", "profile_management", "community_shop", "museum",
        "accessory_bag", "quiver", "potion_bag", "fishing_bag", "crafted_minions", "collection_page", "recipe_view", "forge", "heart_of_the_mountain",
        "unknown_few", "unknown_many", "fake_anvil", "fake_bazaar");
    private static final List<String> SMALL = List.of("skyblock_menu", "auction_browser", "bazaar_product", "bank", "shop_farm", "anvil", "enchant", "heart_of_the_mountain", "unknown_many", "accessory_bag");

    @Override
    public void runTest(ClientGameTestContext context) {
        if (!Replay.wanted(this)) return;
        Replay.inWorld(context, () -> {
            context.runOnClient(mc -> purse(5000000));
            for (String menu : MENUS) {
                int coins = menu.startsWith("shop") || menu.equals("trades") ? 100 : 5000000;
                context.runOnClient(mc -> purse(coins));
                Replay.open(context, menu);
                context.getInput().setCursorPos(5, 5);
                context.waitTicks(1);
                context.takeScreenshot(menu);
            }
            longer(context);
            ghost(context);
            search(context);
            auctionSearch(context);
            milestones(context);
            context.runOnClient(mc -> {
                var editor = new WindowEditor(null);
                mc.gui.setScreen(editor);
                for (int i = 0; i < 4; i++) editor.mouseScrolled(0, 0, 0, -1);
            });
            context.waitTicks(2);
            context.getInput().setCursorPos(800, 450);
            context.getInput().holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
            context.getInput().setCursorPos(936, 392);
            context.waitTicks(3);
            context.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
            context.takeScreenshot("window_editor");
            quests(context);
            context.takeScreenshot("scaled_menu");
            context.runOnClient(mc -> mc.gui.setScreen(new WindowEditor(null)));
            context.getInput().setCursorPos(696, 870);
            context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            context.waitTicks(2);
            Replay.open(context, "skyblock_menu");
            context.getInput().setCursorPos(790, 330);
            context.waitTicks(2);
            context.takeScreenshot("hover_skyblock_menu");
            context.getInput().resizeWindow(854, 480);
            context.waitTicks(5);
            for (String menu : SMALL) {
                Replay.open(context, menu);
                context.getInput().setCursorPos(5, 5);
                context.waitTicks(1);
                context.takeScreenshot("small_" + menu);
            }
            enchanting(context, 19);
            enchanting(context, 13);
            quests(context);
            skiff(context);
        });
    }

    private static void quests(ClientGameTestContext context) {
        Replay.open(context, "skyblock_menu");
        var menu = context.computeOnClient(mc -> (MenuScreen) mc.gui.screen());
        int[] at = context.computeOnClient(mc -> {
            var label = Component.translatable("islet.inventory.button.quests").getString();
            var button = menu.children().stream().filter(c -> c instanceof Button).map(c -> (Button) c)
                .filter(b -> b.visible && b.getMessage().getString().equals(label)).findFirst().orElseThrow();
            int scale = (int) mc.getWindow().getGuiScale();
            var t = WindowEditor.transform(menu);
            if (menu.width >= 600 ? t.scale() != .8f || t.x() < 100 : t != WindowEditor.Transform.NONE)
                throw new AssertionError("window move/scale/reset " + t);
            return new int[]{Math.round((t.x() + (button.getX() + button.getWidth() / 2) * t.scale()) * scale),
                Math.round((t.y() + (button.getY() + 8) * t.scale()) * scale)};
        });
        context.getInput().setCursorPos(at[0], at[1]);
        context.waitTicks(2);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(2);
        context.runOnClient(mc -> {
            if (!(mc.gui.screen() instanceof QuestScreen quests)) throw new AssertionError("local Quests button did not open the log");
            quests.onClose();
            if (mc.gui.screen() != menu || mc.player.containerMenu != menu.getMenu()) throw new AssertionError("quest log lost the server menu");
        });
    }

    //other languages have longer words: every name gets 40 percent more letters and the pictures must still read
    private static void longer(ClientGameTestContext context) {
        for (String menu : List.of("skyblock_levels", "your_skills", "bazaar_product", "trades", "slayer", "fast_travel", "bank", "pets")) {
            Replay.open(context, menu);
            context.runOnClient(mc -> {
                for (var slot : mc.player.containerMenu.slots) {
                    ItemStack stack = slot.getItem();
                    if (slot.container == mc.player.getInventory() || stack.isEmpty()) continue;
                    StringBuilder name = new StringBuilder();
                    for (String word : stack.getHoverName().getString().split(" ")) name.append(word).append("e".repeat((int) Math.ceil(word.length() * 0.4))).append(' ');
                    stack.set(DataComponents.CUSTOM_NAME, Component.literal(name.toString().trim()));
                }
            });
            context.getInput().setCursorPos(5, 5);
            context.waitTicks(3);
            context.takeScreenshot("longer_" + menu);
        }
    }

    //where the middle of a slot is on the window, in window pixels
    private static int[] centerOf(ClientGameTestContext context, int slot) {
        return context.computeOnClient(mc -> {
            var screen = (AbstractContainerScreen<?>) mc.gui.screen();
            var at = screen.getMenu().getSlot(slot);
            int scale = (int) mc.getWindow().getGuiScale();
            return new int[] {((screen.width - screen.imageWidth) / 2 + at.x + 8) * scale, ((screen.height - screen.imageHeight) / 2 + at.y + 8) * scale};
        });
    }

    private static void click(ClientGameTestContext context, int slot) {
        int[] at = centerOf(context, slot);
        context.getInput().setCursorPos(at[0], at[1]);
        context.waitTicks(2);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
    }

    //a button click must leave the item on the mouse alone, an item slot must take it right away
    private static void ghost(ClientGameTestContext context) {
        Replay.open(context, "bank");
        context.runOnClient(mc -> mc.player.containerMenu.setCarried(new ItemStack(Items.DIAMOND)));
        click(context, 11);
        context.takeScreenshot("ghost_button");
        boolean kept = context.computeOnClient(mc -> mc.player.containerMenu.getCarried().is(Items.DIAMOND) && mc.player.containerMenu.getSlot(11).getItem().is(Items.CHEST));
        if (!kept) throw new AssertionError("clicking a button changed what is shown");
        context.runOnClient(mc -> mc.player.containerMenu.setCarried(ItemStack.EMPTY));
        click(context, 11);
        if (!context.computeOnClient(mc -> mc.player.containerMenu.getCarried().isEmpty())) throw new AssertionError("a button went to the mouse");

        Replay.open(context, "anvil");
        context.runOnClient(mc -> mc.player.containerMenu.setCarried(new ItemStack(Items.DIAMOND)));
        click(context, 29);
        boolean placed = context.computeOnClient(mc -> mc.player.containerMenu.getCarried().isEmpty() && mc.player.containerMenu.getSlot(29).getItem().is(Items.DIAMOND));
        if (!placed) throw new AssertionError("an item slot should show the item right away");
    }

    // Test the empty table, the server filling the list, and an unexpected input position.
    private static void enchanting(ClientGameTestContext context, int input) {
        context.runOnClient(mc -> {
            var chest = Fake.filled(54);
            java.util.Arrays.setAll(chest, i -> Fake.pane());
            chest[input] = ItemStack.EMPTY;
            chest[23] = Fake.named(Items.DYE.gray(), "Enchant Item");
            chest[28] = Fake.named(Items.ENCHANTING_TABLE, "Enchanting");
            chest[49] = Fake.named(Items.BARRIER, "Close");
            chest[50] = Fake.named(Items.BOOK, "Enchantments");
            chest[51] = Fake.named(Items.HOPPER, "Sort");
            Fake.open(mc, 6, "Enchant Item", chest);
            mc.player.containerMenu.getSlot(54).set(new ItemStack(Items.DIAMOND_SWORD));
        });
        context.waitTicks(5);
        click(context, 54);
        click(context, input);
        context.runOnClient(mc -> {
            var menu = mc.player.containerMenu;
            if (!menu.getSlot(input).getItem().is(Items.DIAMOND_SWORD) || menu.getSlot(54).hasItem() || !menu.getCarried().isEmpty())
                throw new AssertionError("could not place sword into enchanting slot " + input);
            menu.getSlot(23).set(Fake.named(Items.ENCHANTED_BOOK, "Sharpness V"));
        });
        context.waitTicks(5);
        context.takeScreenshot("enchant_sword_" + input);
        click(context, input);
        click(context, 54);
        context.runOnClient(mc -> {
            var menu = mc.player.containerMenu;
            if (!menu.getSlot(54).getItem().is(Items.DIAMOND_SWORD) || menu.getSlot(input).hasItem() || !menu.getCarried().isEmpty())
                throw new AssertionError("could not retrieve sword from enchanting slot " + input);
        });
    }

    //typing in the box dims what doesnt match, and the wheel moves the list
    private static void search(ClientGameTestContext context) {
        Replay.open(context, "unknown_many");
        int[] box = context.computeOnClient(mc -> {
            var screen = mc.gui.screen();
            var edit = screen.children().stream().filter(child -> child instanceof EditBox).map(child -> (EditBox) child).findFirst().orElseThrow();
            int scale = (int) mc.getWindow().getGuiScale();
            return new int[] {(edit.getX() + 10) * scale, (edit.getY() + 6) * scale};
        });
        context.getInput().setCursorPos(box[0], box[1]);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.getInput().typeChars("ro");
        context.waitTicks(2);
        context.takeScreenshot("search_ro");
        context.getInput().setCursorPos(box[0] - 150, box[1] + 120);
        context.getInput().scroll(-3);
        context.waitTicks(2);
        context.takeScreenshot("scrolled");
        context.getInput().typeChars("e");
        context.waitTicks(2);
        if (!context.computeOnClient(mc -> mc.gui.screen() instanceof MenuScreen menu && menu.getFocused() instanceof EditBox edit && edit.getValue().equals("roe")))
            throw new AssertionError("inventory key interrupted search");
        context.getInput().setCursorPos(box[0], box[1]);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        context.waitTicks(2);
        if (!context.computeOnClient(mc -> mc.gui.screen().getFocused() instanceof EditBox edit && edit.getValue().isEmpty()))
            throw new AssertionError("right click did not clear search");
    }

    private static void milestones(ClientGameTestContext context) {
        context.runOnClient(mc -> {
            var items = Fake.filled(54);
            for (int i = 0; i < 15; i++) items[10 + i % 5 + 9 * (i / 5)] = Fake.named(Items.BOOK,
                "Bestiary Milestone " + (i + 1), i % 5 == 4 ? "+10,000 Combat XP" : "+1 Health",
                i < 3 ? "Already claimed!" : i < 6 ? "Click to claim!" : "Progress: " + (95 - i * 6) + "%");
            items[48] = Fake.named(Items.ARROW, "Go Back");
            items[49] = Fake.named(Items.BARRIER, "Close");
            items[53] = Fake.named(Items.ARROW, "Next Page");
            Fake.open(mc, 6, "(1/5) Bestiary Milestones", items);
        });
        context.waitTicks(3);
        context.takeScreenshot("bestiary_milestones");
        Button claim = context.computeOnClient(mc -> mc.gui.screen().children().stream()
            .filter(c -> c instanceof Button b && b.visible && b.active
                && b.getMessage().getString().equals(Component.translatable("islet.menus.claim.all").getString()))
            .map(c -> (Button) c).findFirst().orElseThrow());
        int scale = context.computeOnClient(mc -> (int) mc.getWindow().getGuiScale());
        context.getInput().setCursorPos((claim.getX() + claim.getWidth() / 2) * scale, (claim.getY() + 8) * scale);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(2);
        context.runOnClient(mc -> {
            var menu = mc.player.containerMenu;
            if (claim.active || !menu.getCarried().isEmpty() || !menu.getSlot(19).getItem().is(Items.BOOK))
                throw new AssertionError("Claim All did not wait for the server with an empty cursor");
            for (int id : new int[]{13, 14, 19})
                menu.getSlot(id).set(Fake.named(Items.BOOK, "Bestiary Milestone", "Already claimed!"));
        });
        context.waitTicks(2);
        context.runOnClient(mc -> {
            if (claim.active) throw new AssertionError("Claim All active without a claimable tier");
        });
        context.getInput().setCursorPos(5, 5);
    }

    //Use the real sign editor in the replay world, including the container close before the sign arrives.
    private static SignEditScreen sign(Minecraft mc, String prompt) {
        if (mc.gui.screen() instanceof MenuScreen) mc.player.connection.handleContainerClose(new ClientboundContainerClosePacket(mc.player.containerMenu.containerId));
        var sign = new SignBlockEntity(mc.player.blockPosition().above(), Blocks.OAK_SIGN.defaultBlockState());
        sign.setLevel(mc.level);
        List<Component> lines = List.of(Component.empty(), Component.literal("^^^^^^^^^^^^^^^"), Component.literal(prompt), Component.literal("here"));
        sign.setText(new SignText(lines, lines, DyeColor.BLACK, false), SignTextSlot.FRONT);
        mc.player.openTextEdit(sign, SignTextSlot.FRONT);
        return (SignEditScreen) mc.gui.screen();
    }

    //Vanilla removed() sends these four strings, including the server's three prompt lines.
    private static void checkSign(SignEditScreen screen, String value, String prompt) {
        try {
            var field = AbstractSignEditScreen.class.getDeclaredField("messages");
            field.setAccessible(true);
            var lines = List.of((String[]) field.get(screen));
            if (!lines.equals(List.of(value, "^^^^^^^^^^^^^^^", prompt, "here"))) throw new AssertionError("wrong sign submission " + lines);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    private static void auctionSearch(ClientGameTestContext context) {
        var input = context.getInput();
        for (String mode : List.of("typing", "gap", "early enter", "ordinary sign")) {
            Replay.open(context, "auction_browser");
            var browser = context.computeOnClient(mc -> (MenuScreen) mc.gui.screen());
            int[] at = context.computeOnClient(mc -> {
                var slot = browser.getMenu().getSlot(48);
                if (!slot.getItem().is(Items.OAK_SIGN) || slot.x >= 0 || slot.y >= 0) throw new AssertionError("duplicate auction sign control");
                var box = browser.searchBox();
                if (!box.visible || browser.children().stream().filter(c -> c instanceof EditBox e && e.visible).count() != 1)
                    throw new AssertionError("auction browser must have one visible search field");
                int scale = (int) mc.getWindow().getGuiScale();
                return new int[] {(box.getX() + 8) * scale, (box.getY() + 6) * scale};
            });
            input.setCursorPos(at[0], at[1]);
            input.pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            if (mode.equals("gap")) {
                context.runOnClient(mc -> {
                    double mx = mc.mouseHandler.xpos(), my = mc.mouseHandler.ypos();
                    mc.player.connection.handleContainerClose(new ClientboundContainerClosePacket(mc.player.containerMenu.containerId));
                    if (!(mc.gui.screen() instanceof MenuScreen.SearchWait)) throw new AssertionError("auction browser disappeared before sign");
                    if (mc.mouseHandler.xpos() != mx || mc.mouseHandler.ypos() != my) throw new AssertionError("auction sign recentered the mouse");
                });
                context.waitTicks(2);
            }
            input.typeChars("ender");
            boolean early = mode.equals("early enter");
            boolean ordinary = mode.equals("ordinary sign");
            if (early) input.pressKey(InputConstants.KEY_NUMPADENTER);
            context.waitTicks(3);
            String prompt = ordinary ? "Enter amount" : mode.equals("gap") ? "Enter your query" : "Enter search";
            var editor = context.computeOnClient(mc -> {
                if (!browser.searchBox().getValue().equals("ender") || !browser.getMenu().getCarried().isEmpty()
                    || !browser.getMenu().getSlot(48).getItem().is(Items.OAK_SIGN)) throw new AssertionError("auction search lost input or picked up the sign");
                return sign(mc, prompt);
            });
            context.waitTicks(2);
            if (!early) {
                boolean shared = context.computeOnClient(mc -> editor.children().contains(browser.searchBox()));
                if (shared == ordinary) throw new AssertionError("wrong sign binding for " + mode);
                input.typeChars(ordinary ? "42" : " pearl");
                context.waitTicks(2);
                context.takeScreenshot(ordinary ? "auction_ordinary_sign" : mode.equals("gap") ? "auction_delayed_sign" : "auction_search_typing");
                input.pressKey(ordinary ? InputConstants.KEY_ESCAPE : InputConstants.KEY_RETURN);
                context.waitTicks(1);
            }
            context.runOnClient(mc -> {
                if (mc.gui.screen() == editor) throw new AssertionError("sign still open after " + mode);
                if (!ordinary && !(mc.gui.screen() instanceof MenuScreen.SearchWait)) throw new AssertionError("auction browser disappeared after sign");
                checkSign(editor, ordinary ? "42" : early ? "ender" : "ender pearl", prompt);
            });
        }
    }

    private static void skiff(ClientGameTestContext context) {
        boolean enabled = context.computeOnClient(mc -> Quests.settings.enabled);
        context.runOnClient(mc -> Quests.settings.enabled = false);
        try {
            Replay.open(context, "skyblock_menu");
            var menu = context.computeOnClient(mc -> (MenuScreen) mc.gui.screen());
            var input = context.getInput();
            int[] at = context.computeOnClient(mc -> {
                int scale = (int) mc.getWindow().getGuiScale();
                return new int[]{(menu.leftPos + menu.imageWidth - 19) * scale, (menu.topPos + 17) * scale};
            });
            input.setCursorPos(at[0], at[1]);
            context.waitTicks(3);
            context.takeScreenshot("skiff_hint");
            context.runOnClient(mc -> menu.getMenu().setCarried(new ItemStack(Items.DIAMOND, 3)));
            input.pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            context.waitTicks(2);
            var game = context.computeOnClient(mc -> (SkiffScreen) mc.gui.screen());
            context.takeScreenshot("skiff_ready");
            input.pressKey(InputConstants.KEY_SPACE);
            context.waitTicks(54);
            input.pressKey(InputConstants.KEY_LEFT);
            context.waitTicks(4);
            context.takeScreenshot("skiff_sailing");
            input.pressKey(InputConstants.KEY_ESCAPE);
            context.waitTicks(2);
            context.runOnClient(mc -> {
                ItemStack carried = mc.player.containerMenu.getCarried();
                if (mc.gui.screen() != menu || mc.player.containerMenu != menu.getMenu() || !carried.is(Items.DIAMOND) || carried.getCount() != 3)
                    throw new AssertionError("Star Skiff lost its menu or changed the cursor");
                menu.getMenu().setCarried(ItemStack.EMPTY);
            });
            Replay.open(context, "bank");
            context.runOnClient(mc -> {
                var replacement = mc.gui.screen();
                game.onClose();
                if (mc.gui.screen() != replacement) throw new AssertionError("stale skiff changed the replacement menu");
            });
        } finally {
            context.runOnClient(mc -> Quests.settings.enabled = enabled);
        }
    }

    //the scoreboard isnt there in a test world, so the purse is put where the layouts look for it
    private static void purse(int coins) {
        try {
            var field = Skyblock.class.getDeclaredField("sidebar");
            field.setAccessible(true);
            field.set(null, List.of(Component.literal("Purse: " + coins)));
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }
}
