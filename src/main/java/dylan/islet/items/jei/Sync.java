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
        void show() {
            visibility().unhideIngredients(type, list, LIST);
        }
    }

    private static final List<UidContext> LIST = List.of(UidContext.Ingredient);
    private static boolean listening;
    private static int ticks;
    private static IJeiRuntime runtime;
    private static boolean skyShown;
    private static boolean recipesAdded;
    private static boolean vanillaHidden;
    private static List<ItemStack> ours = List.of();
    private static final List<Hidden<?>> HIDDEN = new ArrayList<>();
    private static List<IRecipeType<?>> hiddenCategories = List.of();

    public static void start(IJeiRuntime jei) {
        runtime = jei;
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
    }

    public static void update() {
        if (runtime == null) return;
        boolean sky = Skyblock.on() && Items.loaded();
        boolean hide = sky && !Items.settings.showVanilla;
        try {
            if (hide && !vanillaHidden) hideVanilla();
            if (sky && !skyShown) showSky();
            if (!sky && skyShown) hideSky();
            if (!hide && vanillaHidden) showVanilla();
        } catch (RuntimeException e) {
            Islet.LOG.error("couldnt update jei", e);
        }
    }

    private static void hideVanilla() {
        vanillaHidden = true;
        for (IIngredientType<?> type : runtime.getIngredientManager().getRegisteredIngredientTypes()) hide(type);

        IRecipeManager recipes = runtime.getRecipeManager();
        hiddenCategories = recipes.createRecipeCategoryLookup().get().<IRecipeType<?>>map(category -> category.getRecipeType()).filter(type -> !type.getUid().getNamespace().equals("islet")).toList();
        for (var type : hiddenCategories) recipes.hideRecipeCategory(type);
    }

    private static void showVanilla() {
        vanillaHidden = false;
        HIDDEN.forEach(Hidden::show);
        HIDDEN.clear();
        for (var type : hiddenCategories) runtime.getRecipeManager().unhideRecipeCategory(type);
        hiddenCategories = List.of();
    }

    //fluids count as vanilla too
    private static <T> void hide(IIngredientType<T> type) {
        List<T> vanilla = runtime.getIngredientManager().getAllIngredients(type).stream().filter(each -> !(each instanceof ItemStack stack) || Keys.of(stack).isEmpty()).toList();
        if (vanilla.isEmpty()) return;
        visibility().hideIngredients(type, vanilla, LIST);
        HIDDEN.add(new Hidden<>(type, vanilla));
    }

    private static void showSky() {
        skyShown = true;
        long begin = System.currentTimeMillis();
        if (ours.isEmpty()) {
            ours = listed();
            runtime.getIngredientManager().addIngredientsAtRuntime(VanillaTypes.ITEM_STACK, ours);
        } else {
            visibility().unhideIngredients(VanillaTypes.ITEM_STACK, ours, LIST);
        }

        IRecipeManager recipes = runtime.getRecipeManager();
        if (!recipesAdded) {
            recipesAdded = true;
            for (Kind kind : Kind.values()) {
                List<Recipe> own = Items.recipes().stream().filter(recipe -> recipe.kind() == kind).toList();
                if (!own.isEmpty()) recipes.addRecipes(Types.of(kind), own);
            }
        }
        for (Kind kind : Kind.values()) recipes.unhideRecipeCategory(Types.of(kind));
        Islet.LOG.info("showed " + ours.size() + " skyblock items in jei in " + (System.currentTimeMillis() - begin) + " ms");
    }

    private static void hideSky() {
        skyShown = false;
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
        return list;
    }
}
