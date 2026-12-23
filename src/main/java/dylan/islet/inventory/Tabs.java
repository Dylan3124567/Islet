package dylan.islet.inventory;

import dylan.islet.Skyblock;
import dylan.islet.coop.Coop;
import dylan.islet.textures.Icon;
import dylan.islet.ui.Ui;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.ChestMenu;

//the quick buttons beside a screen, two columns in groups. right click one or press the pencil to choose which show and in what order
public class Tabs {
    private static final int SIZE = 20;
    private static final int GAP = 2;
    private static final int GROUP = 5; //extra space between groups
    private static final int MARGIN = 4; //between the buttons and the panel
    private static final int HEAD = 14; //the title of the edit card
    private static final int GOLD = 0xFFE0A030;
    private static final int UNREAD = 0xFFE0409A;
    private static final int LEFT = 1;
    private static final int RIGHT = 3;

    private record Placed(Entry entry, int x, int y) {
    }

    //everything laid out in screen positions. box is the card in edit mode or the strip of buttons
    private record Plan(List<Placed> buttons, Rect2i box, Rect2i pencil, Rect2i done) {
    }

    private static boolean editing;
    private static Entry drag;

    public static boolean shows(AbstractContainerScreen<?> screen) {
        if (!Skyblock.on() || !Inventories.inventory.tabs) return false;
        if (screen instanceof InventoryScreen || screen instanceof StorageScreen || screen instanceof SackScreen || screen instanceof CraftScreen) return true;
        return Inventories.inventory.tabsOnMenus && screen.getMenu() instanceof ChestMenu && !(screen instanceof ContainerScreen);
    }

    public static List<Rect2i> areas(AbstractContainerScreen<?> screen) {
        List<Rect2i> boxes = new ArrayList<>();
        if (shows(screen)) boxes.add(plan(screen).box());
        Rect2i gear = wearing(screen);
        if (gear != null) boxes.add(gear);
        return boxes;
    }

    //Worn equipment is separate from Hypixel's stored sets. Never replace a clickable server slot.
    private static Rect2i wearing(AbstractContainerScreen<?> screen) {
        if (!Skyblock.on() || !Inventories.inventory.equipment || !(screen.getMenu() instanceof ChestMenu)) return null;
        Entry wardrobe = Commands.find("wardrobe");
        if (wardrobe == null || !wardrobe.shows(Skyblock.plain(screen.getTitle()).trim())) return null;
        int x = screen.leftPos + screen.imageWidth + MARGIN;
        int width = Math.min(54, screen.width - x - MARGIN);
        return width < 26 ? null : new Rect2i(x, Math.max(2, screen.topPos), width, 92);
    }

    private static void wearing(GuiGraphicsExtractor g, Font font, Rect2i box, int mouseX, int mouseY) {
        int x = box.getX() + box.getWidth() / 2;
        int y = box.getY();
        Ui.panel(g, box.getX(), y, box.getWidth(), box.getHeight());
        Component label = Component.translatable("islet.menus.loadouts.now");
        float scale = Math.min(1, (box.getWidth() - 6f) / font.width(label));
        g.pose().pushMatrix();
        g.pose().translate(x, y + 5);
        g.pose().scale(scale, scale);
        Ui.centered(g, font, label, 0, 0, Ui.TEXT);
        g.pose().popMatrix();
        for (int i = 0; i < 4; i++) {
            int top = y + 16 + i * Frame.CELL;
            Ui.slot(g, x - 8, top);
            Frame.equipment(g, font, i, new int[] {x - 8, top});
            if (inside(x - 9, top - 1, 18, 18, mouseX, mouseY))
                Frame.tooltip(g, font, new Frame.Spot("bauble", i), mouseX, mouseY);
        }
    }

