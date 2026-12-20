package dylan.islet.items.jei;

import dylan.islet.Skyblock;
import dylan.islet.items.Codes;
import dylan.islet.items.Items;
import dylan.islet.items.Recipe;
import dylan.islet.items.Recipe.Kind;
import dylan.islet.words.Words;
import java.util.ArrayList;
import java.util.List;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.builder.IRecipeSlotBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.widgets.IRecipeExtrasBuilder;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.recipe.types.IRecipeType;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;

//one layout for every kind: the source (npc or mob) and the inputs on the left, an arrow, the result on the right
public class SkyCategory implements IRecipeCategory<Recipe> {
    private static final int SLOT = 18;
    private static final int WIDTH = 132;
    private static final int COLUMNS = 3; //enough for the biggest recipe, 8 inputs
    private static final int ARROW_AT = 60;
    private static final int TEXT_AT = 58;
    private static final int DROP_COLUMNS = 7;
    private static final int DROP_ROWS = 3;

    private final Kind kind;
    private final IDrawable icon;

    public SkyCategory(Kind kind, IGuiHelper gui) {
        this.kind = kind;
        this.icon = gui.createDrawableItemLike(switch (kind) {
            case CRAFTING -> net.minecraft.world.item.Items.CRAFTING_TABLE;
            case FORGE -> net.minecraft.world.item.Items.ANVIL;
            case SHOP -> net.minecraft.world.item.Items.EMERALD;
            case TRADE -> net.minecraft.world.item.Items.GOLD_INGOT;
            case DROPS -> net.minecraft.world.item.Items.IRON_SWORD;
            case UPGRADE -> net.minecraft.world.item.Items.BONE;
            case ESSENCE -> net.minecraft.world.item.Items.NETHER_STAR;
        });
    }

    @Override
    public IRecipeType<Recipe> getRecipeType() {
        return Types.of(kind);
    }

    @Override
    public Component getTitle() {
        return Component.translatable("islet.items.category." + kind.name().toLowerCase());
    }

    @Override
    public int getWidth() {
        return WIDTH;
    }

    @Override
    public int getHeight() {
        return kind == Kind.DROPS ? 40 + DROP_ROWS * SLOT : TEXT_AT + 22;
    }

    @Override
    public IDrawable getIcon() {
        return icon;
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, Recipe recipe, IFocusGroup focuses) {
        if (!recipe.source().isEmpty()) builder.addSlot(RecipeIngredientRole.CRAFTING_STATION, 0, kind == Kind.DROPS ? 0 : SLOT).setStandardSlotBackground().add(Items.stack(recipe.source()));
        if (kind == Kind.DROPS) drops(builder, recipe);
        else grid(builder, recipe);
    }

    private void grid(IRecipeLayoutBuilder builder, Recipe recipe) {
        int left = recipe.source().isEmpty() ? 0 : SLOT + 4;
        for (int i = 0; i < recipe.in().size(); i++) {
            var slot = builder.addInputSlot(left + i % COLUMNS * SLOT, i / COLUMNS * SLOT).setStandardSlotBackground();
            if (!recipe.in().get(i).isEmpty()) slot.add(Items.stack(recipe.in().get(i))); //empty crafting squares keep their frame
        }
        for (String out : recipe.out()) builder.addOutputSlot(left + ARROW_AT + 28, SLOT).setOutputSlotBackground().add(Items.stack(out));
    }

    private void drops(IRecipeLayoutBuilder builder, Recipe recipe) {
        for (int i = 0; i < recipe.out().size(); i++) {
            String chance = recipe.chances().get(i);
            IRecipeSlotBuilder slot = builder.addOutputSlot().setStandardSlotBackground().add(Items.stack(recipe.out().get(i)));
            if (!chance.isEmpty()) slot.addRichTooltipCallback((view, tooltip) -> tooltip.add(Component.translatable("islet.items.chance", chance)));
        }
    }

    @Override
    public void createRecipeExtras(IRecipeExtrasBuilder builder, Recipe recipe, IFocusGroup focuses) {
        List<FormattedText> lines = new ArrayList<>();
        for (String line : recipe.lines()) lines.add(Words.line(Codes.parse(line)));

        if (kind == Kind.DROPS) {
            builder.addText(lines, WIDTH - SLOT - 4, 36).setPosition(SLOT + 4, 0);
            var slots = builder.getRecipeSlots().getSlots(RecipeIngredientRole.OUTPUT);
            builder.addScrollGridWidget(slots, DROP_COLUMNS, DROP_ROWS).setPosition(0, 40);
            return;
        }
        int left = recipe.source().isEmpty() ? 0 : SLOT + 4;
        builder.addRecipeArrowWidget().setPosition(left + ARROW_AT, SLOT);
        builder.addText(lines, WIDTH, 20).setPosition(0, TEXT_AT);
        if (!recipe.viewrecipe().isEmpty() && Skyblock.on()) viewButton(builder, recipe.viewrecipe(), left + ARROW_AT + 24);
    }

    //one click sends one command, the menu it opens has the supercraft button
    private static void viewButton(IRecipeExtrasBuilder builder, String id, int x) {
        builder.addButton(46, 14, () -> {
            var player = Minecraft.getInstance().player;
            if (player != null && Skyblock.on()) player.connection.sendCommand("viewrecipe " + id);
        }).setMessage(Component.translatable("islet.items.view")).setTooltip(Component.translatable("islet.items.view.tooltip")).setPosition(x - 10, 42);
    }
}
