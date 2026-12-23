package dylan.islet.inventory;

import com.mojang.blaze3d.platform.InputConstants;
import dylan.islet.SkyItem;
import dylan.islet.Skyblock;
import dylan.islet.menus.Ghost;
import dylan.islet.ui.Ui;
import dylan.islet.words.Words;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

//the Storage menu, ender chest pages and backpacks as one scrolling list, like one big chest. the open page is the real menu, the others are what we saw last time and a press anywhere on one opens it
public class StorageScreen extends AbstractContainerScreen<ChestMenu> {
    private static final int WIDTH = 186;
    private static final int GRID_X = 9; //where the first item of a row goes
    private static final int CELL = 18;
    private static final int HEAD = 12;
    private static final int GAP = 4;
    private static final int OFF = -10000;
    private static final int SCROLL_X = 174;
    private static final int SCROLL_WIDTH = 6;
    private static final int VIEW_X = 7;
    private static final int VIEW_WIDTH = 168;
    private static final int PLAYER_X = 12;
    private static final int VIEW_TOP = 19;
    private static final int ROW = 108; //the buttons, this far above the bottom
    private static final java.util.regex.Pattern SLOT_NAME = java.util.regex.Pattern.compile("\\s*\\(Slot #\\d+\\)");
    private static final long DWELL = 250; //ms the mouse rests before pointing opens a page
    private static final long POINT_GAP = 600; //ms between commands sent by pointing
    private static final int DIM = 0xB0101010; //items that dont match the search
    private static final int FOUND = 0xFFFFD34D;
    private static final int COUNT = 0xFFB8860B;
    private static final int OPEN = 0xFF2E7D32;
    private static final int TINT = 0x2234A853;
    private static final int HOVER = 0x33FFFFFF;

    private record Block(Page page, int y, int height, int rows, boolean live, List<ItemStack> items) {
    }

    //The slot the player clicked, its expected contents, and any stack selected for deposit.
    private record Press(String page, int index, int button, boolean all, ItemStack item, Pickup pick, long time) {
        boolean withdrawing() { return !all && index >= 0 && pick.carried().isEmpty(); }
        int taken() { return button == 0 ? item.getCount() : (item.getCount() + 1) / 2; }
    }

    private static final long WAIT = 3000; //ms, a page that takes longer isnt coming
    private Press press;
    private Pickup incoming;
    private QuickMoves moves;
    private String pointedPage;

    private final Saved owner = Saved.current();
    private final boolean storage;
    private final Page open;
    private final int enderTotal;
    private final Controls controls = new Controls();
    private final Map<ItemStack, Boolean> matches = new IdentityHashMap<>();
    private int searchLanguage;
    private EditBox search;
    private List<Block> blocks = List.of();
    private int viewTop;
    private int viewBottom;
    private int content;
    private int locked; //pages we cant open yet, one line for all of them
    private int goal = -1; //where the list is scrolling to, -1 when it isnt
    private int scroll;
    private boolean dragging;
    private int pageButton;
    private boolean loaded;
    private String query = "";
    private ItemStack hovered = ItemStack.EMPTY;
    private double mouseX;
    private double mouseY;
    private double[] scrolledAt; //where the mouse was when the wheel moved, resting there doesnt count as pointing
    private String dwellKey;
    private long dwellSince;
    private String pending;
    private long pendingSince;

