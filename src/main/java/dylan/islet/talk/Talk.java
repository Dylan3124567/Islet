package dylan.islet.talk;

import dylan.islet.Chat;
import dylan.islet.Islet;
import dylan.islet.Runs;
import dylan.islet.Settings;
import dylan.islet.Skyblock;
import dylan.islet.ui.Ui;
import dylan.islet.words.Words;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Util;

//what npcs say, in a box with their face instead of somewhere in chat. you can keep walking while they talk
public class Talk {
    private static final int WIDTH = 340;
    private static final int FACE = 58;
    private static final int PAD = 10;
    private static final int LINE = 11;
    private static final int SLIDE = 180; //ms
    private static final int ABOVE_HOTBAR = 66;
    private static final int INK = 0xFF3B2A1E;
    private static final int INK_FAINT = 0xFF8A6B4C;

    public static TalkSettings settings;
    private static final Deque<Line> waiting = new ArrayDeque<>();
    private static List<Line.Choice> pending = List.of();
    private static long answerUntil;
    private static Line line;
    private static List<FormattedCharSequence> text = List.of();
    private static int length;
    private static int typed;
    private static long typedAt;
    private static long doneAt;
    private static long openedAt;
    private static long closedAt = -1;
    private static boolean useHeld;
    private static int wrappedWidth;

    public static void setup() {
        settings = Settings.add("talk", new TalkSettings());
        Chat.take(Talk::hear);
        ClientTickEvents.END_CLIENT_TICK.register(Talk::tick);
        HudElementRegistry.addLast(Islet.id("talk"), (g, delta) -> {
            Minecraft mc = Minecraft.getInstance();
            if (!mc.gui.hud.isHidden() && !(mc.gui.screen() instanceof ChoiceScreen)) draw(g);
        });
        Skyblock.onChange(on -> clear());
    }

    public static void clear() {
        waiting.clear();
        pending = List.of();
        line = null;
        text = List.of();
        useHeld = false;
        closedAt = -1;
        Portrait.clear();
        var gui = Minecraft.getInstance().gui;
        if (gui.screen() instanceof ChoiceScreen) gui.setScreen(null);
    }

    private static boolean hear(Component message, String plain) {
        Minecraft mc = Minecraft.getInstance();
        if (!settings.enabled || mc.level == null || mc.player == null || mc.gui.hud.isHidden()) return false;
        plain = plain.stripLeading();
        if (!(plain.startsWith("[") || plain.startsWith("Select an option:") || plain.startsWith("➜"))) return false;
        Line said = Line.of(message);
        if (said != null) {
            if (waiting.size() >= 10 || mc.font.split(Words.line(said.text()), width() - FACE - PAD * 3).size() > maxRows()) return false;
            waiting.add(said);
            pending = List.of();
            if (!plain.contains("Select an option:"))
                return !settings.keepInChat && Runs.of(message).runs().stream().noneMatch(run -> run.style().getClickEvent() != null);
        }
        List<Line.Choice> choices = Line.choices(message);
        if (choices.isEmpty()) return false;
        Component fallback = message;
        if (!plain.contains("Select an option:")) {
            if (mc.gui.screen() instanceof ChoiceScreen open && open.fallback != null)
                fallback = open.fallback.copy().append("\n").append(message);
            List<Line.Choice> previous = mc.gui.screen() instanceof ChoiceScreen screen ? screen.choices : pending;
            choices = java.util.stream.Stream.concat(previous.stream(), choices.stream()).distinct().toList();
        }
        if (!ChoiceScreen.fits(choices.size())) return false;
        pending = choices;
        answerUntil = Util.getMillis() + 10_000;
        answer(mc);
        if (settings.keepInChat || !(mc.gui.screen() instanceof ChoiceScreen box) || !pending.isEmpty()) return false;
        box.fallback = fallback;
        return true;
    }

    private static void answer(Minecraft mc) {
        if (Util.getMillis() > answerUntil) {
            pending = List.of();
            return;
        }
        //Never close a server menu, interrupt typing, or put down an item on the cursor.
        var screen = mc.gui.screen();
        if (screen != null && !(screen instanceof InventoryScreen || screen instanceof ChoiceScreen)) return;
        if (mc.player.containerMenu != mc.player.inventoryMenu || !mc.player.inventoryMenu.getCarried().isEmpty()) return;
        if (line == null && !waiting.isEmpty()) show(waiting.poll());
        typed = length;
        doneAt = Util.getMillis();
        closedAt = -1;
        mc.gui.setScreen(new ChoiceScreen(pending));
        pending = List.of();
    }

    private static void show(Line next) {
        if (line == null) openedAt = Util.getMillis();
        line = next;
        closedAt = -1;
        Portrait.find(next.name());
        wrap();
        typed = 0;
        typedAt = doneAt = Util.getMillis();
    }

    private static int maxRows() {
        return Math.max(1, (Minecraft.getInstance().getWindow().getGuiScaledHeight() - ABOVE_HOTBAR - PAD * 2 - 24) / LINE);
    }

    private static void wrap() {
        wrappedWidth = width();
        text = Minecraft.getInstance().font.split(Words.line(line.text()), wrappedWidth - FACE - PAD * 3);
        length = 0;
        for (FormattedCharSequence row : text) row.accept((at, style, c) -> ++length > 0);
    }

