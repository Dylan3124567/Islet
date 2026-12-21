package dylan.islet.guide;

import com.mojang.brigadier.arguments.StringArgumentType;
import dylan.islet.Islet;
import dylan.islet.items.Items;
import dylan.islet.items.Repo;
import java.nio.file.Path;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;

//the in game encyclopedia: /islet guide and /islet guide <words>
public class Guide {
    private static final Path ZIP = FabricLoader.getInstance().getGameDir().resolve("islet/repo.zip");

    private static volatile Book book;
    private static volatile boolean failed;
    private static volatile boolean loading;
    private static String pending;

    public static void setup() {
        ClientCommandRegistrationCallback.EVENT.register((commands, access) -> commands.register(
            ClientCommands.literal("islet").then(ClientCommands.literal("guide")
                .executes(run -> ask(""))
                .then(ClientCommands.argument("words", StringArgumentType.greedyString()).executes(run -> ask(StringArgumentType.getString(run, "words")))))
        ));
        //the chat screen closes itself after a command, so the guide opens on the next tick
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (pending == null) return;
            String words = pending;
            pending = null;
            if (mc.player != null && mc.gui.screen() == null) open(mc, words);
        });
    }

    private static int ask(String words) {
        pending = words;
        return 1;
    }

    public static void open(Minecraft mc, String words) {
        start();
        mc.gui.setScreen(new GuideScreen(mc.gui.screen(), words));
    }

    public static Book book() {
        return book;
    }

    public static boolean failed() {
        return failed;
    }

    //reads the repo and the written chapters on its own thread, the screen waits for it
    public static synchronized void start() {
        Items.start();
        if (book != null || loading) return;
        loading = true;
        failed = false;
        Thread thread = new Thread(() -> {
            long begin = System.currentTimeMillis();
            try {
                if (!Repo.usable(ZIP)) Repo.update(ZIP, ZIP.resolveSibling("repo.json"));
                Doc doc = new Doc();
                Library lib = new Library(ZIP, Stages.load(doc.order()));
                book = new Book(doc, lib, new Search(doc, lib));
                Islet.LOG.info("guide ready: " + lib.items.size() + " items, " + doc.pages.size() + " pages in " + (System.currentTimeMillis() - begin) + " ms");
            } catch (Exception e) {
                failed = true;
                Islet.LOG.warn("couldnt build the guide: " + e);
            }
            loading = false;
        }, "Islet guide");
        thread.setDaemon(true);
        thread.start();
    }
}
