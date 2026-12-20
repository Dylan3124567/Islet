package dylan.islet.test;

import dylan.islet.hud.Hud;
import dylan.islet.mixin.BossHealthOverlayAccessor;
import dylan.islet.quests.Progress;
import dylan.islet.quests.QuestScreen;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.LerpingBossEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.BossEvent;

//pictures of the quest marker, the compass and the quest log
public class QuestsTest implements FabricClientGameTest {
    private static final List<String> TAB = List.of("          Coop (2)", "[6] Player1", "", "               Info", "Area: Hub", " Server: mini92BM", "", "Profile: Watermelon");

    @Override
    public void runTest(ClientGameTestContext context) {
        if (!Replay.wanted(this)) return;
        Replay.inWorld(context, () -> {
            context.runOnClient(mc -> {
                Hud.fake = true;
                Hud.tab(TAB);
                Progress.use(new Progress());
                mc.player.setNoGravity(true);
                sidebar("Objective \u2190", "Talk to Smelter Sienna");
                bar("Objective: Talk to Smelter Sienna");
            });
            at(context, -4 + 6, 66, -189 + 9, 180 - 34, 5);
            context.waitTicks(30);
            context.takeScreenshot("quest_marker_near");

            at(context, -4 + 70, 70, -189 + 100, 180 - 36, 4);
            context.waitTicks(12);
            context.takeScreenshot("quest_marker_far");

            at(context, -4 + 3, 64, -189 + 3, 180 - 45, 8);
            context.waitTicks(12);
            context.takeScreenshot("quest_marker_close");

            at(context, -4, 66, -189 - 40, 180 - 10, 0);
            context.waitTicks(12);
            context.takeScreenshot("quest_marker_behind");

            at(context, -4 + 60, 66, -189 + 30, 90 - 20, 0);
            context.waitTicks(12);
            context.takeScreenshot("quest_marker_side");

            context.runOnClient(mc -> {
                bar("Wither King");
                bar("Corrupted Dragon");
            });
            at(context, -4 + 6, 66, -189 + 9, 180 - 34, 5);
            context.waitTicks(15);
            context.takeScreenshot("quest_compass_bossbars");

            context.runOnClient(mc -> {
                clearBars();
                sidebar("Objective", "Talk to Smelter Sienna", "Give Iron Ingot to Rusty");
                bar("Objective: Talk to Smelter Sienna");
            });
            context.waitTicks(20);
            context.takeScreenshot("quest_two_objectives");

            context.runOnClient(mc -> {
                clearBars();
                sidebar("Objective \u2191", "Talk to Lift Operator");
                bar("Objective: Talk to Lift Operator");
            });
            context.waitTicks(20);
            context.takeScreenshot("quest_other_island");

            context.runOnClient(mc -> {
                clearBars();
                sidebar("Objective \u2191", "Find the secret door");
                bar("Objective: Find the secret door");
            });
            context.waitTicks(20);
            context.takeScreenshot("quest_arrow_only");

            //nobody to point at and no arrow, this used to crash in the hub
            context.runOnClient(mc -> {
                clearBars();
                sidebar("Objective", "Find the secret door");
            });
            context.waitTicks(20);

            context.runOnClient(mc -> {
                Progress progress = Progress.now();
                progress.finish("saving_up");
                progress.finish("auctioneer");
                progress.start("time_to_mine", false);
                progress.start("lost_and_found", true);
                progress.tick(dylan.islet.quests.Catalog.quest("slayer_voidgloom"), 0);
                progress.start("slayer_voidgloom", false);
                progress.track("lost_and_found");
                progress.lastQuest = "slayer_voidgloom";
                progress.lastCategory = "all";
                mc.gui.setScreen(new QuestScreen(null));
            });
            context.waitTicks(10);
            context.takeScreenshot("quest_log");

            context.runOnClient(mc -> {
                Progress.now().lastQuest = "garden_visitors";
                Progress.now().lastQuest = "relic_hunting";
                mc.gui.setScreen(new QuestScreen(null));
            });
            context.waitTicks(10);
            context.takeScreenshot("quest_log_rewards");

            context.getInput().typeChars("sulphur");
            context.waitTicks(8);
            context.takeScreenshot("quest_log_search");

            context.runOnClient(mc -> {
                QuestScreen.stretch = " and more words";
                mc.gui.setScreen(new QuestScreen(null));
            });
            context.waitTicks(10);
            context.takeScreenshot("quest_log_long");
            context.runOnClient(mc -> {
                QuestScreen.stretch = "";
                mc.gui.setScreen(null);
            });
            context.getInput().resizeWindow(854, 480);
            context.runOnClient(mc -> mc.gui.setScreen(new QuestScreen(null)));
            context.waitTicks(10);
            context.takeScreenshot("quest_log_small");
            context.runOnClient(mc -> mc.gui.setScreen(null));
            context.getInput().resizeWindow(1600, 900);
            context.waitTicks(3);
        });
    }

    private static void at(ClientGameTestContext context, double x, double y, double z, float yaw, float pitch) {
        context.runOnClient(mc -> {
            mc.player.setPos(x, y, z);
            mc.player.setYRot(yaw);
            mc.player.setXRot(pitch);
            mc.player.yRotO = yaw;
            mc.player.xRotO = pitch;
            mc.player.setDeltaMovement(0, 0, 0);
            mc.player.getAbilities().flying = true;
        });
        context.waitTicks(2);
    }

    private static void sidebar(String... objective) {
        List<Component> lines = new java.util.ArrayList<>(List.of(Component.literal("12/18/26 m92BM"), Component.literal("  "), Component.literal(" Early Winter 1st"),
            Component.literal(" \ue067 Village"), Component.literal("      "), Component.literal(objective[0])));
        for (int i = 1; i < objective.length; i++) lines.add(Component.literal(objective[i]));
        lines.addAll(List.of(Component.literal("         "), Component.literal("Purse: 17,798"), Component.literal("         "), Component.literal("www.hypixel.net")));
        Hud.sidebar(lines);
    }

    private static void bar(String name) {
        var events = ((BossHealthOverlayAccessor) Minecraft.getInstance().gui.hud.getBossOverlay()).islet$events();
        events.put(UUID.randomUUID(), new LerpingBossEvent(UUID.randomUUID(), Component.literal(name), 1f, BossEvent.BossBarColor.YELLOW, BossEvent.BossBarOverlay.PROGRESS, false, false, false));
    }

    private static void clearBars() {
        ((BossHealthOverlayAccessor) Minecraft.getInstance().gui.hud.getBossOverlay()).islet$events().clear();
    }
}
