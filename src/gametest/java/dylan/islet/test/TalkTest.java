package dylan.islet.test;

import com.mojang.blaze3d.platform.InputConstants;
import dylan.islet.hud.Hud;
import dylan.islet.inventory.Commands;
import dylan.islet.popups.Banner;
import dylan.islet.popups.Social;
import dylan.islet.popups.Toasts;
import dylan.islet.test.mixin.ChatLinesAccessor;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;

//npc dialogue and popups from real chat lines
public class TalkTest implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext context) {
        if (!Replay.wanted(this)) return;
        try (var world = context.worldBuilder().create()) {
            world.getConnection().waitForChunksRender();
            context.getInput().resizeWindow(1600, 900);
            var server = world.getServer();
            server.runCommand("execute at @p run summon minecraft:villager ~2 ~ ~3 {NoAI:1b,VillagerData:{profession:\"minecraft:armorer\",level:2,type:\"minecraft:plains\"}}");
            server.runCommand("execute at @p run summon minecraft:armor_stand ~2 ~0.4 ~3 {Invisible:1b,Marker:1b,CustomNameVisible:1b,CustomName:\"Smelter Sienna\"}");
            server.runCommand("execute at @p run tp @p ~ ~ ~ -33 5");
            context.runOnClient(mc -> {
                mc.options.guiScale().set(2);
                dylan.islet.Skyblock.set(true);
            });
            context.waitTicks(20);
            context.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(true));
            say(context, "§e[NPC] Smelter Sienna§f: Welcome! I run the §6Forge§f around here. Bring me §a64 Cobblestone §fand I'll show you how to §bsmelt §fthe good stuff.§7 [§a1/§a2§7]");
            context.waitTicks(22);
            context.takeScreenshot("talk_typing");
            context.waitTicks(80);
            context.takeScreenshot("talk_done");
            Component choices = Component.literal("§eSelect an option: \n").append(option("  §a➜ §a[Sure thing, partner!] ", "/me 1")).append(Component.literal("\n"))
                .append(option("  §a➜ §b[Could ya tell me the rules again?] ", "/me 2")).append(Component.literal("\n")).append(option("  §a➜ §c[Not right now.] ", "/me 3"));
            context.runOnClient(mc -> mc.gui.chatListener().handleSystemMessage(choices, true));
            context.waitTicks(8);
            context.takeScreenshot("talk_choices");
            inChat(context, false, "Sure thing");
            context.runOnClient(mc -> mc.gui.screen().onClose());
            inChat(context, true, "Sure thing");
            context.runOnClient(mc -> {
                mc.gui.setScreen(new InventoryScreen(mc.player));
                mc.player.inventoryMenu.setCarried(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_INGOT));
                mc.gui.chatListener().handleSystemMessage(choices, true);
                if (!(mc.gui.screen() instanceof InventoryScreen) || mc.player.inventoryMenu.getCarried().isEmpty())
                    throw new AssertionError("NPC prompt interrupted a carried item");
                mc.player.inventoryMenu.setCarried(net.minecraft.world.item.ItemStack.EMPTY);
            });
            context.waitTicks(2);
            context.runOnClient(mc -> {
                if (!(mc.gui.screen() instanceof dylan.islet.talk.ChoiceScreen)) throw new AssertionError("inventory swallowed NPC replies");
                mc.gui.setScreen(null);
            });
            context.waitTicks(160);

            say(context, "You earned 173 GEXP + 346 Event EXP from playing SkyBlock!");
            say(context, "§aYou are playing on profile: §eWatermelon§b (Co-op)");
            say(context, "§7Profile ID: f5f8c813-ba85-4c2d-ad70-f17915ca566a");
            say(context, "§cThere are blocks in the way!");
            say(context, "§cThere are blocks in the way!");
            say(context, "§cThere are blocks in the way!");
            say(context, "Friend > Robin joined.");
            say(context, "[60] Wren64: is it worth buying a ruby or jasper drill?");
            context.waitTicks(3);
            context.takeScreenshot("popups_sliding");
            say(context, "§b§lRARE DROP! §r§7(§r§f§r§73x §r§f§r§9Revenant Viscera§r§7) §r§b(+203% §r§b✯ Magic Find§r§b)");
            context.waitTicks(12);
            xp(context, "§3+5 Mining (1,234/5,000)");
            context.waitTicks(10);
            xp(context, "§3+12.5 Mining (1,246.5/5,000)");
            context.waitTicks(7);
            context.takeScreenshot("popups_drop");
            context.waitTicks(120);

            say(context, "§3§l▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬");
            say(context, "  §b§lSKILL LEVEL UP §3Farming §8VII➜§3VIII");
            say(context, "");
            say(context, "  §a§lREWARDS");
            say(context, "    §eFarmhand VIII");
            say(context, "     §fGrants §a+32 §6☘ Farming Fortune§f.");
            say(context, "    §8+§61,000 §7Coins");
            say(context, "§3§l▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬");
            context.waitTicks(5);
            context.takeScreenshot("popups_opening");
            context.waitTicks(30);
            context.takeScreenshot("popups_level");
            context.waitTicks(150);

            String rule = "▬".repeat(64);
            String offline = "   CO-OP » Unlocked while you were offline";
            for (String line : List.of(rule, "  §6§lCOLLECTION LEVEL UP §eBone §8II➜§eIII", offline, "", "  REWARDS",
                    "    §7§7[Lvl 1] §fSkeleton §7Recipe", rule, "§a§lCOLLECTION UNLOCKED! §aRaw Porkchop",
                    offline, rule, "  §6§lCOLLECTION LEVEL UP §eFeather §eI", offline, rule)) say(context, line);
            context.waitTicks(12);
            inChat(context, false, "COLLECTION", "Raw Porkchop", "Unlocked while", "Skeleton Recipe", "▬▬▬▬");
            context.runOnClient(mc -> {
                if (!Banner.busy()) throw new AssertionError("missing offline rewards");
                Banner.clear();
            });
            say(context, "  NEW AREA DISCOVERED!");
            say(context, "    ⏣ Village");
            context.waitTicks(12);
            context.runOnClient(mc -> {
                var titles = ClientReceiveMessageEvents.ALLOW_TITLE.invoker();
                if (titles.allowReceiveTitle(Component.literal("§6New Area Discovered!"))) throw new AssertionError("duplicate discovery title");
                if (titles.allowReceiveTitle(Component.literal("⏣ Village"))) throw new AssertionError("duplicate location title");
                if (!titles.allowReceiveTitle(Component.literal("Level up!"))) throw new AssertionError("unrelated title suppressed");
                Banner.clear();
            });
            context.waitTicks(32);

            say(context, "");
            say(context, "  §6§lOBJECTIVE COMPLETE");
            say(context, "");
            say(context, "    §a§lREWARD");
            say(context, "    §7§fUndead Sword");
            say(context, "");
            say(context, "");
            say(context, "  §6§lNEW OBJECTIVE");
            say(context, "  §fKill Zombies");
            say(context, "");
            say(context, "§aThis line stays in chat");
            context.waitTicks(45);
            context.takeScreenshot("popups_objective");
            inChat(context, false, "GEXP", "LEVEL UP", "OBJECTIVE", "Undead Sword");
            inChat(context, true, "This line stays");
            context.waitTicks(150);

            //what other people do gets an ender popup with buttons, and leaves the chat
            context.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(true));
            String dashes = "§9§m-----------------------------------------------------";
            String bars = "§9§m▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬";
            say(context, dashes);
            say(context, "§cThe party invite to §aMoony §chas expired!");
            say(context, dashes);
            say(context, "Friend > Robin left.");
            say(context, bars);
            say(context, "§eFriend request from §aMoony");
            say(context, Component.empty().append(option("§a[ACCEPT]", "/friend accept Moony")).append(Component.literal(" §8- ")).append(option("§c[DENY]", "/friend deny Moony")).append(Component.literal(" §8- ")).append(option("§7[IGNORE]", "/ignore add Moony")));
            say(context, bars);
            say(context, dashes + "\n§b[MVP§c+§b] Sunny §ehas invited you to join their party!\n§eYou have §c60 §eseconds to accept. §6Click here to join!\n" + dashes, "/party accept Sunny");
            context.waitTicks(3);
            context.takeScreenshot("social_opening");
            context.waitTicks(25);
            context.takeScreenshot("social_world");
            inChat(context, false, "has expired", "Friend request", "[ACCEPT]", "has invited you", "----", "▬▬▬▬", "Robin");
            context.runOnClient(mc -> {
                if (Banner.busy() || Toasts.busy()) throw new AssertionError("a party message looks like a reward");
                Commands.sent = "";
            });
            //with the mouse free the buttons can be clicked, the newest one takes the keys
            context.runOnClient(mc -> mc.gui.setScreen(new InventoryScreen(mc.player)));
            context.waitTicks(3);
            press(context, "accept", 0);
            context.takeScreenshot("social_screen");
            sent(context, "/party accept Sunny");
            context.waitTicks(20);
            context.runOnClient(mc -> mc.gui.setScreen(null));
            context.waitTicks(2);
            context.getInput().pressKey(InputConstants.KEY_K);
            context.waitTicks(2);
            sent(context, "/friend deny Moony");
            context.waitTicks(10);

            //lists and what players say are for reading, they stay
            say(context, dashes);
            say(context, "§6Party Members (2)");
            say(context, "§eParty Leader: §b[MVP§c+§b] Sunny §a●");
            say(context, dashes);
            say(context, "§b[MVP§c+§b] Sunny§f: you have joined my party, accept the trade request");
            context.waitTicks(3);
            inChat(context, true, "Party Members", "Party Leader", "accept the trade request");
            context.runOnClient(mc -> Social.clear());

            //a long one with an action the banner cannot offer
            say(context, "§3§l▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬");
            context.runOnClient(mc -> mc.gui.chatListener().handleSystemMessage(option(" §6§lBESTIARY §b§lZombie §8IV➜§bV", "/bestiary"), true));
            for (int i = 1; i <= 13; i++) say(context, "    §8+§b" + i + " §7Bestiary Stat");
            say(context, "§3§l▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬");
            context.waitTicks(80);
            context.takeScreenshot("popups_bestiary");
            inChat(context, false, "Bestiary Stat", "▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬§3");
            clickable(context, "/bestiary");
            say(context, "You received 20 Wheat.", "/viewrecipe WHEAT");
            clickable(context, "/viewrecipe WHEAT");
            say(context, dashes);
            say(context, "Unrelated server message");
            say(context, dashes);
            inChat(context, true, "Unrelated server message");

            for (int i = 0; i < 5; i++) say(context, "Robin" + i + " has sent you a trade request. Click here to accept!", "/trade Robin" + i);
            clickable(context, "/trade Robin0");
            inChat(context, false, "Robin4");

            //the same cards for friends who play in another language
            for (String language : new String[] {"pt_br", "ru_ru"}) {
                WordsTest.set(context, language);
                context.runOnClient(mc -> Social.clear());
                say(context, "§b[MVP§c+§b] Sunny §ejoined the party.");
                say(context, "§a[VIP] Robin §ehas sent you a trade request. §6Click here to accept!", "/trade Robin");
                say(context, bars);
                say(context, "§eFriend request from §aMoony");
                say(context, Component.empty().append(option("§a[ACCEPT]", "/friend accept Moony")).append(Component.literal(" §8- ")).append(option("§c[DENY]", "/friend deny Moony")).append(Component.literal(" §8- ")).append(option("§7[IGNORE]", "/ignore add Moony")));
                say(context, bars);
                say(context, dashes + "\n§b[MVP§c+§b] Sunny §ehas invited you to join their party!\n§eYou have §c60 §eseconds to accept. §6Click here to join!\n" + dashes, "/party accept Sunny");
                context.waitTicks(40);
                context.takeScreenshot("social_" + language);
            }
            WordsTest.set(context, "en_us");
            for (int scale = 1; scale <= 4; scale++) {
                int size = scale;
                context.runOnClient(mc -> {
                    Social.clear();
                    mc.options.guiScale().set(size);
                    mc.resizeGui();
                });
                say(context, dashes + "\n§b[MVP§c+§b] Sunny §ehas invited you to join their party!\n§eYou have §c60 §eseconds to accept. §6Click here to join!\n" + dashes, "/party accept Sunny");
                say(context, "§a[VIP] Robin §ehas sent you a trade request. §6Click here to accept!", "/trade Robin");
                say(context, "§b[MVP§c+§b] Sunny §ejoined the party.");
                say(context, "§e[NPC] §6Bestiary§f: hi");
                context.waitTicks(40);
                context.takeScreenshot("social_scale" + scale);
            }
            say(context, "[NPC] Smelter Sienna: Open the Forge", "/forge");
            clickable(context, "/forge");
            say(context, choices);
            context.runOnClient(mc -> {
                if (!(mc.gui.screen() instanceof dylan.islet.talk.ChoiceScreen)) throw new AssertionError("missing NPC choices");
                dylan.islet.Skyblock.set(false);
                if (mc.gui.screen() != null || dylan.islet.talk.Talk.showing() || Social.busy() || Banner.busy() || Toasts.busy()) throw new AssertionError("SkyBlock UI leaked to another world");
            });
        }
    }

    private static void clickable(ClientGameTestContext context, String command) {
        context.runOnClient(mc -> {
            var click = new ClickEvent.RunCommand(command);
            long lines = ((ChatLinesAccessor) mc.gui.hud.getChat()).lines().stream()
                .filter(line -> dylan.islet.Runs.of(line.content()).runs().stream().anyMatch(run -> click.equals(run.style().getClickEvent()))).count();
            if (lines != 1) throw new AssertionError(command + " should be clickable once, found " + lines);
        });
    }

    private static void inChat(ClientGameTestContext context, boolean there, String... parts) {
        context.runOnClient(mc -> {
            List<String> lines = ((ChatLinesAccessor) mc.gui.hud.getChat()).lines().stream().map(line -> line.content().getString()).toList();
            for (String part : parts) {
                if (lines.stream().anyMatch(line -> line.contains(part)) != there) throw new AssertionError((there ? "missing in chat: " : "still in chat: ") + part);
            }
        });
    }

    private static void sent(ClientGameTestContext context, String command) {
        context.runOnClient(mc -> {
            if (!Commands.sent.equals(command)) throw new AssertionError("wanted " + command + ", sent " + Commands.sent);
        });
    }

    //the middle of a button on one of the cards
    private static void press(ClientGameTestContext context, String name, int card) {
        double[] at = context.computeOnClient(mc -> {
            int[] spot = Social.spot(card, name);
            double scale = mc.getWindow().getGuiScale();
            return new double[] {spot[0] * scale, spot[1] * scale};
        });
        context.getInput().setCursorPos(at[0], at[1]);
        context.waitTicks(2);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(1);
    }

    private static void say(ClientGameTestContext context, String line, String command) {
        say(context, option(line, command));
    }

    private static void say(ClientGameTestContext context, Component line) {
        context.runOnClient(mc -> mc.gui.chatListener().handleSystemMessage(line, true));
    }

    private static Component option(String text, String command) {
        return Component.literal(text).withStyle(style -> style.withClickEvent(new ClickEvent.RunCommand(command)));
    }

    private static void say(ClientGameTestContext context, String line) {
        context.runOnClient(mc -> mc.gui.chatListener().handleSystemMessage(Component.literal(line), true));
    }

    private static void xp(ClientGameTestContext context, String line) {
        context.runOnClient(mc -> Hud.actionBar(Component.literal(line)));
    }
}
