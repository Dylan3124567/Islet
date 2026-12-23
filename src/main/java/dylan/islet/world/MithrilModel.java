package dylan.islet.world;

import dylan.islet.Islet;
import dylan.islet.Skyblock;
import dylan.islet.quests.Current;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import it.unimi.dsi.fastutil.longs.LongSets;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.client.model.loading.v1.wrapper.WrapperBlockStateModel;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.MutableQuadView;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadEmitter;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

public class MithrilModel extends WrapperBlockStateModel {
    private record Mine(String island, LongSet veins) {}
    private static volatile Mine mine;
    private static final Material.Baked[] materials = new Material.Baked[Ores.values().length];
    private final Material.Baked texture;

    private MithrilModel(BlockStateModel original, ModelBaker baker, Ores ore) {
        super(original);
        texture = baker.materials().get(new Material(Islet.id("block/" + ore.path())), () -> "islet " + ore);
        materials[ore.ordinal()] = texture;
    }

    static BlockStateModel wrap(BlockStateModel model, ModelBaker baker, BlockState state) {
        Ores ore = Ores.of(state.getBlock());
        return ore == null ? model : new MithrilModel(model, baker, ore);
    }

    public static void update(Minecraft mc) {
        String island = mc.level != null && Skyblock.on() && !Skyblock.onIsland() && Pads.settings.mithril ? Current.island() : "";
        boolean mining = island.equals("mining_3") || island.equals("crystal_hollows") || island.equals("mineshaft");
        if (mine == null ? !mining : mine.island.equals(island)) return;
        mine = mining ? new Mine(island, LongSets.synchronize(new LongOpenHashSet())) : null;
        if (mc.level == null || mc.player == null) return;
        int radius = mc.options.getEffectiveRenderDistance();
        int x = mc.player.getBlockX() >> 4, z = mc.player.getBlockZ() >> 4;
        mc.level.setSectionRangeDirty(x - radius, mc.level.getMinSectionY(), z - radius,
            x + radius, mc.level.getMaxSectionY(), z + radius);
    }

    static void clear() { mine = null; }

    // Fieldnotes 0.1.1 calls this exact client-level signature.
    public static boolean vein(BlockAndTintGetter level, BlockPos pos, BlockState state) {
        return at(level, pos, state) != null;
    }

    static Ores at(BlockGetter level, BlockPos pos, BlockState state) {
        Mine current = mine;
        if (current == null) return null;
        Ores ore = Ores.of(state.getBlock());
        if (ore == null) return null;
        boolean shaft = current.island.equals("mineshaft");
        boolean hollows = current.island.equals("crystal_hollows");
        boolean tunnels = shaft || !hollows && pos.getZ() >= 200;
        if (ore.gem()) {
            if (ore == Ores.OPAL) return shaft ? ore : null;
            if (ore == Ores.JASPER) return shaft || hollows ? ore : null;
            return tunnels || hollows && ore.ordinal() >= Ores.RUBY.ordinal() ? ore : null;
        }
        if (!ore.mithril() && ore != Ores.TITANIUM && !ore.pure()) {
            if (!tunnels || !shaft && state.is(Blocks.COBBLESTONE)) return null;
            return ore;
        }
        // Keep a confirmed vein through bedrock, titanium and respawns, but never draw over bedrock.
        if (!ore.pure() && current.veins.contains(pos.asLong())) return ore;
        int matching = 0, axes = 0;
        var cursor = new BlockPos.MutableBlockPos();
        for (int dx = -1; dx <= 1; dx++) for (int dy = -1; dy <= 1; dy++) for (int dz = -1; dz <= 1; dz++) {
            if ((dx | dy | dz) == 0) continue;
            BlockState near = level.getBlockState(cursor.setWithOffset(pos, dx, dy, dz));
            Ores other = Ores.of(near.getBlock());
            if (ore.pure()) {
                if (near.is(Blocks.BEDROCK) || other != null && other.pure() && (other != ore || ++matching >= 3)) return ore;
                continue;
            }
            if (other == null || !other.mithril() && other != Ores.TITANIUM) continue;
            axes |= (dx != 0 ? 1 : 0) | (dy != 0 ? 2 : 0) | (dz != 0 ? 4 : 0);
            // Same-material interiors count when they occupy a volume, not just a flat decorative wall.
            if (near != state || ++matching >= 4 && axes == 7) {
                current.veins.add(pos.asLong());
                return ore;
            }
        }
        return null;
    }

    public static Material.Baked particle(BlockGetter level, BlockPos pos, BlockState state, Material.Baked fallback) {
        Ores ore = at(level, pos, state);
        return ore == null || materials[ore.ordinal()] == null ? fallback : materials[ore.ordinal()];
    }

    @Override
    public void emitQuads(QuadEmitter out, BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random, Predicate<Direction> hidden) {
        if (!vein(level, pos, state)) {
            super.emitQuads(out, level, pos, state, random, hidden);
            return;
        }
        // Keep the actual geometry and render layer (including panes, stairs and slabs).
        out.pushTransform(quad -> {
            quad.materialBake(texture, MutableQuadView.BAKE_LOCK_UV);
            return true;
        });
        try { super.emitQuads(out, level, pos, state, random, hidden); }
        finally { out.popTransform(); }
    }

    @Override
    public Object createGeometryKey(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random) {
        return mine != null ? null : super.createGeometryKey(level, pos, state, random);
    }
}
