package dylan.islet.guide;

import com.mojang.blaze3d.platform.InputConstants;
import dylan.islet.SkyItem;
import dylan.islet.guide.Search.Kind;
import dylan.islet.items.Items;
import dylan.islet.ui.Ui;
import dylan.islet.words.Words;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;
import java.util.function.IntFunction;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ConfirmLinkScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

//the encyclopedia: a search bar, the table of contents, and the page you are reading
public class GuideScreen extends Screen {
    private static final int HEADER = 18, SMALL = 480, STEP = 36, RESULTS = 200;

    private record Button(int x, int y, int w, int h, Component label, Runnable run, boolean on) {
    }

    private final Screen parent;
    private final String query;
    private final Progress progress = Progress.load();
    private final Nav nav = new Nav();
    private final Toc toc = new Toc();
    private final List<Button> buttons = new ArrayList<>();
    private static final List<String> METHODS = List.of("", "shop", "drops", "forge", "trade", "upgrade", "bazaar", "catacombs", "slayer", "skymart", "mining", "activity", "brew", "fishing", "prestige", "fire", "taylor", "seasonal");
    private static final List<String> GROUPS = List.of("", "weapons", "armor", "equipment", "tools", "accessories", "pets", "cosmetics", "other");
    private Search.Filters filters = new Search.Filters();
    private String picker = "";
    private int page, total;

    private Book book;
    private EditBox search;
    private View view;
    private Rows results;
    private int px, py, pw, ph, bodyY, bodyH, tocW, contentX, contentW, colW, top, bottom;
    private boolean tocOpen, dragging, icons, translated;
    private float scroll, target;
    private long last;
    private String shown = "";
    private int shownWidth, words;

    public GuideScreen(Screen parent, String words) {
        super(L.c("title"));
        this.parent = parent;
        query = words;
        progress.look(net.minecraft.client.Minecraft.getInstance());
    }

    @Override
    protected void init() {
        dragging = false;
        search = new EditBox(font, 0, 0, 100, HEADER - 2, L.c("search"));
        search.setHint(L.c("search"));
        search.setMaxLength(60);
        search.setResponder(this::typed);
        addRenderableWidget(search);
        layout();
        if (book != null) {
            syncSearch();
            relayout();
        }
    }

    private void layout() {
        int pad = width < SMALL ? 3 : 8;
        pw = Math.min(680, width - pad * 2);
        px = (width - pw) / 2;
        py = pad;
        ph = height - pad * 2;
        bodyY = py + HEADER + 10;
        bodyH = ph - HEADER - 14;
        boolean narrow = width < SMALL;
        tocW = narrow ? (tocOpen ? pw - 12 : 0) : Math.clamp(pw / 4, 120, 170);
        contentX = narrow ? px + 6 : px + 6 + tocW + 6;
        contentW = px + pw - 6 - contentX;
        colW = Math.min(contentW - 16, 454);
        top = bodyY + 2;
        bottom = bodyY + bodyH - 2;
        int x = px + 6, y = py + 5;
        buttons.clear();
        if (narrow) {
            buttons.add(new Button(x, y, HEADER, HEADER, Component.literal("="), () -> {
                tocOpen = !tocOpen;
                layout();
                relayout();
            }, tocOpen));
            x += HEADER + 2;
        }
        buttons.add(new Button(x, y, HEADER, HEADER, Component.literal("<"), this::goBack, false));
        buttons.add(new Button(x + HEADER + 2, y, HEADER, HEADER, Component.literal(">"), this::goForward, false));
        int home = font.width(L.c("home")) + 10;
        buttons.add(new Button(x + 2 * HEADER + 4, y, home, HEADER, L.c("home"), () -> open("home"), false));
        int boxX = x + 2 * HEADER + home + 8;
        int browse = font.width(L.c("browse")) + 12;
        buttons.add(new Button(boxX, y, browse, HEADER, L.c("browse"), this::browse, false));
        boxX += browse + 4;
        search.setX(boxX);
        search.setY(y + 1);
        search.setWidth(Math.max(60, px + pw - 6 - boxX));
    }

