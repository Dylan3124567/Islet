package dylan.islet.inventory;

import dylan.islet.Islet;
import dylan.islet.hud.ItemExtras;
import dylan.islet.ui.Ui;
import java.util.List;
import dylan.islet.textures.Textures;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

//where everything of the inventory goes. the plain inventory and the Craft Item screen both use it, so nothing moves when one turns into the other
//all spots are the item position, the slot frame is one pixel bigger. columns are 18 apart starting at 8
public class Frame {
    public static final int W = 176;
    public static final int H = 194;
    public static final int CELL = 18;
    public static final int LEFT = 8;
    public static final int TOP = 12;
    public static final int STRIP = 88; //offhand, equipment and pet
    public static final int BAG = 112;
    public static final int HOTBAR = 170;
    private static final int MODEL_X = 26;
    private static final int MODEL_Y = 11;
    private static final int MODEL_W = 50;
    private static final int MODEL_H = 72;
    private static final int HOVER = 0x80FFFFFF;
    private static final float LABEL_SCALE = 0.75f;
    private static final String[] BAUBLES = {"necklace", "cloak", "belt", "gloves"};
    private static final EquipmentSlot[] WORN = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    private static final Identifier PET = Islet.id("slot/pet");

    //what a spot of ours is, kind is armor, offhand, bauble, pet or craft
    public record Spot(String kind, int index) {
    }

    public static int col(int c) {
        return LEFT + c * CELL;
    }

    public static int row(int r) {
        return TOP + r * CELL;
    }

    public static int[] armor(int i) {
        return new int[] {col(0), row(i)};
    }

    public static int[] grid(int i) {
        return new int[] {col(4 + i % 3), row(i / 3)};
    }

    public static int[] output() {
        return new int[] {col(8), row(1)};
    }

    public static int[] quick(int i) {
        return new int[] {col(6 + i), STRIP};
    }

    public static int[] offhand() {
        return new int[] {col(0), STRIP};
    }

    public static int[] bauble(int i) {
        return new int[] {col(1 + i), STRIP};
    }

    public static int[] pet() {
        return new int[] {col(5), STRIP};
    }

    //main inventory rows first, then the hotbar, 36 in all
    public static int[] bag(int i) {
        return i < 27 ? new int[] {col(i % 9), BAG + i / 9 * CELL} : new int[] {col(i - 27), HOTBAR};
    }

    public static void background(GuiGraphicsExtractor g, Font font, int left, int top, int arrowColor) {
        Ui.panel(g, left, top, W, H);
        Ui.inset(g, left + MODEL_X, top + MODEL_Y, MODEL_W, MODEL_H);
        for (int i = 0; i < 4; i++) slot(g, left, top, armor(i));
        for (int i = 0; i < 9; i++) slot(g, left, top, grid(i));
        slot(g, left, top, output());
        for (int i = 0; i < 3; i++) slot(g, left, top, quick(i));
        slot(g, left, top, offhand());
        if (Inventories.inventory.equipment) {
            for (int i = 0; i < 4; i++) slot(g, left, top, bauble(i));
        }
        if (Inventories.inventory.pet) slot(g, left, top, pet());
        for (int i = 0; i < 36; i++) slot(g, left, top, bag(i));

        label(g, font, Component.translatable("islet.inventory.crafting"), left + col(5) + 8, top);
        label(g, font, Component.translatable("islet.inventory.quick"), left + col(7) + 8, top + STRIP - 12);
        arrow(g, left + col(7) + 2, top + row(1) + 4, arrowColor);
    }

    //the player, following the mouse like vanilla
    public static void model(GuiGraphicsExtractor g, int left, int top, float mouseX, float mouseY, LivingEntity player) {
        //39 pixels of player fit, 3 of them are over the head. a step back for what sticks out more
        float more = Math.max(0, Textures.tall(player.getItemBySlot(EquipmentSlot.HEAD)) - 3);
        InventoryScreen.extractEntityInInventoryFollowsMouse(g, left + MODEL_X + 1, top + MODEL_Y + 1, left + MODEL_X + MODEL_W - 1, top + MODEL_Y + MODEL_H - 1, Math.round(30 * 39 / (39 + more)), 0.0625F + more * 0.03f, mouseX, mouseY, player);
    }

