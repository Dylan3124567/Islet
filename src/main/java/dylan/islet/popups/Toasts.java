package dylan.islet.popups;

import dylan.islet.Islet;
import dylan.islet.talk.Talk;
import dylan.islet.ui.Ui;
import dylan.islet.words.Words;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;

//the small popups, they slide in on the right and push each other up
public class Toasts {
    private static final int MAX = 6;
    private static final int TEXT = 180;
    private static final int GAP = 3;
    private static final int BOTTOM = 46;
    private static final int ENTER = 6;
    private static final int LEAVE = 6;

    private static class Toast {
        Popup popup;
        List<FormattedCharSequence> title;
        List<FormattedCharSequence> text;
        int age;
        int bump = 100; //ticks since it last went up
        float y = -1;

        Toast(Popup popup) {
            set(popup);
        }

        void set(Popup next) {
            popup = next;
            Font font = Minecraft.getInstance().font;
            Component head = Words.line(next.title()).copy();
            if (next.count() > 1) head = head.copy().append(Component.literal(" x" + String.format("%,d", next.count())).withStyle(ChatFormatting.GRAY));
            title = font.split(head, TEXT);
            text = new ArrayList<>();
            for (Component line : next.lines()) text.addAll(font.split(Words.line(line), TEXT));
        }

        int height() {
            return Math.max(24, (title.size() + text.size()) * 10 + 10);
        }

        int width() {
            Font font = Minecraft.getInstance().font;
            int widest = 40;
            for (FormattedCharSequence line : title) widest = Math.max(widest, font.width(line));
            for (FormattedCharSequence line : text) widest = Math.max(widest, font.width(line));
            return widest + 34;
        }
    }

    private static final List<Toast> SHOWN = new ArrayList<>(); //oldest first

    public static boolean busy() {
        return !SHOWN.isEmpty();
    }

    public static void clear() {
        SHOWN.clear();
    }

    private static int life() {
        return Popups.settings.seconds * 20;
    }

    public static void add(Popup popup) {
        for (Toast toast : SHOWN) {
            if (popup.key().isEmpty() || !toast.popup.key().equals(popup.key()) || toast.age > life()) continue;
            boolean same = toast.popup.title().equals(popup.title()) && toast.popup.lines().equals(popup.lines());
            if (same && toast.popup.count() > Integer.MAX_VALUE - popup.count()) continue;
            toast.set(same ? popup.with(toast.popup.count() + popup.count()) : popup);
            toast.age = Math.min(toast.age, ENTER);
            toast.bump = 0;
            return;
        }
        SHOWN.add(new Toast(popup));
        if (SHOWN.size() > MAX) SHOWN.get(SHOWN.size() - MAX - 1).age = Math.max(SHOWN.get(SHOWN.size() - MAX - 1).age, life());
        if (Popups.settings.sounds) Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_TOAST_IN, 1.2f, 0.4f));
    }

    public static void tick() {
        for (Toast toast : SHOWN) {
            toast.age++;
            toast.bump++;
        }
        SHOWN.removeIf(toast -> toast.age > life() + LEAVE);
    }

    //where a pile starts. the box somebody talks in is wide on a big gui scale, then it goes on top of that
    static int floor(int widest) {
        var window = Minecraft.getInstance().getWindow();
        int bottom = window.getGuiScaledHeight() - BOTTOM;
        boolean inTheWay = Talk.showing() && window.getGuiScaledWidth() - widest - 8 < Talk.right();
        return inTheWay ? Math.min(bottom, Talk.top() - 14) : bottom;
    }

    public static void draw(GuiGraphicsExtractor g, float tick) {
        float bottom = Math.min(Social.top(tick), floor(SHOWN.stream().mapToInt(Toast::width).max().orElse(0)));
        for (int i = SHOWN.size() - 1; i >= 0; i--) {
            Toast toast = SHOWN.get(i);
            float top = bottom - toast.height();
            toast.y = toast.y < 0 ? top : toast.y + (top - toast.y) * 0.18f;
            float in = Math.clamp((toast.age + tick) / ENTER, 0, 1);
            float out = Math.clamp((toast.age + tick - life()) / LEAVE, 0, 1);
            float slide = overshoot(in) * (1 - out * out);
            one(g, toast, g.guiWidth() - 4 - toast.width() * slide - (1 - slide) * -8, toast.y, tick);
            bottom = top - GAP * (1 - out) + toast.height() * out;
        }
    }

    //goes a little too far and comes back
    static float overshoot(float t) {
        float back = t - 1;
        return 1 + 2.1f * back * back * back + 1.1f * back * back;
    }

    private static void one(GuiGraphicsExtractor g, Toast toast, float x, float y, float tick) {
        int width = toast.width();
        int height = toast.height();
        Font font = Minecraft.getInstance().font;
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        float bump = Math.max(0, 1 - (toast.bump + tick) / 6f);
        if (bump > 0) g.pose().scaleAround(1 + bump * 0.07f, width / 2f, height / 2f);
        Ui.sprite(g, Islet.id("popup/box"), 0, 0, width, height);
        g.fill(3, 3, 4, height - 3, color(toast.popup));
        Icons.draw(g, toast.popup.icon(), 7, (height - 16) / 2);

        int textY = (height - (toast.title.size() + toast.text.size()) * 10) / 2 + 1;
        for (FormattedCharSequence line : toast.title) {
            g.text(font, line, 28, textY, 0xFFFFFFFF, true);
            textY += 10;
        }
        for (FormattedCharSequence line : toast.text) {
            g.text(font, line, 28, textY, 0xFFC8C8C8, true);
            textY += 10;
        }
        g.pose().popMatrix();
    }

    private static int color(Popup popup) {
        return switch (popup.group()) {
            case "drops" -> 0xFFFFAA00;
            case "progress" -> 0xFF55FF55;
            case "combat" -> 0xFFE0554A;
            case "money" -> 0xFFFFD84A;
            case "travel" -> 0xFFB070FF;
            case "social" -> 0xFF55FFFF;
            case "warnings" -> 0xFFFF4040;
            default -> 0xFF8FB8FF;
        };
    }
}