    private void browse() {
        if (!Nav.isSearch(nav.now.go())) open("search:");
        setFocused(search);
        search.setFocused(true);
    }

    //first frame with the data: opens where you were, or at the words from the command
    private void ready() {
        book.search().refresh();
        if (!search.getValue().isBlank()) typed(search.getValue());
        else if (query.startsWith("item:") && book.lib().items.containsKey(query.substring(5))) open(query);
        else if (query.isBlank()) {
            String go = progress.last.isEmpty() ? "home" : progress.last;
            if (go.startsWith("page:") && book.doc().find(go.substring(5)) == null) go = "home";
            nav.go(go, "");
            nav.scrolled(progress.scroll);
            afterMove();
        } else {
            setFocused(search);
            search.setValue(query);
        }
    }

    private void typed(String text) {
        if (book == null) return;
        if (!Nav.isSearch(nav.now.go())) nav.scrolled((int) target);
        if (tocOpen) {
            tocOpen = false;
            layout();
        }
        page = 0;
        picker = "";
        nav.go("search:" + text, "");
        scroll = target = nav.now.scroll();
        relayout();
    }

    private void runSearch() {
        String query = nav.now.go().substring(7);
        List<Rows.Row> rows = new ArrayList<>();
        List<Search.Hit> hits = book.search().find(query, filters);
        total = hits.size();
        page = Math.clamp(page, 0, Math.max(0, (total - 1) / RESULTS));
        for (int i = page * RESULTS; i < Math.min(total, (page + 1) * RESULTS); i++) rows.add(row(hits.get(i).entry(), query));
        int selected = results != null && shown.equals(nav.now.go()) ? results.selected : 0;
        results = new Rows(font, rows, colW);
        results.selected = rows.isEmpty() ? -1 : Math.clamp(selected, 0, rows.size() - 1);
    }

    private Rows.Row row(Search.Entry entry, String query) {
        Library lib = book.lib();
        Doc doc = book.doc();
        switch (entry.kind()) {
            case ITEM, MOB -> {
                Info info = lib.items.get(entry.ref());
                String kind = entry.kind() == Kind.MOB ? L.p("item.mob") : SkyItem.Rarity.values()[info.rarity].name().replace('_', ' ') + " " + info.kind;
                String desc = L.t("dash", kind.trim(), doc.journey.get(Math.clamp(info.stage, 0, doc.journey.size() - 1)).title());
                if (lib.sources.has(info.id, "crafting")) desc = L.t("dash", L.c("craftable"), desc);
                return new Rows.Row(info.id, info.name, desc, entry.go(), color(info), false);
            }
            case NPC -> {
                Info info = lib.items.get(entry.ref());
                return new Rows.Row(info.id, info.name, L.t("dash", L.c("item.npc"), Place.of(lib, info)), entry.go(), Look.BOLD, false);
            }
            case PAGE -> {
                Doc.Page page = doc.pages.get(entry.ref());
                Doc.Chapter chapter = doc.chapters.get(page.chapter());
                return new Rows.Row(chapter.icon(), page.title(), L.t("trail", L.c(chapter.journey() ? "part.journey" : "part.systems"), chapter.title()), entry.go(), Look.LINK, false);
            }
            default -> {
                Doc.Page page = doc.pages.get(entry.ref());
                Doc.Chapter chapter = doc.chapters.get(page.chapter());
                String[] tokens = Search.words(query);
                return new Rows.Row(chapter.icon(), snippet(entry.body(), tokens.length == 0 ? "" : tokens[0]), L.t("trail", page.title(), chapter.title()), entry.go() + "|" + (tokens.length == 0 ? "" : tokens[0]), Look.TEXT, false);
            }
        }
    }

    private static int color(Info info) {
        return info.rarity == 0 ? Look.BOLD : SkyItem.Rarity.values()[info.rarity].color | 0xFF000000;
    }

    private static String snippet(String body, String token) {
        int at = token.isEmpty() ? 0 : Math.max(0, body.toLowerCase(java.util.Locale.ROOT).indexOf(token));
        int from = Math.max(0, at - 30);
        String cut = body.substring(from, Math.min(body.length(), from + 110));
        return (from > 0 ? "..." : "") + cut;
    }

