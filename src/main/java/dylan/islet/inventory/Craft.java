package dylan.islet.inventory;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.protocol.game.ServerboundContainerClosePacket;

//the inventory and the Craft Item menu are one screen. this is the way from one to the other
public class Craft {
    private static final long WAIT = 3000; //ms, the server needs a moment to answer
    private static long asked;
    record Placement(InventoryScreen from, Pickup pick, int cell, int button, QuickMoves moves) {}
    private static Placement pending;

    //one press sends /craft once, then the server menu comes in and takes the place
    public static void open() {
        var shown = Minecraft.getInstance().gui.screen();
        open(shown instanceof InventoryScreen inv ? inv : null, -1, 0);
    }

    static void open(InventoryScreen screen, int cell, int button) {
        if ((pending != null && pending.from() == screen && fresh()) || !Commands.run("/craft", 0)) return;
        asked = System.currentTimeMillis();
        pending = null;
        if (screen == null) return;
        Pickup pick = Pickup.capture(screen);
        pending = new Placement(screen, pick, cell, button, new QuickMoves());
    }

    static void shift(InventoryScreen screen, net.minecraft.world.inventory.Slot slot) {
        open(screen, -1, 0);
        if (pending != null && pending.from() == screen && pending.pick().carried().isEmpty()) pending.moves().deposit(slot);
    }

    static void draw(InventoryScreen screen, net.minecraft.client.gui.GuiGraphicsExtractor g) {
        if (pending == null || pending.from() != screen) return;
        if (!fresh()) {
            cancel();
            return;
        }
        pending.moves().draw(g, screen, true);
    }

    public static void cancel() {
        pending = null;
    }

    //Some server transitions close the inventory first. Keep its local selection through that
    //close, but only if no real cursor stack or unrelated menu is involved.
    public static void serverClose(InventoryScreen from, Runnable close) {
        Minecraft mc = Minecraft.getInstance();
        Placement click = pending != null && pending.from() == from && fresh() ? pending : null;
        Pickup selection = Pickup.current(from);
        close.run();
        if (click == null && Commands.opening(from) == null || mc.gui.screen() != null
            || mc.player == null || mc.player.containerMenu != from.getMenu() || !InventoryLook.active(from.getMenu())) return;
        mc.gui.setScreen(from);
        if (selection != null) selection.preview(from);
        pending = click;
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