    //the middle of the button with that id, null when it isnt shown. for tests
    public static int[] center(AbstractContainerScreen<?> screen, String id) {
        for (Placed placed : plan(screen).buttons()) {
            if (placed.entry().id().equals(id)) return new int[] {placed.x() + SIZE / 2, placed.y() + SIZE / 2};
        }
        return null;
    }

    //called when a screen closes so edit mode doesnt wait for the next one
    public static void leave() {
        Hint.clear();
        editing = false;
        drag = null;
    }

    private static Plan plan(AbstractContainerScreen<?> screen) {
        int space = screen.leftPos - MARGIN;
        int step = SIZE + GAP;
        int cols = editing ? Math.clamp((space - 10) / step, 2, 4) : space >= 2 * step - GAP ? 2 : 1;
        int width = cols * step - GAP;
        List<Entry> list = editing ? Order.all() : Order.shown();
        int rowStep = screen.height < 275 ? SIZE : step;

        List<int[]> spots = new ArrayList<>();
        int col = 0;
        int y = editing ? HEAD : 0;
        String group = null;
        for (Entry entry : list) {
            if (!editing && group != null && !entry.group().equals(group)) {
                if (col != 0) y += rowStep;
                col = 0;
                y += GROUP;
            }
            group = entry.group();
            spots.add(new int[] {col * step, y});
            if (++col == cols) {
                col = 0;
                y += rowStep;
            }
        }
        if (col != 0) y += rowStep;
        int height = editing ? y + 2 + 16 + 4 + 14 : y + 2 + 12;
        if (height > screen.height - 4) {
            //Custom button orders can create many partial rows. Reflow before hiding any buttons.
            int rows = Math.max(1, (screen.height - (editing ? 54 : 18)) / SIZE);
            cols = Math.max(cols, Math.ceilDiv(list.size(), rows));
            width = cols * step - GAP;
            for (int i = 0; i < spots.size(); i++)
                spots.set(i, new int[]{i % cols * step, (editing ? HEAD : 0) + i / cols * SIZE});
            y = (editing ? HEAD : 0) + Math.ceilDiv(list.size(), cols) * SIZE;
            height = y + (editing ? 36 : 14);
        }

        int x0 = Math.max(editing ? 6 : 2, screen.leftPos - MARGIN - width - (editing ? 5 : 0));
        int top = Math.max(2, Math.min(screen.topPos, screen.height - height - 2));
        List<Placed> buttons = new ArrayList<>();
        for (int i = 0; i < list.size(); i++) buttons.add(new Placed(list.get(i), x0 + spots.get(i)[0], top + spots.get(i)[1]));
        Rect2i box = editing ? new Rect2i(x0 - 5, top - 5, width + 10, height + 4) : new Rect2i(x0, top, width, height);
        Rect2i pencil = editing ? null : new Rect2i(x0 + width - 12, top + y + 2, 12, 12);
        Rect2i done = editing ? new Rect2i(x0, top + height - 14, width, 14) : null;
        return new Plan(buttons, box, pencil, done);
    }

