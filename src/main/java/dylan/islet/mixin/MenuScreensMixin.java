package dylan.islet.mixin;

import dylan.islet.Skyblock;
import dylan.islet.ui.Screens;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MenuScreens.class)
public class MenuScreensMixin {
    @Inject(method = "create", at = @At("HEAD"), cancellable = true)
    private static void swapScreen(MenuType<?> type, Minecraft mc, int id, Component title, CallbackInfo ci) {
        if (!Skyblock.on() || mc.player == null) return;
        Screens.Maker maker = Screens.find(Skyblock.plain(title).trim());
        if (maker == null) return;
        if (!(type.create(id, mc.player.getInventory()) instanceof ChestMenu menu)) return;

        var screen = maker.make(menu, mc.player.getInventory(), title);
        mc.player.containerMenu = menu;
        mc.gui.setScreen(screen);
        ci.cancel();
    }
}
