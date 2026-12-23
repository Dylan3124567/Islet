package dylan.islet.world;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dylan.islet.Islet;
import dylan.islet.Settings;
import dylan.islet.Skyblock;
import dylan.islet.quests.Catalog;
import dylan.islet.quests.Current;
import dylan.islet.words.Words;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;

public final class IslandMaps {
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("islet/areas.json");
    private static final boolean XAERO = FabricLoader.getInstance().isModLoaded("xaeroworldmap");
    private static boolean dh = FabricLoader.getInstance().isModLoaded("distanthorizons");
    private static final Map<String, BlockPos> labels = new LinkedHashMap<>();
    private static JsonObject saved;
    private static ClientLevel selected;
    private static String island = "", previous = "";

    private static void failed(Throwable e) {
        dh = false;
        Islet.LOG.warn("Skipping the optional Distant Horizons integration for this session", e);
    }

    static void clear() {
        if (dh && selected != null) {
            try { Horizons.release(selected); }
            catch (LinkageError | RuntimeException e) { failed(e); }
        }
        selected = null;
        previous = island = "";
        labels.clear();
    }

    static void tick(Minecraft mc) {
        if ((!dh && !XAERO) || !Skyblock.on() || mc.level == null || mc.player == null) return;
        String id = Current.island();
        // Randomly generated floors and shafts cannot share a persistent map.
        if (id.isBlank() || id.equals("mineshaft") || id.equals("dungeon") || id.equals("kuudra")) {
            if (!id.isBlank() && !island.isEmpty()) clear();
            return;
        }
        if (!id.equals(island)) {
            clear();
            island = id;
            if (XAERO) load();
        }
        if (dh && selected == null && !mc.hasSingleplayerServer()) {
            try { if (Horizons.select(mc.level, id)) selected = mc.level; }
            catch (LinkageError | RuntimeException e) { failed(e); }
        }
        if (!XAERO || id.equals("dynamic") || id.equals("garden")) return;
        String area = Skyblock.area();
        if (area.isBlank() || area.length() > 56 || !area.equals(previous)) {
            previous = area;
            return;
        }
        if (labels.containsKey(area) || labels.size() >= 256) return;
        BlockPos pos = mc.player.blockPosition();
        labels.put(area, pos);
        JsonArray coords = new JsonArray();
        coords.add(pos.getX());
        coords.add(pos.getZ());
        saved.getAsJsonObject(island).add(area, coords);
        Settings.write(FILE, saved.toString());
    }

    private static void load() {
        if (saved == null) saved = Settings.read(FILE);
        if (!(saved.get(island) instanceof JsonObject)) saved.add(island, new JsonObject());
        for (var entry : saved.getAsJsonObject(island).entrySet()) {
            if (!(entry.getValue() instanceof JsonArray pair) || pair.size() != 2) continue;
            try { labels.put(entry.getKey(), new BlockPos(pair.get(0).getAsInt(), 0, pair.get(1).getAsInt())); }
            catch (RuntimeException ignored) { /* Skip a damaged coordinate. */ }
        }
        // Seed named destinations from the same coordinates used by quest navigation.
        for (var quest : Catalog.quests()) for (var step : quest.steps()) {
            if (step.place() == null || step.place().isBlank()) continue;
            var target = step.destination(quest.island());
            if (target != null && island.equals(target.island()))
                labels.putIfAbsent(step.place(), new BlockPos(target.x(), target.y(), target.z()));
        }
    }

    public static void draw(GuiGraphicsExtractor g, double x, double z, double scale) {
        if (!Skyblock.on() || labels.isEmpty() || !island.equals(Current.island())) return;
        var mc = Minecraft.getInstance();
        double zoom = scale / mc.getWindow().getGuiScale();
        var boxes = new ArrayList<net.minecraft.client.gui.navigation.ScreenRectangle>();
        for (var entry : labels.entrySet()) {
            var point = entry.getValue();
            String name = Words.text(entry.getKey());
            int width = mc.font.width(name);
            int left = (int) Math.round((g.guiWidth() - width) * .5 + (point.getX() - x) * zoom);
            int top = (int) Math.round(g.guiHeight() * .5 + (point.getZ() - z) * zoom) - 5;
            if (mc.player != null && Math.abs(point.getX() - mc.player.getX()) * zoom < width / 2 + 9
                    && Math.abs(point.getZ() - mc.player.getZ()) * zoom < 14)
                top = (int) Math.round(g.guiHeight() * .5 + (mc.player.getZ() - z) * zoom) - 22;
            if (left < 24 || left + width > g.guiWidth() - 24 || top < 20 || top > g.guiHeight() - 32) continue;
            var box = new net.minecraft.client.gui.navigation.ScreenRectangle(left - 4, top - 2, width + 8, 13);
            if (boxes.stream().anyMatch(box::overlaps)) continue;
            boxes.add(box);
            g.fill(left - 3, top - 2, left + width + 3, top + 10, 0x930F141C);
            g.text(mc.font, name, left, top, entry.getKey().equals(Skyblock.area()) ? 0xFFFFDC81 : 0xFFF6F1DD);
        }
    }
}