    //the page for the current place, laid out for the width. runs when the place or the size changes
    private void relayout() {
        if (book == null) return;
        String go = nav.now.go();
        words = Words.version();
        icons = Items.loaded();
        translated = book.search().translated();
        shownWidth = colW;
        if (Nav.isSearch(go)) {
            runSearch();
            view = new View(List.of(results));
        } else {
            results = null;
            view = Pages.of(font, book, progress, go, colW);
            Doc.Page page = go.startsWith("page:") ? book.doc().find(go.substring(5)) : null;
            if (page != null) progress.visited.add(page.id());
            progress.last = go;
        }
        shown = go;
        toc.build(font, book, progress, Nav.isSearch(go) ? "" : go, tocW);
        int at = toc.where(go);
        if (at >= 0 && (at < toc.scroll || at > toc.scroll + bodyH - 30)) toc.scroll = Math.max(0, at - bodyH / 3);
        toc.scroll = Math.min(toc.scroll, Math.max(0, toc.height() - bodyH));
        clamp();
    }

    private void syncSearch() {
        boolean searching = Nav.isSearch(nav.now.go());
        search.setResponder(text -> { });
        search.setValue(searching ? nav.now.go().substring(7) : "");
        search.setResponder(this::typed);
        setFocused(searching ? search : null);
    }

    private void open(String go) {
        String find = "";
        int bar = go.indexOf('|');
        if (bar >= 0) {
            find = go.substring(bar + 1);
            go = go.substring(0, bar);
        }
        nav.scrolled((int) target);
        nav.go(go, find);
        afterMove();
        scroll = target = find.isEmpty() ? 0 : Math.max(0, view.find(find) - 24);
        clamp();
    }

    //for tests: jumps to a place
    public void show(String go) {
        open(go);
    }

    //for tests: types into the search box
    public void look(String text) {
        search.setValue(text);
    }

    private void goBack() {
        if (!nav.canBack()) return;
        nav.scrolled((int) target);
        nav.back();
        afterMove();
    }

    private void goForward() {
        if (!nav.canForward()) return;
        nav.scrolled((int) target);
        nav.forward();
        afterMove();
    }

    private void afterMove() {
        picker = "";
        if (tocOpen) {
            tocOpen = false;
            layout();
        }
        syncSearch();
        scroll = target = nav.now.scroll();
        relayout();
    }

    @Override
    public void tick() {
        if (book == null) {
            book = Guide.book();
            if (book != null) ready();
        } else if (words != Words.version() || icons != Items.loaded() || translated != book.search().translated()) {
            book.search().refresh();
            relayout();
        }
    }

    private void clamp() {
        int most = Math.max(0, (view == null ? 0 : view.height) - (bottom - top));
        target = Math.clamp(target, 0, most);
        scroll = Math.clamp(scroll, 0, most);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float a) {
        Ui.panel(g, px, py, pw, ph);
        if (book == null) {
            loading(g);
            return;
        }
        if (shownWidth != colW || view == null) relayout();
        smooth();
        Paint p = new Paint();
        p.g = g;
        p.font = font;
        p.mx = mx;
        p.my = my;
        for (Button button : buttons) drawButton(g, button, mx, my);
        search.extractRenderState(g, mx, my, a);

        if (tocW > 0) {
            g.fill(px + 6, bodyY, px + 6 + tocW, bodyY + bodyH, Look.BACK);
            p.top = bodyY;
            p.bottom = bodyY + bodyH;
            toc.draw(p, px + 6, bodyY, tocW, bodyH);
        }
        if (!(width < SMALL && tocOpen)) content(g, p, mx, my);
        tooltip(g, mx, my);
    }

    private void smooth() {
        long now = System.currentTimeMillis();
        long dt = Math.min(100, now - last);
        last = now;
        scroll += (target - scroll) * (1 - (float) Math.exp(-dt / 55f));
        if (Math.abs(target - scroll) < 0.4f) scroll = target;
    }

