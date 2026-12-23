package dylan.islet.quests;

import com.mojang.brigadier.arguments.StringArgumentType;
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
    private static final int BAR_TOP = 12, BAR_STEP = 19; //vanilla boss bars start at 12 and every bar takes 19
    private static final java.util.function.IntUnaryOperator JADE = jadeClearance();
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
            if (Current.live()) Learn.chat(plain);
        });
        Skyblock.onChange(on -> {
            Current.reset();
            realBars = 0;
            pending = null;
        });
        ClientCommandRegistrationCallback.EVENT.register((commands, access) -> commands.register(
            ClientCommands.literal("islet").then(ClientCommands.literal("quests").executes(run -> {
                if (!settings.enabled) {
                    run.getSource().sendFeedback(net.minecraft.network.chat.Component.translatable("islet.quests.disabled"));
                    return 0;
                }
                pending = new QuestScreen(null);
                return 1;
            })).then(ClientCommands.literal("npc")
                .executes(run -> findNpc(""))
                .then(ClientCommands.literal("clear").executes(run -> { Current.locate(null); return 1; }))
                .then(ClientCommands.argument("query", StringArgumentType.greedyString())
                    .executes(run -> findNpc(StringArgumentType.getString(run, "query")))))
        ));
    }

    private static int findNpc(String query) {
        if (!settings.enabled) return 0;
        pending = new QuestScreen(null, query);
        return 1;
    }

    //the chat screen closes itself after a command, so the screen opens on the next tick
    private static void tick(Minecraft mc) {
        if (pending != null && !(mc.gui.screen() instanceof net.minecraft.client.gui.screens.ChatScreen)) {
            mc.gui.setScreen(pending);
            pending = null;
        }
        if (!Skyblock.on() || mc.player == null) return;
        if (!settings.enabled) {
            Current.reset();
            return;
        }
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
            else Objectives.merge(found, seen);
        }
        realBars = canReplace() ? real : events.size();
        Current.objectives(found);
    }

    public static boolean canReplace() {
        return Current.live() && Hud.active() && Hud.widget("compass").place.on && settings.compass && settings.replaceServerObjective;
    }

    public static boolean replacing() {
        return canReplace() && Current.any();
    }

    //Preserve ordinary boss bars, including when an unrelated objective is pinned.
    public static Collection<LerpingBossEvent> visibleBars(Collection<LerpingBossEvent> all) {
        if (!replacing()) return all;
        return all.stream().filter(event -> !Objectives.isBar(Skyblock.plain(event.getName()))).toList();
    }

    //Jade is optional. Reserve space only when its tooltip is actually at the top.
    private static java.util.function.IntUnaryOperator jadeClearance() {
        if (FabricLoader.getInstance().isModLoaded("jade")) try {
            Class<?> renderer = Class.forName("snownee.jade.overlay.OverlayRenderer");
            var shown = renderer.getField("shown");
            Object animation = renderer.getField("animation").get(null);
            Object rect = animation.getClass().getField("rect").get(animation);
            var top = rect.getClass().getMethod("getY");
            var bottom = rect.getClass().getMethod("getBottom");
            return bars -> {
                try {
                    if (shown.getBoolean(null) && (float) top.invoke(rect) < bars + 36)
                        return Math.max(bars, (int) Math.ceil((float) bottom.invoke(rect)));
                } catch (ReflectiveOperationException ignored) { }
                return bars;
            };
        } catch (ReflectiveOperationException | LinkageError ignored) { }
        return bars -> bars;
    }

    public static int topClearance() {
        int bars = realBars == 0 ? 0 : BAR_TOP + BAR_STEP * (realBars - 1) + 8;
        return JADE.applyAsInt(bars);
    }
}
