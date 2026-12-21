package dylan.islet.coop;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.NativeImage;
import dylan.islet.coop.local.Languages;
import dylan.islet.textures.Icon;
import dylan.islet.ui.Ender;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.function.Consumer;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.component.ResolvableProfile;

//the co-op chat, your messages on the right and everybody elses with their face on the left
public class CoopScreen extends Screen {
    private static final int WIDTH = 300;
    private static final int PAD = 10;
    private static final int HEAD = 28;
    private static final int FOOT = 30;
    private static final int STRIP = 46; //the code and who to send it to
    private static final int WRAP = 180;
    private static final int PICTURE = 110; //the tallest one in the chat
    private static final int PANEL = 66; //where you pick one
    private static final int COLUMNS = 12;
    private static final int COUNT = 19;
    private static final int RECENT = 4;
    private static final int FACE = 16;
    private static final int GROUP = 300_000; //ms between messages that still belong together
    private static final float SMALL = 0.75f;
    private static final int MINE = 0xF01E5E59;
    private static final int THEIRS = 0xF0321D57;
    private static final int PINK = 0xFFFF8AD0;
    private static final int TEAL = 0xFF5FE0C8;

    private record Button(Component label, boolean yes, int x, int y, int width, Runnable run) {
        boolean over(double mx, double my) {
            return mx >= x && mx < x + width && my >= y && my < y + Ender.BUTTON;
        }
    }

    //something to click that isnt a button
    private record Hot(int x, int y, int width, int height, Consumer<MouseButtonEvent> run) {
    }

    //a bubble, or a line in the middle when line is null
    private record Item(Line line, String middle, List<FormattedCharSequence> text, List<FormattedCharSequence> original, boolean first, int y, int height) {
        float scale() {
            return Math.min(1, Math.min((float) WRAP / line.wide, (float) PICTURE / line.high));
        }

        int wide() {
            return !line.picture() ? 0 : line.gone ? 130 : Math.max(8, Math.round(line.wide * scale()));
        }

        int high() {
            return !line.picture() ? 0 : line.gone ? 24 : Math.max(8, Math.round(line.high * scale()));
        }

        //how tall the bubble is
        int bubble() {
            return (line.picture() ? high() + 6 : 5) + text.size() * 10 + (line.picture() && !text.isEmpty() ? 2 : 0) + (original.isEmpty() ? 0 : original.size() * 8 + 2);
        }
    }

    private record Split(String shown, List<FormattedCharSequence> text, List<FormattedCharSequence> original) {
    }

    private final Map<Line, Split> splits = new IdentityHashMap<>();
    private final List<Button> buttons = new ArrayList<>();
    private final List<Hot> hots = new ArrayList<>();
    private Button save;
    private Button playback;
    private List<Item> items = List.of();
    private EditBox box;
    private Component hint; //the box hides its own while you can type in it
    private String typed = "";
    private boolean inviting;
    private boolean leaving; //asks once more
    private boolean copied;
    private int copiedUntil;
    private boolean emojis;
    private int selected;
    private List<String> history = List.of();
    private int recall = -1;
    private String draft = "";
    private boolean picking;
    private CompletableFuture<Pictures.Attachment> opening;
    private Pictures.Attachment attached;
    private Pictures.Shown preview;
    private String error;
    private List<Path> recent = List.of();
    private Line zoomed;
    private String saveLabel;
    private int tall;
    private int left;
    private int top;
    private int content;
    private double scroll; //from the bottom
    private int age;

    public CoopScreen() {
        super(Component.translatable("islet.coop.title"));
    }

    //comes back with the screenshot it went away for
    private CoopScreen(String typed, NativeImage shot) {
        this();
        this.typed = typed;
        attach(Pictures.screenshot(shot));
        shot.close();
    }

