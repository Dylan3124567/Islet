package dylan.islet;

import dylan.islet.coop.Coop;
import dylan.islet.guide.Guide;
import dylan.islet.hud.Hud;
import dylan.islet.inventory.Inventories;
import dylan.islet.items.Items;
import dylan.islet.menus.Menus;
import dylan.islet.popups.Popups;
import dylan.islet.quests.Quests;
import dylan.islet.talk.Talk;
import dylan.islet.textures.Textures;
import dylan.islet.words.Words;
import dylan.islet.world.Pads;
import net.fabricmc.api.ClientModInitializer;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class Islet implements ClientModInitializer {
    public static final Logger LOG = LoggerFactory.getLogger("Islet");
    public static final KeyMapping.Category KEYS = KeyMapping.Category.register(id("main")); //can only be registered once, so everyone shares this

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath("islet", path);
    }

    @Override
    public void onInitializeClient() {
        Skyblock.setup();
        Chat.setup();
        Words.setup();
        Items.setup();
        Textures.setup();
        Inventories.setup(); //before menus, so storage screens win over the plain ones
        dylan.islet.menus.AccessoryBag.setup();
        Menus.setup();
        Hud.setup();
        Popups.setup();
        Talk.setup();
        Coop.setup();
        Quests.setup();
        Guide.setup();
        Pads.setup();
        Updates.setup();
        Recorder.setup(); //last tab in the settings
    }
}
