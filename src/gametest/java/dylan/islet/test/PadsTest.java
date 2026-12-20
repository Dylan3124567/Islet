package dylan.islet.test;

import dylan.islet.world.Pads;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

//a plain slime block and four launch pads, each has to point over its own edge
public class PadsTest implements FabricClientGameTest {
    private static final int Y = 120;

    @Override
    public void runTest(ClientGameTestContext context) {
        if (!Replay.wanted(this)) return;
        try (var world = context.worldBuilder().create()) {
            context.getInput().resizeWindow(1600, 900);
            var server = world.getServer();
            server.runCommand("fill -12 " + Y + " -12 12 " + Y + " 12 minecraft:stone");
            server.runCommand("fill -2 " + Y + " -12 2 " + Y + " -10 minecraft:slime_block");
            server.runCommand("fill -2 " + Y + " 10 2 " + Y + " 12 minecraft:slime_block");
            server.runCommand("fill 10 " + Y + " -2 12 " + Y + " 2 minecraft:slime_block");
            server.runCommand("fill -12 " + Y + " -2 -10 " + Y + " 2 minecraft:slime_block");
            server.runCommand("setblock 0 " + (Y + 1) + " 0 minecraft:slime_block");
            for (String at : new String[] {"0 124 -11", "0 124 11", "11 124 0", "-11 124 0"}) {
                server.runCommand("summon minecraft:armor_stand " + at + " {Invisible:1b,Marker:1b,CustomNameVisible:1b,CustomName:\"Travel to:\"}");
            }
            server.runCommand("gamemode spectator @a");
            server.runCommand("tp @a 0 138 8 180 60");
            context.waitTicks(60);
            world.getConnection().waitForChunksRender();
            context.runOnClient(mc -> {
                dylan.islet.Skyblock.set(true);
            });
            context.waitTicks(40);
            context.runOnClient(mc -> {
                check(new BlockPos(0, Y, -11), Direction.NORTH);
                check(new BlockPos(0, Y, 11), Direction.SOUTH);
                check(new BlockPos(11, Y, 0), Direction.EAST);
                check(new BlockPos(-11, Y, 0), Direction.WEST);
                check(new BlockPos(0, Y + 1, 0), null);
            });
            context.takeScreenshot("pads");
            server.runCommand("tp @a 0 122 -5 180 25");
            context.waitTicks(20);
            context.takeScreenshot("pads_close");
            context.runOnClient(mc -> {
                dylan.islet.Skyblock.set(false);
            });
        }
    }

    private static void check(BlockPos pos, Direction way) {
        if ((Pads.at(pos) == null ? null : Pads.at(pos).way()) != way) throw new AssertionError(pos + " points " + Pads.at(pos) + " and not " + way);
    }
}
