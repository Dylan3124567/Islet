package dylan.islet.quests;

import com.mojang.blaze3d.platform.InputConstants;
import dylan.islet.guide.Book;
import dylan.islet.guide.Guide;
import dylan.islet.items.Items;
import dylan.islet.words.Words;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Locale;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Util;
import net.minecraft.world.item.ItemStack;

//the quest log: categories on the left, quests in the middle, the open quest on the right
public class QuestScreen extends Screen {
    public static String stretch = "";
    private static final String ALL = "all";
    private static final int ROW = 24, BAR = 22, PAD = 6, FOOT = 24;
    private static final Identifier CHECK = Identifier.fromNamespaceAndPath("islet", "quest/check");
    private static final Identifier SMALL = Identifier.fromNamespaceAndPath("islet", "quest/marker_small");

    private record Hit(int x, int y, int w, int h, Runnable run) {
        boolean at(double mx, double my) {
            return mx >= x && mx < x + w && my >= y && my < y + h;
        }
    }

    private final Screen parent;
    private final boolean finder;
    private Book book;
    private List<Npc> npcs = List.of();
    private Quest recommendation;
    private int cursor;
    private final Map<String, ItemStack> icons = new HashMap<>();
    private final List<Hit> hits = new ArrayList<>();
    private EditBox search;
    private Progress profile;
    private List<Quest> shown = List.of();
    private String category = ALL, query = "", selected = "";
    private int left, top, w, h, catW, listX, listW, detailX, detailW, bodyTop, bodyBottom;
    private float listScroll, listGoal, detailScroll, detailGoal;
    private int detailHeight;
    private long last;
    private Component tooltip;
    private ItemStack tooltipStack = ItemStack.EMPTY;
    private int tipX, tipY;

    public QuestScreen(Screen parent) {
        this(parent, null);
    }

    public QuestScreen(Screen parent, String npcQuery) {
        super(Component.translatable(npcQuery == null ? "islet.quests.title" : "islet.quests.npcs"));
        this.parent = parent;
        finder = npcQuery != null;
        if (finder) query = Catalog.key(npcQuery);
    }

    @Override
    protected void init() {
        w = Math.clamp(width * 4 / 5, Math.min(width - 8, 340), 640);
        h = Math.clamp(height * 4 / 5, Math.min(height - 8, 200), 360);
        left = (width - w) / 2;
        top = (height - h) / 2;
        bodyTop = top + BAR + PAD;
        bodyBottom = top + h - PAD;
        catW = Math.min(Math.max(96, widest() + 18), w * 3 / 10);
        int rest = w - 2 * PAD - catW - PAD * 2;
        listX = left + PAD + catW + PAD;
        listW = rest * 2 / 5;
        detailX = listX + listW + PAD;
        detailW = left + w - PAD - detailX;

        Component hint = Component.translatable(finder ? "islet.quests.findNpc" : "islet.quests.search");
        search = new EditBox(font, left + w - 120 - PAD + 4, top + 7, 112, 10, hint);
        search.setHint(hint);
        search.setMaxLength(100);
        search.setBordered(false);
        search.setValue(query);
        search.setResponder(text -> {
            query = text.trim().toLowerCase(Locale.ROOT);
            listScroll = listGoal = 0;
            refresh();
        });
        addRenderableWidget(search);

        profile = Progress.now();
        if (finder) {
            Guide.start();
            refresh();
            return;
        }
        if (Catalog.categories().contains(profile.lastCategory)) category = profile.lastCategory;
        selected = profile.lastQuest.isEmpty() ? profile.tracked : profile.lastQuest;
        refresh();
        listScroll = listGoal = Math.max(0, indexOf(selected) * ROW - (bodyBottom - bodyTop) / 2 + ROW / 2);
        clampScroll();
        listScroll = listGoal;
    }