    @Override
    protected void init() {
        tall = Math.clamp(height - 24, 150, 260);
        left = (width - WIDTH) / 2;
        top = (height - tall) / 2;
        boolean in = Coop.room() != null;
        int y = in ? tall - 22 : tall - 46;
        hint = Component.translatable(in ? "islet.coop.write" : "islet.coop.code");
        int wide = in ? composerWidth() - COUNT - 10 : WIDTH - PAD * 2 - 60;
        box = new EditBox(in ? Emoji.input(font) : font, left + PAD + 5, top + y, wide, 12, hint);
        box.setBordered(false);
        box.setMaxLength(in ? Line.LONGEST : 40);
        box.setValue(typed);
        box.setResponder(this::edit);
        addRenderableWidget(box);
        setInitialFocus(box);
        Coop.read();
    }

    private void edit(String text) {
        if (text.equals(typed)) return;
        typed = text;
        int cursor = box.getCursorPosition();
        if (Coop.room() == null || cursor == 0 || text.indexOf(':') < 0) return;
        String before = Emoji.expand(text.substring(0, cursor));
        if (before.length() == cursor) return;
        box.setValue(before + text.substring(cursor));
        box.moveCursorTo(before.length(), false);
    }

    private void attach(CompletableFuture<Pictures.Attachment> image) {
        detach();
        emojis = false;
        picking = true;
        opening = image;
    }

    private void detach() {
        if (opening != null) opening.cancel(false);
        if (preview != null) preview.close();
        opening = null;
        preview = null;
        attached = null;
        error = null;
    }

    @Override
    public void removed() {
        detach();
        Pictures.clear();
    }

    //closes the chat for a moment, so only the game is on it
    private void shoot() {
        String text = typed;
        Room room = Coop.room();
        var level = minecraft.level;
        minecraft.gui.setScreen(null);
        Coop.soon(2, () -> {
            if (minecraft.level != level || minecraft.gui.screen() != null || room != Coop.room()) return;
            Screenshot.takeScreenshot(minecraft.gameRenderer.mainRenderTarget(), shot -> minecraft.execute(() -> {
                if (minecraft.level == level && minecraft.gui.screen() == null && room == Coop.room()) minecraft.gui.setScreen(new CoopScreen(text, shot));
                else shot.close();
            }));
        });
    }

    @Override
    public void onFilesDrop(List<Path> files) {
        if (Coop.room() != null && !files.isEmpty()) attach(Pictures.open(files.getFirst()));
    }

    private void again() {
        detach();
        picking = emojis = false;
        recall = -1;
        history = List.of();
        draft = "";
        splits.clear();
        typed = "";
        inviting = leaving = copied = false;
        rebuildWidgets();
    }

    @Override
    public void tick() {
        age++;
        if (opening == null || !opening.isDone()) return;
        try {
            attached = opening.join();
            preview = new Pictures.Shown(CompletableFuture.completedFuture(attached.preview()), new Pictures.Playback());
        } catch (CompletionException e) {
            error = e.getCause() instanceof Frames.TooLarge ? "tooLarge" : "badPicture";
        }
        opening = null;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float a) {
        g.fill(0, 0, width, height, 0x70000000);
        Coop.read();
        buttons.clear();
        hots.clear();
        g.pose().pushMatrix();
        g.pose().translate(left, top);
        Ender.back(g, WIDTH, tall, age + a);
        g.text(font, title, PAD + 2, 11, Ender.TEXT, true);
        if (Coop.room() == null) lobby(g);
        else room(g, mx - left, my - top);
        Ender.frame(g, WIDTH, tall);
        for (Button button : buttons) Ender.button(g, font, button.label(), button.x(), button.y(), button.width(), button.yes(), button.over(mx - left, my - top));
        g.pose().popMatrix();
    }

    private Button button(String name, boolean yes, int x, int y, Runnable run) {
        Component label = Component.translatable("islet.coop." + name);
        Button button = new Button(label, yes, x, y, font.width(label) + 14, run);
        buttons.add(button);
        return button;
    }

    private int widthOf(String name) {
        return font.width(Component.translatable("islet.coop." + name)) + 14;
    }

