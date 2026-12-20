package dylan.islet.test;

import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

//takes a picture of every saved menu
public class LooksTest implements FabricClientGameTest {
    private static final List<String> MENUS = List.of("skyblock_menu", "craft_item", "storage", "ender_chest", "pets", "armor_sets", "equipment_sets", "your_skills", "collections", "recipe_book");

    @Override
    public void runTest(ClientGameTestContext context) {
        if (!Replay.wanted(this)) return;
        Replay.inWorld(context, () -> {
            for (String menu : MENUS) {
                Replay.open(context, menu);
                context.takeScreenshot(menu);
            }
        });
    }
}
