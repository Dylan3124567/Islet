package dylan.islet.menus;

import com.mojang.blaze3d.platform.InputConstants;
import dylan.islet.Skyblock;
import dylan.islet.inventory.Carry;
import dylan.islet.quests.QuestScreen;
import dylan.islet.quests.Quests;
import dylan.islet.ui.Ui;
import dylan.islet.words.Words;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractSignEditScreen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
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
    private static MenuScreen waiting;
    private long deadline;
    private boolean submit;
    private Button quests;
    private Button skiff;
    private Button claim;
    private Claim pendingClaim;
    private int retryAt;
    private String query = "";
    private int scroll;
    private double purse = -1;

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
        String previous = search == null ? "" : search.getValue();
        search = new EditBox(font, 0, 0, 84, 14, Component.translatable("islet.menus.search"));
        search.setHint(Component.translatable("islet.menus.search"));
        search.setValue(previous);
        search.setResponder(text -> {
            if (auction() && font.width(text) > 90) search.setValue(font.plainSubstrByWidth(text, 90));
            else query = text.trim().toLowerCase(Locale.ROOT);
        });
        addRenderableWidget(search);
        quests = addRenderableWidget(Button.builder(Component.translatable("islet.inventory.button.quests"), button -> {
            if (minecraft.player != null && minecraft.player.containerMenu == menu && Carry.empty(minecraft))
                minecraft.gui.setScreen(new QuestScreen(this));
        }).tooltip(Tooltip.create(Component.literal("/islet quests"))).build());
        skiff = addRenderableWidget(new SkiffScreen.Launch(button -> {
            if (minecraft.gui.screen() == this && minecraft.player != null && minecraft.player.containerMenu == menu)
                minecraft.gui.setScreen(new SkiffScreen(this));
        }));
        claim = addRenderableWidget(Button.builder(Component.empty(), button -> claimReward()).build());
        placeControls();
    }

    private void placeControls() {
        if (search == null) return;
        search.visible = layout != null && layout.search != null;
        search.active = search.visible;
        if (search.visible) {
            search.setSize(layout.search.w(), layout.search.h());
            search.setPosition(leftPos + layout.search.x(), topPos + layout.search.y());
        } else if (search.isFocused()) setFocused(null);
        quests.visible = quests.active = layout != null && layout.quests != null && Quests.settings.enabled;
        if (quests.visible) {
            quests.setSize(layout.quests.w(), layout.quests.h());
            quests.setPosition(leftPos + layout.quests.x(), topPos + layout.quests.y());
        } else if (quests.isFocused()) setFocused(null);
        skiff.visible = skiff.active = layout != null && layout.quests != null;
        if (skiff.visible) skiff.setPosition(leftPos + imageWidth - 30, topPos + 5);
        else if (skiff.isFocused()) setFocused(null);
        claim.visible = layout != null && layout.claimBox != null;
        if (claim.visible) {
            Rect box = layout.claimBox;
            Claim action = layout.claim;
            claim.setSize(box.w(), box.h());
            claim.setPosition(leftPos + box.x(), topPos + box.y());
            claim.setMessage(Component.translatable(action.key()));
            claim.active = action.target() != null && !action.equals(pendingClaim);
            String target = action.target() == null ? "" : Look.server(action.target().name());
            claim.setTooltip(target.isEmpty() ? null : Tooltip.create(action.through()
                ? Component.translatable("islet.menus.claim.through", target) : Component.literal(target)));
        } else if (claim.isFocused()) setFocused(null);
    }

    private void claimReward() {
        if (layout == null || layout.claim == null || !claim.active || minecraft.gui.screen() != this
                || minecraft.player == null || minecraft.player.containerMenu != menu || !Carry.empty(minecraft)) return;
        Claim action = layout.claim;
        refresh();
        if (layout == null || !action.equals(layout.claim) || action.target() == null) return;
        int id = action.target().slot();
        pendingClaim = action;
        retryAt = ticks + 30;
        claim.active = false;
        slotClicked(menu.getSlot(id), id, action.mouse(), ContainerInput.PICKUP);
    }

    @Override
    protected void containerTick() {
        ticks++;
        if (pendingClaim != null && ticks >= retryAt) {
            pendingClaim = null;
            placeControls();
        }
        if (ticks % 10 == 0) {
            double now = Money.purse();
            if (purse != now) seen = Integer.MIN_VALUE;
            purse = now;
        }
    }

    //contents arrive after the screen opens and change while its open, so this runs every frame and only does work when they changed
    private void refresh() {
        if (layout != null && (waiting == this || minecraft.gui.screen() != this && auction())) return;
        int now = Words.version() * 4 + (Words.on() ? 2 : 0) + (original ? 1 : 0);
        for (int i = 0; i < rows * 9; i++) {
            ItemStack stack = menu.getSlot(i).getItem();
            now = now * 31 + System.identityHashCode(stack);
            now = now * 31 + System.identityHashCode(stack.get(DataComponents.CUSTOM_NAME));
            now = now * 31 + System.identityHashCode(stack.get(DataComponents.LORE));
        }
        now = now * 31 + scroll;
        if (now == seen) return;
        seen = now;

        List<Cell> cells = new ArrayList<>();
        for (int i = 0; i < rows * 9; i++) cells.add(Cell.of(i, menu.getSlot(i).getItem()));
        String title = Skyblock.plain(this.title).trim();
        boolean own = Menus.settings.ownLayouts && !original;
        boolean clean = Menus.settings.cleanOthers && !original;
        Pedestal previous = layout == null ? null : layout.pedestal;
        layout = Layouts.pick(cells, title, width, height, own, clean, scroll);
        if (previous != null && layout != null && layout.pedestal != null) layout.pedestal.started = previous.started;
        if (layout != null) scroll = layout.scrollAt;
        apply();
        placeControls();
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
        if (slot.index == layout.searchSlot || layout.claim != null && layout.claim.target() != null && slot.index == layout.claim.target().slot()) return true;
        Place place = layout.places.get(slot.index);
        return place != null && !place.real;
    }

    public boolean customHighlight(Slot slot) {
        if (slot == null || layout == null) return false;
        Place place = layout.places.get(slot.index);
        return place != null && (place.frame != Place.Frame.SLOT || place.hit.w() != 18 || place.hit.h() != 18);
    }

    @Override
    protected void slotClicked(Slot slot, int slotId, int button, ContainerInput input) {
        //Slight mouse movement over a single slot sends a drag sequence that SkyBlock rejects.
        //Use its one real target even when the gesture ends just outside it.
        if (input == ContainerInput.QUICK_CRAFT && quickCraftSlots.size() == 1 && AbstractContainerMenu.getQuickcraftType(button) < 2) {
            if (slot != null) slotClicked(slot, slotId, AbstractContainerMenu.getQuickcraftType(button), ContainerInput.PICKUP);
            return;
        }
        if (layout != null && layout.pedestal != null && input == ContainerInput.PICKUP && menu.getCarried().isEmpty())
            layout.pedestal.click(slotId);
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
        int right = layout.search != null ? layout.search.x() : layout.claimBox != null ? layout.claimBox.x() : imageWidth;
        Look.text(g, font, layout.title == null ? Look.title(title) : Look.server(layout.title), layout.titleX, 6, right - layout.titleX - 6);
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
        if (customHighlight(hoveredSlot)) {
            Rect hit = layout.places.get(hoveredSlot.index).hit;
            g.outline(hit.x(), hit.y(), hit.w(), hit.h(), 0xFFFFFFFF);
        }
    }

    private void drawItem(GuiGraphicsExtractor g, Slot slot, Place place, int mx, int my) {
        ItemStack stack = slot.getItem();
        if (place.hideItem || stack.isEmpty()) {
            if (place.icon != null) g.blitSprite(RenderPipelines.GUI_TEXTURED, place.icon, slot.x, slot.y, 16, 16);
        }
        if (place.hideCount && !stack.isEmpty()) g.item(stack.copyWithCount(1), slot.x, slot.y);
        else if (!place.hideItem) extractSlot(g, slot, mx, my);
        if (place.dim) g.fill(slot.x - 1, slot.y - 1, slot.x + 17, slot.y + 17, 0xAA555555);
        if (search.visible && !auction() && !query.isEmpty() && !place.text.isEmpty()) {
            Rect hit = place.hit;
            if (place.text.contains(query)) g.outline(hit.x(), hit.y(), hit.w(), hit.h(), 0xFF246A46);
            else g.fill(hit.x(), hit.y(), hit.x() + hit.w(), hit.y() + hit.h(), 0x90C6C6C6);
        }
    }

    private boolean auction() {
        return layout != null && layout.searchSlot >= 0;
    }

    private void focusSearch() {
        setFocused(search);
        if (!auction() || waiting == this || minecraft.player == null || minecraft.player.containerMenu != menu
                || !Carry.empty(minecraft)) return;
        int id = layout.searchSlot;
        Slot slot = menu.getSlot(id);
        Cell cell = Cell.of(id, slot.getItem());
        if (!cell.item().endsWith("_sign") || !cell.name().equalsIgnoreCase("Search")) return;
        waiting = this;
        submit = false;
        deadline = System.nanoTime() + 5_000_000_000L;
        slotClicked(slot, id, 0, ContainerInput.PICKUP);
    }

    static void expireSearch() {
        if (waiting == null) return;
        var active = waiting.minecraft.gui.screen();
        if (System.nanoTime() >= waiting.deadline || !Skyblock.on() || active != null && active != waiting
                && !(active instanceof SearchWait) && !(active instanceof AbstractSignEditScreen)) waiting = null;
    }

    public static MenuScreen takeSearch(String[] lines) {
        expireSearch();
        MenuScreen pending = waiting;
        waiting = null;
        if (pending == null || lines.length != 4) return null;
        //The server may open a blank sign first, or use "Enter your query" instead of "Search".
        String hint = String.join(" ", lines[1], lines[2], lines[3]).replaceAll("§.|\\^", "").strip().toLowerCase(Locale.ROOT);
        return hint.contains("search") || hint.contains("query") || hint.contains("keyword") || hint.contains("item name")
            || hint.isEmpty() && lines[0].isBlank() ? pending : null;
    }

    public EditBox searchBox() { return search; }
    public boolean submitted() { return submit; }

    public void waitForSign() {
        if (waiting == this && minecraft.gui.screen() == null) minecraft.gui.setScreen(new SearchWait(false));
    }

    public void waitForResults() {
        deadline = System.nanoTime() + 1_500_000_000L;
        minecraft.gui.setScreen(new SearchWait(true)); //vanilla sign.removed sends exactly one update
    }

    //Keep the same text field and view across the server's close -> sign -> results gaps.
    //Only the text field accepts input here. The old container is no longer live.
    public final class SearchWait extends Screen {
        private final boolean sent;

        private SearchWait(boolean sent) {
            super(MenuScreen.this.getTitle());
            this.sent = sent;
        }

        public MenuScreen browser() { return MenuScreen.this; }
        @Override public boolean isPauseScreen() { return false; }
        @Override protected void init() {
            if (!sent) setInitialFocus(addWidget(search));
        }

        @Override public void tick() {
            if (!Skyblock.on() || System.nanoTime() >= deadline || !sent && waiting != browser()) onClose();
        }

        @Override public void onClose() {
            if (waiting == browser()) waiting = null;
            super.onClose();
        }

        @Override public boolean keyPressed(KeyEvent event) {
            if (!sent && (event.key() == InputConstants.KEY_RETURN || event.key() == InputConstants.KEY_NUMPADENTER)) {
                submit = true;
                return true;
            }
            return super.keyPressed(event);
        }

        @Override public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float a) {
            browser().extractBackground(g, -1, -1, a);
        }

        @Override public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float a) {
            browser().extractRenderState(g, -1, -1, a);
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
        if (auction() && search.isMouseOver(event.x(), event.y())) {
            if (event.button() == InputConstants.MOUSE_BUTTON_RIGHT) search.setValue("");
            if (event.button() == InputConstants.MOUSE_BUTTON_LEFT || event.button() == InputConstants.MOUSE_BUTTON_RIGHT) focusSearch();
            return true;
        }
        if (waiting == this) return true;
        if (search.visible && search.isMouseOver(event.x(), event.y()) && event.button() == InputConstants.MOUSE_BUTTON_RIGHT) {
            search.setValue("");
            setFocused(search);
            return true;
        }
        if (search.isFocused() && !search.isMouseOver(event.x(), event.y())) setFocused(null);
        return super.mouseClicked(event, doubled);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        if (layout == null || layout.scrollArea == null || !layout.scrollArea.has(x - leftPos, y - topPos)) return super.mouseScrolled(x, y, scrollX, scrollY);
        scroll = Math.clamp(scroll - (int) Math.signum(scrollY), 0, layout.scrollMax);
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (search.visible && event.hasControlDown() && event.key() == InputConstants.KEY_F) {
            focusSearch();
            search.moveCursorToEnd(false);
            search.setHighlightPos(0);
            return true;
        }
        if (search.isFocused() && event.key() != InputConstants.KEY_TAB) {
            if (auction() && (event.key() == InputConstants.KEY_RETURN || event.key() == InputConstants.KEY_NUMPADENTER)) {
                focusSearch();
                submit = waiting == this;
                return true;
            }
            if (event.key() == InputConstants.KEY_ESCAPE && waiting == this) waiting = null;
            if (event.key() == InputConstants.KEY_ESCAPE || event.key() == InputConstants.KEY_RETURN) setFocused(null);
            else search.keyPressed(event);
            return true;
        }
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
