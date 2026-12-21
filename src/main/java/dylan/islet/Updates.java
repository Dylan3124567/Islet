package dylan.islet;

import dylan.islet.popups.Invite;
import dylan.islet.popups.Social;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.fabricmc.loader.api.Version;
import net.fabricmc.loader.api.VersionParsingException;
import net.minecraft.SharedConstants;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;

//puts the newest islet next to the one thats running. fabric takes the newer one when the game starts again, and that one removes the old one
public class Updates {
    private static final UpdateSettings settings = Settings.add("updates", new UpdateSettings());
    private static final Path OLD = FabricLoader.getInstance().getConfigDir().resolve("islet").resolve("replaced.txt");
    private static final Pattern JAR = Pattern.compile("islet-([\\w.-]+)\\+([\\w.-]+)\\.jar");

    public static void setup() {
        ModContainer mod = FabricLoader.getInstance().getModContainer("islet").orElseThrow();
        Path own = mod.getOrigin().getPaths().getFirst();
        if (!Files.isRegularFile(own)) return; //started from the code
        ClientLifecycleEvents.CLIENT_STARTED.register(mc -> Util.ioPool().execute(() -> {
            try {
                cleanup(own);
                String found = settings.automatic ? look(own, mod.getMetadata().getVersion(), SharedConstants.getCurrentVersion().name()) : "";
                if (found.isEmpty()) return;
                mc.execute(() -> Social.add(new Invite("", List.of(Component.translatable("islet.updates.ready", found), Component.translatable("islet.updates.restart")), List.of(), 20)));
            } catch (IOException e) {
                Islet.LOG.warn("couldnt look for a new version", e);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }));
    }

    //gives back the version it got, or nothing
    public static String look(Path own, Version mine, String game) throws IOException, InterruptedException {
        for (GitHub.Download file : GitHub.files("latest")) {
            Matcher m = JAR.matcher(file.name());
            if (!m.matches() || !m.group(2).equals(game) || !newer(m.group(1), mine)) continue;
            Path next = own.resolveSibling(file.name());
            if (Files.exists(next)) return "";
            GitHub.get(file, next, done -> { });
            Settings.write(OLD, own.getFileName().toString());
            return m.group(1);
        }
        return "";
    }

    private static boolean newer(String version, Version mine) {
        try {
            return Version.parse(version).compareTo(mine) > 0;
        } catch (VersionParsingException e) {
            return false;
        }
    }

    //only ever the one we replaced
    public static void cleanup(Path own) throws IOException {
        if (!Files.exists(OLD)) return;
        String old = Files.readString(OLD);
        Matcher previous = JAR.matcher(old), running = JAR.matcher(own.getFileName().toString());
        if (!previous.matches() || !running.matches() || !previous.group(2).equals(running.group(2))) return;
        try {
            if (!newer(running.group(1), Version.parse(previous.group(1)))) return;
        } catch (VersionParsingException e) {
            return;
        }
        Files.deleteIfExists(own.resolveSibling(old));
        Files.delete(OLD);
    }
}