    private void refresh() {
        if (finder) {
            book = Guide.book();
            cursor = 0;
            npcs = NpcSearch.find(query, Current.island(), book);
            clampScroll();
            return;
        }
        recommendation = Quests.settings.recommendations ? profile.recommend(Current.island()) : null;
        List<Quest> out = new ArrayList<>();
        for (Quest quest : Catalog.quests()) {
            if (query.isEmpty() ? category.equals(ALL) || quest.category().equals(category) : matches(quest)) out.add(quest);
        }
        if (category.equals(ALL) && query.isEmpty()) {
            if (recommendation != null && out.remove(recommendation)) out.addFirst(recommendation);
            for (Goal goal : Current.goals().reversed()) {
                if (goal.quest() != null && out.remove(goal.quest())) out.addFirst(goal.quest());
            }
        }
        shown = out;
        if (indexOf(selected) < 0 && !out.isEmpty()) select(out.get(0).id());
        clampScroll();
    }

    boolean recommended(Quest quest) {
        return quest == recommendation && profile.next(quest) >= 0 && !profile.pinned(quest.id());
    }

    private boolean matches(Quest quest) {
        StringBuilder text = new StringBuilder(String.join(" ", quest.name(), Words.text(quest.name()), Words.text(quest.story()), quest.npc(), String.join(" ", quest.npcs()), quest.place(), Catalog.islandName(quest.island()), quest.story()));
        for (Quest.Step step : quest.steps()) {
            text.append(' ').append(step.text()).append(' ').append(Words.text(step.text()));
            if (step.place() != null) text.append(' ').append(step.place()).append(' ').append(Words.text(step.place()));
            if (step.objectives() != null) for (String label : step.objectives()) text.append(' ').append(label).append(' ').append(Words.text(label));
        }
        String hay = text.toString().toLowerCase(Locale.ROOT);
        for (String word : query.split("\\s+")) {
            if (!hay.contains(word)) return false;
        }
        return true;
    }

    private int indexOf(String id) {
        for (int i = 0; i < shown.size(); i++) {
            if (shown.get(i).id().equals(id)) return i;
        }
        return -1;
    }

    private void select(String id) {
        if (id.equals(selected)) return;
        selected = id;
        detailScroll = detailGoal = 0;
        Progress.now().lastQuest = id;
        Progress.now().touch();
    }

    private void setCategory(String id) {
        category = id;
        if (!query.isEmpty()) search.setValue("");
        Progress.now().lastCategory = id;
        Progress.now().touch();
        listScroll = listGoal = 0;
        refresh();
    }

    private Quest quest() {
        return shown.isEmpty() ? null : Catalog.quest(selected);
    }

    private void clampScroll() {
        listGoal = Math.clamp(listGoal, 0, Math.max(0, (finder ? npcs.size() : shown.size()) * ROW - (bodyBottom - bodyTop)));
    }

    //eases both scrollers toward their goal, by time so it feels the same at any frame rate
    private void animate() {
        long now = Util.getMillis();
        float ease = 1 - (float) Math.exp(-(now - last) / 70.0);
        last = now;
        listScroll += (listGoal - listScroll) * ease;
        detailScroll += (detailGoal - detailScroll) * ease;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float a) {
        if (profile != Progress.now()) {
            minecraft.gui.setScreen(new QuestScreen(parent));
            return;
        }
        animate();
        hits.clear();
        tooltip = null;
        tooltipStack = ItemStack.EMPTY;
        Parchment.wood(g, left, top, w, h);
        g.outline(left, top, w, h, 0xFF120A05);
        title(g, mx, my);
        g.fill(search.getX() - 4, top + 3, search.getX() + search.getWidth() + 4, top + 17, search.isFocused() ? 0xFFE8B84A : 0xFF6A4828);
        g.fill(search.getX() - 3, top + 4, search.getX() + search.getWidth() + 3, top + 16, 0xFF1B100A);
        if (finder) {
            if (book != Guide.book()) refresh();
            directory(g, mx, my);
        } else {
            categories(g, mx, my);
            list(g, mx, my);
            detail(g, mx, my);
        }
        super.extractRenderState(g, mx, my, a);
        if (!tooltipStack.isEmpty()) g.setTooltipForNextFrame(font, tooltipStack, tipX, tipY);
        else if (tooltip != null) g.setTooltipForNextFrame(font, tooltip, tipX, tipY);
    }

