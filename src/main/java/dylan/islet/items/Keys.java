package dylan.islet.items;

import com.google.gson.JsonArray;
import com.google.gson.JsonParser;
import dylan.islet.SkyItem;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.item.ItemStack;

//the repo name of a stack, empty when its not a skyblock item. live stacks and repo stacks give the same key for the same thing
public class Keys {
    //custom data that tells variants of one id apart, like the colors of a party hat
    private static final List<String> VARIANTS = variants();

    public static String of(ItemStack stack) {
        CompoundTag data = SkyItem.data(stack);
        String id = data.getStringOr("id", "");
        if (id.isEmpty()) return "";
        try {
            return switch (id) {
                case "PET" -> pet(data.getStringOr("petInfo", ""));
                case "ENCHANTED_BOOK" -> single(data.getCompoundOrEmpty("enchantments"), "", "", id);
                case "RUNE", "UNIQUE_RUNE" -> single(data.getCompoundOrEmpty("runes"), "", "_RUNE", id);
                case "ATTRIBUTE_SHARD" -> single(data.getCompoundOrEmpty("attributes"), "ATTRIBUTE_SHARD_", "", id);
                case "POTION" -> potion(data, id);
                default -> id + variant(data);
            };
        } catch (RuntimeException e) {
            return id; //a pet or potion with data we dont understand
        }
    }

    private static String variant(CompoundTag data) {
        StringBuilder text = new StringBuilder();
        for (String name : VARIANTS) {
            if (data.contains(name)) text.append('~').append(data.get(name).toString());
        }
        return text.toString();
    }

    private static String pet(String info) {
        var json = JsonParser.parseString(info).getAsJsonObject();
        int tier = SkyItem.Rarity.valueOf(json.get("tier").getAsString()).ordinal();
        return json.get("type").getAsString() + ";" + tier;
    }

    //a book or rune with exactly one thing on it is that thing. several (or none) stays the plain item
    private static String single(CompoundTag tag, String prefix, String suffix, String fallback) {
        if (tag.size() != 1) return fallback;
        String name = tag.keySet().iterator().next();
        return prefix + name.toUpperCase(Locale.ROOT) + suffix + ";" + tag.getIntOr(name, 1);
    }

    private static String potion(CompoundTag data, String fallback) {
        boolean dungeon = data.getBooleanOr("dungeon_potion", false);
        if (dungeon && data.contains("potion_level")) return "POTION_DUNGEON;" + data.getIntOr("potion_level", 1);
        if (data.contains("potion") && !dungeon) return "POTION_" + data.getStringOr("potion", "").toUpperCase(Locale.ROOT) + ";" + data.getIntOr("potion_level", 1);
        ListTag effects = data.getListOrEmpty("effects");
        if (effects.isEmpty()) return fallback + variant(data);
        CompoundTag effect = effects.getCompoundOrEmpty(0);
        String kind = dungeon ? "DUNGEON" : effect.getStringOr("effect", "").toUpperCase(Locale.ROOT);
        return "POTION_" + kind + ";" + effect.getIntOr("level", 1);
    }

    private static List<String> variants() {
        try (var in = new InputStreamReader(Keys.class.getResourceAsStream("/assets/islet/skyblock/variants.json"), StandardCharsets.UTF_8)) {
            JsonArray array = JsonParser.parseReader(in).getAsJsonArray();
            List<String> list = new ArrayList<>();
            array.forEach(each -> list.add(each.getAsString()));
            return list;
        } catch (java.io.IOException e) {
            return List.of();
        }
    }
}