    //without a code you can make a chat or go to the one a friend made
    private void lobby(GuiGraphicsExtractor g) {
        int y = HEAD + 6;
        for (String part : new String[] {"about", "aboutCode", "aboutServices"}) {
            for (FormattedCharSequence line : font.split(Component.translatable("islet.coop." + part), WIDTH - PAD * 2 - 4)) {
                g.text(font, line, PAD + 2, y, part.equals("aboutServices") ? Ender.FAINT : Ender.TEXT, true);
                y += 10;
            }
            y += 6;
        }
        button("make", true, (WIDTH - widthOf("make")) / 2, tall - 74, () -> {
            Coop.make();
            again();
            inviting = true;
        });
        field(g, tall - 50, WIDTH - PAD * 2 - 8 - widthOf("join"));
        button("join", true, WIDTH - PAD - widthOf("join"), tall - 49, this::join);
        Room room = Room.read(typed);
        if (room == null && typed.length() > 15) small(g, Component.translatable("islet.coop.badCode").getString(), PAD + 2, tall - 26, PINK);
    }

    private void join() {
        Room found = Room.read(typed);
        if (found == null) return;
        Coop.join(found);
        again();
    }

    private void field(GuiGraphicsExtractor g, int y, int wide) {
        g.fill(PAD, y, PAD + wide, y + 18, 0xB0080410);
        g.outline(PAD, y, wide, 18, box.isFocused() ? 0xFF8A4FD0 : 0xFF472070);
        if (typed.isEmpty()) g.text(font, hint, PAD + 9, y + 5, 0xFF6A5890, false);
        if (Coop.room() != null) {
            int remaining = Line.LONGEST - typed.length();
            String count = Integer.toString(remaining);
            if (!typed.isEmpty()) small(g, count, PAD + wide - 4 - font.width(count) * SMALL, y + 6, remaining < 20 ? PINK : Ender.FAINT);
            wide -= COUNT;
        }
        box.setWidth(wide - 10);
        box.setPosition(left + PAD + 5, top + y + 5);
    }

    private void small(GuiGraphicsExtractor g, String text, float x, float y, int color) {
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(SMALL, SMALL);
        g.text(font, text, 0, 0, color, true);
        g.pose().popMatrix();
    }

    private void room(GuiGraphicsExtractor g, int mx, int my) {
        int at = PAD + 8 + font.width(title);
        g.fill(at, 13, at + 4, 17, Coop.online() ? TEAL : PINK);
        double done = Languages.done();
        int invite = WIDTH - PAD - widthOf("invite");
        int x = invite;
        if (Coop.settings.archive) {
            x -= widthOf("archive") + 4;
            button("archive", false, x, 7, Archive::open);
        }
        Component status = age < copiedUntil ? Component.translatable("islet.coop.copied")
            : !Coop.online() ? Component.translatable(Coop.settings.enabled ? "islet.coop.connecting" : "islet.coop.off")
            : done >= 0 ? Component.translatable("islet.coop.language.progress", (int) (done * 100)) : Component.empty();
        String visible = font.plainSubstrByWidth(status.getString(), Math.max(0, (int) ((x - at - 12) / SMALL)));
        small(g, visible, at + 8, 12, Coop.online() || age < copiedUntil ? TEAL : PINK);
        at += 8 + (int) (font.width(visible) * SMALL);
        button("invite", false, invite, 7, () -> {
            inviting = !inviting;
            leaving = copied = false;
        });
        int shown = 0;
        var members = Coop.members();
        for (var member : members.entrySet()) {
            if (++shown > 6 || x - 15 < at) break;
            x -= 15;
            face(g, member.getKey(), member.getValue(), x, 9, 12);
        }
        g.fill(PAD - 4, HEAD - 2, WIDTH - PAD + 4, HEAD - 1, 0xFF472070);
        if (done >= 0) g.fill(PAD - 4, HEAD - 2, PAD - 4 + (int) ((WIDTH - PAD * 2 + 8) * done), HEAD - 1, TEAL);

        int from = HEAD + 2;
        if (inviting) {
            strip(g);
            from += STRIP;
        }
        int to = bottom();
        layout();
        scroll = Math.clamp(scroll, 0, Math.max(0, content - (to - from)));
        g.enableScissor(5, from, WIDTH - 5, to);
        int base = content < to - from ? from : to - content + (int) scroll;
        for (Item item : items) {
            int y = base + item.y();
            if (y + item.height() >= from && y < to) draw(g, item, y, mx, my);
        }
        g.disableScissor();
        if (members.size() < 2 && !inviting && Coop.lines().stream().allMatch(Line::joined)) {
            Component alone = Component.translatable("islet.coop.alone");
            int y = from + (to - from) / 2;
            for (FormattedCharSequence line : font.split(alone, WIDTH - 60)) {
                g.text(font, line, (WIDTH - font.width(line)) / 2, y, Ender.FAINT, true);
                y += 10;
            }
        }
        if (content > to - from) {
            int length = Math.max(12, (to - from) * (to - from) / content);
            int y = to - length - (int) ((to - from - length) * scroll / (content - (to - from)));
            g.fill(WIDTH - 8, y, WIDTH - 6, y + length, 0xFF8A4FD0);
        }
        if (emojis) picker(g, mx, my);
        else if (picking) panel(g, mx, my);
        field(g, tall - 28, composerWidth());
        int camera = WIDTH - PAD - widthOf("send") - 18;
        int smile = camera - 20;
        boolean over = mx >= smile && mx < smile + 18 && my >= tall - 28 && my < tall - 10;
        if (over || emojis) g.fill(smile, tall - 28, smile + 18, tall - 10, 0x508A4FD0);
        emoji(g, Emoji.SMILE, smile + 9, tall - 19, 1.5f);
        if (over && !emojis && !picking && zoomed == null) g.setTooltipForNextFrame(font, Component.translatable("islet.coop.emoji"), mx + left, my + top);
        hots.add(new Hot(smile, tall - 28, 18, 18, event -> emojis = !emojis));
        if (mx >= camera && mx < camera + 16 && my >= tall - 27 && my < tall - 11 || picking) g.fill(camera - 1, tall - 28, camera + 17, tall - 10, 0x508A4FD0);
        Icon.draw(g, "camera", camera, tall - 27, 16);
        hots.add(new Hot(camera, tall - 27, 16, 16, event -> {
            if (emojis) {
                emojis = false;
                if (picking) return;
            }
            picking = !picking;
            detach();
            recent = Pictures.newest(RECENT);
        }));
        button("send", true, WIDTH - PAD - widthOf("send"), tall - 27, this::send);
    }