    private static void slot(GuiGraphicsExtractor g, int left, int top, int[] spot) {
        Ui.slot(g, left + spot[0], top + spot[1]);
    }

    //small gray words over a column, they shrink when a translation is longer
    private static void label(GuiGraphicsExtractor g, Font font, Component text, int centerX, int top) {
        float scale = Math.min(LABEL_SCALE, 54f / font.width(text));
        g.pose().pushMatrix();
        g.pose().translate(centerX, top + 3);
        g.pose().scale(scale, scale);
        g.text(font, text, -font.width(text) / 2, 0, Ui.FAINT, false);
        g.pose().popMatrix();
    }

    //the same arrow as the crafting table, in the colour the server status gives it
    private static void arrow(GuiGraphicsExtractor g, int x, int y, int color) {
        g.fill(x, y + 4, x + 8, y + 7, color);
        for (int i = 0; i < 6; i++) g.fill(x + 8 + i, y + i, x + 9 + i, y + 11 - i, color);
    }

    //items and pictures of the spots that arent slots of the menu. relative to the panel, mouse is absolute
    public static void gear(GuiGraphicsExtractor g, Font font, int left, int top, int mouseX, int mouseY, boolean worn) {
        Minecraft mc = Minecraft.getInstance();
        if (!worn) Ui.slot(g, col(4), row(3));
        if (worn) {
            for (int i = 0; i < 4; i++) item(g, font, mc.player.getItemBySlot(WORN[i]), armor(i), null);
            item(g, font, mc.player.getOffhandItem(), offhand(), null);
        }
        if (Inventories.inventory.equipment) {
            for (int i = 0; i < 4; i++) equipment(g, font, i, bauble(i));
        }
        if (Inventories.inventory.pet) {
            ItemStack stack = Pet.stack(Saved.current());
            item(g, font, stack, pet(), PET, Pet.name().isEmpty() && stack.isEmpty() ? 0x70FFFFFF : 0xFFFFFFFF);
        }
        Spot hover = at(left, top, mouseX, mouseY, worn);
        if (hover != null && !hover.kind().equals("craft")) {
            int[] spot = place(hover);
            g.fill(spot[0], spot[1], spot[0] + 16, spot[1] + 16, HOVER);
        }
    }

    static void equipment(GuiGraphicsExtractor g, Font font, int index, int[] spot) {
        Saved saved = Saved.current();
        item(g, font, saved.equipment[index], spot, Islet.id("slot/" + BAUBLES[index]), saved.equipmentKnown ? 0xFFFFFFFF : 0x70FFFFFF);
    }

    private static void item(GuiGraphicsExtractor g, Font font, ItemStack stack, int[] spot, Identifier empty) {
        item(g, font, stack, spot, empty, 0xFFFFFFFF);
    }

    //the empty picture shows when there is nothing in the spot
    private static void item(GuiGraphicsExtractor g, Font font, ItemStack stack, int[] spot, Identifier empty, int tint) {
        if (stack.isEmpty()) {
            if (empty != null) g.blitSprite(RenderPipelines.GUI_TEXTURED, empty, spot[0], spot[1], 16, 16, tint);
            return;
        }
        ItemExtras.behind(g, stack, spot[0], spot[1]);
        g.item(stack, spot[0], spot[1]);
        g.itemDecorations(font, stack, spot[0], spot[1]);
        ItemExtras.over(g, font, stack, spot[0], spot[1]);
    }

    public static int[] place(Spot spot) {
        return switch (spot.kind()) {
            case "trash" -> new int[] {col(4), row(3)};
            case "armor" -> armor(spot.index());
            case "offhand" -> offhand();
            case "quick" -> quick(spot.index());
            case "bauble" -> bauble(spot.index());
            default -> pet();
        };
    }