    public StorageScreen(ChestMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, WIDTH, Math.clamp(Minecraft.getInstance().getWindow().getGuiScaledHeight() - 10, 190, 300));
        String text = Skyblock.plain(title).trim();
        storage = Pages.STORAGE.matcher(text).matches();
        open = Pages.fromTitle(text, menu.getRowCount() * 9 - 9);
        Screen prior = Minecraft.getInstance().gui.screen();
        StorageScreen previous = shown(prior);
        if (open != null && previous != null && previous.owner == owner && open.key().equals(previous.pending)
            && System.currentTimeMillis() - previous.pendingSince < WAIT) {
            pointedPage = open.key();
            moves = previous.moves;
            previous.moves = null;
            press = previous.press;
            previous.press = null;
            query = previous.query;
            scrolledAt = new double[] {previous.mouseX, previous.mouseY};
        } else if (Commands.awaitingStorage() && (prior instanceof InventoryScreen || prior instanceof StorageScreen)) {
            incoming = Pickup.current((AbstractContainerScreen<?>) prior);
            if (prior instanceof InventoryScreen inv && (storage && Commands.sent.equals("/storage")
                || open != null && (open.command().equals(Commands.sent) || open.isEnder() && Commands.sent.equals("/ec")))) {
                QuickMoves request = Commands.opening(inv);
                if (request != null && !request.empty() && request.valid()) moves = request;
            }
            Commands.clearStorage();
        }
        enderTotal = Pages.enderTotal(text);
        titleLabelX = 8;
        titleLabelY = 6;
        inventoryLabelX = PLAYER_X;
    }

    public ItemStack hoveredStack() {
        return hoveredSlot != null ? hoveredSlot.getItem() : hovered;
    }

    //Only the renderer sees this preview. A real pickup still requires matching fresh server contents.
    public ItemStack cursorPreview(ItemStack actual) {
        return actual.isEmpty() && press != null && press.withdrawing() ? press.item().copyWithCount(press.taken()) : actual;
    }

    public static StorageScreen shown(Screen screen) {
        return screen instanceof Waiting wait ? wait.previous : screen instanceof StorageScreen page ? page : null;
    }

    @Override
    protected void init() {
        super.init();
        if (incoming != null) {
            incoming.preview(this);
            incoming = null;
        }
        if (press != null && open != null && press.page().equals(open.key())) press.pick().preview(this);
        search = new EditBox(font, leftPos + 118, topPos + 4, 60, 12, Component.translatable("islet.inventory.search"));
        search.setHint(Component.translatable("islet.inventory.search"));
        search.setValue(query);
        search.setResponder(text -> {
            query = text.trim().toLowerCase(java.util.Locale.ROOT);
            matches.clear();
        });
        addRenderableWidget(search);
        scroll = Saved.current().scroll; //the screen before us saved it as it closed
        layout();
        Block live = blocks.stream().filter(Block::live).findFirst().orElse(null);
        if (live != null && scrolledAt == null) goal = visible(live);
        clamp();
    }

    //the scroll that shows the whole block, -1 when it already is
    private int visible(Block block) {
        int height = viewBottom - viewTop;
        if (block.y() < scroll || block.height() > height) return block.y();
        return block.y() + block.height() > scroll + height ? block.y() + block.height() - height : -1;
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        if (!current()) return;
        buttons();
        if (moves != null && !moves.valid()) {
            moves = null;
            Hint.show(Component.translatable("islet.inventory.changed"));
        }
        dwell();
        if (pending != null && System.currentTimeMillis() - pendingSince > WAIT) pending = null;
        if (press != null && System.currentTimeMillis() - press.time() > WAIT) cancelPress();
        //Even an empty page has a toolbar. A timeout alone must never erase the last snapshot.
        if (!loaded && !menu.getContainer().isEmpty()) loaded = true;
        Saved saved = Saved.current();
        if (storage) readIndex();
        else if (open != null && loaded && Inventories.storage.rememberPages) {
            snapshot(saved);
            List<Page> merged = Pages.merge(saved.layout, open, enderTotal);
            if (!merged.equals(saved.layout)) {
                saved.layout = merged;
                saved.touch();
            }
        }
        if (storage && loaded && moves != null && pending == null) {
            layout();
            Block target = destination();
            if (target != null) openPage(target, 0);
        }
        int language = Words.on() ? Words.version() : -1;
        if (searchLanguage != language || minecraft.player.tickCount % 100 == 0) {
            matches.clear();
            searchLanguage = language;
        }
    }

    private void readIndex() {
        List<Page> pages = Pages.fromStorage(items(0, menu.getRowCount() * 9));
        if (pages.isEmpty()) return;
        if (!pages.equals(owner.layout)) {
            owner.layout = pages;
            owner.touch();
            layout();
            clamp();
        }
    }

    //the server buttons, drawn by us
    private void buttons() {
        List<Slot> found = new ArrayList<>();
        for (int i = 0; i < menu.getRowCount() * 9; i++) {
            Slot slot = menu.slots.get(i);
            if ((storage ? i >= 45 : i < 9) && shows(slot)) found.add(slot);
        }
        controls.rebuild(font, found, VIEW_X, VIEW_WIDTH, true);
    }

    private boolean current() {
        return Skyblock.on() && minecraft.player != null && minecraft.player.containerMenu == menu && owner == Saved.current();
    }

    private List<ItemStack> items(int from, int to) {
        List<ItemStack> list = new ArrayList<>();
        for (int i = from; i < to; i++) list.add(menu.slots.get(i).getItem());
        return list;
    }

    //Do not mistake a single toolbar update for an empty page.
    public void contents() {
        if (!current() || menu.getContainer().isEmpty()) return;
        loaded = true;
        if (storage) readIndex();
        if (open != null && moves != null && pending == null) {
            moves.apply(this, null);
            moves = null;
        }
        if (press != null && open != null && press.page().equals(open.key())) take();
    }

    private void take() {
        Press last = press;
        if (last.index() < 0) { //Changing pages by header or by pointing only keeps the selection.
            press = null;
            return;
        }
        cancelPress();
        if (System.currentTimeMillis() - last.time() > WAIT || last.index() >= open.slots()) return;
        Slot slot = menu.slots.get(9 + last.index());
        if (!ItemStack.matches(slot.getItem(), last.item()) || !last.pick().carried().isEmpty() && !slot.mayPlace(last.pick().carried())
            || !last.pick().send(this)) return;
        slotClicked(slot, slot.index, last.button(), ContainerInput.PICKUP);
    }

    private void cancelPress() {
        if (press != null && open != null && press.page().equals(open.key())) Pickup.clear(this);
        press = null;
    }

    //Hypixel often closes the old page immediately before opening the next one.
    //Keep only the view during that gap. Escape, another screen or timeout discards the request.
    public void waitForPage() {
        if (minecraft.gui.screen() == null && pending != null && owner == Saved.current()
            && Skyblock.on() && System.currentTimeMillis() - pendingSince < WAIT)
            minecraft.gui.setScreen(new Waiting(this));
    }

    public static final class Waiting extends Screen {
        private final StorageScreen previous;

        Waiting(StorageScreen previous) {
            super(previous.getTitle());
            this.previous = previous;
            if (previous.press != null) previous.press.pick().preview(previous);
        }

        @Override public boolean isPauseScreen() { return false; }

        @Override public void removed() { Pickup.clear(previous); }

        @Override public void tick() {
            if (!Skyblock.on() || previous.owner != Saved.current() || System.currentTimeMillis() - previous.pendingSince >= WAIT)
                onClose();
        }

        @Override public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
            if (QuickMoves.shift(event) && previous.deposit(event)) return true;
            Block target = previous.savedBlockAt(event.x(), event.y());
            if (target != null && target.page().key().equals(previous.pending)) previous.queue(target, event);
            return true;
        }

        @Override public void extractBackground(GuiGraphicsExtractor g, int x, int y, float a) {
            if (previous.owner == Saved.current()) previous.extractBackground(g, x, y, a);
        }

        @Override public void extractRenderState(GuiGraphicsExtractor g, int x, int y, float a) {
            if (previous.owner == Saved.current()) previous.extractRenderState(g, x, y, a);
        }
    }

    //live contents always win, so this only ever copies from the menu into the saved page
    private void snapshot(Saved saved) {
        List<ItemStack> now = items(9, menu.getRowCount() * 9);
        List<ItemStack> before = saved.pages.get(open.key());
        boolean same = before != null && before.size() == now.size();
        for (int i = 0; same && i < now.size(); i++) same = ItemStack.matches(before.get(i), now.get(i));
        if (same) return;
        saved.pages.put(open.key(), new ArrayList<>(now.stream().map(ItemStack::copy).toList()));
        saved.touch();
    }

    @Override
    public void removed() {
        super.removed();
        if (!Skyblock.on() || owner != Saved.current()) return;
        Saved saved = Saved.current();
        if (open != null && loaded && Inventories.storage.rememberPages) snapshot(saved);
        saved.scroll = scroll;
        saved.touch();
        saved.save();
    }

    //builds the list of blocks. the open page shows what we remember of it until its items arrive
    private void layout() {
        Saved saved = Saved.current();
        List<Page> pages = storage ? saved.layout : Pages.merge(saved.layout, open, enderTotal);
        int y = 0;
        List<Block> list = new ArrayList<>();
        locked = 0;
        for (Page page : pages) {
            if (page.state().equals(Page.LOCKED)) {
                locked++;
                continue;
            }
            boolean live = open != null && page.key().equals(open.key());
            List<ItemStack> items = live && loaded || !Inventories.storage.rememberPages ? List.of() : saved.pages.getOrDefault(page.key(), List.of());
            int rows = rows(page, live, items);
            boolean plain = page.state().equals(Page.OPEN);
            int height = plain ? HEAD + rows * CELL + GAP : HEAD + 2; //locked pages and empty slots are just a line
            list.add(new Block(page, y, height, rows, live, items));
            y += height;
        }
        blocks = list;
        content = y + (locked > 0 ? HEAD + 2 : 0);
        viewTop = VIEW_TOP;
        viewBottom = imageHeight - ROW - 2;
    }

    private int rows(Page page, boolean live, List<ItemStack> items) {
        if (live) return menu.getRowCount() - 1;
        if (!items.isEmpty()) return (items.size() + 8) / 9;
        if (page.slots() > 0) return (page.slots() + 8) / 9;
        return page.isEnder() ? 5 : 2;
    }

    private boolean shows(Slot slot) {
        return slot.hasItem() && !Filler.is(slot.getItem());
    }

    private void place() {
        int rowsInMenu = menu.getRowCount() * 9;
        for (int i = 0; i < rowsInMenu; i++) {
            Slot slot = menu.slots.get(i);
            slot.x = OFF;
            slot.y = OFF;
        }
        for (Block block : blocks) {
            if (!block.live() || !loaded) continue;
            for (int i = 0; i < block.rows() * 9; i++) {
                Slot slot = menu.slots.get(9 + i);
                int y = viewTop - scroll + block.y() + HEAD + 1 + i / 9 * CELL;
                boolean visible = y >= viewTop - CELL + 2 && y < viewBottom;
                slot.x = visible ? GRID_X + i % 9 * CELL : OFF;
                slot.y = visible ? y : OFF;
            }
        }
        for (int i = 0; i < 36; i++) {
            Slot slot = menu.slots.get(rowsInMenu + i);
            slot.x = PLAYER_X + i % 9 * CELL;
            slot.y = i < 27 ? imageHeight - 82 + i / 9 * CELL : imageHeight - 24;
        }
    }

    //a few pixels a frame toward the goal, smooth and never past it
    private void glide() {
        if (goal < 0) return;
        int far = Math.clamp(goal, 0, Math.max(0, content - (viewBottom - viewTop))) - scroll;
        scroll += Math.abs(far) <= 3 ? far : far / 4 + (far > 0 ? 1 : -1);
        if (far == 0 || Math.abs(far) <= 3) goal = -1;
    }

    private void clamp() {
        scroll = Math.clamp(scroll, 0, Math.max(0, content - (viewBottom - viewTop)));
        place();
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        this.mouseX = mouseX;
        this.mouseY = mouseY;
        layout();
        glide();
        clamp();
        super.extractBackground(g, mouseX, mouseY, a);
        Ui.panel(g, leftPos, topPos, imageWidth, imageHeight);
        for (Slot slot : menu.slots) {
            if (slot.x > OFF && !inList(slot.y)) Ui.slot(g, leftPos + slot.x, topPos + slot.y);
        }
        Ui.inset(g, leftPos + VIEW_X - 1, topPos + viewTop - 1, VIEW_WIDTH + 2, viewBottom - viewTop + 2);
        g.enableScissor(leftPos + VIEW_X, topPos + viewTop, leftPos + VIEW_X + VIEW_WIDTH, topPos + viewBottom);
        hovered = ItemStack.EMPTY;
        Block under = savedBlockAt(mouseX, mouseY);
        for (Block block : blocks) {
            int y = topPos + viewTop - scroll + block.y();
            if (y + block.height() >= topPos + viewTop && y < topPos + viewBottom) drawBlock(g, block, y, mouseX, mouseY, block == under);
        }
        if (locked > 0) {
            int y = topPos + viewTop - scroll + content - HEAD - 2;
            Component more = Component.translatable(locked == 1 ? "islet.inventory.storage.lockedOne" : "islet.inventory.storage.lockedMore", locked);
            g.text(font, Say.fit(font, more.getString(), 160), leftPos + GRID_X, y + 2, Ui.FAINT, false);
        }
        g.disableScissor();
        scrollbar(g);
        controls.draw(g, font, leftPos, topPos, imageHeight - ROW, mouseX, mouseY);
    }

    private void drawBlock(GuiGraphicsExtractor g, Block block, int y, int mouseX, int mouseY, boolean pointed) {
        Page page = block.page();
        boolean plain = page.state().equals(Page.OPEN);
        boolean shown = !block.live() || !loaded; //saved items are ours to draw
        int left = leftPos + GRID_X;
        if (block == destination()) {
            g.fill(left - 2, y, left + 164, y + block.height() - GAP + 1, TINT);
            g.outline(left - 3, y - 1, 166, block.height() - GAP + 3, OPEN);
        } else if (pointed) {
            g.fill(left - 2, y, left + 164, y + block.height() - GAP + 1, HOVER);
        }
        int room = 162 - tag(g, block, left + 162, y, plain, pointed) - 6;
        String name = Say.fit(font, Say.name(page.name()), room);
        g.text(font, name, left, y + 2, block.live() ? OPEN : Ui.TEXT, false);
        if (!plain) return;

        int found = 0;
        for (int i = 0; i < block.rows() * 9; i++) {
            int x = left + i % 9 * CELL;
            int cellY = y + HEAD + 1 + i / 9 * CELL;
            Ui.slot(g, x, cellY);
            ItemStack stack = shown && i < block.items().size() ? block.items().get(i) : liveStack(block, i);
            if (shown && press != null && press.index() == i && press.page().equals(page.key())) {
                g.outline(x - 1, cellY - 1, CELL, CELL, FOUND);
                if (press.withdrawing()) stack = stack.copyWithCount(stack.getCount() - press.taken());
            } else if (shown && mouseX >= x && mouseX < x + 16 && mouseY >= cellY && mouseY < cellY + 16) {
                g.fill(x, cellY, x + 16, cellY + 16, HOVER);
            }
            if (stack.isEmpty()) continue;
            if (shown) {
                g.item(stack, x, cellY);
                g.itemDecorations(font, stack, x, cellY);
            }
            if (!query.isEmpty()) found += mark(g, stack, x, cellY, shown);
            boolean over = shown && mouseX >= x && mouseX < x + 16 && mouseY >= cellY && mouseY < cellY + 16;
            if (over && mouseY >= topPos + viewTop && mouseY < topPos + viewBottom) hovered = stack;
        }
        if (found > 0) g.text(font, Integer.toString(found), left + font.width(name) + 6, y + 2, COUNT, false);
    }

    private ItemStack liveStack(Block block, int i) {
        return block.live() && loaded ? menu.slots.get(9 + i).getItem() : ItemStack.EMPTY;
    }

    //a match gets a gold frame, the rest is dimmed. returns 1 for a match
    private int mark(GuiGraphicsExtractor g, ItemStack stack, int x, int y, boolean ours) {
        if (!matches(stack)) {
            if (ours) g.fill(x, y, x + 16, y + 16, DIM);
            return 0;
        }
        g.outline(x - 1, y - 1, 18, 18, FOUND);
        return 1;
    }

    //on the right of the header, what the page is and what a press does
    private int tag(GuiGraphicsExtractor g, Block block, int right, int y, boolean plain, boolean pointed) {
        boolean waiting = block.page().key().equals(pending) || block.live() && !loaded;
        Component text = waiting ? Component.translatable("islet.inventory.storage.opening")
            : block.live() ? Component.translatable("islet.inventory.storage.open")
            : !plain ? Component.translatable(block.page().state().equals(Page.LOCKED) ? "islet.inventory.storage.locked" : "islet.inventory.storage.emptyBackpack")
            : pointed ? Component.translatable("islet.inventory.storage.press")
            : Component.translatable(block.items().isEmpty() ? "islet.inventory.storage.unseen" : "islet.inventory.storage.saved");
        int width = font.width(text);
        if (block.live()) {
            g.fill(right - width - 6, y, right + 1, y + 11, OPEN);
            g.text(font, text, right - width - 2, y + 2, 0xFFFFFFFF, false);
            return width + 6;
        }
        g.text(font, text, right - width, y + 2, pointed || waiting ? Ui.TEXT : Ui.FAINT, false);
        return width;
    }

    private void scrollbar(GuiGraphicsExtractor g) {
        int height = viewBottom - viewTop;
        Ui.inset(g, leftPos + SCROLL_X, topPos + viewTop - 1, SCROLL_WIDTH, height + 2);
        if (content <= height) return;
        int thumb = Math.max(12, height * height / content);
        int y = viewTop + (height - thumb) * scroll / (content - height);
        Ui.card(g, leftPos + SCROLL_X, topPos + y, SCROLL_WIDTH, thumb, dragging, true);
    }

    @Override
    protected void extractSlots(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        for (Slot slot : menu.slots) {
            if (slot.x <= OFF) continue;
            if (Filler.is(slot.getItem())) continue;
            boolean listed = inList(slot.y);
            if (listed) g.enableScissor(0, viewTop, imageWidth, viewBottom);
            extractSlot(g, slot, mouseX, mouseY);
            if (listed && !query.isEmpty() && slot.hasItem() && !matches(slot.getItem())) g.fill(slot.x, slot.y, slot.x + 16, slot.y + 16, DIM);
            if (listed) g.disableScissor();
        }
        if (moves != null) moves.draw(g, this, false);
    }

    //the players slots sit below the list
    private boolean inList(int y) {
        return y < viewBottom;
    }

    //the part of a row thats scrolled away cant be clicked, the toolbar is right behind it
    @Override
    public boolean isHovering(int left, int top, int w, int h, double mx, double my) {
        if (inList(top) && (my < topPos + viewTop || my >= topPos + viewBottom)) return false;
        return super.isHovering(left, top, w, h, mx, my);
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        g.text(font, Say.fit(font, Say.name(SLOT_NAME.matcher(title.getString()).replaceAll("")), 106), titleLabelX, titleLabelY, Ui.TEXT, false);
        g.text(font, playerInventoryTitle, inventoryLabelX, imageHeight - 94, Ui.TEXT, false);
        Block target = destination();
        if (target == null) return;
        Component where = Component.translatable("islet.inventory.storage.shift", Say.name(target.page().name()));
        g.pose().pushMatrix();
        g.pose().translate(PLAYER_X + 162, imageHeight - 93);
        g.pose().scale(0.75f, 0.75f);
        //keeps it from running into the Inventory label
        int room = (int) ((162 - font.width(playerInventoryTitle) - 6) / 0.75f);
        String line = font.plainSubstrByWidth(where.getString(), room);
        g.text(font, line, -font.width(line), 0, OPEN, false);
        g.pose().popMatrix();
    }

    @Override
    protected void extractTooltip(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        if (press != null) return;
        super.extractTooltip(g, mouseX, mouseY);
        if (hoveredSlot != null || !menu.getCarried().isEmpty() || Pickup.current(this) != null) return;
        if (!hovered.isEmpty()) {
            g.setTooltipForNextFrame(font, hovered, mouseX, mouseY);
            return;
        }
        Block block = savedBlockAt(mouseX, mouseY);
        if (block == null) return;
        var gray = ChatFormatting.GRAY;
        Component line = Component.translatable(block.items().isEmpty() ? "islet.inventory.storage.unseenTip" : "islet.inventory.storage.savedTip").withStyle(gray);
        List<Component> lines = new ArrayList<>(List.of(Component.literal(Say.name(block.page().name())), line, Component.translatable("islet.inventory.storage.press").withStyle(ChatFormatting.DARK_GRAY)));
        if (Inventories.storage.openByPointing) lines.add(Component.translatable("islet.inventory.storage.pointTip").withStyle(ChatFormatting.DARK_GRAY));
        g.setComponentTooltipForNextFrame(font, lines, mouseX, mouseY);
    }

    //Include the new page until its first contents arrive. Its visible cells still belong to the snapshot.
    private Block savedBlockAt(double mouseX, double mouseY) {
        Block block = blockAt(mouseX, mouseY);
        return block != null && block.live() && loaded ? null : block;
    }

    private Block blockAt(double mouseX, double mouseY) {
        if (mouseX < leftPos + VIEW_X || mouseX >= leftPos + VIEW_X + VIEW_WIDTH - 2 || mouseY < topPos + viewTop || mouseY >= topPos + viewBottom) return null;
        for (Block block : blocks) {
            int y = topPos + viewTop - scroll + block.y();
            if (mouseY < y || mouseY >= y + block.height()) continue;
            boolean plain = block.page().state().equals(Page.OPEN);
            return plain ? block : null;
        }
        return null;
    }

    private boolean matches(ItemStack stack) {
        return matches.computeIfAbsent(stack, key -> {
            if (contains(key.getHoverName(), query)) return true;
            for (Component line : SkyItem.lore(key)) if (contains(line, query)) return true;
            return false;
        });
    }

    static boolean contains(Component line, String query) {
        return Skyblock.plain(line).toLowerCase(java.util.Locale.ROOT).contains(query)
            || Words.on() && Skyblock.plain(Words.name(line)).toLowerCase(java.util.Locale.ROOT).contains(query);
    }

    //one press is one command. the server answers with the page and a new screen takes this ones place
    private void openPage(Block block, long gap) {
        if (Carry.empty(minecraft) && Commands.run(block.page().command(), gap)) {
            pending = block.page().key();
            pendingSince = System.currentTimeMillis();
            goal = -1;
            Pickup pick = Pickup.current(this);
            if (pick != null) press = new Press(pending, -1, 0, false, ItemStack.EMPTY, pick, pendingSince);
        }
    }

    //Use the page the player just pointed at, or the most visible page after scrolling.
    //Freeze that choice for the entire transition, including the close/open gap.
    private Block destination() {
        Block best = null;
        int visible = 0;
        boolean bottom = scroll > 0 && scroll + viewBottom - viewTop >= content;
        for (Block block : blocks) {
            if (!Page.OPEN.equals(block.page().state())) continue;
            if (pending != null) {
                if (pending.equals(block.page().key())) return block;
                continue;
            }
            int pixels = Math.min(block.y() + block.height() - GAP, scroll + viewBottom - viewTop)
                - Math.max(block.y(), scroll);
            if (pixels <= HEAD) continue;
            if (block.page().key().equals(pointedPage)) return block;
            if (bottom || pixels > visible || pixels == visible && block.live()) {
                visible = pixels;
                best = block;
            }
        }
        return best;
    }

    private boolean deposit(MouseButtonEvent event) {
        Slot slot = QuickMoves.playerSlot(this, event);
        if (slot == null) return false;
        if (press != null || owner != Saved.current()) return true;
        Block target = destination();
        if (target == null && (loaded || !storage)) {
            Hint.show(Component.translatable("islet.inventory.changed"));
            return true;
        }
        if (target != null && target.live() && loaded && pending == null) return false;
        if (target != null && !target.live() && pending == null) {
            openPage(target, 0);
            if (pending == null) return true;
        }
        if (moves == null || !moves.valid()) moves = new QuickMoves();
        moves.deposit(slot);
        return true;
    }

    private void queue(Block block, MouseButtonEvent event) {
        if (press != null && press.index() >= 0) return;
        int button = event.button() == InputConstants.MOUSE_BUTTON_LEFT ? 0 : event.button() == InputConstants.MOUSE_BUTTON_RIGHT ? 1 : -1;
        if (button < 0) return;
        Press next = press(block, event.x(), event.y(), button, event.hasShiftDown());
        if (next == null) return;
        if (next.all()) {
            if (moves == null || !moves.valid()) moves = new QuickMoves();
            moves.withdraw(next.index(), next.item());
        } else if (moves == null) press = next;
    }

    //A deposit into an unseen cell is accepted only if it comes back empty.
    private Press press(Block block, double x, double y, int button, boolean all) {
        double dx = x - leftPos - GRID_X;
        double dy = y - topPos - viewTop + scroll - block.y() - HEAD - 1;
        if (dx < -1 || dy < -1) return null;
        int column = (int) (dx + 1) / CELL;
        int row = (int) (dy + 1) / CELL;
        int index = row * 9 + column;
        if (column > 8 || row >= block.rows()) return null;
        ItemStack expected = index < block.items().size() ? block.items().get(index) : ItemStack.EMPTY;
        Pickup pick = Pickup.capture(this);
        if (pick.carried().isEmpty() && expected.isEmpty()) return null;
        return new Press(block.page().key(), index, button, all && pick.carried().isEmpty(), expected.copy(), pick, System.currentTimeMillis());
    }

    //A local selection can follow the page. A real cursor stack must stay in the live menu.
    private void dwell() {
        if (moves != null || !loaded || !menu.getCarried().isEmpty() || dragging || pending != null || press != null) {
            dwellKey = null;
            return;
        }
        if (scrolledAt != null) {
            if (mouseX == scrolledAt[0] && mouseY == scrolledAt[1]) return;
            scrolledAt = null;
        }
        Block block = blockAt(mouseX, mouseY);
        String key = block == null ? null : block.page().key();
        long now = System.currentTimeMillis();
        if (!Objects.equals(key, dwellKey)) {
            dwellKey = key;
            dwellSince = now;
        }
        //Crossing several pages on the way back to the inventory must not change the target.
        if (block != null && now - dwellSince >= 100) pointedPage = key;
        if (Inventories.storage.openByPointing && block != null && !block.live() && now - dwellSince >= DWELL) openPage(block, POINT_GAP);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
        if (!current()) return true;
        if (QuickMoves.shift(event) && deposit(event)) {
            pageButton = event.button();
            return true;
        }
        boolean left = event.button() == InputConstants.MOUSE_BUTTON_LEFT;
        Block target = savedBlockAt(event.x(), event.y());
        if (target != null && (left || event.button() == InputConstants.MOUSE_BUTTON_RIGHT)) {
            pageButton = event.button();
            if (!target.live() && pending == null && press == null) openPage(target, 0);
            if (target.live() || target.page().key().equals(pending)) queue(target, event);
            return true;
        }
        if (pending != null || press != null || moves != null) {
            pageButton = event.button();
            return true;
        }
        Controls.Button button = controls.at(leftPos, topPos, imageHeight - ROW, event.x(), event.y());
        if (button != null) {
            if (!button.accepts(event) || !Carry.empty(minecraft)) return true;
            int mouse = left ? 0 : 1;
            new Ghost(menu).click(true, ContainerInput.PICKUP, mouse, () -> slotClicked(button.slot(), button.slot().index, mouse, ContainerInput.PICKUP));
            return true;
        }
        if (hoveredSlot == null) {
            int height = viewBottom - viewTop;
            if (left && content > height && event.x() >= leftPos + SCROLL_X && event.x() < leftPos + SCROLL_X + SCROLL_WIDTH && event.y() >= topPos + viewTop && event.y() < topPos + viewBottom) {
                dragging = true;
                goal = -1;
                dragTo(event.y());
                return true;
            }
        }
        return super.mouseClicked(event, doubled);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (!dragging) return super.mouseDragged(event, dx, dy);
        dragTo(event.y());
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (event.button() == pageButton) {
            pageButton = 0;
            return true;
        }
        dragging = false;
        return super.mouseReleased(event);
    }

    private void dragTo(double mouseY) {
        int height = viewBottom - viewTop;
        double fraction = (mouseY - topPos - viewTop) / height;
        pointedPage = null;
        scroll = (int) (fraction * (content - height));
        clamp();
    }

    @Override
    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        if (x >= leftPos && x < leftPos + imageWidth && y >= topPos + viewTop && y < topPos + viewBottom) {
            goal = -1;
            pointedPage = null;
            scroll -= (int) (scrollY * CELL);
            scrolledAt = new double[] {x, y};
            dwellKey = null;
            clamp();
            return true;
        }
        return super.mouseScrolled(x, y, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.key() == InputConstants.KEY_ESCAPE || minecraft.options.keyInventory.matches(event) && !search.isFocused()) cancelPress();
        else if (press != null || pending != null || moves != null) return true;
        if (!search.isFocused() || event.key() == InputConstants.KEY_ESCAPE) return super.keyPressed(event);
        search.keyPressed(event);
        return true; //so typing e doesnt close the screen
    }
}