    private int composerWidth() {
        return WIDTH - PAD * 2 - 4 - widthOf("send") - 38;
    }

    private int bottom() {
        return tall - FOOT - 2 - (picking || emojis ? PANEL : 0);
    }

    private void emoji(GuiGraphicsExtractor g, Emoji emoji, int x, int y, float scale) {
        Component glyph = Emoji.text(emoji.symbol);
        g.pose().pushMatrix();
        g.pose().translate(x - (font.width(glyph) - 1) * scale / 2, y - 3.5f * scale);
        g.pose().scale(scale, scale);
        g.text(font, glyph, 0, 0, 0xFFFFFFFF, false);
        g.pose().popMatrix();
    }

    private void picker(GuiGraphicsExtractor g, int mx, int my) {
        int y = bottom() + 2;
        g.fill(PAD - 4, y, WIDTH - PAD + 4, y + PANEL - 2, 0xE0100820);
        for (Emoji entry : Emoji.ALL) {
            int col = PAD + 2 + entry.ordinal() % COLUMNS * 23;
            int row = y + 15 + entry.ordinal() / COLUMNS * 23;
            boolean over = minecraft.getLastInputType().isMouse() && mx >= col && mx < col + 22 && my >= row && my < row + 22;
            if (over) selected = entry.ordinal();
            g.fill(col, row, col + 22, row + 22, over ? 0xFF593483 : 0xFF271440);
            if (over || entry.ordinal() == selected) g.outline(col, row, 22, 22, over ? TEAL : 0xFF9563D9);
            emoji(g, entry, col + 11, row + 11, 2);
            hots.add(new Hot(col, row, 22, 22, event -> insert(entry, event.hasShiftDown())));
        }
        Component label = Emoji.ALL.get(selected).label();
        boolean full = !fits(Emoji.ALL.get(selected));
        g.text(font, label, PAD + 3, y + 4, full ? PINK : TEAL, false);
        String keys = Component.translatable(full ? "islet.coop.emoji.full" : "islet.coop.emoji.keys").getString();
        if (font.width(label) + font.width(keys) * SMALL < WIDTH - PAD * 2 - 10)
            small(g, keys, WIDTH - PAD - 3 - font.width(keys) * SMALL, y + 5, full ? PINK : Ender.FAINT);
    }