    private void loading(GuiGraphicsExtractor g) {
        Component text = Guide.failed() ? L.c("failed") : L.c("loading", ".".repeat((int) (System.currentTimeMillis() / 400 % 4)));
        g.centeredText(font, text, width / 2, height / 2 - 4, Guide.failed() ? Look.WARN : Look.TEXT);
    }

    private void content(GuiGraphicsExtractor g, Paint p, int mx, int my) {
        g.fill(contentX, bodyY, contentX + contentW, bodyY + bodyH, Look.BACK);
        int filterH = 0;
        if (Nav.isSearch(nav.now.go())) filterH = filters(g, mx, my);
        top = bodyY + 2 + filterH;
        bottom = bodyY + bodyH - 2;
        clamp();
        p.top = top;
        p.bottom = bottom;
        g.enableScissor(contentX, top, contentX + contentW, bottom);
        view.draw(p, contentX + (contentW - colW) / 2, top - Math.round(scroll) + 8);
        g.disableScissor();
        scrollbar(g);
        if (Nav.isSearch(nav.now.go()) && results != null && results.count() == 0) g.text(font, L.c("nothing"), contentX + 12, top + 8, Look.DIM, false);
    }

    private void scrollbar(GuiGraphicsExtractor g) {
        int total = view.height, visible = bottom - top;
        if (total <= visible) return;
        int x = contentX + contentW - 5;
        g.fill(x, top, x + 3, bottom, Look.RAISED);
        int thumb = Math.max(16, visible * visible / total);
        int y = top + (int) ((visible - thumb) * (scroll / (float) (total - visible)));
        g.fill(x, y, x + 3, y + thumb, dragging ? Look.HEAD : Look.DIM);
    }

    private final List<Button> chips = new ArrayList<>();

    //All selectors share the same wrapping row, including the chooser on narrow windows.
    private int chipX, chipY;

    private void chip(Component label, boolean on, Runnable run) {
        int w = Math.min(contentW - 12, font.width(label) + 10);
        if (chipX + w > contentX + contentW - 6) nextRow();
        chips.add(new Button(chipX, chipY, w, 14, label, run, on));
        chipX += w + 3;
    }

    private void nextRow() {
        chipX = contentX + 6;
        chipY += 17;
    }

    private void choices(String key, int selected, int count, IntFunction<Component> label, IntConsumer select) {
        if (!picker.equals(key)) {
            chip(label.apply(selected), selected != 0, () -> picker = key);
            return;
        }
        chip(label.apply(selected), true, () -> picker = "");
        options = () -> {
            nextRow();
            for (int i = 0; i < count; i++) {
                int choice = i;
                chip(label.apply(i), i == selected, () -> {
                    select.accept(choice);
                    if (!key.equals("stage")) filters.kind = Kind.ITEM;
                    refresh(0);
                });
            }
        };
    }

    private Runnable options;

