package dylan.islet.test;

import mezz.jei.api.IModPlugin;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.resources.Identifier;

//lets the test reach the jei runtime
public class JeiHandle implements IModPlugin {
    public static volatile IJeiRuntime runtime;

    @Override
    public Identifier getPluginUid() {
        return Identifier.fromNamespaceAndPath("islet-test", "handle");
    }

    @Override
    public void onRuntimeAvailable(IJeiRuntime jei) {
        runtime = jei;
    }

    @Override
    public void onRuntimeUnavailable() {
        runtime = null;
    }
}
