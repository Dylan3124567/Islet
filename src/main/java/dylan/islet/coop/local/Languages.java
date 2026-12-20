package dylan.islet.coop.local;

import dylan.islet.GitHub;
import dylan.islet.Islet;
import dylan.islet.coop.Coop;
import dylan.islet.coop.CoopScreen;
import dylan.islet.popups.Invite;
import dylan.islet.popups.Social;
import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;

//translates on this computer. the language files arent part of the mod, they come from github when somebody here needs one
public class Languages {
    private static final Path FOLDER = FabricLoader.getInstance().getConfigDir().resolve("islet").resolve("languages");
    private static final long REST = 600_000; //ms, until it lets go of the memory

    //from one language to another
    private static class Pack {
        volatile Path file; //null until its here
        volatile Language open;
        volatile double done = -1; //of the download, 0 to 1
        volatile long used;
    }

    private static final Map<String, Pack> packs = new ConcurrentHashMap<>();
    private static boolean clean;
    //one after another and behind the game, so the frames dont suffer
    private static final ExecutorService THREAD = Executors.newSingleThreadExecutor(work -> {
        Thread thread = new Thread(work, "islet translator");
        thread.setDaemon(true);
        thread.setPriority(Thread.MIN_PRIORITY);
        return thread;
    });

    //gets the file when theres none yet. tries once, then again after a restart
    public static void need(String from, String to, String name) {
        clean = false;
        packs.computeIfAbsent(from + " " + to, key -> {
            Pack pack = new Pack();
            Util.ioPool().execute(() -> find(pack, pairs(from, to), name));
            return pack;
        });
    }

    //pb is how they call the portuguese from brazil, the other one is better than none
    private static List<String> names(String code) {
        return switch (code) {
            case "pt-BR" -> List.of("pb", "pt");
            case "pt-PT" -> List.of("pt", "pb");
            case "zh-TW", "zh-HK" -> List.of("zt", "zh");
            default -> List.of(code.substring(0, 2));
        };
    }

    private static List<String> pairs(String from, String to) {
        List<String> pairs = new ArrayList<>();
        for (String a : names(from)) {
            for (String b : names(to)) pairs.add("translate-" + a + "_" + b + "-");
        }
        return pairs;
    }

    private static void find(Pack pack, List<String> pairs, String name) {
        try {
            Files.createDirectories(FOLDER);
            for (String pair : pairs) {
                try (DirectoryStream<Path> here = Files.newDirectoryStream(FOLDER, pair + "*.argosmodel")) {
                    for (Path file : here) pack.file = file;
                }
                if (pack.file != null) return;
            }
            List<GitHub.Download> files = GitHub.files("tags/languages");
            for (String pair : pairs) {
                for (GitHub.Download file : files) {
                    if (!file.name().matches(pair + "[\\w.]+\\.argosmodel")) continue;
                    Path to = FOLDER.resolve(file.name());
                    tell("getting", name, file.size() / 1_000_000);
                    GitHub.get(file, to, done -> {
                        if (!Coop.settings.local) throw new CancellationException();
                        pack.done = done;
                    });
                    pack.file = to;
                    tell("got", name);
                    return;
                }
            }
            tell("none", name);
        } catch (IOException e) {
            Islet.LOG.warn("couldnt get the language file", e);
            tell("failed", name);
        } catch (CancellationException e) {
            Islet.LOG.info("turned off, stopped the download");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } finally {
            pack.done = -1;
        }
    }

    private static void tell(String what, Object... words) {
        Minecraft mc = Minecraft.getInstance();
        mc.execute(() -> {
            boolean fine = what.equals("getting") || what.equals("got");
            if (fine && mc.gui.screen() instanceof CoopScreen) return; //it says so there
            Social.add(new Invite("", List.of(Component.translatable("islet.coop.language." + what, words)), List.of(), 10));
        });
    }

    public static boolean ready(String from, String to) {
        Pack pack = packs.get(from + " " + to);
        return pack != null && pack.file != null;
    }

    public static CompletableFuture<String> say(String from, String to, String text) {
        Pack pack = packs.get(from + " " + to);
        return CompletableFuture.supplyAsync(() -> {
            try {
                Language open = pack.open;
                if (open == null) open = new Language(pack.file, from.substring(0, 2), to.substring(0, 2));
                pack.used = System.currentTimeMillis();
                pack.open = open;
                return open.say(text);
            } catch (IOException | RuntimeException e) {
                pack.file = null; //the website does it then
                throw new IllegalStateException("couldnt read the language file", e);
            }
        }, THREAD);
    }

    //how far the download is, -1 without one
    public static double done() {
        return packs.values().stream().mapToDouble(pack -> pack.done).max().orElse(-1);
    }

    //once a second
    public static void tick() {
        long now = System.currentTimeMillis();
        for (Pack pack : packs.values()) {
            if (pack.open != null && now - pack.used > REST) pack.open = null;
        }
    }

    //turned off, so the files go too
    public static void forget() {
        if (clean) return;
        packs.clear();
        clean = true;
        if (!Files.exists(FOLDER)) return;
        THREAD.execute(() -> {
            try (DirectoryStream<Path> files = Files.newDirectoryStream(FOLDER, "*.argosmodel")) {
                for (Path file : files) Files.delete(file);
            } catch (IOException e) {
                Islet.LOG.warn("couldnt remove the language files", e);
            }
        });
    }
}