    private int filters(GuiGraphicsExtractor g, int mx, int my) {
        chips.clear();
        chipX = contentX + 6;
        chipY = bodyY + 3;
        options = null;
        chip(L.c("all"), filters.kind == null && filters.stage < 0, () -> {
            filters = new Search.Filters();
            refresh(0);
        });
        for (Kind kind : Kind.values()) {
            chip(L.c("kind." + kind.name().toLowerCase(java.util.Locale.ROOT)), filters.kind == kind, () -> {
                if (kind != Kind.ITEM) {
                    int stage = filters.stage;
                    filters = new Search.Filters();
                    filters.stage = stage;
                }
                filters.kind = kind;
                refresh(0);
            });
        }
        nextRow();
        choices("stage", filters.stage + 1, book.doc().journey.size() + 1,
            i -> i == 0 ? L.c("stage.any") : Component.literal(Markup.plain(book.doc().journey.get(i - 1).title())), i -> filters.stage = i - 1);
        if (filters.kind == null || filters.kind == Kind.ITEM) {
            for (int flag : List.of(1, -1)) chip(L.c(flag == 1 ? "craftable" : "uncraftable"), filters.craft == flag, () -> {
                filters.kind = Kind.ITEM;
                filters.craft = filters.craft == flag ? 0 : flag;
                refresh(0);
            });
            choices("method", METHODS.indexOf(filters.method), METHODS.size(),
                i -> L.c(i == 0 ? "anySource" : "method." + METHODS.get(i)), i -> filters.method = METHODS.get(i));
            choices("group", GROUPS.indexOf(filters.group), GROUPS.size(),
                i -> L.c(i == 0 ? "anyGroup" : "group." + GROUPS.get(i)), i -> filters.group = GROUPS.get(i));
            choices("rarity", filters.rarity + 1, SkyItem.Rarity.values().length + 1,
                i -> i == 0 ? L.c("anyRarity") : Component.literal(Words.text(SkyItem.Rarity.values()[i - 1].name().replace('_', ' '))), i -> filters.rarity = i - 1);
        }
        if (options != null) options.run();
        else if (total > 0) {
            if (page > 0) chip(Component.literal("<"), false, () -> refresh(page - 1));
            String range = total <= RESULTS ? String.valueOf(total) : (page * RESULTS + 1) + "-" + Math.min(total, (page + 1) * RESULTS) + "/" + total;
            chip(Component.literal(range), false, () -> refresh(0));
            if (total > (page + 1) * RESULTS) chip(Component.literal(">"), false, () -> refresh(page + 1));
        }
        for (Button chip : chips) drawButton(g, chip, mx, my);
        return Math.min(bodyH - 8, chipY + 17 - bodyY);
    }

    private void refresh(int toPage) {
        picker = "";
        page = toPage;
        results = null;
        target = scroll = 0;
        relayout();
    }

    private void drawButton(GuiGraphicsExtractor g, Button b, int mx, int my) {
        boolean hover = mx >= b.x && my >= b.y && mx < b.x + b.w && my < b.y + b.h;
        g.fill(b.x, b.y, b.x + b.w, b.y + b.h, b.on ? 0xFF3A4A70 : hover ? Look.RAISED_HOVER : Look.RAISED);
        g.outline(b.x, b.y, b.w, b.h, hover ? Look.HEAD : Look.LINE);
        g.text(font, b.label, b.x + (b.w - font.width(b.label)) / 2, b.y + (b.h - 8) / 2, hover || b.on ? Look.BOLD : Look.TEXT, false);
    }

    private Hot hot(int mx, int my) {
        if (view == null || mx < contentX || mx >= contentX + contentW || my < top || my >= bottom || (width < SMALL && tocOpen)) return null;
        int lx = mx - contentX - (contentW - colW) / 2, ly = my - (top - Math.round(scroll) + 8);
        return view.at(lx, ly, new int[2]);
    }

    private void tooltip(GuiGraphicsExtractor g, int mx, int my) {
        Hot hot = hot(mx, my);
        if (hot == null || hot.tip().isEmpty()) return;
        var stack = Icons.of(hot.tip());
        if (stack.isEmpty()) return;
        g.setComponentTooltipForNextFrame(font, Screen.getTooltipFromItem(minecraft, stack), mx, my);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        int mx = (int) event.x(), my = (int) event.y();
        if (book == null || event.button() != InputConstants.MOUSE_BUTTON_LEFT) return false;
        for (Button b : buttons) {
            if (mx >= b.x && my >= b.y && mx < b.x + b.w && my < b.y + b.h) {
                b.run.run();
                return true;
            }
        }
        if (super.mouseClicked(event, doubleClick)) return true;
        for (Button b : chips) {
            if (!tocOpen && mx >= b.x && my >= b.y && mx < b.x + b.w && my < b.y + b.h && Nav.isSearch(nav.now.go())) {
                b.run.run();
                return true;
            }
        }
        if (tocW > 0 && mx >= px + 6 && mx < px + 6 + tocW && my >= bodyY && my < bodyY + bodyH) {
            String go = toc.at(my - bodyY);
            if (go != null) {
                if (width < SMALL) {
                    tocOpen = false;
                    layout();
                }
                open(go);
            }
            return true;
        }
        if (view != null && mx >= contentX + contentW - 9 && mx < contentX + contentW && my >= top && my < bottom && view.height > bottom - top) {
            dragging = true;
            drag(my);
            return true;
        }
        Hot hot = hot(mx, my);
        if (hot != null && !hot.go().isEmpty()) {
            go(hot.go());
            return true;
        }
        return false;
    }

