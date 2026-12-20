package dylan.islet.test;

import com.mojang.blaze3d.platform.InputConstants;
import dylan.islet.Skyblock;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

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