    private void title(GuiGraphicsExtractor g, int mx, int my) {
        g.text(font, title, left + PAD + 2, top + 7, Parchment.BRIGHT, true);
        List<Quest> all = Catalog.quests();
        Progress progress = Progress.now();
        Component totals = Component.translatable("islet.quests.totals", progress.count(all, Progress.Status.DONE), all.size());
        int x = left + PAD + 2 + font.width(title) + 12;
        int end = search.getX() - 9;
        if (finder) {
            shortcut(g, end, mx, my, "←", Component.translatable("islet.quests.title"), () -> minecraft.gui.setScreen(new QuestScreen(parent)));
            Component count = Component.translatable("islet.quests.searching", npcs.size());
            if (x + font.width(count) < end - 28) g.text(font, count, x, top + 7, 0xFFB69A70, false);
            return;
        }
        end = shortcut(g, end, mx, my, Component.translatable("islet.quests.npcs").getString(),
            Component.translatable("islet.quests.npcHint"), () -> minecraft.gui.setScreen(new QuestScreen(parent, query)));
        if (recommendation != null && recommended(recommendation) && x + 20 < end) {
            Quest suggestion = recommendation;
            Component tip = Component.translatable("islet.quests.tip", Words.text(suggestion.name())).append("\n")
                .append(Words.text(suggestion.steps().get(profile.next(suggestion)).text()));
            end = shortcut(g, end, mx, my, "★", tip, () -> {
                setCategory(ALL);
                select(suggestion.id());
                detailScroll = detailGoal = 0;
            });
        }
        int width = font.width("/quests") + 10;
        if (x + width < end) {
            end -= width;
            boolean hover = mx >= end && mx < end + width && my >= top + 2 && my < top + 18;
            Parchment.button(g, end, top + 2, width, 16, hover, false);
            g.centeredText(font, "/quests", end + width / 2, top + 6, 0xFFE8D4B0);
            if (hover) tip(Component.translatable("islet.quests.server"), mx, my);
            hits.add(new Hit(end, top + 2, width, 16, () -> {
                if (dylan.islet.inventory.Commands.run("/quests")) onClose();
            }));
        }
        if (x + font.width(totals) < end - 4) g.text(font, totals, x, top + 7, 0xFFB69A70, false);
    }

    private int shortcut(GuiGraphicsExtractor g, int end, int mx, int my, String label, Component hint, Runnable action) {
        int width = font.width(label) + 12;
        Hit hit = new Hit(end - width, top + 2, width, 16, action);
        boolean hover = hit.at(mx, my);
        Parchment.button(g, hit.x(), hit.y(), width, 16, hover, false);
        g.centeredText(font, label, hit.x() + width / 2, top + 6, Parchment.BRIGHT);
        if (hover) tip(hint, mx, my);
        hits.add(hit);
        return hit.x() - 3;
    }

