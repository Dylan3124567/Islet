package dylan.islet.world;

import dylan.islet.Islet;
import dylan.islet.Skyblock;
import dylan.islet.quests.Current;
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
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

public class MithrilModel extends WrapperBlockStateModel {
    private static final Direction[] SIDES = Direction.values();
    private static volatile boolean mining;
    private final Material.Baked texture;

    private MithrilModel(BlockStateModel original, ModelBaker baker, int tier) {
        super(original);
        texture = baker.materials().get(new Material(Islet.id("block/mithril_" + tier)), () -> "islet mithril");
    }

    static BlockStateModel wrap(BlockStateModel model, ModelBaker baker, BlockState state) {
        int tier = tier(state);
        return tier == 0 ? model : new MithrilModel(model, baker, tier);
    }

    public static void update(Minecraft mc) {
        boolean next = mc.level != null && Skyblock.on() && !Skyblock.onIsland() && Pads.settings.mithril
            && switch (Current.island()) {
                case "mining_3", "crystal_hollows", "mineshaft" -> true;
                default -> false;
            };
        if (next == mining) return;
        mining = next;
        if (mc.level == null || mc.player == null) return;
        //Keep the previous geometry visible until each replacement section is ready.
        int radius = mc.options.getEffectiveRenderDistance();
        int x = mc.player.getBlockX() >> 4, z = mc.player.getBlockZ() >> 4;
        mc.level.setSectionRangeDirty(x - radius, mc.level.getMinSectionY(), z - radius,
            x + radius, mc.level.getMaxSectionY(), z + radius);
    }

    private static int tier(BlockState state) {
        if (state.is(Blocks.DYED_TERRACOTTA.cyan()) || state.is(Blocks.WOOL.gray())) return 1;
        if (state.is(Blocks.PRISMARINE) || state.is(Blocks.PRISMARINE_BRICKS) || state.is(Blocks.DARK_PRISMARINE)) return 2;
        return state.is(Blocks.WOOL.lightBlue()) ? 3 : 0;
    }

    //Require a mixed vein. A uniform wall or an isolated decoration keeps its ordinary material.
    public static boolean vein(BlockAndTintGetter level, BlockPos pos, BlockState state) {
        if (!mining || tier(state) == 0) return false;
        for (Direction side : SIDES) {
            BlockState other = level.getBlockState(pos.relative(side));
            if (other != state && tier(other) != 0) return true;
        }
        return false;
    }

    @Override
    public void emitQuads(QuadEmitter out, BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random, Predicate<Direction> hidden) {
        if (!vein(level, pos, state)) {
            super.emitQuads(out, level, pos, state, random, hidden);
            return;
        }
        for (Direction face : SIDES) {
            if (hidden.test(face)) continue;
            out.square(face, 0, 0, 1, 1, 0);
            out.materialBake(texture, MutableQuadView.BAKE_LOCK_UV);
            out.color(-1, -1, -1, -1);
            out.emit();
        }
    }

    @Override
    public Object createGeometryKey(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random) {
        return mining ? null : super.createGeometryKey(level, pos, state, random);
    }
}
