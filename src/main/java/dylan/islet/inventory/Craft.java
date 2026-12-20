package dylan.islet.inventory;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.protocol.game.ServerboundContainerClosePacket;

//the inventory and the Craft Item menu are one screen. this is the way from one to the other
public class Craft {
    private static final long WAIT = 1500; //ms, the server needs a moment to answer
    private static long asked;

    //one press sends /craft once, then the server menu comes in and takes the place
    public static void open() {
        if (System.currentTimeMillis() - asked < WAIT) return;
        if (Commands.run("/craft")) asked = System.currentTimeMillis();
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
