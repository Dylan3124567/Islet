package dylan.islet.menus;

import dylan.islet.Islet;
import dylan.islet.ui.Ui;
import dylan.islet.words.Words;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;

//small drawing pieces the layouts share
public class Look {
    public static final int GOLD = 0xFF9A6A00; //coins, readable on the light panel
    public static final int RED = 0xFFB03030;
    public static final int GREEN = 0xFF2F8A2F;

    private static final Map<String, Integer> DYES = Map.ofEntries(
        Map.entry("red", 0xFFD04848), Map.entry("orange", 0xFFE08830), Map.entry("yellow", 0xFFE0C830), Map.entry("lime", 0xFF58C848),
        Map.entry("green", 0xFF48A048), Map.entry("cyan", 0xFF38A8A8), Map.entry("light_blue", 0xFF58A8E8), Map.entry("blue", 0xFF4858D0),
        Map.entry("purple", 0xFF8048B8), Map.entry("magenta", 0xFFC048B8), Map.entry("pink", 0xFFE888B0), Map.entry("brown", 0xFF886038),
        Map.entry("gold", 0xFFE0A020));

    //a color pulled towards the vanilla gray so a band sits quietly on the panel
    public static int mute(int color) {
        int out = 0xFF000000;
        for (int shift = 16; shift >= 0; shift -= 8) out |= ((((color >> shift) & 0xFF) * 6 + 0x50 * 4) / 10) << shift;
        return out;
    }

    public static int dye(String color) {
        return DYES.getOrDefault(color, 0xFF8B8B8B);
    }

    //text the mod says, from the lang file. a value that isnt a key is shown as it is
    public static String tr(String key, Object... args) {
        return key.startsWith("islet.") ? Component.translatable(key, args).getString() : key;
    }

    //text the server or the item repo said
    public static String server(String text) {
        return Words.text(text);
    }

    //the menus own title, from the server
    public static String title(Component title) {
        return Words.line(title).getString();
    }

    public static String fit(Font font, String text, int width) {
        if (font.width(text) <= width) return text;
        return font.plainSubstrByWidth(text, width - font.width("...")) + "...";
    }

    public static void text(GuiGraphicsExtractor g, Font font, String text, int x, int y, int width) {
        g.text(font, fit(font, text, width), x, y, Ui.TEXT, false);
    }

    public static int width(String text) {
        var mc = Minecraft.getInstance();
        return mc == null || mc.font == null ? text.length() * 6 : mc.font.width(text);
    }

    public static int longest(String text) {
        int widest = 0;
        for (String word : text.split(" ")) widest = Math.max(widest, width(word));
        return widest;
    }

    //breaks between words only
    public static List<String> wrap(String text, int width) {
        List<String> lines = new ArrayList<>();
        String line = "";
        for (String word : text.split(" ")) {
            String joined = line.isEmpty() ? word : line + " " + word;
            if (!line.isEmpty() && width(joined) > width) {
                lines.add(line);
                line = word;
            } else {
                line = joined;
            }
        }
        lines.add(line);
        return lines;
    }

    //at most two lines, the rest of the text goes on the second one and gets cut with ...
    public static List<String> two(Font font, String text, int width) {
        List<String> lines = wrap(text, width);
        if (lines.size() > 2) lines = List.of(lines.get(0), String.join(" ", lines.subList(1, lines.size())));
        List<String> out = new ArrayList<>();
        for (String line : lines) out.add(fit(font, line, width));
        return out;
    }

    //a section title with a thin line after it
    public static void heading(GuiGraphicsExtractor g, Font font, String text, int x, int y, int width) {
        g.text(font, text, x + 1, y + 1, Ui.TEXT, false);
        int from = x + font.width(text) + 6;
        if (from >= x + width) return;
        g.fill(from, y + 5, x + width, y + 6, 0xFF8B8B8B);
        g.fill(from, y + 6, x + width, y + 7, 0xFFFFFFFF);
    }

    public static void button(GuiGraphicsExtractor g, Font font, Rect rect, String label, boolean hovered) {
        Ui.card(g, rect.x(), rect.y(), rect.w(), rect.h(), hovered, true);
        String shown = fit(font, label, rect.w() - 6);
        g.text(font, shown, rect.x() + (rect.w() - font.width(shown)) / 2, rect.y() + (rect.h() - 8) / 2 + 1, Ui.TEXT, false);
    }

    public static void progress(GuiGraphicsExtractor g, int x, int y, int width, float fraction) {
        Ui.inset(g, x, y, width, 5);
        int filled = Math.round((width - 2) * Math.clamp(fraction, 0f, 1f));
        if (filled > 0) g.fill(x + 1, y + 1, x + 1 + filled, y + 4, 0xFF5CB83C);
    }