    private void go(String go) {
        if (go.startsWith("url:")) {
            ConfirmLinkScreen.confirmLinkNow(this, URI.create(go.substring(4)));
            return;
        }
        if (go.startsWith("locate:")) {
            dylan.islet.quests.Current.locate(NpcPage.target(book.lib().items.get(go.substring(7))));
            relayout();
            return;
        }
        open(go);
    }

    private void drag(int my) {
        int visible = bottom - top, total = view.height;
        int thumb = Math.max(16, visible * visible / total);
        float part = Math.clamp((my - top - thumb / 2f) / (float) (visible - thumb), 0, 1);
        target = part * (total - visible);
        scroll = target;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (!dragging) return super.mouseDragged(event, dx, dy);
        drag((int) event.y());
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        dragging = false;
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double sx, double sy) {
        if (book == null) return false;
        if (tocW > 0 && x >= px + 6 && x < px + 6 + tocW) {
            toc.scroll = Math.clamp(toc.scroll - (int) (sy * STEP), 0, Math.max(0, toc.height() - bodyH));
            return true;
        }
        target = target - (float) sy * STEP;
        clamp();
        return true;
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        if (!search.isFocused() && event.codepoint() > 31) {
            search.setFocused(true);
            setFocused(search);
        }
        return super.charTyped(event);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int key = event.input();
        if (key == InputConstants.KEY_ESCAPE) {
            if (tocOpen) {
                tocOpen = false;
                layout();
                relayout();
                return true;
            }
            if (!picker.isEmpty()) {
                picker = "";
                return true;
            }
            if (Nav.isSearch(nav.now.go())) {
                nav.leaveSearch();
                afterMove();
                return true;
            }
            onClose();
            return true;
        }
        if (key == InputConstants.KEY_F && event.hasControlDown()) {
            if (book != null) browse();
            return true;
        }
        if (event.hasAltDown() && key == InputConstants.KEY_LEFT) {
            goBack();
            return true;
        }
        if (event.hasAltDown() && key == InputConstants.KEY_RIGHT) {
            goForward();
            return true;
        }
        if (book != null && move(event, key)) return true;
        return super.keyPressed(event);
    }

    //arrows pick a search result when there are some, and scroll the page otherwise
    private boolean move(KeyEvent event, int key) {
        boolean listing = Nav.isSearch(nav.now.go()) && results != null && results.count() > 0;
        int page = bottom - top - 24;
        if (listing && (key == InputConstants.KEY_DOWN || key == InputConstants.KEY_UP)) {
            int next = Math.clamp(results.selected + (key == InputConstants.KEY_DOWN ? 1 : -1), 0, results.count() - 1);
            results.selected = next;
            if (results.top(next) < target) target = results.top(next);
            else if (results.top(next) + Rows.ROW > target + bottom - top - 8) target = results.top(next) + Rows.ROW - (bottom - top) + 8;
            clamp();
            return true;
        }
        if (listing && event.isConfirmation()) {
            Rows.Row row = results.row(results.selected);
            if (row != null) go(row.go());
            return true;
        }
        if (key == InputConstants.KEY_PAGEDOWN) target += page;
        else if (key == InputConstants.KEY_PAGEUP) target -= page;
        else if (key == InputConstants.KEY_DOWN) target += 24;
        else if (key == InputConstants.KEY_UP) target -= 24;
        else if (!search.isFocused() && key == InputConstants.KEY_HOME) target = 0;
        else if (!search.isFocused() && key == InputConstants.KEY_END) target = Integer.MAX_VALUE;
        else return false;
        clamp();
        return true;
    }

    @Override
    public void added() {
        Words.reading(true);
    }

    @Override
    public void removed() {
        Words.reading(false);
        if (book == null) return;
        progress.scroll = (int) target;
        if (Nav.isSearch(nav.now.go())) progress.scroll = 0;
        progress.save();
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