    private void directory(GuiGraphicsExtractor g, int mx, int my) {
        int x = left + PAD, width = w - 2 * PAD;
        Parchment.paper(g, x, bodyTop, width, bodyBottom - bodyTop);
        g.enableScissor(x + 2, bodyTop + 2, x + width - 2, bodyBottom - 2);
        if (npcs.isEmpty()) g.centeredText(font, Component.translatable("islet.quests.noNpc"), x + width / 2, bodyTop + 16, Parchment.FADED);
        for (int i = 0; i < npcs.size(); i++) {
            int y = bodyTop + Math.round(i * ROW - listScroll);
            if (y >= bodyBottom || y + ROW <= bodyTop) continue;
            Npc npc = npcs.get(i);
            boolean pinned = npc.equals(Current.located());
            Hit row = new Hit(x + 3, Math.max(bodyTop + 2, y), width - 6, Math.min(y + ROW, bodyBottom - 2) - Math.max(bodyTop + 2, y), () -> locate(npc));
            boolean hover = row.at(mx, my);
            if (hover || i == cursor || pinned) g.fill(x + 3, y + 1, x + width - 3, y + ROW - 1, hover ? 0x50804010 : 0x30D9A441);
            int start = x + 18, split = x + width / 2;
            g.text(font, pinned ? "◆" : i == cursor ? "›" : "·", x + 7, y + 8, Parchment.GOLD, false);
            g.text(font, font.plainSubstrByWidth(npc.name(), split - start - 5), start, y + 3, Parchment.INK, false);
            g.text(font, font.plainSubstrByWidth(Words.text(Catalog.islandName(npc.island())), split - start - 5), start, y + 13, Parchment.FADED, false);
            g.text(font, npc.x() + ", " + npc.y() + ", " + npc.z(), split, y + 8, 0xFF2F6080, false);
            Component action = Component.translatable(pinned ? "islet.quests.unpin" : "islet.quests.pin");
            g.text(font, action, x + width - 11 - font.width(action), y + 8, Parchment.GOLD, false);
            if (hover) tip(Component.translatable("islet.quests.npcPin", npc.name()), mx, my);
            hits.add(row);
        }
        g.disableScissor();
        scrollbar(g, x + width - 5, bodyTop + 3, bodyBottom - bodyTop - 6, listScroll, npcs.size() * ROW);
    }

    private void locate(Npc npc) {
        Current.locate(npc);
        onClose();
    }

    private void categories(GuiGraphicsExtractor g, int mx, int my) {
        List<String> ids = new ArrayList<>();
        ids.add(ALL);
        ids.addAll(Catalog.categories());
        int room = catW - 10;
        List<List<FormattedCharSequence>> names = ids.stream().map(id -> wrap(Component.translatable("islet.quests.category." + id).getString() + stretch, room)).toList();
        int need = 0;
        for (List<FormattedCharSequence> lines : names) need += rowHeight(lines, false);
        boolean compact = need > bodyBottom - bodyTop;
        if (compact) need = names.stream().mapToInt(lines -> rowHeight(lines, true)).sum();
        int gap = Math.clamp((bodyBottom - bodyTop - need) / ids.size(), 0, 2), y = bodyTop;
        for (int i = 0; i < ids.size(); i++) {
            String id = ids.get(i);
            List<FormattedCharSequence> lines = names.get(i);
            int row = rowHeight(lines, compact);
            List<Quest> list = id.equals(ALL) ? Catalog.quests() : Catalog.quests().stream().filter(q -> q.category().equals(id)).toList();
            boolean on = query.isEmpty() && category.equals(id), hover = mx >= left + PAD && mx < left + PAD + catW && my >= y && my < y + row;
            if (on) g.fillGradient(left + PAD, y, left + PAD + catW, y + row, 0x66E8B84A, 0x33E8B84A);
            else if (hover) g.fill(left + PAD, y, left + PAD + catW, y + row, 0x22E8B84A);
            if (on) g.fill(left + PAD, y, left + PAD + 2, y + row, Parchment.BRIGHT);
            int done = Progress.now().count(list, Progress.Status.DONE);
            String count = done + "/" + list.size();
            int color = on ? 0xFFFFE6A8 : hover ? 0xFFE8D4A8 : 0xFFC4AC82;
            for (int line = 0; line < lines.size(); line++) g.text(font, lines.get(line), left + PAD + 6, y + 3 + line * 9, color, false);
            float fraction = list.isEmpty() ? 0 : (float) done / list.size();
            if (compact) {
                int last = lines.size() - 1;
                if (font.width(lines.get(last)) + font.width(count) + 8 < room) g.text(font, count, left + PAD + catW - 4 - font.width(count), y + 3 + last * 9, 0xFF8A7352, false);
                g.fill(left + PAD + 6, y + row - 2, left + PAD + 6 + Math.round((catW - 12) * fraction), y + row - 1, 0xFFC9962E);
            } else {
                int under = y + 3 + lines.size() * 9 + 1;
                g.text(font, count, left + PAD + 6, under, 0xFF8A7352, false);
                Parchment.bar(g, left + PAD + catW - 34, under + 2, 30, 4, fraction, 0xFFC9962E);
            }
            String key = id;
            hits.add(new Hit(left + PAD, y, catW, row, () -> setCategory(key)));
            y += row + gap;
        }
        if (query.isEmpty() || y + 14 > bodyBottom) return;
        g.text(font, Component.translatable("islet.quests.searching", shown.size()), left + PAD + 4, y + 4, 0xFFB69A70, false);
    }

