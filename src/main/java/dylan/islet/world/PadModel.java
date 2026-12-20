package dylan.islet.world;

import dylan.islet.Islet;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.client.model.loading.v1.wrapper.WrapperBlockStateModel;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.MutableQuadView;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadEmitter;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;

//a slime block that looks like a booster pad where Pads says so
public class PadModel extends WrapperBlockStateModel {
    private final Material.Baked top;
    private final Material.Baked side;

    public PadModel(BlockStateModel slime, ModelBaker baker) {
        super(slime);
        top = baker.materials().get(new Material(Islet.id("block/pad")), () -> "islet booster pad");
        side = baker.materials().get(new Material(Islet.id("block/pad_side")), () -> "islet booster pad");
    }

    @Override
    public void emitQuads(QuadEmitter out, BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random, Predicate<Direction> hidden) {
        Pad pad = Pads.at(pos);
        if (pad == null) {
            super.emitQuads(out, level, pos, state, random, hidden);
            return;
        }
        for (Direction face : Direction.values()) {
            if (hidden.test(face)) continue;
            boolean arrows = face == Direction.UP;
            out.square(face, 0, 0, 1, 1, 0);
            if (arrows) stretch(out, pad, pos);
            out.materialBake(arrows ? top : side, arrows ? MutableQuadView.BAKE_NORMALIZED : MutableQuadView.BAKE_LOCK_UV);
            out.color(-1, -1, -1, -1);
            if (arrows) out.emissive(true).animated(true);
            out.emit();
        }
    }

    //every block shows its own part of the arrow
    private static void stretch(QuadEmitter out, Pad pad, BlockPos pos) {
        int length = pad.arrow();
        int first = Math.floorDiv((int) pad.back(pos.getX() + 0.5f, pos.getZ() + 0.5f), length) * length;
        for (int i = 0; i < 4; i++) {
            float x = pos.getX() + out.x(i);
            float z = pos.getZ() + out.z(i);
            out.uv(i, pad.across(x, z) / pad.width(), (pad.back(x, z) - first) / length);
        }
    }

    //the same slime block looks different depending on where it is
    @Override
    public Object createGeometryKey(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random) {
        return Pads.at(pos) == null ? super.createGeometryKey(level, pos, state, random) : null;
    }
}
