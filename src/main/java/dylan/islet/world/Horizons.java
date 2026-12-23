package dylan.islet.world;

import com.seibel.distanthorizons.common.wrappers.world.ClientLevelWrapper;
import com.seibel.distanthorizons.core.api.internal.SharedApi;
import com.seibel.distanthorizons.core.dependencyInjection.SingletonInjector;
import com.seibel.distanthorizons.core.level.IKeyedClientLevelManager;
import dylan.islet.Islet;
import dylan.islet.inventory.Profile;
import net.minecraft.client.multiplayer.ClientLevel;

// DH 3.4's client level manager, the same identity boundary used for multi-world servers.
final class Horizons {
    private static final String SERVER = "islet_skyblock";

    static boolean select(ClientLevel level, String island) {
        var world = SharedApi.getAbstractDhWorld();
        if (world == null) return false;
        var manager = SingletonInjector.INSTANCE.get(IKeyedClientLevelManager.class);
        var wrapper = ClientLevelWrapper.getWrapper(level, true);
        if (wrapper == null || manager == null) return false;
        var existing = manager.getServerKeyedLevel(wrapper);
        if (existing != null && !SERVER.equals(existing.getServerKey())) return true;
        String key = island;
        if (island.equals("dynamic") || island.equals("garden")) {
            if (Profile.id().isEmpty()) return false;
            key += "_" + java.util.UUID.nameUUIDFromBytes(Profile.id().getBytes(java.nio.charset.StandardCharsets.UTF_8));
        }
        if (existing != null && key.equals(existing.getServerLevelKey())) return true;
        var keyed = manager.setServerKeyedLevel(wrapper, wrapper.getDimensionName(), SERVER, key);
        if (keyed == null) return false;
        world.getOrLoadLevel(keyed);
        Islet.LOG.info("Distant Horizons selected SkyBlock island {}", island);
        return true;
    }

    static void release(ClientLevel level) {
        if (level == null) return;
        var manager = SingletonInjector.INSTANCE.get(IKeyedClientLevelManager.class);
        if (manager == null) return;
        var existing = manager.getServerKeyedLevel(ClientLevelWrapper.getWrapper(level, true));
        if (existing != null && SERVER.equals(existing.getServerKey())) manager.disable();
    }
}
