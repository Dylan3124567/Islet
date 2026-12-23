package dylan.islet.world;

import dylan.islet.Settings;
import dylan.islet.Skyblock;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLevelEvents;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;

//the slime blocks that shoot you to another island get arrows on them, pointing to where you fly
public class Pads {
    private static final int SIDE = 5; //how far the sign can float from its pad
    private static final int BELOW = 9;
    private static final int MAX = 100;
    private static final int LOOK = 6;

    public static WorldSettings settings;
    private static final Map<BlockPos, Integer> lastSeen = new HashMap<>();
    private static volatile Map<BlockPos, Pad> pads = Map.of(); //read while chunks are built, so its swapped and never changed

    public static void setup() {
        settings = Settings.add("world", new WorldSettings());
        ModelLoadingPlugin.register(plugin -> plugin.modifyBlockModelAfterBake().register((model, context) ->
            context.state().is(Blocks.SLIME_BLOCK) ? new PadModel(model, context.baker())
                : context.state().is(Blocks.END_PORTAL_FRAME) ? new PedestalModel(model, context.baker())
                : MithrilModel.wrap(model, context.baker(), context.state())));
        ClientLevelEvents.AFTER_CLIENT_LEVEL_CHANGE.register((mc, level) -> {
            lastSeen.clear();
            pads = Map.of();
            MithrilModel.clear();
            IslandMaps.clear();
            NoteMusic.reset();
        });
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (mc.player != null && mc.player.tickCount % 5 == 0) {
                find(mc);
                PedestalModel.update(mc);
                MithrilModel.update(mc);
                if (mc.player.tickCount >= 20) IslandMaps.tick(mc);
            }
        });
        Skyblock.onChange(on -> {
            if (!on) IslandMaps.clear();
            if (!on) NoteMusic.reset();
            if (!on) set(Minecraft.getInstance().level, Map.of());
            if (!on) PedestalModel.update(Minecraft.getInstance());
            if (!on) MithrilModel.update(Minecraft.getInstance());
        });
    }

    //null for a slime block that is just a slime block
    public static Pad at(BlockPos pos) {
        return pads.get(pos);
    }

    public static void find(Minecraft mc) {
        ClientLevel level = mc.level;
        if (level == null || !Skyblock.on() || Skyblock.onIsland() || !settings.boosterPads) {
            set(level, Map.of());
            return;
        }
        Map<BlockPos, Pad> found = new HashMap<>();
        Set<BlockPos> done = new HashSet<>();
        for (Entity entity : level.entitiesForRendering()) {
            Component text = entity instanceof Display.TextDisplay display ? display.getText() : entity.getCustomName();
            if (text == null) continue;
            String label = Skyblock.plain(text).strip().toLowerCase(java.util.Locale.ROOT);
            if (!(label.contains("travel to") || label.contains("warp to") || label.contains("viajar para")
                    || label.contains("viajar a ") || label.contains("launch pad"))) continue;
            BlockPos start = slime(level, entity.blockPosition());
            if (start == null || done.contains(start)) continue;
            Set<BlockPos> blocks = spread(level, start);
            Pad pad = Pad.of(way(level, blocks), blocks); //again every time, the chunk beside it may have just come in
            for (BlockPos pos : blocks) found.put(pos, pad);
            done.addAll(blocks);
        }
        int now = mc.player.tickCount;
        for (var pos : found.keySet()) lastSeen.put(pos, now);
        // Holograms disappear at entity tracking distance and briefly during refreshes.
        pads.forEach((pos, pad) -> {
            if (!found.containsKey(pos) && (now - lastSeen.getOrDefault(pos, now) < 20 || pos.distSqr(mc.player.blockPosition()) > 32 * 32)
                    && level.hasChunkAt(pos) && level.getBlockState(pos).is(Blocks.SLIME_BLOCK)) found.put(pos, pad);
        });
        lastSeen.keySet().retainAll(found.keySet());
        set(level, Map.copyOf(found));
    }

    private static void set(ClientLevel level, Map<BlockPos, Pad> next) {
        Map<BlockPos, Pad> before = pads;
        if (before.equals(next)) return;
        pads = next;
        if (level == null) return;
        Set<BlockPos> changed = new HashSet<>(before.keySet());
        changed.addAll(next.keySet());
        for (BlockPos pos : changed) {
            if (java.util.Objects.equals(before.get(pos), next.get(pos)) || !level.getChunkSource().hasChunk(pos.getX() >> 4, pos.getZ() >> 4)) continue;
            int x = pos.getX() >> 4, y = pos.getY() >> 4, z = pos.getZ() >> 4;
            level.setSectionRangeDirty(x, y, z, x, y, z);
        }
    }

    private static BlockPos slime(ClientLevel level, BlockPos sign) {
        BlockPos best = null;
        for (BlockPos pos : BlockPos.betweenClosed(sign.offset(-SIDE, -BELOW, -SIDE), sign.offset(SIDE, 0, SIDE))) {
            if (!level.getBlockState(pos).is(Blocks.SLIME_BLOCK)) continue;
            if (best == null || pos.distSqr(sign) < best.distSqr(sign)) best = pos.immutable();
        }
        return best;
    }

    private static Set<BlockPos> spread(ClientLevel level, BlockPos start) {
        Set<BlockPos> pad = new HashSet<>(Set.of(start));
        ArrayDeque<BlockPos> next = new ArrayDeque<>(pad);
        while (!next.isEmpty() && pad.size() < MAX) {
            BlockPos pos = next.poll();
            for (Direction side : Direction.Plane.HORIZONTAL) {
                BlockPos beside = pos.relative(side);
                if (level.getBlockState(beside).is(Blocks.SLIME_BLOCK) && pad.add(beside)) next.add(beside);
            }
        }
        return pad;
    }

    //you fly off over the side with the least ground
    private static Direction way(ClientLevel level, Set<BlockPos> pad) {
        Direction best = Direction.NORTH;
        double most = -1;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            int open = 0;
            int edges = 0;
            for (BlockPos pos : pad) {
                if (pad.contains(pos.relative(side))) continue;
                edges++;
                for (int out = 1; out <= LOOK; out++) {
                    if (empty(level, pos.relative(side, out))) open++;
                }
            }
            double share = open / (double) (edges * LOOK);
            if (share > most) {
                most = share;
                best = side;
            }
        }
        return best;
    }

    //nothing to stand on and nothing in the way
    private static boolean empty(ClientLevel level, BlockPos pos) {
        for (int y = -3; y <= 1; y++) {
            if (!level.getBlockState(pos.above(y)).isAir()) return false;
        }
        return true;
    }
}