    private boolean fits(Emoji emoji) {
        return typed.length() - box.getHighlighted().length() + emoji.symbol.length() <= Line.LONGEST;
    }

    private void insert(Emoji emoji, boolean keepOpen) {
        if (!fits(emoji)) return;
        selected = emoji.ordinal();
        box.insertText(emoji.symbol);
        emojis = keepOpen;
        setFocused(box);
    }

    //where the picture comes from, and then how it looks before you send it
    private void panel(GuiGraphicsExtractor g, int mx, int my) {
        int y = bottom() + 2;
        g.fill(PAD - 4, y, WIDTH - PAD + 4, y + PANEL - 2, 0x90100820);
        if (preview != null) {
            int high = PANEL - 10;
            float scale = Math.min((float) high / attached.height(), 200f / attached.width());
            int wide = Math.max(1, Math.round(attached.width() * scale));
            high = Math.max(1, Math.round(attached.height() * scale));
            preview.draw(g, PAD, y + 4, wide, high);
            g.outline(PAD - 1, y + 3, wide + 2, high + 2, 0xFF8A4FD0);
            button("remove", false, WIDTH - PAD - widthOf("remove"), y + 4, this::detach);
            if (preview.animated()) {
                String action = preview.clock.paused() ? "play" : "pause";
                button(action, false, WIDTH - PAD - widthOf(action), y + 24, preview.clock::toggle);
            }
            return;
        }
        Button shot = button("screenshot", true, PAD, y + 4, this::shoot);
        button("choose", false, PAD + shot.width() + 4, y + 4, () -> Pictures.choose(file -> {
            if (minecraft.gui.screen() == this && Coop.room() != null) attach(Pictures.open(file));
        }));
        int x = PAD;
        for (Path file : recent) {
            boolean over = mx >= x && mx < x + 56 && my >= y + 24 && my < y + 56;
            if (!Pictures.draw(g, file, 200, x, y + 24, 56, 32)) g.fill(x, y + 24, x + 56, y + 56, 0xFF1F1136);
            g.outline(x - 1, y + 23, 58, 34, over ? TEAL : 0xFF472070);
            hots.add(new Hot(x, y + 24, 56, 32, event -> attach(Pictures.open(file))));
            x += 62;
        }
        Component tip = opening != null ? Component.literal("...") : Component.translatable("islet.coop." + (error == null ? "drop" : error));
        int textY = y + 5;
        int from = PAD + shot.width() + widthOf("choose") + 12;
        for (FormattedCharSequence line : font.split(tip, (int) ((WIDTH - PAD - from) / SMALL))) {
            g.pose().pushMatrix();
            g.pose().translate(from, textY);
            g.pose().scale(SMALL, SMALL);
            g.text(font, line, 0, 0, error != null ? PINK : Ender.FAINT, true);
            g.pose().popMatrix();
            textY += 8;
        }
    }

    private void strip(GuiGraphicsExtractor g) {
        g.fill(PAD - 4, HEAD, WIDTH - PAD + 4, HEAD + STRIP - 2, 0x90100820);
        String code = Coop.room().shown();
        g.text(font, code, PAD + 2, HEAD + 8, TEAL, true);
        String copy = copied ? "copied" : "copy";
        button(copy, false, WIDTH - PAD - widthOf(copy), HEAD + 4, () -> {
            minecraft.keyboardHandler.setClipboard(code);
            copied = true;
        });
        button("toCoop", true, PAD, HEAD + 24, () -> {
            if (Coop.invite()) inviting = false;
        });
        String leave = leaving ? "leaveSure" : "leave";
        button(leave, false, WIDTH - PAD - widthOf(leave), HEAD + 24, () -> {
            if (!leaving) {
                leaving = true;
                return;
            }
            Coop.leave();
            again();
        });
    }

