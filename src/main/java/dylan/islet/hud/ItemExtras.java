package dylan.islet.hud;

import com.google.gson.JsonObject;
import dylan.islet.Settings;
import dylan.islet.SkyItem;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;

//a soft color behind items by rarity, and a small number in the corner for pets, books, minions and runes
public class ItemExtras {
    private record Info(int color, String corner, int cornerColor) {
    }

    private static final Info NONE = new Info(0, "", 0);
    private static final Pattern PET_LEVEL = Pattern.compile("\\[Lvl (\\d+)]");
    private static final Pattern MINION = Pattern.compile(".*_GENERATOR_(\\d+)");
    private static final Map<ItemStack, Info> CACHE = new WeakHashMap<>();

    public static SlotSettings settings;
    public static JsonObject sell = new JsonObject();

    public static void setup() {
        settings = Settings.add("slots", new SlotSettings());
        try (var in = ItemExtras.class.getResourceAsStream("/assets/islet/sell_prices.json")) {
            if (in != null) sell = com.google.gson.JsonParser.parseReader(new InputStreamReader(in)).getAsJsonObject();
        } catch (IOException | RuntimeException e) {
            dylan.islet.Islet.LOG.warn("couldnt read the sell prices", e);
        }
    }

    private static boolean wanted(ItemStack stack) {
        return Hud.active() && !stack.isEmpty();
    }

    private static Info info(ItemStack stack) {
        return CACHE.computeIfAbsent(stack, ItemExtras::read);
    }

    private static Info read(ItemStack stack) {
        String id = SkyItem.id(stack);
        if (id.isEmpty()) return NONE;
        SkyItem.Rarity rarity = SkyItem.rarity(stack);
        int color = rarity == null ? 0 : rarity.color;
        CompoundTag data = SkyItem.data(stack);
        String corner = "";
        int cornerColor = 0xFFFFFF;

        Matcher m = MINION.matcher(id);
        if (id.equals("PET")) {
            Matcher level = PET_LEVEL.matcher(dylan.islet.Skyblock.plain(stack.getHoverName()));
            if (level.find()) corner = level.group(1);
        } else if (id.equals("ENCHANTED_BOOK")) {
            corner = only(data.getCompoundOrEmpty("enchantments"));
            cornerColor = 0xFFFF55;
        } else if (id.equals("RUNE")) {
            corner = only(data.getCompoundOrEmpty("runes"));
            cornerColor = 0xFF55FF;
        } else if (m.matches()) {
            corner = m.group(1);
            cornerColor = 0x55FFFF;
        }
        return new Info(color, corner, cornerColor);
    }

    //the number when a compound has a single entry, like one enchantment on a book
    private static String only(CompoundTag tag) {
        if (tag.size() != 1) return "";
        return String.valueOf(tag.getIntOr(tag.keySet().iterator().next(), 0));
    }

    public static void behind(GuiGraphicsExtractor g, ItemStack stack, int x, int y) {
        if (!wanted(stack) || !settings.rarityBackground) return;
        Info info = info(stack);
        if (info.color == 0) return;
        int alpha = settings.rarityStrength * 255 / 100;
        var sprite = Draw.own(settings.rarityStyle == SlotSettings.Style.CIRCLE ? "rarity_circle" : "rarity_square");
        g.blitSprite(RenderPipelines.GUI_TEXTURED, sprite, x, y, 16, 16, alpha << 24 | info.color);
    }

    public static void over(GuiGraphicsExtractor g, Font font, ItemStack stack, int x, int y) {
        if (!wanted(stack) || !settings.cornerText) return;
        Info info = info(stack);
        if (info.corner.isEmpty()) return;
        int width = font.width(info.corner);
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        if (width > 16) g.pose().scale(16f / width, 16f / width); //three digits dont fit in a slot
        g.text(font, info.corner, 0, 0, 0xFF000000 | info.cornerColor, true);
        g.pose().popMatrix();
    }

    //what the npc pays for the item, empty when it doesnt buy it
    public static long sellValue(ItemStack stack) {
        String id = SkyItem.id(stack);
        return id.isEmpty() || !sell.has(id) ? 0 : (long) (sell.get(id).getAsDouble() * stack.getCount());
    }
}
