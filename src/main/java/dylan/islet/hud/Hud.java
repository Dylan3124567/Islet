package dylan.islet.hud;

import dylan.islet.Chat;
import dylan.islet.Islet;
import dylan.islet.Settings;
import dylan.islet.SkyItem;
import dylan.islet.Skyblock;
import dylan.islet.quests.Objectives;
import dylan.islet.quests.Quests;
import dylan.islet.popups.Rules;
import dylan.islet.ui.SettingsScreen;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

//moves what hypixel squeezes into the action bar, scoreboard and tab list to proper places on the screen
public class Hud {
    private static final Pattern COOLDOWN = Pattern.compile("(\\d+(?:\\.\\d+)?)s");
    private static final Pattern ON_COOLDOWN = Pattern.compile("(?i)on cooldown for (\\d+(?:\\.\\d+)?)s");
    private static final Pattern ABILITY = Pattern.compile("Ability: (.+?)(?:  (?:RIGHT|LEFT) CLICK|  SNEAK)?");
    private static final int ACTION_BAR_TICKS = 60;

    public static HudSettings settings;
    public static Stats stats = new Stats();
    private static final Stats SAMPLE = Stats.sample();
    public static List<Widget> widgets;
    private static final Map<String, Widget> BY_ID = new HashMap<>();
    public static List<Component> board = List.of();
    private static List<Objectives.Seen> objectives = List.of();
    public static boolean editing; //the editor is open, widgets show sample text
    public static int version; //goes up when anything a widget says changed
    public static long ticks;
    public static int actionTime;
    public static boolean fake; //the tests feed their own tab list, singleplayer has one with just you in it

    private static ActionBar bar;
    private static String barText = "";
    private static Component rest = Component.empty();
    private static int restFor = -1;
    private static List<Component> seenSidebar = List.of();
    private static List<String> lastTab = List.of();
    private static Supplier<Screen> pending;

    public static void setup() {
        settings = Settings.add("hud", new HudSettings());
        widgets = Widgets.all();
        for (Widget widget : widgets) BY_ID.put(widget.id, widget);
        Layout.load(widgets);
        ItemExtras.setup();
        Keys.setup();

        HudElementRegistry.attachElementAfter(VanillaHudElements.HOTBAR, Islet.id("widgets"), Hud::draw);
        hide(VanillaHudElements.HEALTH_BAR, () -> bars() && on("health"));
        hide(VanillaHudElements.ARMOR_BAR, () -> bars() && on("defense"));
        hide(VanillaHudElements.FOOD_BAR, () -> active() && !stats.rift && settings.hideFood);
        hide(VanillaHudElements.SCOREBOARD, () -> active() && settings.replaceScoreboard && on("board"));
        hide(VanillaHudElements.OVERLAY_MESSAGE, () -> active() && settings.replaceActionBar && on("actionbar") && actionTime > 0);

        ClientTickEvents.END_CLIENT_TICK.register(Hud::tick);
        ClientReceiveMessageEvents.GAME.register((text, overlay) -> {
            if (overlay) actionBar(text);
        });
        Chat.onLine((text, plain) -> chat(plain));
        Skyblock.onChange(on -> reset());
        ItemTooltipCallback.EVENT.register((stack, context, flag, lines) -> {
            long coins = Skyblock.on() && ItemExtras.settings.sellValue ? ItemExtras.sellValue(stack) : 0;
            if (coins > 0) lines.add(Component.translatable("islet.hud.sell", String.format("%,d", coins)).withStyle(ChatFormatting.GRAY));
        });
        ClientCommandRegistrationCallback.EVENT.register((commands, access) -> commands.register(
            ClientCommands.literal("islet")
                .executes(run -> open(() -> new SettingsScreen(null)))
                .then(ClientCommands.literal("hud").executes(run -> open(() -> new HudEditor(null))))
        ));
    }

