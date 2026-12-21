package dylan.islet.inventory;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.protocol.game.ServerboundContainerClosePacket;

//the inventory and the Craft Item menu are one screen. this is the way from one to the other
public class Craft {
    private static final long WAIT = 1500; //ms, the server needs a moment to answer
    private static long asked;
    record Placement(InventoryScreen from, Pickup pick, int cell, int button) {}
    private static Placement pending;

    //one press sends /craft once, then the server menu comes in and takes the place
    public static void open() {
        open(null, -1, 0);
    }

    static void open(InventoryScreen screen, int cell, int button) {
        if (System.currentTimeMillis() - asked < WAIT || !Commands.run("/craft")) return;
        asked = System.currentTimeMillis();
        pending = null;
        if (screen == null) return;
        Pickup pick = Pickup.capture(screen);
        if (!pick.carried().isEmpty()) pending = new Placement(screen, pick, cell, button);
    }

    public static void cancel() {
        pending = null;
    }

    static Placement take() {
        Placement click = pending;
        pending = null;
        return click != null && System.currentTimeMillis() - asked < WAIT && Minecraft.getInstance().gui.screen() == click.from()
            && InventoryLook.active(click.from().getMenu()) ? click : null;
    }

    static boolean fresh() {
        return System.currentTimeMillis() - asked < WAIT;
    }

    //closes the server menu and shows the plain inventory in the same place. going through no screen at all would put the mouse back in the middle
    public static void back() {
        Minecraft mc = Minecraft.getInstance();
        if (!Carry.allows(mc)) return;
        mc.player.connection.send(new ServerboundContainerClosePacket(mc.player.containerMenu.containerId));
        mc.player.containerMenu = mc.player.inventoryMenu;
        mc.gui.setScreen(new InventoryScreen(mc.player));
    }
}
