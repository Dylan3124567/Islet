package dylan.islet.test;

import dylan.islet.world.Pads;
import dylan.islet.world.NoteMusic;
import dylan.islet.hud.Pickups;
import dylan.islet.world.MithrilModel;
import dylan.islet.world.Ores;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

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
            server.runCommand("fill 0 121 -8 3 122 -8 minecraft:prismarine");
            server.runCommand("fill 1 121 -8 1 122 -8 minecraft:gray_wool");
            server.runCommand("fill 3 121 -8 3 122 -8 minecraft:light_blue_wool");
            server.runCommand("setblock -3 121 -8 minecraft:prismarine");
            server.runCommand("fill 5 120 -10 7 122 -8 minecraft:dark_prismarine");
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
                var ore = new BlockPos(0, 121, -8);
                var decor = new BlockPos(-3, 121, -8);
                if (dylan.islet.world.MithrilModel.vein(mc.level, ore, mc.level.getBlockState(ore))) throw new AssertionError("outside mining");
                dylan.islet.hud.Hud.fake = true;
                dylan.islet.hud.Hud.stats.area = "Dwarven Mines";
                dylan.islet.world.MithrilModel.update(mc);
                if (!dylan.islet.world.MithrilModel.vein(mc.level, ore, mc.level.getBlockState(ore))
                        || dylan.islet.world.MithrilModel.vein(mc.level, decor, mc.level.getBlockState(decor))) throw new AssertionError("ore classification");
            });
            context.waitTicks(12);
            world.getConnection().waitForChunksRender();
            context.takeScreenshot("mithril");
            server.runCommand("fill 1 121 -8 2 122 -8 minecraft:bedrock");
            context.waitTicks(5);
            context.runOnClient(mc -> {
                for (var pos : new BlockPos[]{ new BlockPos(0, 121, -8), new BlockPos(6, 121, -9) }) {
                    if (!MithrilModel.vein(mc.level, pos, mc.level.getBlockState(pos))) throw new AssertionError("lost vein " + pos);
                }
                var spent = new BlockPos(1, 121, -8);
                if (MithrilModel.vein(mc.level, spent, mc.level.getBlockState(spent))) throw new AssertionError("bedrock replaced");
                if (Ores.stacks().stream().map(dylan.islet.items.Keys::of).distinct().count() != Ores.values().length)
                    throw new AssertionError("JEI merged ores");
                var inventory = mc.player.getInventory();
                var hook = skyItem(Items.FISHING_ROD, "GRAPPLING_HOOK");
                var model = dylan.islet.textures.Textures.model(hook, net.minecraft.resources.Identifier.parse("hypixel_skyblock:item/grappling_hook"));
                if (!model.equals(dylan.islet.Islet.id("grappling_hook"))) throw new AssertionError("wrong hook model " + model);
                inventory.setItem(0, hook);
                var torch = skyItem(Items.TORCH, "INFINI_TORCH");
                inventory.setItem(1, torch);
                Pickups.clear();
                Pickups.tick(mc, 100);
                inventory.setItem(1, ItemStack.EMPTY);
                Pickups.tick(mc, 102);
                inventory.setItem(1, torch);
                if (Pickups.tick(mc, 104) || !Pickups.log().isEmpty()) throw new AssertionError("phantom InfiniTorch");
                inventory.setItem(2, torch.copy());
                if (!Pickups.tick(mc, 106) || Pickups.log().getFirst().count() != 1) throw new AssertionError("missed genuine gain");
                Pickups.clear();
            });
            server.runCommand("gamemode survival @a");
            context.waitTicks(10);
            context.takeScreenshot("grappling_hook");
            if (net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("xaeroworldmap")) {
                // The test server has no Hypixel sidebar. Supply a zone while the player is looking at Mithril.
                context.runOnClient(mc -> zone("Royal Mines"));
                context.waitTicks(25);
                context.takeScreenshot("mine_hud");
                context.getInput().pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_M);
                context.waitTicks(16);
                context.takeScreenshot("mine_map");
                context.runOnClient(mc -> {
                    mc.gui.setScreen(null);
                    zone("");
                });
            }
            context.runOnClient(mc -> dylan.islet.hud.Hud.fake = false);
            notes(context);
            server.runCommand("kill @e[type=minecraft:armor_stand]");
            context.waitTicks(25);
            context.runOnClient(mc -> {
                check(new BlockPos(0, Y, -11), null);
                dylan.islet.Skyblock.set(false);
            });
        }
    }

    private static ItemStack skyItem(net.minecraft.world.item.Item base, String id) {
        CompoundTag tag = new CompoundTag();
        tag.putString("id", id);
        ItemStack stack = new ItemStack(base);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        return stack;
    }

    private static void zone(String name) {
        try {
            var field = dylan.islet.Skyblock.class.getDeclaredField("area");
            field.setAccessible(true);
            field.set(null, name);
        } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
    }

    private static void notes(ClientGameTestContext context) {
        boolean audio = context.computeOnClient(mc -> mc.options.getFinalSoundSourceVolume(SoundSource.RECORDS) > 0
            && org.lwjgl.openal.ALC10.alcGetCurrentContext() != 0);
        if (!audio) {
            System.out.println("Skipping note playback because OpenAL is unavailable or records are muted");
            return;
        }
        context.runOnClient(mc -> NoteMusic.reset());
        int before = context.computeOnClient(mc -> mixed());
        int accepted = 0;
        for (int i = 0; i < 32 && accepted < 4; i++) {
            int index = i;
            boolean played = context.computeOnClient(mc -> {
                var player = mc.player;
                return NoteMusic.note(new ClientboundSoundPacket(SoundEvents.NOTE_BLOCK_HARP, SoundSource.RECORDS,
                    player.getX(), player.getY(), player.getZ(), .04f, index % 2 == 0 ? 1f : 1.25f, index));
            });
            if (played && i < 3) throw new AssertionError("an isolated note was treated as music");
            if (played) accepted++;
            context.waitTicks(1);
            //The test server can run faster than OpenAL's sample clock.
            java.util.concurrent.locks.LockSupport.parkNanos(45_000_000L);
        }
        String stats = context.computeOnClient(mc -> NoteMusic.stats());
        if (accepted < 4 || context.computeOnClient(mc -> mixed()) != before + accepted
                || !stats.startsWith("channel=" + SoundSource.RECORDS + " ")) throw new AssertionError(stats);
        System.out.println("Synthetic harp playback " + stats);
        context.waitTicks(12);
    }

    private static int mixed() {
        return Integer.parseInt(NoteMusic.stats().split(" mixed=")[1].split(" ")[0]);
    }

    private static void check(BlockPos pos, Direction way) {
        if ((Pads.at(pos) == null ? null : Pads.at(pos).way()) != way) throw new AssertionError(pos + " points " + Pads.at(pos) + " and not " + way);
    }
}
