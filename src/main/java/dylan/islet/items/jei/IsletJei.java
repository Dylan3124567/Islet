package dylan.islet.items.jei;

import dylan.islet.Skyblock;
import dylan.islet.inventory.StorageScreen;
import dylan.islet.menus.MenuScreen;
import dylan.islet.items.Keys;
import dylan.islet.items.Recipe.Kind;
import dylan.islet.ui.ExtraAreas;
import dylan.islet.ui.WindowEditor;
import java.util.Collection;
import java.util.List;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.gui.handlers.IGlobalGuiHandler;
import mezz.jei.api.gui.handlers.IGuiProperties;
import mezz.jei.api.ingredients.subtypes.ISubtypeInterpreter;
import mezz.jei.api.registration.IGuiHandlerRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.ISubtypeRegistration;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.SignEditScreen;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

//only uses classes from mezz.jei.api, the internals change between versions
public class IsletJei implements IModPlugin {
    //jei hides a whole group when it hides an item that has no subtype, which would take the skyblock versions of the same base item with it.
    //so every plain item gets a marker subtype, and only skyblock ones get their skyblock id
    private static final String VANILLA = "vanilla";
    private static final ISubtypeInterpreter<ItemStack> SUBTYPES = (stack, context) -> {
        if (!Skyblock.on() && !Sync.leaving) return VANILLA;
        String key = Keys.of(stack);
        return key.isEmpty() ? VANILLA : key;
    };

    @Override
    public Identifier getPluginUid() {
        return Identifier.fromNamespaceAndPath("islet", "items");
    }

    @Override
    public void registerItemSubtypes(ISubtypeRegistration registration) {
        for (Item item : BuiltInRegistries.ITEM) registration.registerSubtypeInterpreter(item, SUBTYPES);
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        for (Kind kind : Kind.values()) registration.addRecipeCategories(new SkyCategory(kind, registration.getJeiHelpers().getGuiHelper()));
    }

    @Override
    public void registerGuiHandlers(IGuiHandlerRegistration registration) {
        registration.addGuiScreenHandler(SignEditScreen.class, IsletJei::transition);
        registration.addGuiScreenHandler(MenuScreen.SearchWait.class, IsletJei::transition);
        registration.addGuiScreenHandler(StorageScreen.Waiting.class, IsletJei::transition);
        registration.addGlobalGuiHandler(new IGlobalGuiHandler() {
            @Override
            public Collection<Rect2i> getGuiExtraAreas() {
                Screen current = Minecraft.getInstance().gui.screen();
                if (current instanceof ExtraAreas screen) return screen.extraAreas();
                return WindowEditor.shown(current) instanceof ExtraAreas screen ? screen.extraAreas() : List.of();
            }
        });
    }

    private record Bounds(Class<? extends Screen> screenClass, int guiLeft, int guiTop, int guiXSize, int guiYSize,
                          int screenWidth, int screenHeight) implements IGuiProperties {}

    //JEI normally hides on a sign or between containers. Keep the bounds of the visible menu.
    private static IGuiProperties transition(Screen current) {
        var shown = WindowEditor.shown(current);
        return shown == null ? null : new Bounds(current.getClass(), shown.leftPos, shown.topPos,
            shown.imageWidth, shown.imageHeight, shown.width, shown.height);
    }

    @Override
    public void onRuntimeAvailable(IJeiRuntime runtime) {
        Sync.start(runtime);
    }

    @Override
    public void onRuntimeUnavailable() {
        Sync.stop();
    }
}
