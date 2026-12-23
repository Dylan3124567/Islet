package dylan.islet.world;

import dylan.islet.Islet;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

import static net.minecraft.world.level.block.Blocks.*;

// Client block identities. Never add a raw ID to a registry synchronized with the server.
public enum Ores {
    MITHRIL_1(WOOL.gray(), DYED_TERRACOTTA.cyan()),
    MITHRIL_2(PRISMARINE, DARK_PRISMARINE, PRISMARINE_BRICKS),
    MITHRIL_3(WOOL.lightBlue()),
    TITANIUM(POLISHED_DIORITE),
    GLACITE(PACKED_ICE),
    UMBER(TERRACOTTA, DYED_TERRACOTTA.brown(), RED_SANDSTONE, SMOOTH_RED_SANDSTONE),
    TUNGSTEN(INFESTED_COBBLESTONE, COBBLESTONE, CLAY, COBBLESTONE_STAIRS, COBBLESTONE_SLAB),
    PURE_COAL(COAL_BLOCK),
    PURE_IRON(IRON_BLOCK),
    PURE_REDSTONE(REDSTONE_BLOCK),
    PURE_LAPIS(LAPIS_BLOCK),
    PURE_DIAMOND(DIAMOND_BLOCK),
    PURE_EMERALD(EMERALD_BLOCK),
    PURE_QUARTZ(QUARTZ_BLOCK),
    PURE_GOLD(GOLD_BLOCK),
    PERIDOT(STAINED_GLASS.green(), STAINED_GLASS_PANE.green()),
    AQUAMARINE(STAINED_GLASS.blue(), STAINED_GLASS_PANE.blue()),
    CITRINE(STAINED_GLASS.brown(), STAINED_GLASS_PANE.brown()),
    ONYX(STAINED_GLASS.black(), STAINED_GLASS_PANE.black()),
    RUBY(STAINED_GLASS.red(), STAINED_GLASS_PANE.red()),
    SAPPHIRE(STAINED_GLASS.lightBlue(), STAINED_GLASS_PANE.lightBlue()),
    AMBER(STAINED_GLASS.orange(), STAINED_GLASS_PANE.orange()),
    AMETHYST(STAINED_GLASS.purple(), STAINED_GLASS_PANE.purple()),
    TOPAZ(STAINED_GLASS.yellow(), STAINED_GLASS_PANE.yellow()),
    JADE(STAINED_GLASS.lime(), STAINED_GLASS_PANE.lime()),
    JASPER(STAINED_GLASS.magenta(), STAINED_GLASS_PANE.magenta()),
    OPAL(Blocks.STAINED_GLASS.white(), STAINED_GLASS_PANE.white());

    private final Block[] blocks;
    private static final java.util.Map<Block, Ores> TYPES = new java.util.IdentityHashMap<>();
    static {
        for (var ore : values()) for (var block : ore.blocks) TYPES.put(block, ore);
    }

    Ores(Block... blocks) { this.blocks = blocks; }
    static Ores of(Block block) { return TYPES.get(block); }
    boolean gem() { return ordinal() >= PERIDOT.ordinal(); }
    boolean pure() { return name().startsWith("PURE_"); }
    boolean mithril() { return ordinal() <= MITHRIL_3.ordinal(); }
    String path() { return name().toLowerCase(Locale.ROOT); }
    Component title() { return Component.translatable("islet.ore." + path()); }

    public ItemStack stack() {
        var result = new ItemStack(blocks[0]);
        var tag = new CompoundTag();
        tag.putString("id", "ISLET_ORE_" + name());
        result.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        result.set(DataComponents.ITEM_NAME, title());
        result.set(DataComponents.ITEM_MODEL, Islet.id("ore_" + path()));
        String area = mithril() || pure() ? "mines" : this == TITANIUM ? "spawn"
            : this == OPAL ? "opal" : ordinal() >= RUBY.ordinal() ? "crystal" : "tunnels";
        result.set(DataComponents.LORE, new ItemLore(List.of(Component.translatable("islet.ore.source." + area))));
        return result;
    }

    public static List<ItemStack> stacks() { return Arrays.stream(values()).map(Ores::stack).toList(); }
}
