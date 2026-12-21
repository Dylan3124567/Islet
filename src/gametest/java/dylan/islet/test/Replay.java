package dylan.islet.test;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import dylan.islet.Skyblock;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.core.NonNullList;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;

//opens menus that were saved on the real server with /islet dump
public class Replay {
    private static final MenuType<?>[] CHESTS = {
        MenuType.GENERIC_9x1, MenuType.GENERIC_9x2, MenuType.GENERIC_9x3, MenuType.GENERIC_9x4, MenuType.GENERIC_9x5, MenuType.GENERIC_9x6
    };
    private static int id = 100;

    //set ISLET_TEST to a comma-separated list of suites for a targeted replay
    public static boolean wanted(Object test) {
        String only = System.getenv("ISLET_TEST");
        return only == null || java.util.Arrays.asList(only.split(",")).contains(test.getClass().getSimpleName());
    }

    public static void inWorld(ClientGameTestContext context, Runnable run) {
        try (var world = context.worldBuilder().create()) {
            world.getConnection().waitForChunksRender();
            context.getInput().resizeWindow(1600, 900);
            context.runOnClient(mc -> {
                mc.options.guiScale().set(2);
                Skyblock.set(true);
            });
            context.waitTicks(5);
            run.run();
            context.runOnClient(mc -> Skyblock.set(false));
        }
    }

    public static void open(ClientGameTestContext context, String file) {
        context.runOnClient(mc -> open(mc, file));
        context.waitTicks(5);
    }

    private static void open(Minecraft mc, String file) {
        JsonObject json = JsonParser.parseReader(new InputStreamReader(Replay.class.getResourceAsStream("/menus/" + file + ".json"), StandardCharsets.UTF_8)).getAsJsonObject();
        int size = json.get("size").getAsInt();
        MenuScreens.create(CHESTS[(size - 36) / 9 - 1], mc, ++id, Component.literal(json.get("title").getAsString()));

        var ops = mc.player.registryAccess().createSerializationContext(JsonOps.INSTANCE);
        var items = NonNullList.withSize(size, ItemStack.EMPTY);
        for (var slot : json.getAsJsonArray("slots")) {
            JsonObject entry = slot.getAsJsonObject();
            items.set(entry.get("slot").getAsInt(), ItemStack.CODEC.parse(ops, entry.get("stack")).getOrThrow());
        }
        mc.player.containerMenu.initializeContents(0, items, ItemStack.EMPTY);
    }
}
