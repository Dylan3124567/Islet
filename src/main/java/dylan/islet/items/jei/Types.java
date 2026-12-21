package dylan.islet.items.jei;

import dylan.islet.items.Recipe;
import dylan.islet.items.Recipe.Kind;
import java.util.EnumMap;
import java.util.Map;
import mezz.jei.api.recipe.types.IRecipeType;

public class Types {
    private static final Map<Kind, IRecipeType<Recipe>> TYPES = new EnumMap<>(Kind.class);

    public static IRecipeType<Recipe> of(Kind kind) {
        return TYPES.computeIfAbsent(kind, each -> IRecipeType.create("islet", each.name().toLowerCase(java.util.Locale.ROOT), Recipe.class));
    }
}
