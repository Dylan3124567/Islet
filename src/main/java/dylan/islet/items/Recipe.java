package dylan.islet.items;

import java.util.List;

//every item is an id with a count after a colon, like ENCHANTED_DIAMOND:16
public record Recipe(Kind kind, String source, List<String> in, List<String> out, List<String> chances, List<String> lines, String viewrecipe) {
    public enum Kind {
        CRAFTING, FORGE, SHOP, TRADE, DROPS, UPGRADE, ESSENCE
    }
}
