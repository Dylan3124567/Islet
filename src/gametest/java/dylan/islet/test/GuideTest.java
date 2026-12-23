package dylan.islet.test;

import com.google.gson.JsonObject;
import com.mojang.blaze3d.platform.InputConstants;
import dylan.islet.guide.Book;
import dylan.islet.guide.Guide;
import dylan.islet.guide.GuideScreen;
import dylan.islet.items.Items;
import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.KeyEvent;

//the guide: the start page, chapters, search, item pages, npc pages and a small window
public class GuideTest implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext context) {
        if (!Replay.wanted(this)) return;
        if (!copyRepo()) {
            System.out.println("skipped, set ISLET_REPO to islet/repo.zip");
            return;
        }

        try (var world = context.worldBuilder().create()) {
            world.getConnection().waitForChunksRender();
            context.getInput().resizeWindow(1600, 900);
            context.runOnClient(mc -> {
                mc.options.guiScale().set(2);
                dylan.islet.Skyblock.set(false);
                Guide.start();
            });
            for (int i = 0; i < 1200 && !Items.loaded(); i++) context.waitTicks(5);
            if (!Items.loaded() || context.computeOnClient(mc -> dylan.islet.guide.Icons.of("ASPECT_OF_THE_END").isEmpty()))
                throw new AssertionError("opening the guide outside SkyBlock must load its item icons");
            for (int i = 0; i < 1200 && Guide.book() == null; i++) context.waitTicks(5);
            Book book = Guide.book();
            if (book == null) throw new AssertionError("the guide did not load");
            System.out.println("guide: " + book.lib().items.size() + " items, " + book.doc().pages.size() + " pages");

            context.runOnClient(mc -> Guide.open(mc, ""));
            context.waitTicks(20);
            context.takeScreenshot("guide_start");
            for (String index : java.util.List.of("journey", "systems", "items")) {
                show(context, index);
                context.takeScreenshot("guide_" + index);
            }

            show(context, "page:" + book.doc().find("hub").id());
            context.takeScreenshot("guide_chapter");
            show(context, "page:" + book.doc().chapters.get("dungeons").pages().get(3).id());
            context.takeScreenshot("guide_chapter_floor");
            show(context, "page:" + book.doc().chapters.get("hub").pages().get(2).id());
            context.takeScreenshot("guide_chapter_npcs");

            look(context, "aspect end");
            context.takeScreenshot("guide_search");
            context.runOnClient(mc -> {
                var guide = (GuideScreen) mc.gui.screen();
                guide.keyPressed(new KeyEvent(InputConstants.KEY_RETURN, 0, 0));
                guide.keyPressed(new KeyEvent(InputConstants.KEY_LEFT, 0, InputConstants.MOD_ALT));
                if (!(guide.getFocused() instanceof EditBox search) || !search.getValue().equals("aspect end")) throw new AssertionError("Enter failed or Back lost the query");
                mc.resizeGui();
                guide.keyPressed(new KeyEvent(InputConstants.KEY_RIGHT, 0, InputConstants.MOD_ALT));
                if (guide.getFocused() instanceof EditBox) throw new AssertionError("Forward left a stale query after resizing");
            });
            look(context, "asepct of teh end");
            context.takeScreenshot("guide_search_typo");
            look(context, "");

            show(context, "item:ASPECT_OF_THE_END");
            context.takeScreenshot("guide_item_crafted");
            show(context, "item:ENDER_PEARL");
            context.takeScreenshot("guide_item_drop");
            show(context, "item:MEDIUM_FROG_TREAT");
            context.takeScreenshot("guide_item_shop");
            String none = book.lib().ordered.stream().filter(info -> book.lib().made(info.id).isEmpty() && !info.mob() && info.rarity >= 3 && !info.name.isBlank()).map(info -> info.id).findFirst().orElse("ASPECT_OF_THE_END");
            System.out.println("item without data: " + none);
            show(context, "item:" + none);
            context.takeScreenshot("guide_item_nodata");
            show(context, "item:AGATHA_NPC");
            context.takeScreenshot("guide_npc");
            show(context, "stage:dwarven");
            context.takeScreenshot("guide_stage_items");
            show(context, "npcs");
            context.takeScreenshot("guide_npcs");

            context.getInput().resizeWindow(640, 400);
            context.waitTicks(10);
            show(context, "home");
            context.takeScreenshot("guide_small_start");
            show(context, "page:" + book.doc().find("hub").id());
            context.takeScreenshot("guide_small_page");
            show(context, "item:ASPECT_OF_THE_END");
            context.takeScreenshot("guide_small_item");
            look(context, "archer");
            context.takeScreenshot("guide_small_search");
            show(context, "item:JAX_NPC");
            context.takeScreenshot("guide_small_npc");
            context.getInput().resizeWindow(1600, 900);
            context.waitTicks(10);
            context.runOnClient(mc -> mc.gui.setScreen(null));
        }
    }

    private static void show(ClientGameTestContext context, String go) {
        context.runOnClient(mc -> ((GuideScreen) mc.gui.screen()).show(go));
        context.waitTicks(8);
    }

    private static void look(ClientGameTestContext context, String text) {
        context.runOnClient(mc -> ((GuideScreen) mc.gui.screen()).look(text));
        context.waitTicks(8);
    }

    //false when there is no repo to copy
    static boolean copyRepo() {
        String repo = System.getenv("ISLET_REPO");
        if (repo == null) return false;
        try {
            Path dir = FabricLoader.getInstance().getGameDir().resolve("islet");
            Files.createDirectories(dir);
            Files.copy(Path.of(repo), dir.resolve("repo.zip"), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            JsonObject state = new JsonObject();
            state.addProperty("sha", "test");
            state.addProperty("checked", System.currentTimeMillis());
            Files.writeString(dir.resolve("repo.json"), state.toString());
            return true;
        } catch (java.io.IOException e) {
            throw new RuntimeException(e);
        }
    }
}