    private void list(GuiGraphicsExtractor g, int mx, int my) {
        Parchment.paper(g, listX, bodyTop, listW, bodyBottom - bodyTop);
        g.enableScissor(listX + 2, bodyTop + 2, listX + listW - 2, bodyBottom - 2);
        if (shown.isEmpty()) g.centeredText(font, Component.translatable("islet.quests.none"), listX + listW / 2, bodyTop + 20, Parchment.FADED);
        Progress progress = Progress.now();
        for (int i = 0; i < shown.size(); i++) {
            int y = bodyTop + Math.round(i * ROW - listScroll);
            if (y > bodyBottom || y + ROW < bodyTop) continue;
            Quest quest = shown.get(i);
            boolean on = quest.id().equals(selected), hover = mx >= listX && mx < listX + listW && my >= Math.max(y, bodyTop) && my < Math.min(y + ROW, bodyBottom);
            if (on) g.fillGradient(listX + 3, y + 1, listX + listW - 3, y + ROW - 1, 0x60D9A441, 0x30D9A441);
            else if (hover) g.fill(listX + 3, y + 1, listX + listW - 3, y + ROW - 1, 0x25804010);
            if (on) g.fill(listX + 3, y + 1, listX + 5, y + ROW - 1, Parchment.GOLD);
            state(g, listX + 9, y + 4, progress.status(quest.id()));
            int textW = listW - 34;
            name(g, Words.text(quest.name()) + stretch, listX + 22, y + 3, textW, quest.island().isEmpty() ? "" : Words.text(Catalog.islandName(quest.island())));
            float fraction = progress.fraction(quest);
            if (fraction > 0 && fraction < 1) Parchment.bar(g, listX + 8, y + 18, 10, 4, fraction, Parchment.GOLD);
            if (progress.pinned(quest.id())) g.blitSprite(RenderPipelines.GUI_TEXTURED, SMALL, listX + listW - 14, y + 3, 9, 9);
            else if (recommended(quest)) g.text(font, "★", listX + listW - 14, y + 3, Parchment.GOLD, false);
            if (hover) tip(Component.literal(Words.text(quest.name())), mx, my);
            String id = quest.id();
            if (hover) hits.add(new Hit(listX, Math.max(y, bodyTop), listW, ROW, () -> select(id)));
        }
        g.disableScissor();
        scrollbar(g, listX + listW - 4, bodyTop + 3, bodyBottom - bodyTop - 6, listScroll, shown.size() * ROW);
    }

    //one line with the island under it, or the name on two lines, or smaller when it is very long
    private void name(GuiGraphicsExtractor g, String text, int x, int y, int room, String where) {
        List<FormattedCharSequence> lines = wrap(text, room);
        if (lines.size() == 1) {
            g.text(font, lines.get(0), x, y, Parchment.INK, false);
            if (font.width(where) <= room) g.text(font, where, x, y + 10, Parchment.FADED, false);
            return;
        }
        float scale = lines.size() > 2 ? 0.75f : 1;
        if (scale < 1) lines = wrap(text, Math.round(room / scale));
        g.pose().pushMatrix();
        g.pose().translate(x, y - (scale < 1 ? 1 : 2));
        g.pose().scale(scale, scale);
        for (int i = 0; i < Math.min(lines.size(), 3); i++) g.text(font, lines.get(i), 0, i * 9, Parchment.INK, false);
        g.pose().popMatrix();
    }

