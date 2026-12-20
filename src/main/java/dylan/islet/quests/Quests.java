package dylan.islet.quests;

import dylan.islet.Chat;
import dylan.islet.Islet;
import dylan.islet.Settings;
import dylan.islet.Skyblock;
import dylan.islet.hud.Hud;
import dylan.islet.mixin.BossHealthOverlayAccessor;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.LerpingBossEvent;

public class Quests {
    private static final int BAR_TOP = 12, BAR_STEP = 19, JADE = 40; //vanilla boss bars start at 12 and every bar takes 19
    private static final boolean JADE_LOADED = FabricLoader.getInstance().isModLoaded("jade");
    public static QuestSettings settings;
    private static int realBars;
    private static net.minecraft.client.gui.screens.Screen pending;

    public static void setup() {
        settings = Settings.add("quests", new QuestSettings());
        Catalog.load();
        Progress.setup();
        HudElementRegistry.attachElementAfter(VanillaHudElements.HOTBAR, Islet.id("quest_marker"), (g, delta) -> Marker.draw(g, delta.getGameTimeDeltaPartialTick(false)));
        ClientTickEvents.END_CLIENT_TICK.register(Quests::tick);
        Chat.onLine((text, plain) -> {
            if (Skyblock.on()) Learn.chat(plain);
        });
        Skyblock.onChange(on -> Current.reset());
        ClientCommandRegistrationCallback.EVENT.register((commands, access) -> commands.register(
            ClientCommands.literal("islet").then(ClientCommands.literal("quests").executes(run -> {
                pending = new QuestScreen(null);
                return 1;
            }))
        ));
    }

    //the chat screen closes itself after a command, so the screen opens on the next tick
    private static void tick(Minecraft mc) {
        if (pending != null && !(mc.gui.screen() instanceof net.minecraft.client.gui.screens.ChatScreen)) {
            mc.gui.setScreen(pending);
            pending = null;
        }
        if (!Skyblock.on() || mc.player == null) return;
        if (mc.player.tickCount % 5 == 0) readBars(mc);
        Current.tick(mc);
        Learn.tick(mc);
    }

    //the boss bar objective counts as an objective, and the rest of the bars decide how far down the compass goes
    private static void readBars(Minecraft mc) {
        var events = ((BossHealthOverlayAccessor) mc.gui.hud.getBossOverlay()).islet$events();
        List<Objectives.Seen> found = new ArrayList<>(Hud.objectives());
        int real = 0;
        for (LerpingBossEvent event : events.values()) {
            Objectives.Seen seen = Objectives.bar(Skyblock.plain(event.getName()));
            if (seen == null) real++;
            else if (found.stream().noneMatch(one -> one.text().equals(seen.text()))) found.add(seen);
        }
        realBars = real;
        Current.objectives(found);
    }

    public static boolean replacing() {
        return Current.live() && settings.compass && settings.replaceServerObjective && Current.any();
    }

    //the objective bar is hidden only when the compass says the same thing
    public static Collection<LerpingBossEvent> visibleBars(Collection<LerpingBossEvent> all) {
        if (!replacing()) return all;
        return all.stream().filter(event -> !Objectives.isBar(Skyblock.plain(event.getName()))).toList();
    }

    //how far down the compass has to sit to clear real boss bars and the Jade box
    public static int topClearance() {
        int bars = realBars == 0 ? 0 : BAR_TOP + BAR_STEP * (realBars - 1) + 8;
        return Math.max(bars, JADE_LOADED ? JADE : 0);
    }
}
