package dylan.islet.world;

import dylan.islet.Islet;
import dylan.islet.Skyblock;
import dylan.islet.quests.Catalog;
import dylan.islet.quests.Current;
import dylan.islet.textures.Textures;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.client.model.loading.v1.wrapper.WrapperBlockStateModel;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadEmitter;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.block.dispatch.Variant;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;

// Only the portal frame at Dusk's station in the Hub gets the menu's pedestal model.
final class PedestalModel extends WrapperBlockStateModel {
    private static volatile BlockPos dusk;
    private final BlockStateModelPart pedestal;

    PedestalModel(BlockStateModel original, ModelBaker baker) {
        super(original);
        pedestal = new Variant(Islet.id("block/runic_pedestal")).bake(baker);
    }

    static void update(Minecraft mc) {
        boolean hub = mc.level != null && Skyblock.on() && Textures.settings.itemTextures && Current.island().equals("hub");
        BlockPos old = dusk;
        if ((old != null) == hub) return;
        var npc = Catalog.npc("Dusk", "hub");
        if (npc == null && hub) return;
        dusk = hub ? new BlockPos(npc.x(), npc.y(), npc.z()) : null;
        BlockPos pos = hub ? dusk : old;
        if (mc.level != null && mc.level.hasChunkAt(pos)) {
            int x = pos.getX(), y = pos.getY(), z = pos.getZ();
            mc.level.setSectionRangeDirty((x - 6) >> 4, (y - 6) >> 4, (z - 6) >> 4, (x + 6) >> 4, (y + 6) >> 4, (z + 6) >> 4);
        }
    }

    private static boolean at(BlockPos pos) {
        BlockPos center = dusk;
        return center != null && center.distSqr(pos) <= 36;
    }

    @Override public void emitQuads(QuadEmitter out, BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random, Predicate<Direction> hidden) {
        if (at(pos)) pedestal.emitQuads(out, hidden);
        else super.emitQuads(out, level, pos, state, random, hidden);
    }

    @Override public Object createGeometryKey(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random) {
        return at(pos) ? null : super.createGeometryKey(level, pos, state, random);
    }
}
