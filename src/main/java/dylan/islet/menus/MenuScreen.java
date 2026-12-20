package dylan.islet.menus;

import dylan.islet.Skyblock;
import dylan.islet.ui.Ui;
import dylan.islet.words.Words;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

//a chest screen that moves the servers slots around. the menu stays exactly as the server made it
public class MenuScreen extends AbstractContainerScreen<ChestMenu> {
    private static final Identifier CHEST = Identifier.withDefaultNamespace("textures/gui/container/generic_54.png");
    private static final int OFF = -10000; //slots we dont show wait here, nothing can hover them

    private final int rows;
    private final Ghost ghost;
    private final Map<Long, Rect> hits = new HashMap<>();
    private Layout layout;
    private int seen = Integer.MIN_VALUE;
    private int ticks;
    private boolean original;
    private EditBox search;
    private String query = "";
    private int scroll;

    public MenuScreen(ChestMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 176, 114 + menu.getRowCount() * 18);
        rows = menu.getRowCount();
        ghost = new Ghost(menu);
    }

    @Override
    protected void init() {
        seen = Integer.MIN_VALUE;
        refresh();
        super.init();
        leftPos = (width - imageWidth) / 2;
        topPos = (height - imageHeight) / 2;
        search = new EditBox(font, 0, 0, 84, 12, Component.translatable("islet.menus.search"));
        search.setHint(Component.translatable("islet.menus.search"));
        search.setValue(query);
        search.setResponder(text -> query = text.trim().toLowerCase());
        addRenderableWidget(search);
        placeSearch();
    }

    //the box only exists when the layout asked for it
    private void placeSearch() {
        if (search == null) return;
        search.visible = layout != null && layout.search != null;
        search.active = search.visible;
        if (search.visible) search.setPosition(leftPos + layout.search.x(), topPos + layout.search.y());
    }

    @Override
    protected void containerTick() {
        ticks++;
    }

    //contents arrive after the screen opens and change while its open, so this runs every frame and only does work when they changed
    private void refresh() {
        int now = original ? 1 : 0;
        for (int i = 0; i < rows * 9; i++) now = now * 31 + System.identityHashCode(menu.getSlot(i).getItem());
        now = now * 31 + scroll;
        if (now == seen) return;
        seen = now;

        List<Cell> cells = new ArrayList<>();
        for (int i = 0; i < rows * 9; i++) cells.add(Cell.of(i, menu.getSlot(i).getItem()));
        String title = Skyblock.plain(this.title).trim();
        boolean own = Menus.settings.ownLayouts && !original;
        boolean clean = Menus.settings.cleanOthers && !original;
        layout = Layouts.pick(cells, title, width, height, own, clean, scroll);
        if (layout != null) scroll = layout.scrollAt;
        apply();
        placeSearch();
    }

    private boolean loading() {
        if (ticks >= 3) return false;
        for (int i = 0; i < rows * 9; i++) {
            if (!menu.getSlot(i).getItem().isEmpty()) return false;
        }
        return true;
    }

    private void apply() {
        imageWidth = layout == null ? 176 : layout.width;
        imageHeight = layout == null ? 114 + rows * 18 : layout.height;
        leftPos = (width - imageWidth) / 2;
        topPos = (height - imageHeight) / 2;

        int invX = layout == null ? 8 : layout.invX;
        int invY = layout == null ? imageHeight - 82 : layout.invY;
        boolean showInventory = layout == null || layout.showInventory();
        hits.clear();
        for (Slot slot : menu.slots) {
            if (slot.index >= rows * 9) {
                int i = slot.index - rows * 9;
                slot.x = showInventory ? invX + i % 9 * 18 : OFF;
                slot.y = showInventory ? invY + (i < 27 ? i / 9 * 18 : 58) : OFF;
                continue;
            }
            Place place = layout == null ? null : layout.places.get(slot.index);
            slot.x = layout == null ? 8 + slot.index % 9 * 18 : place == null ? OFF : place.x;
            slot.y = layout == null ? 18 + slot.index / 9 * 18 : place == null ? OFF : place.y;
            if (place != null) hits.put(key(slot.x, slot.y), place.hit);
        }
    }

    private static long key(int x, int y) {
        return (long) x << 32 ^ y;
    }

    //a slot that is a button in the layout, empty ones and item slots act normally
    private boolean button(Slot slot) {
        if (slot == null || layout == null || slot.index >= rows * 9 || slot.getItem().isEmpty()) return false;
        Place place = layout.places.get(slot.index);
        return place != null && !place.real;
    }

    @Override
    protected void slotClicked(Slot slot, int slotId, int button, ContainerInput input) {
        ghost.click(button(slot), input, button, () -> super.slotClicked(slot, slotId, button, input));
    }

    @Override
    public boolean isHovering(int left, int top, int w, int h, double mx, double my) {
        Rect hit = w == 16 && h == 16 ? hits.get(key(left, top)) : null;
        return hit == null ? super.isHovering(left, top, w, h, mx, my) : hit.has(mx - leftPos, my - topPos);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float a) {
        super.extractBackground(g, mx, my, a);
        refresh();
        if (loading()) return;
        if (layout == null) {
            g.blit(RenderPipelines.GUI_TEXTURED, CHEST, leftPos, topPos, 0.0F, 0.0F, imageWidth, rows * 18 + 17, 256, 256);
            g.blit(RenderPipelines.GUI_TEXTURED, CHEST, leftPos, topPos + rows * 18 + 17, 0.0F, 126.0F, imageWidth, 96, 256, 256);
            return;
        }
        Ui.panel(g, leftPos, topPos, imageWidth, imageHeight);
        g.pose().pushMatrix();
        g.pose().translate(leftPos, topPos);
        for (Piece piece : layout.under) piece.draw(g, font, mx - leftPos, my - topPos);
        g.pose().popMatrix();
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor g, int mx, int my) {
        if (loading()) return;
        if (layout == null) {
            super.extractLabels(g, mx, my);
            return;
        }
        g.text(font, Words.line(layout.title == null ? title : Component.literal(layout.title)), layout.titleX, 6, Ui.TEXT, false);
        if (layout.showInventory()) g.text(font, playerInventoryTitle, layout.invX, layout.invLabelY, Ui.TEXT, false);
    }

    @Override
    protected void extractSlots(GuiGraphicsExtractor g, int mx, int my) {
        if (loading()) return;
        if (layout == null) {
            super.extractSlots(g, mx, my);
            return;
        }
        for (Slot slot : menu.slots) {
            if (slot.x == OFF) continue;
            Place place = slot.index < rows * 9 ? layout.places.get(slot.index) : null;
            if (place == null) {
                Ui.slot(g, slot.x, slot.y);
                extractSlot(g, slot, mx, my);
                continue;
            }
            if (place.frame == Place.Frame.SLOT) Ui.slot(g, slot.x, slot.y);
            else if (place.frame == Place.Frame.BIG) Ui.inset(g, place.hit.x(), place.hit.y(), place.hit.w(), place.hit.h());
            drawItem(g, slot, place, mx, my);
        }
        for (Piece piece : layout.over) piece.draw(g, font, mx - leftPos, my - topPos);
    }

    private void drawItem(GuiGraphicsExtractor g, Slot slot, Place place, int mx, int my) {
        ItemStack stack = slot.getItem();
        if (place.hideItem || stack.isEmpty()) {
            if (place.icon != null) g.blitSprite(RenderPipelines.GUI_TEXTURED, place.icon, slot.x, slot.y, 16, 16);
        }
        if (place.hideCount && !stack.isEmpty()) g.item(stack.copyWithCount(1), slot.x, slot.y);
        else if (!place.hideItem) extractSlot(g, slot, mx, my);
        if (place.dim) g.fill(slot.x - 1, slot.y - 1, slot.x + 17, slot.y + 17, 0xAA555555);
        if (!query.isEmpty() && !place.text.isEmpty() && !place.text.contains(query)) g.fill(place.hit.x(), place.hit.y(), place.hit.x() + place.hit.w(), place.hit.y() + place.hit.h(), 0xB0C6C6C6);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        if (layout == null || layout.scrollArea == null || !layout.scrollArea.has(x - leftPos, y - topPos)) return super.mouseScrolled(x, y, scrollX, scrollY);
        scroll = Math.clamp(scroll - (int) Math.signum(scrollY), 0, layout.scrollMax);
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (Menus.original.matches(event)) {
            original = true;
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean keyReleased(KeyEvent event) {
        if (Menus.original.matches(event)) {
            original = false;
            return true;
        }
        return super.keyReleased(event);
    }
}