    //the spot under the mouse, null when there is none. worn is true on the screen that has no real armor slots
    public static Spot at(int left, int top, double mouseX, double mouseY, boolean worn) {
        if (worn) {
            for (int i = 0; i < 4; i++) {
                if (over(left, top, armor(i), mouseX, mouseY)) return new Spot("armor", i);
            }
            if (over(left, top, offhand(), mouseX, mouseY)) return new Spot("offhand", 0);
        }
        for (int i = 0; Inventories.inventory.equipment && i < 4; i++) {
            if (over(left, top, bauble(i), mouseX, mouseY)) return new Spot("bauble", i);
        }
        if (Inventories.inventory.pet && over(left, top, pet(), mouseX, mouseY)) return new Spot("pet", 0);
        for (int i = 0; !worn && i < 3; i++) {
            if (over(left, top, quick(i), mouseX, mouseY)) return new Spot("quick", i);
        }
        if (!worn) {
            if (over(left, top, new int[]{col(4), row(3)}, mouseX, mouseY)) return new Spot("trash", 0);
            for (int i = 0; i < 9; i++) {
                if (over(left, top, grid(i), mouseX, mouseY)) return new Spot("craft", i);
            }
            if (over(left, top, output(), mouseX, mouseY)) return new Spot("craft", -1);
        }
        return null;
    }

    private static boolean over(int left, int top, int[] spot, double mouseX, double mouseY) {
        return mouseX >= left + spot[0] - 1 && mouseX < left + spot[0] + 17 && mouseY >= top + spot[1] - 1 && mouseY < top + spot[1] + 17;
    }

    public static void tooltip(GuiGraphicsExtractor g, Font font, Spot spot, int mouseX, int mouseY) {
        Saved saved = Saved.current();
        var gray = ChatFormatting.GRAY;
        switch (spot.kind()) {
            case "craft" -> g.setComponentTooltipForNextFrame(font, List.of(Component.translatable("islet.inventory.button.craft"), Component.translatable("islet.inventory.tip.craft").withStyle(gray)), mouseX, mouseY);
            case "quick" -> g.setComponentTooltipForNextFrame(font, List.of(Component.translatable("islet.inventory.slot.quick"), Component.translatable("islet.inventory.tip.quick").withStyle(gray)), mouseX, mouseY);
            case "bauble" -> {
                ItemStack stack = saved.equipment[spot.index()];
                if (saved.equipmentKnown && !stack.isEmpty()) g.setTooltipForNextFrame(font, stack, mouseX, mouseY);
                else g.setComponentTooltipForNextFrame(font, baubleText(spot.index(), saved.equipmentKnown), mouseX, mouseY);
            }
            case "pet" -> {
                ItemStack stack = Pet.stack(saved);
                if (!stack.isEmpty()) g.setTooltipForNextFrame(font, stack, mouseX, mouseY);
                else g.setComponentTooltipForNextFrame(font, List.of(Component.translatable("islet.inventory.slot.pet"), Component.translatable("islet.inventory.tip.pet").withStyle(gray), Component.translatable("islet.inventory.tip.petUnknown").withStyle(ChatFormatting.DARK_GRAY)), mouseX, mouseY);
            }
            default -> {
                var player = Minecraft.getInstance().player;
                ItemStack stack = spot.kind().equals("offhand") ? player.getOffhandItem() : player.getItemBySlot(WORN[spot.index()]);
                if (!stack.isEmpty()) g.setTooltipForNextFrame(font, stack, mouseX, mouseY);
                else g.setComponentTooltipForNextFrame(font, List.of(Component.translatable("islet.inventory.tip.back").withStyle(gray)), mouseX, mouseY);
            }
        }
    }

    private static List<Component> baubleText(int i, boolean known) {
        var gray = ChatFormatting.GRAY;
        Component name = Component.translatable("islet.inventory.slot." + BAUBLES[i]);
        if (known) return List.of(name, Component.translatable("islet.inventory.tip.equipment").withStyle(gray));
        return List.of(name, Component.translatable("islet.inventory.tip.equipmentUnknown").withStyle(gray), Component.translatable("islet.inventory.tip.equipmentRemember").withStyle(ChatFormatting.DARK_GRAY));
    }

    //what a press on a spot does. true when it was ours
    public static boolean click(Spot spot) {
        switch (spot.kind()) {
            case "bauble" -> Commands.run("/equipment");
            case "pet" -> Commands.run("/pets");
            case "craft", "quick" -> Craft.open();
            default -> Craft.back();
        }
        return true;
    }
}
