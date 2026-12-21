package dylan.islet.inventory;

import com.mojang.blaze3d.platform.InputConstants;
import dylan.islet.Skyblock;
import dylan.islet.ui.Ui;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

//the buttons of a server menu drawn as our own, back on the left, close on the right, pages and the rest between. a press still goes to the slot they came from
public class Controls {
    public static final int HEIGHT = 12;
    private static final int GAP = 2;
    private static final int MIN = 26; //an other button thats narrower than this shows its item instead

    public record Button(Slot slot, String kind, Component text, int x, int w, ItemStack displayed) {
        Button(Slot slot, String kind, Component text, int x, int w) {
            this(slot, kind, text, x, w, slot.getItem());
        }

        boolean accepts(MouseButtonEvent event) {
            return slot.getItem() == displayed && !displayed.isEmpty() &&
                (event.button() == InputConstants.MOUSE_BUTTON_LEFT || event.button() == InputConstants.MOUSE_BUTTON_RIGHT);
        }
    }

    private List<Button> list = List.of();

    public static String kind(ItemStack stack) {
        String name = Skyblock.plain(stack.getHoverName()).trim().toLowerCase(java.util.Locale.ROOT);
        if (stack.is(Items.BARRIER) || name.equals("close")) return "close";
        if (name.equals("go back") || name.equals("back")) return "back";
        if (name.startsWith("next")) return "next";
        if (name.startsWith("previous")) return "prev";
        if (name.startsWith("first") || name.startsWith("last")) return "end";
        return "other";
    }

    //x is where the row starts and width how wide it is, relative to the panel. ends drops first and last page for screens that list every page
    public void rebuild(Font font, List<Slot> slots, int x, int width, boolean ends) {
        List<Slot> back = new ArrayList<>();
        List<Slot> close = new ArrayList<>();
        List<Slot> prev = new ArrayList<>();
        List<Slot> next = new ArrayList<>();
        List<Slot> other = new ArrayList<>();
        for (Slot slot : slots) {
            switch (kind(slot.getItem())) {
                case "back" -> back.add(slot);
                case "close" -> close.add(slot);
                case "prev" -> prev.add(slot);
                case "next" -> next.add(slot);
                case "end" -> {
                    if (!ends) other.add(slot);
                }
                default -> other.add(slot);
            }
        }
        List<Button> out = new ArrayList<>();
        int left = x;
        for (Slot slot : back) {
            Component text = Component.translatable("islet.inventory.control.back");
            out.add(new Button(slot, "back", text, left, font.width(text) + 10));
            left += font.width(text) + 10 + GAP;
        }
        int right = x + width;
        for (Slot slot : close) {
            Component text = Component.translatable("islet.inventory.control.close");
            right -= font.width(text) + 10;
            out.add(new Button(slot, "close", text, right, font.width(text) + 10));
            right -= GAP;
        }
        middle(font, out, prev, next, other, left, right - left);
        list = out;
    }

    private void middle(Font font, List<Button> out, List<Slot> prev, List<Slot> next, List<Slot> other, int left, int room) {
        int arrows = (prev.size() + next.size()) * (16 + GAP);
        int each = other.isEmpty() ? 0 : (room - arrows) / other.size() - GAP;
        boolean icons = each < MIN;
        int[] widths = new int[other.size()];
        int total = arrows;
        for (int i = 0; i < widths.length; i++) {
            String name = Say.name(Skyblock.plain(other.get(i).getItem().getHoverName()).trim());
            widths[i] = icons ? 16 : Math.min(font.width(name) + 8, each);
            total += widths[i] + GAP;
        }
        int x = left + Math.max(0, (room - total) / 2);
        for (Slot slot : prev) {
            out.add(new Button(slot, "prev", Component.literal("<"), x, 16));
            x += 16 + GAP;
        }
        for (int i = 0; i < widths.length; i++) {
            Slot slot = other.get(i);
            Component text = icons ? null : Component.literal(Say.fit(font, Say.name(Skyblock.plain(slot.getItem().getHoverName()).trim()), widths[i] - 8));
            out.add(new Button(slot, "other", text, x, widths[i]));
            x += widths[i] + GAP;
        }
        for (Slot slot : next) {
            out.add(new Button(slot, "next", Component.literal(">"), x, 16));
            x += 16 + GAP;
        }
    }

    public Button at(int left, int top, int y, double mouseX, double mouseY) {
        for (Button button : list) {
            if (mouseX >= left + button.x() && mouseX < left + button.x() + button.w() && mouseY >= top + y && mouseY < top + y + HEIGHT) return button;
        }
        return null;
    }

    public void draw(GuiGraphicsExtractor g, Font font, int left, int top, int y, int mouseX, int mouseY) {
        Button over = at(left, top, y, mouseX, mouseY);
        for (Button button : list) {
            int x = left + button.x();
            boolean hovered = button == over;
            if (button.text() == null) {
                g.item(button.slot().getItem(), x, top + y - 2);
                if (hovered) g.fill(x, top + y - 2, x + 16, top + y + 14, 0x80FFFFFF);
                continue;
            }
            Ui.card(g, x, top + y, button.w(), HEIGHT, hovered, true);
            Ui.centered(g, font, button.text(), x + button.w() / 2, top + y + 2, Ui.TEXT);
        }
        if (over != null) g.setTooltipForNextFrame(font, over.slot().getItem(), mouseX, mouseY);
    }
}