    public static void draw(AbstractContainerScreen<?> screen, GuiGraphicsExtractor g, int mouseX, int mouseY) {
        Font font = Minecraft.getInstance().font;
        Hint.draw(g, font, screen.leftPos + screen.imageWidth / 2, Math.max(2, screen.topPos - 16));
        Rect2i gear = wearing(screen);
        if (gear != null) wearing(g, font, gear, mouseX, mouseY);
        if (!shows(screen)) return;
        Plan plan = plan(screen);
        String title = Skyblock.plain(screen.getTitle()).trim();
        if (editing) card(g, font, plan);

        Placed hovered = null;
        for (Placed placed : plan.buttons()) {
            boolean current = !editing && !(screen instanceof InventoryScreen) && placed.entry().shows(title);
            boolean over = inside(placed.x(), placed.y(), SIZE, SIZE, mouseX, mouseY);
            boolean off = editing && Order.hidden(placed.entry());
            Ui.card(g, placed.x(), placed.y(), SIZE, SIZE, over && !current, !off);
            Icon.draw(g, placed.entry().id(), placed.x() + 2, placed.y() + 2, 16);
            if (placed.entry().id().equals("chat") && Coop.unread() > 0) g.fill(placed.x() + SIZE - 6, placed.y() + 2, placed.x() + SIZE - 2, placed.y() + 6, UNREAD);
            if (off) g.fill(placed.x() + 2, placed.y() + 2, placed.x() + 18, placed.y() + 18, 0x99202020);
            if (current) g.outline(placed.x(), placed.y(), SIZE, SIZE, GOLD);
            if (over) hovered = placed;
        }
        if (plan.pencil() != null) pencil(g, plan.pencil(), mouseX, mouseY);
        if (plan.done() != null) {
            boolean over = inside(plan.done(), mouseX, mouseY);
            Ui.card(g, plan.done().getX(), plan.done().getY(), plan.done().getWidth(), 14, over, true);
            Ui.centered(g, font, Component.translatable("islet.inventory.edit.done"), plan.done().getX() + plan.done().getWidth() / 2, plan.done().getY() + 3, Ui.TEXT);
        }
        if (drag == null) {
            tip(g, font, hovered, plan, mouseX, mouseY);
            flyout(g, font, plan, hovered, mouseX, mouseY);
        } else {
            g.nextStratum();
            Icon.draw(g, drag.id(), mouseX - 8, mouseY - 8, 16);
            if (hovered != null && hovered.entry() != drag) g.outline(hovered.x(), hovered.y(), SIZE, SIZE, 0xFFFFFFFF);
        }
    }

    private static void card(GuiGraphicsExtractor g, Font font, Plan plan) {
        Rect2i box = plan.box();
        Ui.panel(g, box.getX(), box.getY(), box.getWidth(), box.getHeight());
        g.text(font, Component.translatable("islet.inventory.edit.title"), box.getX() + 6, box.getY() + 6, Ui.TEXT, false);
        int hintY = box.getY() + box.getHeight() - 14 - 4 - 16;
        var hint = font.split(Component.translatable("islet.inventory.edit.hint"), (int) ((box.getWidth() - 10) / 0.75f));
        g.pose().pushMatrix();
        g.pose().translate(box.getX() + 6, hintY);
        g.pose().scale(0.75f, 0.75f);
        for (int i = 0; i < hint.size() && i < 3; i++) g.text(font, hint.get(i), 0, i * 9, Ui.FAINT, false);
        g.pose().popMatrix();
    }

    //a small pencil, 7 steps up and to the right
    private static void pencil(GuiGraphicsExtractor g, Rect2i box, int mouseX, int mouseY) {
        Ui.card(g, box.getX(), box.getY(), 12, 12, inside(box, mouseX, mouseY), true);
        int x = box.getX() + 2;
        int y = box.getY() + 2;
        for (int i = 0; i < 7; i++) g.fill(x + i, y + 7 - i, x + i + 2, y + 8 - i, 0xFF404040);
        g.fill(x, y + 8, x + 1, y + 9, 0xFFC04040);
    }

    private static void tip(GuiGraphicsExtractor g, Font font, Placed hovered, Plan plan, int mouseX, int mouseY) {
        if (plan.pencil() != null && inside(plan.pencil(), mouseX, mouseY)) {
            g.setTooltipForNextFrame(font, Component.translatable("islet.inventory.edit.tip"), mouseX, mouseY);
            return;
        }
        if (hovered == null) return;
        Entry entry = hovered.entry();
        List<Component> lines = new ArrayList<>(List.of(entry.name(), Component.literal(entry.command()).withStyle(ChatFormatting.DARK_GRAY)));
        if (entry.cookie()) lines.add(Component.translatable("islet.inventory.tip.cookie").withStyle(ChatFormatting.GOLD));
        if (editing) lines.add(Component.translatable(Order.hidden(entry) ? "islet.inventory.edit.show" : "islet.inventory.edit.hide").withStyle(ChatFormatting.GRAY));
        g.setComponentTooltipForNextFrame(font, lines, mouseX, mouseY);
    }

