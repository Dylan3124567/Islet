package dylan.islet.inventory;

import dylan.islet.Settings;
import dylan.islet.Skyblock;
import dylan.islet.ui.Screens;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;

public class Inventories {
    public static InventorySettings inventory;
    public static StorageSettings storage;
    public static SackSettings sacks;
    public static KeySettings keys;

    public static void setup() {
        inventory = Settings.add("inventory", new InventorySettings());
        storage = Settings.add("storage", new StorageSettings());
        sacks = Settings.add("sacks", new SackSettings());
        keys = Settings.add("keys", new KeySettings());

        Profile.setup();
        Profile.onChange(id -> {
            Pet.reset();
            SackRow.reset();
        });
        Saved.setup();
        Keys.setup();
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (!Commands.awaitingStorage()) Commands.clearStorage();
            if (mc.player != null && mc.player.tickCount % 20 == 0 && Skyblock.on()) Pet.readTab(mc);
        });

        Screens.add(title -> inventory.revamp && inventory.bigCrafting && title.equals("Craft Item"), CraftScreen::new);
        Screens.add(title -> storage.enabled && (Pages.STORAGE.matcher(title).matches() || Pages.ENDER.matcher(title).matches() || Pages.BACKPACK.matcher(title).matches()), StorageScreen::new);
        Screens.add(title -> sacks.enabled && Sack.TITLE.matcher(title).matches(), SackScreen::new);
    }
}
