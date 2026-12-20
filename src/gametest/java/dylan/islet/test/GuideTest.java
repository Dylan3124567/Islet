package dylan.islet.test;

import com.google.gson.JsonObject;
import dylan.islet.guide.Book;
import dylan.islet.guide.Guide;
import dylan.islet.guide.GuideScreen;
import dylan.islet.items.Items;
import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.loader.api.FabricLoader;

//the guide: the start page, chapters, search, item pages, npc pages and a small window
public class GuideTest implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext context) {
        if (!Replay.wanted(this)) return;
        if (!copyRepo()) {
            System.out.println("skipped, set ISLET_REPO to islet/repo.zip");
            return;
        }

        Replay.inWorld(context, () -> {
            for (int i = 0; i < 1200 && !context.computeOnClient(mc -> Items.loaded()); i++) context.waitTicks(5);
            context.runOnClient(mc -> Guide.start());
            for (int i = 0; i < 1200 && Guide.book() == null; i++) context.waitTicks(5);
            Book book = Guide.book();
            if (book == null) throw new AssertionError("the guide did not load");
            System.out.println("guide: " + book.lib().items.size() + " items, " + book.doc().pages.size() + " pages");

            context.runOnClient(mc -> Guide.open(mc, ""));
            context.waitTicks(20);
            context.takeScreenshot("guide_start");

            show(context, "page:" + book.doc().find("hub").id());
            context.takeScreenshot("guide_chapter");
            show(context, "page:" + book.doc().chapters.get("dungeons").pages().get(3).id());
            context.takeScreenshot("guide_chapter_floor");
            show(context, "page:" + book.doc().chapters.get("hub").pages().get(2).id());
            context.takeScreenshot("guide_chapter_npcs");

            look(context, "aspect end");
            context.takeScreenshot("guide_search");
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
            context.getInput().resizeWindow(1600, 900);
            context.waitTicks(10);
            context.runOnClient(mc -> mc.gui.setScreen(null));
        });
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