    //where the row of sacks goes, to the left of the sack button
    private static int[] flyoutSpot(Placed placed, int count) {
        return new int[] {placed.x() - 8 - count * Frame.CELL, placed.y() + 2};
    }

    //the sacks in your inventory, shown while the mouse is on the sack button or the row
    private static void flyout(GuiGraphicsExtractor g, Font font, Plan plan, Placed hovered, int mouseX, int mouseY) {
        if (editing) return;
        for (Placed placed : plan.buttons()) {
            if (!placed.entry().bag() || SackRow.list().size() < 2) continue;
            int[] spot = flyoutSpot(placed, SackRow.list().size());
            boolean over = hovered == placed || mouseX >= spot[0] - 4 && mouseX < placed.x() && mouseY >= spot[1] - 4 && mouseY < spot[1] + 22;
            if (over) SackRow.draw(g, font, spot[0], spot[1], mouseX, mouseY, "");
        }
    }

    //true when the click was ours
    public static boolean click(AbstractContainerScreen<?> screen, double mouseX, double mouseY, int button) {
        Rect2i gear = wearing(screen);
        if (gear != null && inside(gear, mouseX, mouseY)) {
            if (button == LEFT && Carry.empty(Minecraft.getInstance())) Commands.run("/equipment");
            return true;
        }
        if (!shows(screen)) return false;
        Plan plan = plan(screen);
        if (!editing) {
            for (Placed placed : plan.buttons()) {
                if (!placed.entry().bag() || SackRow.list().size() < 2) continue;
                int[] spot = flyoutSpot(placed, SackRow.list().size());
                var sack = SackRow.at(spot[0], spot[1], mouseX, mouseY);
                if (sack != null && button == LEFT) {
                    Bags.click(sack);
                    return true;
                }
            }
        }
        if (editing) return edit(plan, mouseX, mouseY);

        Placed placed = at(plan, mouseX, mouseY);
        if (placed == null) {
            if (plan.pencil() == null || !inside(plan.pencil(), mouseX, mouseY)) return false;
            editing = true;
            return true;
        }
        if (button == RIGHT) {
            editing = true;
            return true;
        }
        String title = Skyblock.plain(screen.getTitle()).trim();
        if (button == LEFT && (screen instanceof InventoryScreen || !placed.entry().shows(title))) Commands.run(placed.entry());
        return true;
    }

    //a press in edit mode starts a drag, it is a click when it ends on the same button
    private static boolean edit(Plan plan, double mouseX, double mouseY) {
        if (inside(plan.done(), mouseX, mouseY)) {
            editing = false;
            return true;
        }
        Placed placed = at(plan, mouseX, mouseY);
        if (placed != null) drag = placed.entry();
        return placed != null || inside(plan.box(), mouseX, mouseY);
    }

    public static boolean release(AbstractContainerScreen<?> screen, double mouseX, double mouseY) {
        if (drag == null || !shows(screen)) return false;
        Placed target = at(plan(screen), mouseX, mouseY);
        if (target != null && target.entry() == drag) Order.toggle(drag);
        else if (target != null) Order.move(drag, target.entry());
        drag = null;
        return true;
    }

    private static Placed at(Plan plan, double mouseX, double mouseY) {
        for (Placed placed : plan.buttons()) {
            if (inside(placed.x(), placed.y(), SIZE, SIZE, mouseX, mouseY)) return placed;
        }
        return null;
    }

    private static boolean inside(Rect2i box, double mouseX, double mouseY) {
        return inside(box.getX(), box.getY(), box.getWidth(), box.getHeight(), mouseX, mouseY);
    }

    private static boolean inside(int x, int y, int w, int h, double mouseX, double mouseY) {
        return mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
    }
}