    public static boolean active() {
        return Skyblock.on() && settings.enabled;
    }

    private static boolean on(String id) {
        return BY_ID.get(id).place.on;
    }

    //hearts only go away once the bars have something to show
    private static boolean bars() {
        return active() && !stats.rift && stats.seenBars && settings.replaceHearts;
    }

    private static void hide(Identifier element, java.util.function.BooleanSupplier hidden) {
        HudElementRegistry.replaceElement(element, vanilla -> (g, delta) -> {
            if (!hidden.getAsBoolean()) vanilla.extractRenderState(g, delta);
        });
    }

    //the chat screen closes itself after a command, so the screen opens on the next tick
    private static int open(Supplier<Screen> screen) {
        pending = screen;
        return 1;
    }

    public static List<Objectives.Seen> objectives() {
        return objectives;
    }

    public static Stats view() {
        return editing ? SAMPLE : stats;
    }

    public static void changed() {
        version++;
    }

    //called when a widget is turned on or off, the action bar has to be cut again
    public static void layoutChanged() {
        Layout.version++;
        version++;
    }

    public static Widget widget(String id) {
        return BY_ID.get(id);
    }

    public static void reset() {
        pending = null;
        stats = new Stats();
        board = List.of();
        objectives = List.of();
        seenSidebar = List.of();
        lastTab = List.of();
        bar = null;
        barText = "";
        rest = Component.empty();
        restFor = -1;
        actionTime = 0;
        ticks = 0;
        Pickups.clear();
        version++;
    }

    private static void tick(Minecraft mc) {
        if (pending != null && !(mc.gui.screen() instanceof ChatScreen)) {
            Supplier<Screen> screen = pending;
            pending = null;
            if (mc.player != null && mc.gui.screen() == null) mc.gui.setScreen(screen.get());
        }
        while (Keys.SETTINGS.consumeClick()) {
            if (mc.player != null && mc.gui.screen() == null) mc.gui.setScreen(new SettingsScreen(null));
        }
        if (!Skyblock.on() || mc.player == null || !settings.enabled && !Quests.settings.enabled) return;

        ticks++;
        if (actionTime > 0 && --actionTime == 0) {
            stats.drillFuel = stats.secrets = stats.riftTime = "";
            bar = null;
            barText = "";
            version++;
        }
        if (Skyblock.sidebar() != seenSidebar) {
            seenSidebar = Skyblock.sidebar();
            sidebar(seenSidebar);
        }
        if (ticks % 20 == 0) readTab(mc);
        if (!settings.enabled || !settings.pickupLog) {
            if (!Pickups.log().isEmpty()) version++;
            Pickups.clear();
        }
        if (!settings.enabled) return;
        if (settings.pickupLog && ticks > 100 && Pickups.tick(mc, ticks)) version++;
        if (stats.abilityEnd >= ticks || ticks - stats.abilityTick <= 40 || !Pickups.log().isEmpty()) version++; //these change every tick
    }

    //the tests feed these too, singleplayer has no scoreboard to read
    public static void sidebar(List<Component> lines) {
        List<String> plain = lines.stream().map(Skyblock::plain).toList();
        boolean rift = stats.rift;
        boolean[] keep = Sidebar.read(plain, stats);
        if (rift != stats.rift) {
            stats.seenBars = false;
            stats.ability = stats.drillFuel = stats.secrets = stats.riftTime = "";
            stats.skillTick = stats.abilityTick = stats.abilityEnd = -1000;
            stats.defense = 0;
            actionTime = 0;
            bar = null;
            barText = "";
        }
        objectives = Objectives.sidebar(plain);
        boolean[] objective = Objectives.lines(plain);
        boolean hide = Quests.canReplace() && !objectives.isEmpty();
        List<Component> kept = new ArrayList<>();
        for (int i = 0; i < keep.length; i++) {
            if (keep[i] && !(hide && objective[i])) kept.add(lines.get(i));
        }
        board = kept;
        version++;
    }