    private static void tick(Minecraft mc) {
        if (mc.player == null || !Skyblock.on() || !settings.enabled) {
            if (line != null || !waiting.isEmpty() || !pending.isEmpty() || mc.gui.screen() instanceof ChoiceScreen) clear();
            return;
        }
        if (!pending.isEmpty()) answer(mc);
        boolean use = mc.options.keyUse.isDown();
        boolean pressed = use && !useHeld;
        useHeld = use;

        long now = Util.getMillis();
        if (line == null) {
            if (!waiting.isEmpty()) show(waiting.poll());
            return;
        }
        if (wrappedWidth != width()) wrap();
        if (text.size() > maxRows()) {
            if (!settings.keepInChat) mc.gui.hud.getChat().addServerSystemMessage(Component.literal("[NPC] " + line.name() + ": ").append(line.text()));
            line = null;
            Portrait.clear();
            return;
        }
        if (closedAt >= 0) {
            if (!waiting.isEmpty()) show(waiting.poll());
            else if (now - closedAt > SLIDE) clear();
            return;
        }
        if (typed < length) {
            type(mc, now, pressed);
            return;
        }
        long read = now - doneAt;
        if (!waiting.isEmpty()) {
            if (pressed || read > 900) show(waiting.poll());
        } else if (pending.isEmpty() && !(mc.gui.screen() instanceof ChoiceScreen) && read > 2500 + length * 35L) {
            closedAt = now;
        }
    }

    //right clicking shows the rest of the line at once
    private static void type(Minecraft mc, long now, boolean skip) {
        int before = typed;
        typed = skip || waiting.size() > 2 ? length : Math.min(length, (int) ((now - typedAt) * settings.textSpeed / 1000));
        if (typed >= length) doneAt = now;
        if (!settings.voices || typed / 3 == before / 3) return;
        float pitch = 0.75f + Math.floorMod(line.name().hashCode(), 80) / 100f;
        mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_BIT.value(), pitch + (typed % 5) * 0.02f, 0.06f));
    }

    private static int width() {
        return Math.min(WIDTH, Minecraft.getInstance().getWindow().getGuiScaledWidth() - 20);
    }

    public static int height() {
        return Math.max(FACE + PAD * 2, text.size() * LINE + PAD * 2 + 8);
    }

    public static int left() {
        return (Minecraft.getInstance().getWindow().getGuiScaledWidth() - width()) / 2;
    }

    public static int top() {
        return Minecraft.getInstance().getWindow().getGuiScaledHeight() - ABOVE_HOTBAR - height();
    }

    public static int right() {
        return left() + width();
    }

    public static boolean showing() {
        return line != null;
    }

    public static void draw(GuiGraphicsExtractor g) {
        if (line == null) return;
        var font = Minecraft.getInstance().font;
        long now = Util.getMillis();
        float shown = closedAt >= 0 ? 1 - (now - closedAt) / (float) SLIDE : (now - openedAt) / (float) SLIDE;
        shown = Math.clamp(shown, 0, 1);
        float slide = (1 - shown) * (1 - shown) * (height() + ABOVE_HOTBAR);

        int x = left();
        int y = top();
        g.pose().pushMatrix();
        g.pose().translate(0, slide);
        Ui.sprite(g, Islet.id("talk/box"), x, y, width(), height());

        boolean talking = typed < length;
        float nod = talking ? (float) Math.sin(now / 90.0) : 0;
        g.fill(x + PAD - 1, y + PAD - 1, x + PAD + FACE + 1, y + PAD + FACE + 1, INK);
        g.fillGradient(x + PAD, y + PAD, x + PAD + FACE, y + PAD + FACE, 0xFF7F9DB5, 0xFF3A4658);
        if (slide < 1) Portrait.draw(g, x + PAD, y + PAD, FACE, FACE, nod); //entities dont follow the slide

        String name = font.plainSubstrByWidth(Words.text(line.name()), width() - FACE - PAD * 3 - 12);
        int nameWidth = font.width(name) + 16;
        Ui.sprite(g, Islet.id("talk/name"), x + FACE + PAD * 2 - 4, y - 9, nameWidth, 18);
        g.text(font, name, x + FACE + PAD * 2 + 4, y - 4, 0xFFFFF2D0, true);

        int textX = x + FACE + PAD * 2;
        int left = typed;
        for (int i = 0; i < text.size() && left > 0; i++) left = row(g, text.get(i), textX, y + PAD + 4 + i * LINE, left);

        if (line.pages() > 1) {
            String page = line.page() + "/" + line.pages();
            g.text(font, page, x + width() - PAD - font.width(page) - (talking ? 0 : 12), y + height() - PAD - 6, INK_FAINT, false);
        }
        if (!talking) g.text(font, "▼", x + width() - PAD - 7, y + height() - PAD - 7 + (int) (now / 300 % 2), INK_FAINT, false);
        g.pose().popMatrix();
    }

    //draws as much of a row as is typed, returns how many letters are left for the next one
    private static int row(GuiGraphicsExtractor g, FormattedCharSequence row, int x, int y, int letters) {
        int[] left = {letters};
        FormattedCharSequence part = sink -> row.accept((at, style, c) -> left[0]-- > 0 && sink.accept(at, dark(style), c));
        g.text(Minecraft.getInstance().font, part, x, y, INK, false);
        int[] count = {0};
        row.accept((at, style, c) -> ++count[0] > 0);
        return letters - count[0];
    }

    //chat colors are made for a dark background, the box is paper
    private static Style dark(Style style) {
        if (style.getColor() == null) return style;
        int color = style.getColor().getValue();
        int r = color >> 16 & 255, gr = color >> 8 & 255, b = color & 255;
        if (Math.max(r, Math.max(gr, b)) - Math.min(r, Math.min(gr, b)) < 30) return style.withColor(INK & 0xFFFFFF);
        return style.withColor((r * 6 / 11) << 16 | (gr * 5 / 11) << 8 | b * 7 / 11);
    }
}
