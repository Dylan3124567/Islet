package dylan.islet.items.jei;

import dylan.islet.Islet;
import dylan.islet.Skyblock;
import dylan.islet.items.Entry;
import dylan.islet.items.Items;
import dylan.islet.items.Keys;
import dylan.islet.items.Recipe;
import dylan.islet.items.Recipe.Kind;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.ingredients.IIngredientType;
import mezz.jei.api.ingredients.subtypes.UidContext;
import mezz.jei.api.recipe.IRecipeManager;
import mezz.jei.api.recipe.types.IRecipeType;
import mezz.jei.api.runtime.IIngredientVisibility;
import mezz.jei.api.runtime.IJeiRuntime;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.world.item.ItemStack;

//makes jei show skyblock when skyblock is on and plain vanilla otherwise. jei restarts on every server swap and can start before the repo is in or before skyblock is detected, so it all hangs off one check that runs every half second
public class Sync {
    //the ids that jei looks items up by only exist on skyblock, so hiding our items again has to look at them as skyblock ones
    public static volatile boolean leaving;
    private record Hidden<T>(IIngredientType<T> type, List<T> list) {
        void hide() {
            visibility().hideIngredients(type, list, LIST);
        }

        void show() {
            visibility().unhideIngredients(type, list, LIST);
        }
    }

    private static final List<UidContext> LIST = List.of(UidContext.Ingredient);
    private static boolean listening;
    private static int ticks;
    private static IJeiRuntime runtime;
    //null means a transition failed partway and must be retried or reversed.
    private static Boolean skyShown;
    private static boolean ingredientsAdded;
    private static boolean recipesAdded;
    private static Boolean vanillaHidden;
    private static long retryAt;
    private static List<ItemStack> ours = List.of();
    private static final List<Hidden<?>> HIDDEN = new ArrayList<>();
    private static List<IRecipeType<?>> hiddenCategories = List.of();

    public static void start(IJeiRuntime jei) {
        runtime = jei;
        retryAt = 0;
        ingredientsAdded = false;
        skyShown = false;
        recipesAdded = false;
        vanillaHidden = false;
        ours = List.of();
        HIDDEN.clear();
        hiddenCategories = List.of();
        if (!listening) {
            listening = true;
            ClientTickEvents.END_CLIENT_TICK.register(mc -> {
                if (++ticks % 10 == 0) update(); //skyblock, the repo and the setting can all change on their own
            });
        }
        update();
    }

    //true while the jei search box has the keyboard
    public static boolean typing() {
        return runtime != null && runtime.getGuiRuntime().getIngredientListOverlay().hasKeyboardFocus();
    }

    public static void stop() {
        runtime = null;
        ours = List.of();
        HIDDEN.clear();
        hiddenCategories = List.of();
    }

    public static void update() {
        if (runtime == null || System.currentTimeMillis() < retryAt) return;
        boolean sky = Skyblock.on() && Items.loaded();
        boolean hide = sky && !Items.settings.showVanilla;
        try {
            if (skyShown == null || sky != skyShown) {
                skyShown = null;
                if (sky) showSky();
                else hideSky();
                skyShown = sky;
            }
            if (vanillaHidden == null || hide != vanillaHidden) {
                vanillaHidden = null;
                if (hide) hideVanilla();
                else showVanilla();
                vanillaHidden = hide;
            }
            retryAt = 0;
        } catch (RuntimeException e) {
            if (retryAt == 0) Islet.LOG.error("couldnt update jei, retrying in 10 seconds", e);
            retryAt = System.currentTimeMillis() + 10_000;
        }
    }

    private static void hideVanilla() {
        for (IIngredientType<?> type : runtime.getIngredientManager().getRegisteredIngredientTypes()) {
            if (HIDDEN.stream().noneMatch(entry -> entry.type() == type)) remember(type);
        }

        IRecipeManager recipes = runtime.getRecipeManager();
        if (hiddenCategories.isEmpty()) hiddenCategories = recipes.createRecipeCategoryLookup().get().<IRecipeType<?>>map(category -> category.getRecipeType()).filter(type -> !type.getUid().getNamespace().equals("islet")).toList();
        HIDDEN.forEach(Hidden::hide);
        for (var type : hiddenCategories) recipes.hideRecipeCategory(type);
    }

    private static void showVanilla() {
        HIDDEN.forEach(Hidden::show);
        for (var type : hiddenCategories) runtime.getRecipeManager().unhideRecipeCategory(type);
        HIDDEN.clear();
        hiddenCategories = List.of();
    }

    //fluids count as vanilla too
    private static <T> void remember(IIngredientType<T> type) {
        List<T> vanilla = runtime.getIngredientManager().getAllIngredients(type).stream().filter(each -> !(each instanceof ItemStack stack) || Keys.of(stack).isEmpty()).toList();
        if (vanilla.isEmpty()) return;
        HIDDEN.add(new Hidden<>(type, vanilla));
    }

    private static void showSky() {
        long begin = System.currentTimeMillis();
        if (!ingredientsAdded) {
            var ingredients = runtime.getIngredientManager();
            var present = ingredients.getAllItemStacks().stream().map(Keys::of).filter(key -> !key.isEmpty()).collect(Collectors.toSet());
            if (ours.isEmpty()) ours = listed();
            var missing = present.isEmpty() ? ours : ours.stream().filter(stack -> !present.contains(Keys.of(stack))).toList();
            if (!missing.isEmpty()) ingredients.addIngredientsAtRuntime(VanillaTypes.ITEM_STACK, missing);
            ingredientsAdded = true;
        }
        if (!ours.isEmpty()) visibility().unhideIngredients(VanillaTypes.ITEM_STACK, ours, LIST);

        IRecipeManager recipes = runtime.getRecipeManager();
        if (!recipesAdded) {
            for (Kind kind : Kind.values()) {
                var present = recipes.createRecipeLookup(Types.of(kind)).includeHidden().get().collect(Collectors.toSet());
                List<Recipe> own = new ArrayList<>();
                for (Recipe recipe : Items.recipes()) if (recipe.kind() == kind && !present.contains(recipe)) own.add(recipe);
                if (kind == Kind.OBTAIN) for (var ore : dylan.islet.world.Ores.values()) {
                    Recipe page = new Recipe(kind, "", List.of(), List.of("ISLET_ORE_" + ore.name()), List.of(), List.of(), "");
                    if (!present.contains(page)) own.add(page);
                }
                if (!own.isEmpty()) recipes.addRecipes(Types.of(kind), own);
            }
            recipesAdded = true;
        }
        for (Kind kind : Kind.values()) recipes.unhideRecipeCategory(Types.of(kind));
        Islet.LOG.info("showed " + ours.size() + " skyblock items in jei in " + (System.currentTimeMillis() - begin) + " ms");
    }

    private static void hideSky() {
        leaving = true;
        try {
            if (!ours.isEmpty()) visibility().hideIngredients(VanillaTypes.ITEM_STACK, ours, LIST);
        } finally {
            leaving = false;
        }
        for (Kind kind : Kind.values()) runtime.getRecipeManager().hideRecipeCategory(Types.of(kind));
    }

    private static IIngredientVisibility visibility() {
        return runtime.getJeiHelpers().getIngredientVisibility();
    }

    private static List<ItemStack> listed() {
        List<ItemStack> list = new ArrayList<>();
        for (Entry entry : Items.entries()) if (entry.listed()) list.add(Items.shown(entry.stack()));
        list.addAll(dylan.islet.world.Ores.stacks());
        return list;
    }
}