    private static void readTab(Minecraft mc) {
        if (fake) return;
        var tab = mc.gui.hud.getTabList();
        List<String> names = new ArrayList<>();
        for (var info : tab.getPlayerInfos()) names.add(Skyblock.plain(tab.getNameForDisplay(info)));
        if (names.equals(lastTab)) return;
        lastTab = names;
        tab(names);
    }

    public static void tab(List<String> names) {
        TabList.read(names, stats);
        version++;
    }

    public static void actionBar(Component text) {
        if (!active()) return;
        String coded = Legacy.code(text);
        actionTime = ACTION_BAR_TICKS;
        if (coded.equals(barText)) return;
        barText = coded;
        stats.drillFuel = stats.secrets = stats.riftTime = "";
        bar = new ActionBar(coded, stats, ticks);
        restFor = -1;
        if (stats.abilityTick == ticks && Minecraft.getInstance().player != null) readAbility(Minecraft.getInstance().player.getMainHandItem());
        version++;
    }

    //the parts of the action bar that are left once the shown widgets took theirs
    public static Component rest() {
        if (bar == null) return Component.empty();
        if (restFor != Layout.version) {
            restFor = Layout.version;
            rest = Legacy.parse(bar.rest(Hud::taken));
        }
        return rest;
    }

    private static boolean taken(ActionBar.Kind kind) {
        boolean bars = !stats.rift && stats.seenBars;
        return switch (kind) {
            case HEALTH -> bars && on("health");
            case MANA -> bars && on("mana");
            case DEFENSE -> bars && on("defense");
            case SKILL -> on("skill");
            default -> on("gauges");
        };
    }

    private static void chat(String text) {
        if (!active() || Rules.fromPlayer(text) || Minecraft.getInstance().player == null) return;
        Matcher m = ON_COOLDOWN.matcher(text);
        if (!m.find()) return;
        ItemStack held = Minecraft.getInstance().player.getMainHandItem();
        stats.abilityEnd = ticks + (long) (Double.parseDouble(m.group(1)) * 20);
        stats.abilityTick = ticks;
        String name = heldAbility(held);
        stats.ability = name.isEmpty() ? stats.ability : name;
        if (stats.ability.isEmpty()) stats.ability = "Ability";
        version++;
    }

    //reads the cooldown from the lore of the item in your hand, nothing is guessed when it isnt there
    private static void readAbility(ItemStack held) {
        stats.abilityEnd = -1000;
        for (Component line : SkyItem.lore(held)) {
            String text = Skyblock.plain(line).trim();
            if (!text.startsWith("Cooldown: ")) continue;
            Matcher m = COOLDOWN.matcher(text.substring(10));
            if (m.find()) stats.abilityEnd = ticks + (long) (Double.parseDouble(m.group(1)) * 20);
            return;
        }
    }

    private static String heldAbility(ItemStack held) {
        for (Component line : SkyItem.lore(held)) {
            Matcher m = ABILITY.matcher(Skyblock.plain(line).trim());
            if (m.matches()) return m.group(1);
        }
        return "";
    }

    private static void draw(GuiGraphicsExtractor g, net.minecraft.client.DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (!active() || mc.gui.hud.isHidden() || mc.gui.screen() instanceof HudEditor) return;
        float tick = delta.getGameTimeDeltaPartialTick(false);
        for (Widget widget : widgets) {
            if (widget.place.on && widget.shows()) drawOne(g, widget, tick);
        }
    }

    public static void drawOne(GuiGraphicsExtractor g, Widget widget, float tick) {
        g.pose().pushMatrix();
        g.pose().translate(Layout.x(widget, g.guiWidth()), Layout.y(widget, g.guiHeight()));
        g.pose().scale(widget.place.scale, widget.place.scale);
        widget.draw(g, tick);
        g.pose().popMatrix();
    }
}
