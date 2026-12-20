package dylan.islet.items;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.Dynamic;
import dylan.islet.SkyItem;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import net.minecraft.SharedConstants;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.TagParser;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.RegistryOps;
import net.minecraft.util.datafix.DataFixers;
import net.minecraft.util.datafix.fixes.References;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;

//one repo item (and its newer overlay if it has one) into a real item stack
public class Parse {
    private static final int OLD_VERSION = 99; //before the flattening, where the repo ids and damage values come from
    private static final Pattern LIST_INDEX = Pattern.compile("([\\[,])\\d+:");

    private final RegistryOps<Tag> ops;
    private final Pets pets;

    public Parse(HolderLookup.Provider registries, Pets pets) {
        this.ops = RegistryOps.create(NbtOps.INSTANCE, registries);
        this.pets = pets;
    }

    public ItemStack stack(JsonObject json, String overlay) throws Exception {
        String id = json.get("internalname").getAsString();
        ItemStack stack = overlay == null ? legacy(json, id) : fromOverlay(overlay);

        boolean isPet = SkyItem.id(stack).equals("PET");
        stack.set(DataComponents.CUSTOM_NAME, Codes.parse(fill(isPet, id, json.get("displayname").getAsString())));
        List<Component> lore = new ArrayList<>();
        for (JsonElement line : json.getAsJsonArray("lore")) lore.add(Codes.parse(fill(isPet, id, line.getAsString())));
        stack.set(DataComponents.LORE, new ItemLore(lore));
        return stack;
    }

    private String fill(boolean isPet, String id, String line) {
        return isPet ? pets.fill(id, line) : line;
    }

    private ItemStack fromOverlay(String snbt) throws Exception {
        CompoundTag tag = TagParser.parseCompoundFully(snbt);
        CompoundTag components = tag.getCompoundOrEmpty("components");
        components.remove("minecraft:tooltip_style"); //the style only exists in hypixels pack, without it the tooltip is a purple square
        return ItemStack.CODEC.parse(ops, tag).getOrThrow();
    }

    //the few items with no overlay: the old id and damage go through vanillas own fixers
    private ItemStack legacy(JsonObject json, String id) throws Exception {
        CompoundTag old = new CompoundTag();
        old.putString("id", json.get("itemid").getAsString());
        old.putByte("Count", (byte) 1);
        old.putShort("Damage", json.get("damage").getAsShort());
        int now = SharedConstants.getCurrentVersion().dataVersion().version();
        Dynamic<Tag> fixed = DataFixers.getDataFixer().update(References.ITEM_STACK, new Dynamic<>(NbtOps.INSTANCE, (Tag) old), OLD_VERSION, now);
        CompoundTag fixedTag = (CompoundTag) fixed.getValue();
        fixedTag.remove("components"); //only the item matters, the rest comes from the repo
        ItemStack stack = ItemStack.CODEC.parse(ops, fixedTag).getOrThrow();

        CompoundTag extra = extraAttributes(json.get("nbttag").getAsString());
        if (!extra.contains("id")) extra.putString("id", id);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(extra));
        return stack;
    }

    private static CompoundTag extraAttributes(String nbt) {
        try {
            //old lists are written 0:"a",1:"b" which the parser doesnt know
            return TagParser.parseCompoundFully(LIST_INDEX.matcher(nbt).replaceAll("$1")).getCompoundOrEmpty("ExtraAttributes");
        } catch (Exception e) {
            return new CompoundTag();
        }
    }
}
