package dylan.islet.hud;

import com.mojang.blaze3d.platform.InputConstants;
import dylan.islet.Islet;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;

public class Keys {
    public static final KeyMapping SETTINGS = KeyMappingHelper.registerKeyMapping(
        new KeyMapping("key.islet.settings", InputConstants.UNKNOWN.getValue(), Islet.KEYS));

    //loading the class registers the keys, this has to happen before the game reads its options
    public static void setup() {
    }
}
