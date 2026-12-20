package dylan.islet.test;

import dylan.islet.guide.Guide;
import dylan.islet.guide.GuideScreen;
import dylan.islet.hud.Hud;
import dylan.islet.items.Items;
import dylan.islet.quests.Progress;
import dylan.islet.quests.QuestScreen;
import dylan.islet.words.Words;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.BookViewScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignTextSlot;
import org.spongepowered.asm.mixin.MixinEnvironment;

//minecraft set to every language we have, with real menus, talking, the quest log and the guide
public class WordsTest implements FabricClientGameTest {
    private static final String[] LANGUAGES = {"pt_br", "es_es", "mk_mk", "ru_ru"};

    @Override
    public void runTest(ClientGameTestContext context) {
        if (!Replay.wanted(this)) return;
        boolean guide = GuideTest.copyRepo();
        //loads everything we change in the game, a hook that doesnt fit stops the test here
        MixinEnvironment.getCurrentEnvironment().audit();
        Replay.inWorld(context, () -> {
            set(context, "pt_br");
            world(context);
            if (guide) {
                for (int i = 0; i < 1200 && !context.computeOnClient(mc -> Items.loaded()); i++) context.waitTicks(5);
                context.runOnClient(mc -> Guide.start());
                for (int i = 0; i < 1200 && Guide.book() == null; i++) context.waitTicks(5);
            }
            for (String language : LANGUAGES) {
                set(context, language);
                if (!context.computeOnClient(mc -> Words.on())) throw new AssertionError("no words for " + language);
                menu(context, "skyblock_menu", 13, language);
                menu(context, "skyblock_menu", 21, language);
                menu(context, "pets", 10, language);
                menu(context, "skyblock_menu", 55, language);
                menu(context, "shop_weapons", 10, language);
                menu(context, "bank", 11, language);
                context.runOnClient(mc -> {
                    mc.gui.setScreen(null);
                    mc.gui.hud.getChat().clearMessages(true);
                    for (String line : new String[] {"§e[NPC] Combat Merchant§f: For a price, you can have it all!", "§6§lRARE DROP! §r§aEnchanted Ender Pearl (+20% ✯ Magic Find)", "§aYou sold §fWheat §8x64 §afor §6160 Coins§a!", "§cYou don't have enough mana!"}) {
                        mc.gui.chatListener().handleSystemMessage(Component.literal(line), true);
                    }
                });
                context.waitTicks(50);
                context.takeScreenshot("words_" + language + "_talk");

                context.runOnClient(mc -> {
                    Progress.now().lastQuest = "relic_hunting";
                    mc.gui.setScreen(new QuestScreen(null));
                });
                context.waitTicks(10);
                context.takeScreenshot("words_" + language + "_quests");
                if (!guide) continue;
                context.runOnClient(mc -> Guide.open(mc, ""));
                context.waitTicks(20);
                for (String page : new String[] {"home", "page:" + Guide.book().doc().find("hub").id(), "page:" + Guide.book().doc().chapters.get("dungeons").pages().get(3).id(), "item:ASPECT_OF_THE_END", "item:AGATHA_NPC"}) {
                    context.runOnClient(mc -> ((GuideScreen) mc.gui.screen()).show(page));
                    context.waitTicks(12);
                    context.takeScreenshot("words_" + language + "_guide");
                }
                context.runOnClient(mc -> mc.gui.setScreen(null));
            }
            set(context, "en_us");
        });
    }

    //signs, name tags, the normal sidebar, a book, a dialog and the chat
    private static void world(ClientGameTestContext context) {
        context.runOnClient(mc -> {
            Hud.settings.enabled = false;
            mc.player.setXRot(0);
            mc.player.setYRot(0);
        });
        for (String command : new String[] {
            "setblock ~ ~1 ~3 oak_sign[rotation=8]{front_text:{messages:['','^^^^^^^^^^^^^^^','Enter amount','to order']}}",
            "summon pig ~2 ~ ~4 {NoAI:1b,CustomNameVisible:1b,CustomName:'[Lv30] Crypt Ghoul 2,000/2,000❤'}",
            "summon armor_stand ~-2 ~ ~4 {Invisible:1b,NoGravity:1b,CustomNameVisible:1b,CustomName:'CLICK'}",
            "summon text_display ~-2 ~3 ~5 {billboard:'center',text:'Seasons of Jerry'}",
            "scoreboard objectives add side dummy 'SKYBLOCK'",
            "scoreboard objectives setdisplay sidebar side",
            "scoreboard players set a side 2",
            "scoreboard players display name a side 'Purse: 1,234'",
            "scoreboard players set b side 1",
            "scoreboard players display name b side 'Late Summer 11th'",
            "tellraw @s {text:'[BOSS] Storm: Pathetic Maxor, just like expected.'}",
            "title @s actionbar 'Not enough mana!'"
        }) run(context, command);
        context.waitTicks(30);
        context.takeScreenshot("words_world");
        context.runOnClient(mc -> mc.player.openTextEdit((SignBlockEntity) mc.level.getBlockEntity(mc.player.blockPosition().offset(0, 1, 3)), SignTextSlot.FRONT));
        context.waitTicks(5);
        context.takeScreenshot("words_sign");
        context.runOnClient(mc -> mc.gui.setScreen(new BookViewScreen(new BookViewScreen.BookAccess(List.of(Component.literal("What is the name of the lady of the Nether?"))))));
        context.waitTicks(5);
        context.takeScreenshot("words_book");
        context.runOnClient(mc -> mc.gui.setScreen(null));
        run(context, "dialog show @s {type:'minecraft:notice',title:'Bazaar Orders',body:{type:'minecraft:plain_message',contents:'You have been outbid!'},action:{label:'Claim your rewards!'}}");
        context.waitTicks(20);
        context.takeScreenshot("words_dialog");
        context.runOnClient(mc -> {
            mc.gui.setScreen(null);
            Hud.settings.enabled = true;
        });
        run(context, "scoreboard objectives remove side");
        context.waitTicks(5);
    }

    private static void run(ClientGameTestContext context, String command) {
        context.runOnClient(mc -> {
            var server = mc.getSingleplayerServer();
            server.execute(() -> server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "execute as @p at @s run " + command));
        });
    }

    static void set(ClientGameTestContext context, String language) {
        var done = context.computeOnClient(mc -> {
            mc.getLanguageManager().setSelected(language);
            return mc.reloadResourcePacks();
        });
        while (!done.isDone()) context.waitTicks(5);
        context.waitTicks(40);
    }

    private static void menu(ClientGameTestContext context, String name, int slot, String language) {
        Replay.open(context, name);
        double[] at = context.computeOnClient(mc -> {
            var screen = (AbstractContainerScreen<?>) mc.gui.screen();
            var found = screen.getMenu().slots.get(slot);
            double scale = mc.getWindow().getGuiScale();
            return new double[] {(screen.leftPos + found.x + 8) * scale, (screen.topPos + found.y + 8) * scale};
        });
        context.getInput().setCursorPos(at[0], at[1]);
        context.waitTicks(3);
        context.takeScreenshot("words_" + language + "_" + name + "_" + slot);
    }
}
