package dylan.islet.test;

import com.mojang.blaze3d.platform.InputConstants;
import dylan.islet.inventory.Commands;
import dylan.islet.inventory.Locks;
import dylan.islet.menus.AccessoryBag;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;

public class AccessoryTest implements FabricClientGameTest {
    private static final KeyEvent ENTER = new KeyEvent(InputConstants.KEY_RETURN, 0, 0);

    @Override
    public void runTest(ClientGameTestContext context) {
        if (!Replay.wanted(this)) return;
        Replay.inWorld(context, () -> {
            ItemStack[] bag = Fake.filled(54);
            for (int i = 0; i < 54; i++) if (i < 9 || i % 9 == 0 || i % 9 == 8 || i > 44) bag[i] = Fake.pane();
            bag[10] = Fake.named(Items.FLINT, "Speed Talisman", "Not obtained!");
            bag[11] = Fake.named(Items.FEATHER, "Feather Ring", "Click to remove!");
            bag[48] = Fake.named(Items.ARROW, "Go Back");
            bag[49] = Fake.named(Items.BARRIER, "Close");
            ItemStack speed = accessory("one", "COMMON ACCESSORY");
            context.runOnClient(mc -> {
                var inv = new InventoryScreen(mc.player);
                mc.gui.setScreen(inv);
                var slot = inv.getMenu().getSlot(9);
                slot.set(speed.copy());
                var click = new MouseButtonEvent(inv.leftPos + slot.x + 8, inv.topPos + slot.y + 8,
                    new MouseButtonInfo(InputConstants.MOUSE_BUTTON_RIGHT, InputConstants.MOD_SHIFT));
                if (Locks.on()) {
                    Locks.toggle(slot.getItem(), 9);
                    if (AccessoryBag.open(inv, click)) throw new AssertionError("opened bag on locked accessory");
                    Locks.toggle(slot.getItem(), 9);
                }
                int before = Commands.count;
                inv.mouseClicked(click, false);
                if (Commands.count != before + 1 || !Commands.sent.equals("/accessories") || !ItemStack.matches(slot.getItem(), speed))
                    throw new AssertionError("Shift + right-click did not open bag with source intact");
                Fake.openEmpty(mc, 6, "Accessory Bag (1/5)");
                if (!(mc.gui.screen() instanceof AccessoryBag screen) || screen.keyPressed(ENTER))
                    throw new AssertionError("failed to wait for real bag contents");
                Fake.fill(mc, 6, bag);
            });
            context.getInput().setCursorPos(5, 5);
            context.waitTicks(3);
            context.takeScreenshot("accessory_equip");
            context.runOnClient(mc -> {
                var screen = (AccessoryBag) mc.gui.screen();
                var source = screen.getMenu().getSlot(54);
                source.set(accessory("other", "COMMON ACCESSORY"));
                if (screen.keyPressed(ENTER)) throw new AssertionError("accepted a different accessory");
                source.set(speed.copy());
                screen.getMenu().setCarried(new ItemStack(Items.DIAMOND));
                if (screen.keyPressed(ENTER)) throw new AssertionError("ignored real cursor");
                screen.getMenu().setCarried(ItemStack.EMPTY);
                screen.getMenu().getSlot(10).set(accessory("owned", "Click to remove!"));
                if (screen.keyPressed(ENTER)) throw new AssertionError("equipped same accessory twice");
                screen.getMenu().getSlot(10).set(bag[10]);
                if (!screen.keyPressed(ENTER) || screen.keyPressed(ENTER)) throw new AssertionError("expected one equip action");
                if (!screen.getMenu().getCarried().isEmpty() || !ItemStack.matches(source.getItem(), speed))
                    throw new AssertionError("predicted an unconfirmed bag change");
            });
        });
    }

    private static ItemStack accessory(String uuid, String line) {
        var item = Fake.named(Items.SUGAR, "Speed Talisman", "Works while in Accessory Bag!", line);
        CompoundTag data = new CompoundTag();
        data.putString("id", "SPEED_TALISMAN");
        data.putString("uuid", uuid);
        item.set(DataComponents.CUSTOM_DATA, CustomData.of(data));
        return item;
    }
}