    private void state(GuiGraphicsExtractor g, int x, int y, Progress.Status status) {
        switch (status) {
            case DONE -> g.blitSprite(RenderPipelines.GUI_TEXTURED, CHECK, x, y, 9, 9);
            case ACTIVE -> g.blitSprite(RenderPipelines.GUI_TEXTURED, SMALL, x, y, 9, 9);
            default -> Parchment.ring(g, x + 1, y + 1, 7, 0xFF9C8460);
        }
    }

    private void scrollbar(GuiGraphicsExtractor g, int x, int y, int height, float scroll, int content) {
        if (content <= height) return;
        int thumb = Math.max(10, height * height / content);
        int at = y + Math.round((height - thumb) * scroll / (content - height));
        g.fill(x, y, x + 2, y + height, 0x22000000);
        g.fill(x, at, x + 2, at + thumb, 0xAA7A5A28);
    }

    private void detail(GuiGraphicsExtractor g, int mx, int my) {
        Parchment.paper(g, detailX, bodyTop, detailW, bodyBottom - bodyTop);
        Quest quest = quest();
        if (quest == null) return;
        int viewBottom = bodyBottom - FOOT;
        g.enableScissor(detailX + 3, bodyTop + 3, detailX + detailW - 3, viewBottom);
        int end = Detail.draw(this, g, quest, detailX + 10, bodyTop + 8 - Math.round(detailScroll), detailW - 20, mx, my);
        g.disableScissor();
        detailHeight = end + Math.round(detailScroll) - bodyTop;
        detailGoal = Math.clamp(detailGoal, 0, Math.max(0, detailHeight - (viewBottom - bodyTop)));
        scrollbar(g, detailX + detailW - 4, bodyTop + 3, viewBottom - bodyTop - 3, detailScroll, detailHeight);
        buttons(g, quest, mx, my, viewBottom);
    }

    private void buttons(GuiGraphicsExtractor g, Quest quest, int mx, int my, int y) {
        Progress progress = Progress.now();
        boolean tracked = progress.pinned(quest.id()), done = progress.status(quest.id()) == Progress.Status.DONE;
        g.fill(detailX + 6, y + 1, detailX + detailW - 6, y + 2, 0x44604020);
        int bw = (detailW - 20) / 2;
        if (!done) button(g, detailX + 8, y + 4, bw, tracked ? "islet.quests.unpin" : "islet.quests.pin", mx, my, () -> progress.togglePin(quest.id()), true);
        else g.blitSprite(RenderPipelines.GUI_TEXTURED, CHECK, detailX + 3 + bw / 2, y + 7, 10, 10);
        button(g, detailX + 8 + bw + 4, y + 4, bw, done ? "islet.quests.undo" : "islet.quests.markDone", mx, my, () -> {
            if (done) progress.reset(quest.id());
            else {
                progress.state(quest.id()).manual = true;
                progress.finish(quest.id());
            }
        }, false);
    }

    private void button(GuiGraphicsExtractor g, int x, int y, int bw, String key, int mx, int my, Runnable run, boolean main) {
        boolean hover = mx >= x && mx < x + bw && my >= y && my < y + 16;
        Parchment.button(g, x, y, bw, 16, hover, main);
        Component label = Component.translatable(key);
        float scale = Math.min(1, (float) (bw - 6) / Math.max(1, font.width(label)));
        g.pose().pushMatrix();
        g.pose().translate(x + bw / 2f, y + 8);
        g.pose().scale(scale, scale);
        g.centeredText(font, label, 0, -4, main ? 0xFFFFE6A8 : 0xFFE8D4B0);
        g.pose().popMatrix();
        if (hover) tip(Component.translatable(main ? "islet.quests.pin.tip" : "islet.quests.local"), mx, my);
        hits.add(new Hit(x, y, bw, 16, run));
    }

    //the detail drawing asks for these
    Font font() {
        return font;
    }

    void click(int x, int y, int cw, int ch, Runnable run) {
        int start = Math.max(bodyTop + 3, y), end = Math.min(bodyBottom - FOOT, y + ch);
        if (start < end) hits.add(new Hit(x, start, cw, end - start, run));
    }

    void tip(Component text, int x, int y) {
        tooltip = text;
        tipX = x;
        tipY = y;
    }

