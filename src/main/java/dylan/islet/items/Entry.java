package dylan.islet.items;

import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import net.minecraft.world.item.ItemStack;

//listed is false for npcs and mobs, they only show up inside recipes
public record Entry(String id, ItemStack stack, boolean listed, int category, int rarity, String name, String wiki) {
    public static URI wiki(String name, String url) {
        try {
            URI link = URI.create(url);
            if ("https".equalsIgnoreCase(link.getScheme()) && ("hypixelskyblock.minecraft.wiki".equalsIgnoreCase(link.getHost()) || "wiki.hypixel.net".equalsIgnoreCase(link.getHost()))) return link;
        } catch (IllegalArgumentException ignored) { }
        return URI.create("https://hypixelskyblock.minecraft.wiki/w/" + URLEncoder.encode(name.replace(' ', '_'), StandardCharsets.UTF_8));
    }
}
