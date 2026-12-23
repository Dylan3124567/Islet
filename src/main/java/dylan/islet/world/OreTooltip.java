package dylan.islet.world;

import dylan.islet.Islet;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import snownee.jade.api.*;
import snownee.jade.api.config.IPluginConfig;
import snownee.jade.api.ui.Element;
import snownee.jade.api.ui.JadeUI;

public final class OreTooltip implements IWailaPlugin, IBlockComponentProvider {
    @Override public void registerClient(IWailaClientRegistration jade) {
        jade.registerBlockIcon(this, Block.class);
        jade.registerBlockComponent(this, Block.class);
    }

    @Override public Identifier getUid() { return Islet.id("ores"); }
    // Jade adds its mod-name line at priority 9999.
    @Override public int getDefaultPriority() { return 10000; }

    private static Ores ore(BlockAccessor block) {
        return MithrilModel.at(block.getLevel(), block.getPosition(), block.getBlockState());
    }

    @Override public Element getIcon(BlockAccessor block, IPluginConfig config, Element icon) {
        var ore = ore(block);
        return ore == null ? icon : JadeUI.item(ore.stack());
    }

    @Override public void appendTooltip(ITooltip tip, BlockAccessor block, IPluginConfig config) {
        var ore = ore(block);
        if (ore == null) return;
        tip.replace(JadeIds.CORE_OBJECT_NAME, ore.title());
        tip.replace(JadeIds.CORE_MOD_NAME, Component.literal("Hypixel SkyBlock")
                .withStyle(net.minecraft.ChatFormatting.BLUE, net.minecraft.ChatFormatting.ITALIC));
    }
}
