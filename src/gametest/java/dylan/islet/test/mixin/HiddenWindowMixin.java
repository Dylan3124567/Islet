package dylan.islet.test.mixin;

import com.mojang.renderpearl.backend.opengl.GlBackend;
import com.mojang.renderpearl.backend.vulkan.VulkanBackend;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

//tests run without a window so they dont get in the way. SHOW_TESTS=1 brings it back
@Mixin({GlBackend.class, VulkanBackend.class})
public class HiddenWindowMixin {
    private static final long HIDDEN = 8;

    @ModifyArg(method = "*", at = @At(value = "INVOKE", target = "Lorg/lwjgl/sdl/SDLVideo;SDL_CreateWindow(Ljava/lang/CharSequence;IIJ)J"), index = 3, remap = false)
    private static long hide(long flags) {
        return System.getenv("SHOW_TESTS") == null ? flags | HIDDEN : flags;
    }
}