    void tipItem(ItemStack stack, int x, int y) {
        if (y < bodyTop + 3 || y >= bodyBottom - FOOT) return;
        tooltipStack = stack;
        tipX = x;
        tipY = y;
    }

    ItemStack icon(String token) {
        ItemStack found = icons.get(token);
        if (found != null) return found;
        ItemStack stack = token.contains(":") && !Items.loaded() ? ItemStack.EMPTY : Items.stack(token);
        if (Items.loaded()) icons.put(token, stack);
        return stack;
    }

    private static int rowHeight(List<FormattedCharSequence> lines, boolean compact) {
        return 3 + lines.size() * 9 + (compact ? 3 : 12);
    }

    //the longest category name in one line, the column grows to fit it up to a limit
    private int widest() {
        int most = font.width(Component.translatable("islet.quests.category.all").getString() + stretch);
        for (String id : Catalog.categories()) most = Math.max(most, font.width(Component.translatable("islet.quests.category." + id).getString() + stretch));
        return most;
    }

    List<FormattedCharSequence> wrap(String text, int width) {
        return font.split(Words.line(Component.literal(text)), width);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
        if (super.mouseClicked(event, doubled)) return true;
        if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) return false;
        search.setFocused(false);
        for (int i = hits.size() - 1; i >= 0; i--) {
            if (hits.get(i).at(event.x(), event.y())) {
                hits.get(i).run().run();
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        if (finder || x >= listX && x < listX + listW) listGoal -= (float) scrollY * ROW * 1.5f;
        else if (x >= detailX) detailGoal -= (float) scrollY * 24;
        clampScroll();
        detailGoal = Math.max(0, detailGoal);
        return true;
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        if (!search.isFocused() && Character.isLetterOrDigit(event.codepoint())) {
            search.setFocused(true);
            setFocused(search);
        }
        return super.charTyped(event);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int key = event.key();
        if (finder && key == InputConstants.KEY_RETURN && !npcs.isEmpty()) {
            locate(npcs.get(cursor));
            return true;
        }
        if (search.isFocused()) {
            if (key == InputConstants.KEY_ESCAPE) search.setFocused(false);
            else if (key == InputConstants.KEY_RETURN || key == InputConstants.KEY_DOWN) search.setFocused(false);
            else return search.keyPressed(event);
            return true;
        }
        if (key == InputConstants.KEY_DOWN || key == InputConstants.KEY_UP) {
            move(key == InputConstants.KEY_DOWN ? 1 : -1);
            return true;
        }
        if (!finder && (key == InputConstants.KEY_LEFT || key == InputConstants.KEY_RIGHT)) {
            List<String> ids = new ArrayList<>(List.of(ALL));
            ids.addAll(Catalog.categories());
            int at = Math.floorMod(ids.indexOf(category) + (key == InputConstants.KEY_RIGHT ? 1 : -1), ids.size());
            setCategory(ids.get(at));
            return true;
        }
        if (key == InputConstants.KEY_RETURN && quest() != null) {
            Progress progress = Progress.now();
            progress.togglePin(selected);
            return true;
        }
        return super.keyPressed(event);
    }

    private void move(int by) {
        int size = finder ? npcs.size() : shown.size();
        if (size == 0) return;
        int at = Math.clamp((finder ? cursor : indexOf(selected)) + by, 0, size - 1);
        if (finder) cursor = at;
        else select(shown.get(at).id());
        float y = at * ROW;
        if (y < listGoal) listGoal = y;
        else if (y + ROW > listGoal + bodyBottom - bodyTop) listGoal = y + ROW - (bodyBottom - bodyTop);
        clampScroll();
    }

    @Override
    public void added() {
        Words.reading(true);
    }

    @Override
    public void removed() {
        Words.reading(false);
    }

    @Override
    public void onClose() {
        Progress.now().save();
        boolean closed = parent instanceof AbstractContainerScreen<?> old && (minecraft.player == null || minecraft.player.containerMenu != old.getMenu());
        minecraft.gui.setScreen(closed ? null : parent);
    }
}
