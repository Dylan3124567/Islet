package dylan.islet.test;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import dylan.islet.Islet;
import dylan.islet.Skyblock;
import dylan.islet.textures.Textures;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;

//grids of skyblock items, then rows of mannequins wearing sets seen from the front, the side and the back
public class TexturesTest implements FabricClientGameTest {
    private static final List<String> SCREENS = List.of("armor", "heads", "gear", "books", "shards", "runes", "blocks", "more_blocks", "new", "buttons");
    private static final List<String> SIDES = List.of("front", "side", "back");
    private static final int ROW = 7;
    private static final String STANDING = "minecraft:mannequin {immovable:1b,hide_description:1b,";
    //one leg forward and one back, so the skirts have something to do
    private static final String WALKING = "minecraft:armor_stand {ShowArms:1b,Pose:{LeftLeg:[-40f,0f,0f],RightLeg:[40f,0f,0f],Head:[10f,25f,0f]},";
    private static int menuId = 300;

    @Override
    public void runTest(ClientGameTestContext context) {
        if (!Replay.wanted(this)) return;
        JsonObject probe = JsonParser.parseReader(new InputStreamReader(TexturesTest.class.getResourceAsStream("/textures_probe.json"), StandardCharsets.UTF_8)).getAsJsonObject();
        try (var world = context.worldBuilder().create()) {
            world.getConnection().waitForChunksRender();
            context.getInput().resizeWindow(1600, 900);
            context.runOnClient(mc -> {
                mc.options.guiScale().set(2);
                Skyblock.set(true);
            });
            context.waitTicks(5);
            for (String name : SCREENS) {
                context.runOnClient(mc -> open(mc, name, probe.getAsJsonArray(name)));
                context.waitTicks(5);
                if (name.equals("shards") || name.equals("books") || name.equals("runes") || name.equals("heads")) context.runOnClient(TexturesTest::allDifferent);
                context.takeScreenshot("textures_" + name);
            }
            context.runOnClient(mc -> {
                same("bonzo_mask", "BONZO_MASK", Map.of());
                same("party_hat_crab_red", "PARTY_HAT_CRAB", Map.of("party_hat_color", "red"));
                same("party_hat_sloth_cool", "PARTY_HAT_SLOTH", Map.of("party_hat_emoji", "cool"));
                same("party_hat_crab", "PARTY_HAT_CRAB", Map.of("party_hat_color", "beige"));
                //a skin somebody paid for stays
                same(null, "SUPERIOR_DRAGON_HELMET", Map.of("skin", "SUPERIOR_SHIMMER"));
                Skyblock.set(false);
            });
            context.runOnClient(mc -> open(mc, "armor", probe.getAsJsonArray("armor")));
            context.waitTicks(5);
            context.takeScreenshot("textures_armor_off");
            context.runOnClient(mc -> {
                mc.gui.setScreen(null);
                Skyblock.set(true);
            });
            world.getServer().runCommand("time set noon");
            JsonArray worn = probe.getAsJsonArray("worn");
            for (int round = 0; round * ROW < worn.size(); round++) {
                JsonArray row = row(worn, round);
                stands(context, world.getServer(), row, STANDING);
                for (String side : SIDES) {
                    context.takeScreenshot("textures_worn" + round + "_" + side);
                    world.getServer().runCommand("execute as @e[type=minecraft:mannequin] at @s run tp @s ~ ~ ~ ~90 ~");
                    context.waitTicks(8);
                }
                if (round == 0) {
                    context.runOnClient(mc -> Skyblock.set(false));
                    context.waitTicks(3);
                    context.takeScreenshot("textures_worn_off");
                    context.runOnClient(mc -> Skyblock.set(true));
                }
                world.getServer().runCommand("kill @e[type=minecraft:mannequin]");
                context.waitTicks(40);
            }
            stands(context, world.getServer(), row(worn, 0), WALKING);
            for (String side : SIDES) {
                context.takeScreenshot("textures_walking_" + side);
                world.getServer().runCommand("execute as @e[type=minecraft:armor_stand] at @s run tp @s ~ ~ ~ ~50 ~");
                context.waitTicks(8);
            }
        }
    }

    private static JsonArray row(JsonArray worn, int round) {
        JsonArray row = new JsonArray();
        for (int i = round * ROW; i < Math.min(worn.size(), (round + 1) * ROW); i++) row.add(worn.get(i));
        return row;
    }

    private void stands(ClientGameTestContext context, TestServerContext server, JsonArray sets, String entity) {
        var pos = context.computeOnClient(mc -> mc.player.position());
        context.runOnClient(mc -> {
            mc.player.setYRot(0);
            mc.player.setXRot(5);
        });
        for (int i = 0; i < sets.size(); i++) {
            JsonArray pieces = sets.get(i).getAsJsonArray();
            StringBuilder equipment = new StringBuilder();
            for (int p = 0; p < pieces.size(); p++) {
                JsonObject piece = pieces.get(p).getAsJsonObject();
                String id = piece.get("id").getAsString();
                String slot = id.endsWith("helmet") || id.endsWith("_head") ? "head" : id.endsWith("chestplate") ? "chest" : id.endsWith("leggings") ? "legs" : "feet";
                equipment.append(slot).append(":").append(piece).append(",");
            }
            double x = pos.x + (i - (ROW - 1) / 2.0) * 1.2;
            String[] kind = entity.split(" ");
            server.runCommand(String.format("summon %s %.2f %.2f %.2f %sRotation:[180f,0f],equipment:{%s}}", kind[0], x, pos.y, pos.z + 3.6, kind[1], equipment));
        }
        //the smoke of the last ones has to clear first
        context.waitTicks(100);
    }

    //every shard, book and bottle on the screen has to get a picture of its own
    private static void allDifferent(Minecraft mc) {
        Set<Identifier> seen = new HashSet<>();
        for (ItemStack stack : mc.player.containerMenu.getItems().subList(0, 54)) {
            Identifier model = Textures.model(stack, stack.get(DataComponents.ITEM_MODEL));
            if (!seen.add(model)) throw new AssertionError("two things look the same: " + model);
        }
    }

    //null when hypixels own look has to stay
    private static void same(String model, String id, Map<String, String> tags) {
        CompoundTag tag = new CompoundTag();
        tag.putString("id", id);
        tags.forEach(tag::putString);
        ItemStack stack = new ItemStack(Items.PLAYER_HEAD);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        Identifier plain = stack.get(DataComponents.ITEM_MODEL);
        Identifier found = Textures.model(stack, plain);
        if (!found.equals(model == null ? plain : Islet.id(model))) throw new AssertionError(id + " " + tags + " looks like " + found);
        if (Textures.hasWorn(stack) == (model == null)) throw new AssertionError(id + " " + tags + " is worn wrong");
    }

    private static void open(Minecraft mc, String name, JsonArray stacks) {
        MenuScreens.create(MenuType.GENERIC_9x6, mc, ++menuId, Component.literal(name));
        var ops = mc.player.registryAccess().createSerializationContext(JsonOps.INSTANCE);
        var items = NonNullList.withSize(90, ItemStack.EMPTY);
        int i = 0;
        for (JsonElement stack : stacks) {
            if (i < 54) items.set(i++, ItemStack.CODEC.parse(ops, stack).getOrThrow());
        }
        mc.player.containerMenu.initializeContents(0, items, ItemStack.EMPTY);
    }
}
