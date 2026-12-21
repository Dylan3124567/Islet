package dylan.islet.test;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import com.mojang.blaze3d.platform.InputConstants;
import dylan.islet.Settings;
import dylan.islet.Skyblock;
import dylan.islet.hud.Hud;
import dylan.islet.hud.HudEditor;
import dylan.islet.hud.Layout;
import dylan.islet.hud.Widget;
import dylan.islet.ui.SettingsScreen;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;

//pictures of the hud with the real scoreboard, tab list and action bar from the island, the editor and the settings
public class HudTest implements FabricClientGameTest {
    public static class Demo {
        public boolean toggle = true;
        public boolean other;
        @dylan.islet.Range(min = 0, max = 10)
        public int whole = 3;
        @dylan.islet.Range(min = 0, max = 1)
        public float decimal = 0.5f;
        public Mode mode = Mode.ONE;
        public String text = "hello";
    }

    public enum Mode { ONE, TWO, THREE }

    @Override
    public void runTest(ClientGameTestContext context) {
        if (!Replay.wanted(this)) return;
        Replay.inWorld(context, () -> {
            context.runOnClient(mc -> {
                feed();
                List<ItemStack> items = skyItems();
                for (int i = 0; i < items.size(); i++) mc.player.getInventory().setItem(i, items.get(i));
            });
            context.runOnClient(mc -> Hud.widgets.forEach(w -> w.place = w.home.copy()));
            context.waitTicks(130);
            context.runOnClient(mc -> mc.player.getInventory().add(new ItemStack(Items.COBBLESTONE, 3)));
            context.waitTicks(10);
            context.takeScreenshot("hud_world");

            context.runOnClient(mc -> Hud.actionBar(coded("&3+5 Mining (1,234/5,000)     &c172/172\ue010     &6&lSomething New 5")));
            context.waitTicks(3);
            context.takeScreenshot("hud_skill");

            context.runOnClient(mc -> mc.gui.setScreen(new HudEditor(null)));
            context.waitTicks(3);
            context.takeScreenshot("hud_editor");

            drag(context);
            context.runOnClient(mc -> {
                Hud.widget("pickups").place.on = false;
                Hud.widget("pet").place.on = false;
                Hud.layoutChanged();
                mc.gui.setScreen(new HudEditor(null));
            });
            context.waitTicks(3);
            context.takeScreenshot("hud_editor_tray");

            rift(context);
            context.runOnClient(mc -> {
                Settings.add("demo", new Demo());
                mc.gui.setScreen(new SettingsScreen(null));
            });
            context.waitTicks(3);
            context.takeScreenshot("settings_hud");
            context.runOnClient(mc -> mc.gui.setScreen(new SettingsScreen(null, "demo")));
            context.waitTicks(3);
            context.takeScreenshot("settings_demo");
            context.getInput().typeChars("rarity");
            context.waitTicks(3);
            context.takeScreenshot("settings_search");
            context.runOnClient(mc -> {
                var settings = mc.gui.screen();
                button(settings, "islet.ui.hudEditor");
                if (!(mc.gui.screen() instanceof HudEditor)) throw new AssertionError("editor didn't open");
                button(mc.gui.screen(), "islet.hud.settings");
                if (mc.gui.screen() != settings || Hud.editing) throw new AssertionError("settings screens kept stacking");
                settings.onClose();
                if (mc.gui.screen() != null) throw new AssertionError("closing settings reopened the editor");
            });

            context.runOnClient(mc -> mc.gui.setScreen(null));
            context.getInput().resizeWindow(854, 480);
            context.waitTicks(5);
            context.takeScreenshot("hud_small");
            context.runOnClient(mc -> mc.gui.setScreen(new HudEditor(null)));
            context.waitTicks(3);
            context.takeScreenshot("hud_editor_small");
            context.runOnClient(mc -> mc.gui.setScreen(null));
            context.getInput().resizeWindow(1600, 900);
            context.runOnClient(mc -> mc.options.guiScale().set(3));
            context.waitTicks(5);
            context.takeScreenshot("hud_scale3");
            context.runOnClient(mc -> mc.options.guiScale().set(2));

            context.runOnClient(mc -> mc.gui.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(mc.player)));
            context.waitTicks(3);
            context.takeScreenshot("slots_inventory");
            Replay.open(context, "ender_chest");
            context.takeScreenshot("slots_ender");
            context.runOnClient(mc -> mc.gui.setScreen(null));
            context.runOnClient(mc -> Hud.widget("pet").place.on = true);
        });
    }

    private static void button(net.minecraft.client.gui.screens.Screen screen, String key) {
        var button = screen.children().stream().filter(child -> child instanceof net.minecraft.client.gui.components.Button)
            .map(child -> (net.minecraft.client.gui.components.Button) child)
            .filter(b -> b.getMessage().getString().equals(Component.translatable(key).getString())).findFirst().orElseThrow();
        button.onPress(new net.minecraft.client.input.KeyEvent(InputConstants.KEY_RETURN, 0, 0));
    }

    private static JsonObject json(String file) {
        return JsonParser.parseReader(new InputStreamReader(HudTest.class.getResourceAsStream("/menus/" + file + ".json"), StandardCharsets.UTF_8)).getAsJsonObject();
    }

    //the text is what the island really sends, without the names. & stands for the color code sign
    private static final List<String> SIDEBAR = List.of("&712/18/26 &8m92&8BM", "  ", " Early Winter 1st", " &710:20am", " &7\ue067 &aYour Isla&and",
        "      ", "Flight Duration: &a29:01", "Purse: &617,798", "         ", "&ewww.hypixel.ne&et");
    private static final List<String> TAB = List.of("          Coop (2)", "[6] Player1", "Player2 (Offline 22h)", "", "               Info", "Area: Private Island",
        " Server: mini92BM", " Gems: 0", "", "Profile: Watermelon", " SB Level: [6] 96/100 XP", " Bank: 0 / 279.1k", "", "Pet:", " [Lvl 20] Iron Golem",
        " 561.7/600 XP (93.6%)", "", "Fire Sales: (1)", " Starts in: 13h", "", "Event: Traveling Zoo", " Ends In: 51m", "", "Minions: 5/6",
        " 4x Wheat II [FULL]", " 1x Wheat III [FULL]");

    private static Component coded(String text) {
        return Component.literal(text.replace('&', '\u00a7'));
    }

    private static int[] center(ClientGameTestContext context, String id) {
        return context.computeOnClient(mc -> {
            Widget widget = Hud.widget(id);
            int scale = mc.getWindow().getGuiScale();
            return new int[] {(Layout.x(widget, mc.getWindow().getGuiScaledWidth()) + 20) * scale,
                (Layout.y(widget, mc.getWindow().getGuiScaledHeight()) + 10) * scale,
                Layout.x(widget, mc.getWindow().getGuiScaledWidth())};
        });
    }

    //grabs the minions box, drags it with snapping, scrolls it bigger and nudges it
    private static void drag(ClientGameTestContext context) {
        int[] at = center(context, "minions");
        context.getInput().setCursorPos(at[0], at[1]);
        context.waitTicks(2);
        context.getInput().holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.getInput().moveCursor(120, -200);
        context.getInput().moveCursor(120, -200);
        context.waitTicks(2);
        context.takeScreenshot("hud_drag");
        context.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
        at = center(context, "minions");
        context.getInput().setCursorPos(at[0], at[1]);
        context.getInput().scroll(3);
        context.waitTicks(2);
        for (int i = 0; i < 3; i++) context.getInput().pressKey(InputConstants.KEY_RIGHT);
        context.waitTicks(2);
        int after = center(context, "minions")[2];
        float scale = context.computeOnClient(mc -> Hud.widget("minions").place.scale);
        if (Math.abs(scale - 1.1f) > 0.01f) throw new AssertionError("scroll should scale to 1.1 but it is " + scale);
        if (after - at[2] != 3) throw new AssertionError("arrow keys should move 3 pixels but moved " + (after - at[2]));
        context.takeScreenshot("hud_dragged");
    }

    //the rift has its own hearts, and with skyblock off everything is vanilla again
    private static void rift(ClientGameTestContext context) {
        context.runOnClient(mc -> {
            mc.gui.setScreen(null);
            Hud.sidebar(List.of(coded("&7\u0444 &dWizard Tower"), coded("Motes: &d1,000")));
            Hud.actionBar(coded("&a2m 30s \u0444 Left"));
            if (Hud.widget("purse").shows() || Hud.widget("skill").shows() || Hud.stats.seenBars) throw new AssertionError("island widgets survived a Rift transfer");
            if (!Hud.rest().getString().isBlank() || !Hud.stats.riftTime.equals("2m 30s")) throw new AssertionError("Rift timer lost or duplicated");
        });
        context.waitTicks(3);
        context.takeScreenshot("hud_rift");
        context.runOnClient(mc -> Skyblock.set(false));
        context.waitTicks(3);
        context.takeScreenshot("hud_off");
        context.runOnClient(mc -> {
            Skyblock.set(true);
            feed();
        });
    }

    private static void feed() {
        Hud.fake = true;
        Hud.sidebar(SIDEBAR.stream().map(HudTest::coded).toList());
        Hud.tab(TAB);
        Hud.actionBar(coded("&c172/172\ue010     &a446&a\ue008 Defense     &b107/107\ue003 Mana     "));
    }

    private static ItemStack sky(Item item, String id, String name, String rarity, CompoundTag extra) {
        ItemStack stack = new ItemStack(item);
        CompoundTag tag = extra == null ? new CompoundTag() : extra;
        tag.putString("id", id);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        stack.set(DataComponents.CUSTOM_NAME, coded(name));
        stack.set(DataComponents.LORE, new ItemLore(List.of(coded("&7Some stats"), Component.empty(), coded("&6&l" + rarity))));
        return stack;
    }

    //one of every rarity, and the ones that get a number in the corner
    private static List<ItemStack> skyItems() {
        CompoundTag book = new CompoundTag();
        CompoundTag enchants = new CompoundTag();
        enchants.putInt("sharpness", 5);
        book.put("enchantments", enchants);
        CompoundTag rune = new CompoundTag();
        CompoundTag runes = new CompoundTag();
        runes.putInt("WHITE_SPIRAL", 3);
        rune.put("runes", runes);
        List<ItemStack> list = new ArrayList<>(List.of(
            sky(Items.OAK_LOG, "LOG", "&fWood", "COMMON", null),
            sky(Items.IRON_SWORD, "SWORD_U", "&aUncommon Sword", "UNCOMMON", null),
            sky(Items.DIAMOND_PICKAXE, "PICK_R", "&9Rare Pickaxe", "RARE", null),
            sky(Items.BOW, "BOW_E", "&5Epic Bow", "EPIC", null),
            sky(Items.GOLDEN_SWORD, "SWORD_L", "&6Legendary Sword", "LEGENDARY", null),
            sky(Items.NETHERITE_SWORD, "SWORD_M", "&dMythic Sword", "MYTHIC", null),
            sky(Items.DIAMOND, "GEM", "&bDivine Gem", "DIVINE", null),
            sky(Items.NETHER_STAR, "STAR", "&cSpecial Star", "SPECIAL", null),
            sky(Items.ENCHANTED_BOOK, "ENCHANTED_BOOK", "&9Enchanted Book", "RARE", book),
            sky(Items.PLAYER_HEAD, "PET", "&7[Lvl 20] &aIron Golem", "COMMON", null),
            sky(Items.PLAYER_HEAD, "PET", "&7[Lvl 100] &6Ender Dragon", "LEGENDARY", null),
            sky(Items.PLAYER_HEAD, "WHEAT_GENERATOR_5", "&9Wheat Minion V", "RARE", null),
            sky(Items.PAPER, "RUNE", "&fWhite Spiral Rune III", "COMMON", rune),
            sky(Items.EMERALD, "ADMIN", "&4Admin Thing", "ADMIN", null)));
        return list;
    }
}