    //a small gold coin for prices, 7 by 7
    private static void coin(GuiGraphicsExtractor g, int x, int y) {
        g.fill(x + 2, y, x + 5, y + 7, 0xFF7A5200);
        g.fill(x, y + 2, x + 7, y + 5, 0xFF7A5200);
        g.fill(x + 1, y + 1, x + 6, y + 6, 0xFFE8B020);
        g.fill(x + 1, y + 1, x + 4, y + 3, 0xFFFFE070);
        g.fill(x + 3, y + 2, x + 4, y + 5, 0xFFB87A10);
    }

    //the same purse as on the hud, 16 by 16
    public static void purse(GuiGraphicsExtractor g, int x, int y) {
        g.blitSprite(RenderPipelines.GUI_TEXTURED, Islet.id("hud/purse"), x, y, 16, 16);
    }

    //two lines at most, the second one holds the rest
    public static List<String> wrapTwo(String text, int width) {
        List<String> lines = wrap(text, width);
        return lines.size() > 2 ? List.of(lines.get(0), String.join(" ", lines.subList(1, lines.size()))) : lines;
    }

    private static Map<String, net.minecraft.world.item.ItemStack> known;

    //the stack the repo has for an item name, EMPTY when it doesnt know it
    private static net.minecraft.world.item.ItemStack stackNamed(String name) {
        if (known == null) {
            known = new java.util.HashMap<>();
            for (var entry : dylan.islet.items.Items.entries()) known.putIfAbsent(entry.name().replaceAll("\\u00a7.", "").toLowerCase(), entry.stack());
        }
        return known.getOrDefault(name.toLowerCase(), net.minecraft.world.item.ItemStack.EMPTY);
    }

    private static final java.util.regex.Pattern COST = java.util.regex.Pattern.compile("^(?:[\\d,]+x?\\s+)?(.+?)(?:\\s+x[\\d,]+)?$");

    //an item cost with its small icon before it when the repo knows the item
    public static void cost(GuiGraphicsExtractor g, Font font, String text, int x, int y, int width) {
        java.util.regex.Matcher match = COST.matcher(text);
        var stack = match.matches() ? stackNamed(match.group(1)) : net.minecraft.world.item.ItemStack.EMPTY;
        int at = x;
        if (!stack.isEmpty()) {
            g.pose().pushMatrix();
            g.pose().translate(x, y - 1);
            g.pose().scale(0.6f, 0.6f);
            g.item(dylan.islet.items.Items.shown(stack), 0, 0);
            g.pose().popMatrix();
            at += 11;
        }
        g.text(font, fit(font, text, width - (at - x)), at, y, Ui.FAINT, false);
    }

    public static int priceWidth(Money money) {
        return money.isCoins() ? width(money.text()) + 9 : Math.min(70, width(server(money.text())));
    }

    public static int pairWidth(Money[] prices) {
        int total = 0;
        for (int i = 0; i < 2; i++) {
            if (prices[i] != null) total += width(server(prices[i].text())) + width(tr(i == 0 ? "islet.menus.buy" : "islet.menus.sell")) + 12;
        }
        return Math.max(0, total - 6);
    }

    //buy and sell side by side, right aligned. returns where it starts
    public static int pair(GuiGraphicsExtractor g, Font font, Money[] prices, int right, int y) {
        int at = right;
        String[] labels = {tr("islet.menus.sell"), tr("islet.menus.buy")};
        for (int i = 1; i >= 0; i--) {
            if (prices[i] == null) continue;
            String text = server(prices[i].text());
            g.text(font, text, at - font.width(text), y, GOLD, false);
            g.text(font, labels[1 - i], at - font.width(text) - font.width(labels[1 - i]) - 3, y, Ui.FAINT, false);
            at -= font.width(text) + font.width(labels[1 - i]) + 12;
        }
        return at + 6;
    }

    //a price with its right edge at x, coins in gold, red when the purse cant pay it. returns where it starts
    public static int price(GuiGraphicsExtractor g, Font font, Money money, int right, int y, double purse) {
        if (!money.isCoins()) {
            String text = fit(font, server(money.text()), 70);
            g.text(font, text, right - font.width(text), y, Ui.FAINT, false);
            return right - font.width(text);
        }
        int color = purse >= 0 && money.coins() > purse ? RED : GOLD;
        int left = right - font.width(money.text());
        g.text(font, money.text(), left, y, color, false);
        coin(g, left - 9, y + 1);
        return left - 9;
    }
}
