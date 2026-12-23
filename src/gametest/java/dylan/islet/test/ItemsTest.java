package dylan.islet.test;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import dylan.islet.Skyblock;
import dylan.islet.items.Items;
import dylan.islet.items.Keys;
import dylan.islet.items.Recipe;
import dylan.islet.items.jei.Sync;
import dylan.islet.items.jei.Types;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.recipe.RecipeIngredientRole;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.item.ItemStack;

//jei shows skyblock items on skyblock and plain vanilla when it is off
public class ItemsTest implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext context) {
        if (!Replay.wanted(this)) return;
        String repo = System.getenv("ISLET_REPO"); //a zip of the whole repo, so nothing is downloaded
        if (repo == null) {
            System.out.println("skipped, set ISLET_REPO to islet/repo.zip");
            return;
        }
        copyRepo(Path.of(repo));

        Replay.inWorld(context, () -> {
            waitFor(context, () -> Items.loaded(), "the repo to load");
            waitFor(context, () -> JeiHandle.runtime != null && filtered().stream().anyMatch(stack -> !Keys.of(stack).isEmpty()), "jei to list the skyblock items");
            context.waitTicks(100);
            System.out.println("jei filter " + context.computeOnClient(mc -> filtered().size()) + ", " + context.computeOnClient(mc -> filtered().stream().map(stack -> stack.getItem()).distinct().count()) + " base items, " + context.computeOnClient(mc -> JeiHandle.runtime.getIngredientManager().getAllItemStacks().size()) + " in the manager");
            int sky = context.computeOnClient(mc -> filtered().size());
            long vanilla = context.computeOnClient(mc -> filtered().stream().filter(stack -> Keys.of(stack).isEmpty()).count());
            var first = context.computeOnClient(mc -> filtered().stream().limit(6).map(stack -> stack.getItem() + " " + Keys.of(stack)).toList());
            System.out.println("jei list starts with " + first);
            var all = context.computeOnClient(mc -> filtered());
            System.out.println("jei filter has " + all.size());
            for (int i : new int[] {0, 50, 200, 900, 1000, 2000, 4000, 8000}) if (i < all.size()) System.out.println("jei #" + i + " " + Keys.of(all.get(i)));
            System.out.println("jei on skyblock: " + sky + " items, " + vanilla + " of them vanilla");
            if (vanilla != 0) throw new AssertionError("vanilla items are still in the list");

            context.runOnClient(mc -> mc.gui.setScreen(new InventoryScreen(mc.player)));
            context.waitTicks(40);
            context.takeScreenshot("items_list");

            search(context, "aspect of the end");
            context.takeScreenshot("items_search_name");
            search(context, "teleport");
            context.takeScreenshot("items_search_lore");
            search(context, "");

            show(context, Items.get("ASPECT_OF_THE_END"), RecipeIngredientRole.OUTPUT);
            context.takeScreenshot("items_recipe_craft");
            show(context, Items.get("AMBER_MATERIAL"), RecipeIngredientRole.OUTPUT);
            context.takeScreenshot("items_recipe_forge");
            show(context, Items.get("ENCHANTED_DIAMOND"), RecipeIngredientRole.INPUT);
            context.takeScreenshot("items_uses");
            show(context, Items.get("ABYSSAL_MINER_SC"), RecipeIngredientRole.CRAFTING_STATION);
            context.takeScreenshot("items_recipe_drops");
            show(context, Items.get("AGATHA_NPC"), RecipeIngredientRole.CRAFTING_STATION);
            context.takeScreenshot("items_recipe_shop");
            show(context, Items.get("ANVIL"), RecipeIngredientRole.OUTPUT);
            context.takeScreenshot("items_recipe_trade");
            show(context, Items.get("ARMADILLO;2"), RecipeIngredientRole.OUTPUT);
            context.takeScreenshot("items_recipe_kat");
            show(context, Items.get("ADAPTIVE_CHESTPLATE"), RecipeIngredientRole.OUTPUT);
            context.takeScreenshot("items_recipe_essence");
            show(context, Items.get("RECOMBOBULATOR_3000"), RecipeIngredientRole.OUTPUT);
            context.takeScreenshot("items_source_catacombs");
            show(context, context.computeOnClient(mc -> dylan.islet.world.Ores.MITHRIL_1.stack()), RecipeIngredientRole.OUTPUT);
            context.takeScreenshot("items_source_ore");
            context.runOnClient(mc -> {
                var pages = JeiHandle.runtime.getRecipeManager().createRecipeLookup(Types.of(Recipe.Kind.OBTAIN)).get()
                    .map(recipe -> recipe.out().getFirst()).collect(java.util.stream.Collectors.toSet());
                for (String id : List.of("ISLET_ORE_MITHRIL_1", "RECOMBOBULATOR_3000", "ENCHANTED_DIAMOND"))
                    if (!pages.contains(id)) throw new AssertionError("Missing JEI source page for " + id);
            });

            ItemStack book = live(context, "ender_chest", 27);
            ItemStack pet = live(context, "pets", 10);
            System.out.println("live book " + Keys.of(book) + ", live pet " + Keys.of(pet));
            sameIngredient(context, book, Items.get("EFFICIENCY;5"));
            sameIngredient(context, pet, Items.get("GOLEM;0"));
            search(context, "efficiency v");
            context.takeScreenshot("items_live_book");
            search(context, "");
            show(context, pet, RecipeIngredientRole.INPUT);
            context.takeScreenshot("items_live_pet");

            context.runOnClient(mc -> mc.gui.setScreen(null));
            context.runOnClient(mc -> Skyblock.set(false));
            waitFor(context, () -> filtered().stream().noneMatch(stack -> !Keys.of(stack).isEmpty()), "jei to go back to vanilla");
            context.runOnClient(mc -> mc.gui.setScreen(new InventoryScreen(mc.player)));
            context.waitTicks(40);
            context.takeScreenshot("items_vanilla_again");
            int back = context.computeOnClient(mc -> filtered().size());
            System.out.println("jei back on vanilla: " + back + " items");
            if (back < 1000) throw new AssertionError("vanilla items did not come back");
            context.runOnClient(mc -> {
                var runtime = JeiHandle.runtime;
                var crafting = Types.of(Recipe.Kind.CRAFTING);
                long before = runtime.getRecipeManager().createRecipeLookup(crafting).includeHidden().get().count();
                Skyblock.set(true);
                Sync.start(runtime); //simulate retry after JEI already accepted recipes
                long after = runtime.getRecipeManager().createRecipeLookup(crafting).includeHidden().get().count();
                if (before == 0 || before != after) throw new AssertionError("JEI retry changed crafting count from " + before + " to " + after);
            });
            waitFor(context, () -> filtered().stream().anyMatch(stack -> !Keys.of(stack).isEmpty()), "JEI to re-show SkyBlock items");
        });
    }

    //what the jei list shows right now
    private static List<ItemStack> filtered() {
        return JeiHandle.runtime.getGuiRuntime().getIngredientFilter().getFilteredItemStacks();
    }

    private static void copyRepo(Path repo) {
        try {
            Path dir = FabricLoader.getInstance().getGameDir().resolve("islet");
            Files.createDirectories(dir);
            Files.copy(repo, dir.resolve("repo.zip"), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            JsonObject state = new JsonObject();
            state.addProperty("sha", "test");
            state.addProperty("checked", System.currentTimeMillis()); //so it doesnt look for a newer one
            Files.writeString(dir.resolve("repo.json"), state.toString());
        } catch (java.io.IOException e) {
            throw new RuntimeException(e);
        }
    }

    private static void waitFor(ClientGameTestContext context, java.util.function.BooleanSupplier done, String what) {
        for (int i = 0; i < 1200; i++) {
            if (context.computeOnClient(mc -> done.getAsBoolean())) return;
            context.waitTicks(5);
        }
        throw new AssertionError("timed out waiting for " + what);
    }

    private static void search(ClientGameTestContext context, String text) {
        context.runOnClient(mc -> JeiHandle.runtime.getGuiRuntime().getIngredientFilter().setFilterText(text));
        context.waitTicks(20);
    }

    //opens the jei recipe screen for a stack, and checks it found something
    private static void show(ClientGameTestContext context, ItemStack stack, RecipeIngredientRole role) {
        long found = context.computeOnClient(mc -> {
            var jei = JeiHandle.runtime;
            var focus = jei.getJeiHelpers().getFocusFactory().createFocus(role, VanillaTypes.ITEM_STACK, stack);
            long count = jei.getRecipeManager().createRecipeCategoryLookup().limitFocus(List.of(focus)).get().count();
            if (count > 0) jei.getRecipesGui().show(focus);
            return count;
        });
        System.out.println("recipe categories for " + Keys.of(stack) + " " + role + ": " + found);
        if (found == 0) throw new AssertionError("no recipes for " + Keys.of(stack));
        context.waitTicks(15);
    }

    //the live stack and the repo one have to be the same thing to jei, that is what makes R and U and bookmarks work
    private static void sameIngredient(ClientGameTestContext context, ItemStack live, ItemStack repo) {
        boolean same = context.computeOnClient(mc -> {
            var ingredients = JeiHandle.runtime.getIngredientManager();
            var helper = ingredients.getIngredientHelper(VanillaTypes.ITEM_STACK);
            var a = ingredients.createTypedIngredient(VanillaTypes.ITEM_STACK, live, true).orElseThrow();
            var b = ingredients.createTypedIngredient(VanillaTypes.ITEM_STACK, repo, true).orElseThrow();
            return helper.getUid(a, mezz.jei.api.ingredients.subtypes.UidContext.Ingredient).equals(helper.getUid(b, mezz.jei.api.ingredients.subtypes.UidContext.Ingredient));
        });
        System.out.println("live " + Keys.of(live) + " is the repo item: " + same);
        if (!same) throw new AssertionError("live " + Keys.of(live) + " does not match the repo");
    }

    private static ItemStack live(ClientGameTestContext context, String menu, int slot) {
        return context.computeOnClient(mc -> {
            JsonObject json = JsonParser.parseReader(new InputStreamReader(ItemsTest.class.getResourceAsStream("/menus/" + menu + ".json"), StandardCharsets.UTF_8)).getAsJsonObject();
            var ops = mc.player.registryAccess().createSerializationContext(JsonOps.INSTANCE);
            for (var each : json.getAsJsonArray("slots")) {
                JsonObject entry = each.getAsJsonObject();
                if (entry.get("slot").getAsInt() == slot) return ItemStack.CODEC.parse(ops, entry.get("stack")).getOrThrow();
            }
            throw new AssertionError("no slot " + slot);
        });
    }
}
