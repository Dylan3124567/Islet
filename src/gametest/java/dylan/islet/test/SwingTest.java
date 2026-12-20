package dylan.islet.test;

import dylan.islet.Skyblock;
import dylan.islet.textures.Swing;
import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.file.Path;
import javax.imageio.ImageIO;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import org.joml.Vector3f;

//wears the abyssal helmet and shakes its head, the lantern has to swing and come to rest again
public class SwingTest implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext context) {
        if (!Replay.wanted(this)) return;
        try (var world = context.worldBuilder().create()) {
            world.getConnection().waitForChunksRender();
            context.getInput().resizeWindow(1600, 900);
            world.getServer().runCommand("time set noon");
            world.getServer().runCommand("gamemode survival @a");
            for (String piece : new String[] {"helmet", "chestplate", "leggings", "boots"}) {
                String slot = switch (piece) {
                    case "helmet" -> "head";
                    case "chestplate" -> "chest";
                    case "leggings" -> "legs";
                    default -> "feet";
                };
                String item = piece.equals("helmet") ? "player_head" : "leather_" + piece;
                world.getServer().runCommand("item replace entity @a armor." + slot + " with minecraft:" + item + "[custom_data={id:\"ABYSSAL_" + piece.toUpperCase() + "\"}]");
            }
            context.runOnClient(mc -> {
                Skyblock.set(true);
                mc.options.guiScale().set(2);
                mc.options.fov().set(40);
                mc.gui.hud.toggle();
                mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
                mc.player.setXRot(0);
            });
            wait(context, 60);
            lantern(context.takeScreenshot("swing_rest"));
            float rest = off(context, false);
            if (rest > 0.01f) throw new AssertionError("doesnt rest: " + rest);

            float most = 0;
            context.runOnClient(mc -> mc.player.setYRot(mc.player.getYRot() + 70));
            for (int i = 0; i < 8; i++) {
                wait(context, 1);
                most = Math.max(most, off(context, false));
                context.takeScreenshot("swing_turn" + i);
            }
            if (most < 0.05f) throw new AssertionError("a turn didnt move it: " + most);
            wait(context, 60);
            if (off(context, false) > 0.01f) throw new AssertionError("never stops: " + off(context, false));

            context.getInput().holdKey(o -> o.keyUp);
            context.getInput().holdKey(o -> o.keySprint);
            wait(context, 25);
            lantern(context.takeScreenshot("swing_run"));
            context.getInput().holdKey(o -> o.keyJump);
            for (int i = 0; i < 6; i++) {
                wait(context, 2);
                context.takeScreenshot("swing_jump" + i);
            }
            context.getInput().releaseKey(o -> o.keyUp);
            context.getInput().releaseKey(o -> o.keySprint);
            context.getInput().releaseKey(o -> o.keyJump);
            wait(context, 40);

            //three from the side, looking down, ahead and up
            context.runOnClient(mc -> {
                mc.options.setCameraType(CameraType.FIRST_PERSON);
                mc.player.setYRot(0);
                mc.player.setXRot(0);
            });
            for (int i = 0; i < 3; i++) world.getServer().runCommand("execute as @p at @s rotated 0 0 run summon mannequin ^" + (i - 1) * 1.1 + " ^ ^4 {immovable:1b,hide_description:1b,Rotation:[90f," + (50 - i * 50) + "f],equipment:{head:{id:\"minecraft:player_head\",components:{\"minecraft:custom_data\":{id:\"ABYSSAL_HELMET\"}}}}}");
            wait(context, 60);
            lantern(context.takeScreenshot("swing_side"));
            world.getServer().runCommand("execute as @e[type=mannequin] at @s run tp @s ~ ~ ~ 130 ~");
            for (int i = 0; i < 4; i++) {
                wait(context, 2);
                context.takeScreenshot("swing_side_turn" + i);
            }

            context.runOnClient(mc -> {
                mc.gui.hud.toggle();
                mc.gui.setScreen(new InventoryScreen(mc.player));
            });
            context.getInput().setCursorPos(300, 300);
            wait(context, 50);
            context.takeScreenshot("swing_inventory_rest");
            context.getInput().setCursorPos(1300, 300);
            for (int i = 0; i < 4; i++) {
                wait(context, 1);
                context.takeScreenshot("swing_inventory" + i);
            }
        }
    }

    //the springs go by the clock, the test would run the ticks faster
    private static void wait(ClientGameTestContext context, int ticks) {
        for (int i = 0; i < ticks; i++) {
            context.waitTick();
            try {
                Thread.sleep(45);
            } catch (InterruptedException e) {
                throw new AssertionError(e);
            }
        }
    }

    //it has to be on the picture, not only in the numbers
    private static void lantern(Path picture) {
        try {
            var image = ImageIO.read(picture.toFile());
            int found = 0;
            for (int x = 0; x < image.getWidth(); x++) {
                for (int y = 0; y < image.getHeight() / 2; y++) {
                    int color = image.getRGB(x, y), red = color >> 16 & 255, green = color >> 8 & 255, blue = color & 255;
                    if (green > 160 && green > red + 70 && green > blue + 10) found++; //the glow comes and goes
                }
            }
            if (found < 300) throw new AssertionError("no lantern on " + picture.getFileName() + ": " + found);
        } catch (IOException e) {
            throw new AssertionError(e);
        }
    }

    private static float off(ClientGameTestContext context, boolean inventory) {
        return context.computeOnClient(mc -> {
            try {
                Field tip = Swing.class.getDeclaredField("tip");
                tip.setAccessible(true);
                Object spring = tip.get(Swing.of(mc.player, inventory));
                Field off = spring.getClass().getDeclaredField("off");
                off.setAccessible(true);
                return ((Vector3f) off.get(spring)).length();
            } catch (ReflectiveOperationException e) {
                throw new AssertionError(e);
            }
        });
    }
}