    private void face(GuiGraphicsExtractor g, UUID who, String name, int x, int y, int size) {
        var server = minecraft.getConnection();
        var here = server == null ? null : server.getPlayerInfo(who);
        if (here != null) PlayerFaceExtractor.extractRenderState(g, here.getSkin(), x, y, size);
        else PlayerFaceExtractor.extractRenderState(g, ResolvableProfile.createUnresolved(name), x, y, size);
    }

    private Split split(Line line) {
        String shown = Coop.shown(line);
        Split old = splits.get(line);
        if (old != null && old.shown().equals(shown)) return old;
        List<FormattedCharSequence> original = shown.equals(line.text) ? List.of() : font.split(Emoji.text(line.text), (int) (WRAP / SMALL));
        Split fresh = new Split(shown, shown.isEmpty() ? List.of() : font.split(Emoji.text(shown), WRAP), original);
        splits.put(line, fresh);
        return fresh;
    }

    private void layout() {
        List<Item> list = new ArrayList<>();
        int y = 2;
        Line before = null;
        LocalDate day = null;
        for (Line line : Coop.lines()) {
            LocalDate on = when(line).toLocalDate();
            if (!on.equals(day)) {
                boolean today = on.equals(LocalDate.now());
                list.add(new Item(null, today ? Component.translatable("islet.coop.today").getString() : DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).format(on), null, null, false, y, 12));
                y += 12;
                before = null;
            }
            day = on;
            if (line.joined()) {
                list.add(new Item(null, Component.translatable("islet.coop.joined", line.name).getString(), null, null, false, y, 12));
                y += 12;
                before = null;
                continue;
            }
            boolean first = before == null || !before.who.equals(line.who) || line.time - before.time > GROUP;
            Split split = split(line);
            Item item = new Item(line, "", split.text(), split.original(), first, y, 0);
            int height = item.bubble() + (first ? 11 : 0) + (line.failed ? 9 : 0) + 2;
            list.add(new Item(line, "", split.text(), split.original(), first, y, height));
            y += height;
            before = line;
        }
        items = list;
        content = y + 2;
    }

    private static ZonedDateTime when(Line line) {
        return Instant.ofEpochMilli(line.time).atZone(ZoneId.systemDefault());
    }

    private int wide(Item item) {
        int widest = 8;
        for (FormattedCharSequence line : item.text()) widest = Math.max(widest, font.width(line));
        for (FormattedCharSequence line : item.original()) widest = Math.max(widest, (int) Math.ceil(font.width(line) * SMALL));
        return Math.max(widest + 10, item.wide() + 6);
    }

    private int bubbleX(Item item) {
        return Coop.mine(item.line()) ? WIDTH - PAD - 2 - wide(item) : PAD + FACE + 5;
    }

    private void draw(GuiGraphicsExtractor g, Item item, int y, int mx, int my) {
        Line line = item.line();
        if (line == null) {
            small(g, item.middle(), (WIDTH - font.width(item.middle()) * SMALL) / 2, y + 3, Ender.FAINT);
            return;
        }
        boolean mine = Coop.mine(line);
        int x = bubbleX(item);
        int width = wide(item);
        if (item.first()) {
            String time = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).format(when(line));
            String head = mine ? time : line.name + "  " + time;
            small(g, head, mine ? x + width - font.width(head) * SMALL : x + 1, y + 3, Ender.FAINT);
            y += 11;
            if (!mine) face(g, line.who, line.name, PAD, y, FACE);
        }
        int height = item.bubble();
        int color = mine ? MINE : THEIRS;
        int light = mine ? 0xFF3FA898 : 0xFF6D35B0;
        //corners cut off by one
        g.fill(x + 1, y, x + width - 1, y + height, color);
        g.fill(x, y + 1, x + 1, y + height - 1, color);
        g.fill(x + width - 1, y + 1, x + width, y + height - 1, color);
        g.fill(x + 1, y, x + width - 1, y + 1, light);
        if (mx >= x && mx < x + width && my >= y && my < y + height && (line.picture() || line.failed || canTranslate(line))) g.fill(x, y + 1, x + width, y + height, 0x20FFFFFF);
        int textY = y + 4;
        if (line.picture()) {
            int wide = item.wide();
            int high = item.high();
            if (!Pictures.thumb(g, line, x + 3, y + 3, wide, high)) {
                g.fill(x + 3, y + 3, x + 3 + wide, y + 3 + high, 0x60000000);
                String wait = line.gone ? Component.translatable("islet.coop.gone").getString() : Pictures.broken(line) ? Component.translatable("islet.coop.badPicture").getString() : ".".repeat(1 + age / 6 % 3);
                g.pose().pushMatrix();
                g.pose().translate(x + 7, y + 7);
                g.pose().scale(SMALL, SMALL);
                int at = 0;
                for (FormattedCharSequence part : font.split(Component.literal(wait), (int) (wide / SMALL) - 8)) g.text(font, part, 0, 10 * at++, Ender.FAINT, false);
                g.pose().popMatrix();
            }
            textY += high + 3;
        }
        int text = mine && !line.sent && !line.failed ? 0xFF9CC4C0 : 0xFFFFFFFF;
        for (FormattedCharSequence part : item.text()) {
            g.text(font, part, x + 5, textY, text, false);
            textY += 10;
        }
        for (FormattedCharSequence part : item.original()) {
            g.pose().pushMatrix();
            g.pose().translate(x + 5, textY);
            g.pose().scale(SMALL, SMALL);
            g.text(font, part, 0, 0, 0xFFB79FE0, false);
            g.pose().popMatrix();
            textY += 8;
        }
        if (line.failed) {
            String again = Component.translatable("islet.coop.failed").getString();
            small(g, again, x + width - font.width(again) * SMALL, y + height + 2, PINK);
        }
    }

    private static boolean canTranslate(Line line) {
        return Coop.settings.translate && !Coop.mine(line) && !line.translating && line.translated.isEmpty()
            && line.text.codePoints().anyMatch(Character::isLetter) && (!Coop.offline(line) || Translate.foreign(line));
    }

    private void send() {
        if (opening != null) return;
        String text = Line.clean(typed);
        if (text.isEmpty() && attached == null) return;
        if (attached == null) Coop.send(text);
        else Coop.send(text, attached);
        detach();
        picking = emojis = false;
        recall = -1;
        box.setValue("");
        scroll = 0;
    }

    private void recall(int step) {
        if (recall < 0) {
            if (step < 0) return;
            draft = typed;
            history = Coop.lines().reversed().stream().filter(Coop::mine).map(line -> line.text).filter(text -> !text.isEmpty()).distinct().toList();
        }
        recall = Math.clamp(recall + step, -1, history.size() - 1);
        box.setValue(recall < 0 ? draft : history.get(recall));
    }

    @Override
    protected Component getUsageNarration() {
        if (Coop.room() == null) return super.getUsageNarration();
        if (!emojis) return Component.translatable("islet.coop.emoji");
        Emoji emoji = Emoji.ALL.get(selected);
        return emoji.label().copy().append(" ").append(Component.translatable(fits(emoji) ? "islet.coop.emoji.keys" : "islet.coop.emoji.full"));
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (zoomed != null) {
            if (event.isEscape()) zoomed = null;
            else if (event.key() == InputConstants.KEY_SPACE && playback != null) playback.run().run();
            return true;
        }
        if (Coop.room() != null && event.hasControlDownWithQuirk() && event.key() == InputConstants.KEY_E) {
            emojis = !emojis;
            return true;
        }
        if (emojis) {
            if (event.isEscape()) emojis = false;
            else if (event.key() == InputConstants.KEY_RETURN || event.key() == InputConstants.KEY_NUMPADENTER) insert(Emoji.ALL.get(selected), event.hasShiftDown());
            else if (event.isLeft() || event.isRight() || event.isUp() || event.isDown()) {
                int step = event.isLeft() ? -1 : event.isRight() ? 1 : event.isUp() ? -COLUMNS : COLUMNS;
                selected = Math.floorMod(selected + step, Emoji.ALL.size());
            } else return super.keyPressed(event);
            return true;
        }
        if (Coop.room() != null && box.isFocused() && (event.isUp() || event.isDown())) {
            recall(event.isUp() ? 1 : -1);
            return true;
        }
        if (event.isPaste() && Coop.room() != null) {
            var pasted = Pictures.pasted();
            if (pasted != null) {
                attach(pasted);
                return true;
            }
        }
        if (event.key() == InputConstants.KEY_RETURN || event.key() == InputConstants.KEY_NUMPADENTER) {
            if (Coop.room() == null) join();
            else send();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean twice) {
        double mx = event.x() - left;
        double my = event.y() - top;
        if (zoomed != null) {
            if (save != null && save.over(event.x(), event.y())) save.run().run();
            else if (playback != null && playback.over(event.x(), event.y())) playback.run().run();
            else zoomed = null;
            return true;
        }
        if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) {
            if (event.button() != InputConstants.MOUSE_BUTTON_RIGHT || Coop.room() == null) return false;
            Line line = at(mx, my);
            if (line == null || line.text.isEmpty()) return false;
            minecraft.keyboardHandler.setClipboard(line.text);
            copiedUntil = age + 30;
            return true;
        }
        for (Hot hot : List.copyOf(hots)) {
            if (mx < hot.x() || mx >= hot.x() + hot.width() || my < hot.y() || my >= hot.y() + hot.height()) continue;
            hot.run().accept(event);
            return true;
        }
        for (Button button : List.copyOf(buttons)) {
            if (!button.over(mx, my)) continue;
            button.run().run();
            return true;
        }
        Line line = Coop.room() == null ? null : at(mx, my);
        if (line != null) {
            if (line.failed) Coop.post(line);
            else if (line.picture() && !line.gone && !Pictures.broken(line)) {
                zoomed = line;
                save = playback = null;
                saveLabel = "save";
            }
            else if (canTranslate(line)) Translate.ask(line, () -> { });
            return true;
        }
        return super.mouseClicked(event, twice);
    }

    private Line at(double mx, double my) {
        int from = HEAD + 2 + (inviting ? STRIP : 0);
        int to = bottom();
        if (my < from || my >= to) return null;
        int base = content < to - from ? from : to - content + (int) scroll;
        for (Item item : items) {
            if (item.line() == null || my < base + item.y() || my >= base + item.y() + item.height()) continue;
            int x = bubbleX(item);
            return mx >= x && mx < x + wide(item) ? item.line() : null;
        }
        return null;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double across, double up) {
        scroll += up * 20;
        return true;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float a) {
        Pictures.beginFrame();
        super.extractRenderState(g, mx, my, a);
        if (zoomed != null) zoom(g, mx, my);
    }

    //as big as it fits
    private void zoom(GuiGraphicsExtractor g, int mx, int my) {
        g.nextStratum();
        g.fill(0, 0, width, height, 0xE0080410);
        float scale = Math.min((width - 20f) / zoomed.wide, (height - 36f) / zoomed.high);
        int wide = Math.round(zoomed.wide * scale);
        int high = Math.round(zoomed.high * scale);
        int x = (width - wide) / 2;
        int y = (height - 22 - high) / 2;
        //the small one until the big one is ready
        if (!Pictures.draw(g, Pictures.file(zoomed), Pictures.WIDEST, x, y, wide, high)) Pictures.thumb(g, zoomed, x, y, wide, high);
        g.outline(x - 1, y - 1, wide + 2, high + 2, 0xFF8A4FD0);
        var clock = Pictures.playback(zoomed);
        String action = clock != null && clock.paused() ? "play" : "pause";
        int start = (width - widthOf(saveLabel) - (clock == null ? 0 : widthOf(action) + 4)) / 2;
        playback = null;
        if (clock != null) {
            playback = new Button(Component.translatable("islet.coop." + action), false, start, height - 20, widthOf(action), clock::toggle);
            Ender.button(g, font, playback.label(), start, playback.y(), playback.width(), false, playback.over(mx, my));
            start += playback.width() + 4;
        }
        save = new Button(Component.translatable("islet.coop." + saveLabel), true, start, height - 20, widthOf(saveLabel), () -> {
            if (saveLabel.equals("saved") || saveLabel.equals("saving")) return;
            saveLabel = "saving";
            Line target = zoomed;
            Pictures.save(target, ok -> {
                if (zoomed == target) saveLabel = ok ? "saved" : "saveFailed";
            });
        });
        Ender.button(g, font, save.label(), save.x(), save.y(), save.width(), true, save.over(mx, my));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
