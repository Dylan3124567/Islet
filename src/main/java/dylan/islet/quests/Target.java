package dylan.islet.quests;

import dylan.islet.words.Words;
import net.minecraft.network.chat.Component;

//Non-exact targets use a relative server arrow or travel advice. NaN means no known direction.
//via is the next island. island is where the marker stands now.
public record Target(String label, String island, double x, double y, double z, boolean exact, String via, String warp, double arrow) {
    public Component route() {
        String area = Words.text(via);
        if (!exact) return Component.literal(area + (warp.isEmpty() ? "" : " · /warp " + warp));
        return warp.isEmpty() ? Component.translatable("islet.quests.via", area)
            : Component.translatable("islet.quests.viaWarp", area, warp);
    }

    public static Target arrow(String label, double relative) {
        return new Target(label, "", 0, 0, 0, false, "", "", relative);
    }

    public static Target at(String label, String island, double x, double y, double z, String via, String warp) {
        return new Target(label, island, x, y, z, true, via, warp, Double.NaN);
    }
}
