package dylan.islet.menus;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.InputConstants;
import dylan.islet.Islet;
import dylan.islet.Settings;
import dylan.islet.ui.Screens;
import java.io.IOException;
import java.util.Map;
import java.util.TreeMap;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.resource.v1.ResourceLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.ResourceManager;

//chest menus from the server as proper screens
public class Menus {
    public static final MenuSettings settings = Settings.add("menus", new MenuSettings());
    public static KeyMapping original;

    public static void setup() {
        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK.register(mc -> MenuScreen.expireSearch());
        original = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.islet.original", InputConstants.UNKNOWN.getValue(), Islet.KEYS));
        ResourceLoader.get(PackType.CLIENT_RESOURCES).registerReloadListener(Islet.id("menus"), (net.minecraft.server.packs.resources.ResourceManagerReloadListener) Menus::reload);
        Screens.add(title -> settings.revamp, MenuScreen::new);
    }

    private static void reload(ResourceManager manager) {
        dylan.islet.world.NoteMusic.reset();
        Map<String, JsonObject> files = new TreeMap<>();
        var found = manager.listResources("menus", id -> id.getNamespace().equals("islet") && id.getPath().endsWith(".json"));
        for (var entry : found.entrySet()) {
            String path = entry.getKey().getPath();
            String name = path.substring(path.lastIndexOf('/') + 1, path.length() - 5);
            try (var reader = entry.getValue().openAsReader()) {
                files.put(name, JsonParser.parseReader(reader).getAsJsonObject());
            } catch (IOException | RuntimeException e) {
                Islet.LOG.warn("couldnt read the menu layout " + name, e);
            }
        }
        Designs.load(files);
        Islet.LOG.info("loaded " + files.size() + " menu layouts");
    }
}
