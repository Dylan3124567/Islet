package dylan.islet;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import java.nio.file.Path;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

//saves every menu you open to islet/menus, for making layouts from the real thing
public class Recorder {
    private static final Path FOLDER = FabricLoader.getInstance().getGameDir().resolve("islet");
    private static final RecorderSettings settings = Settings.add("recorder", new RecorderSettings());
    private static Component actionBar = Component.empty();
    private static int lastMenu;
    private static int stableTicks;

    public static void setup() {
        ClientCommandRegistrationCallback.EVENT.register((commands, access) -> commands.register(
            ClientCommands.literal("islet").then(ClientCommands.literal("dump").executes(run -> {
                settings.saveMenus = !settings.saveMenus;
                Settings.save();
                run.getSource().sendFeedback(Component.translatable(settings.saveMenus ? "islet.dump.on" : "islet.dump.off"));
                return 1;
            }))
        ));
        ClientReceiveMessageEvents.GAME.register((text, overlay) -> {
            if (overlay) actionBar = text;
        });
        ClientTickEvents.END_CLIENT_TICK.register(Recorder::tick);
    }

    private static void tick(Minecraft mc) {
        if (!settings.saveMenus || !Skyblock.on() || !(mc.gui.screen() instanceof AbstractContainerScreen<?> screen)) return;

        int menu = look(screen.getMenu());
        stableTicks = menu == lastMenu ? stableTicks + 1 : 0;
        lastMenu = menu;
        if (stableTicks != 10) return; //items trickle in, wait until they stop

        String title = Skyblock.plain(screen.getTitle());
        JsonObject json = new JsonObject();
        json.addProperty("title", title);
        json.add("titleText", text(mc, screen.getTitle()));
        json.addProperty("screen", screen.getClass().getSimpleName());
        json.addProperty("area", Skyblock.area());
        json.add("actionBar", text(mc, actionBar));
        json.add("sidebar", lines(mc, Skyblock.sidebar()));
        json.add("tab", lines(mc, mc.gui.hud.getTabList().getPlayerInfos().stream().map(info -> mc.gui.hud.getTabList().getNameForDisplay(info)).toList()));

        JsonArray slots = new JsonArray();
        for (Slot slot : screen.getMenu().slots) {
            if (!slot.hasItem()) continue;
            JsonObject entry = new JsonObject();
            entry.addProperty("slot", slot.index);
            entry.addProperty("name", Skyblock.plain(slot.getItem().getHoverName()));
            entry.add("stack", encode(mc, ItemStack.CODEC, slot.getItem()));
            slots.add(entry);
        }
        json.addProperty("size", screen.getMenu().slots.size());
        json.add("slots", slots);

        String file = title.replaceAll("[^A-Za-z0-9]+", "_").toLowerCase(java.util.Locale.ROOT);
        Settings.write(FOLDER.resolve("menus").resolve(file + ".json"), new GsonBuilder().setPrettyPrinting().create().toJson(json));
        mc.gui.hud.setOverlayMessage(Component.translatable("islet.dump.saved", file), false);
    }

    private static int look(AbstractContainerMenu menu) {
        int hash = menu.containerId;
        for (ItemStack stack : menu.getItems()) hash = hash * 31 + ItemStack.hashItemAndComponents(stack);
        return hash;
    }

    private static JsonArray lines(Minecraft mc, Iterable<Component> lines) {
        JsonArray array = new JsonArray();
        for (Component line : lines) array.add(text(mc, line));
        return array;
    }

    private static JsonElement text(Minecraft mc, Component text) {
        return encode(mc, ComponentSerialization.CODEC, text);
    }

    private static <T> JsonElement encode(Minecraft mc, Codec<T> codec, T value) {
        return codec.encodeStart(mc.player.registryAccess().createSerializationContext(JsonOps.INSTANCE), value).getOrThrow();
    }
}
