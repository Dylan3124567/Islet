package dylan.islet.popups;

import dylan.islet.Islet;
import dylan.islet.ui.Ui;
import dylan.islet.words.Words;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;

//the big popup at the top for level ups and rare drops, one at a time
public class Banner {
    private static final int TOP = 44;
    private static final int MAX_WIDTH = 260;
    private static final int OPEN = 7;
    private static final int CLOSE = 6;
    private static final int RAYS = 12;

    private static final Deque<Popup> WAITING = new ArrayDeque<>();
    private static Popup now;
    private static List<FormattedCharSequence> title;
    private static List<FormattedCharSequence> lines;
    private static int age;
    private static int life;

    public static boolean busy() {
        return now != null || !WAITING.isEmpty();
    }

    public static void clear() {
        WAITING.clear();
        now = null;
    }

    public static void add(Popup popup) {
        if (popup.group().equals("progress") && (popup.equals(WAITING.peekLast()) || age < OPEN && popup.equals(now))) return;
        WAITING.add(popup);
        if (now != null && life - age > 30) life = Math.max(age + 1, Math.min(life, 40)); //hurry up when more are waiting
    }

    public static void tick() {
        if (now != null && ++age > life + CLOSE) now = null;
        if (now != null || WAITING.isEmpty()) return;

        now = WAITING.poll();
        Font font = Minecraft.getInstance().font;
        title = font.split(Words.line(now.title()), MAX_WIDTH * 2 / 3);
        lines = new ArrayList<>();
        for (Component line : now.lines()) {
            Component text = Words.line(line);
            if (now.count() > 1) text = Component.literal(now.count() + "x ").append(text);
            lines.addAll(font.split(text, MAX_WIDTH - 30));
        }
        age = 0;
        life = Popups.settings.seconds * 20 + lines.size() * 8;
        if (!WAITING.isEmpty()) life = Math.min(life, 50 + lines.size() * 3);
        if (Popups.settings.sounds) {
            var sound = now.group().equals("drops") ? SoundEvents.PLAYER_LEVELUP : SoundEvents.UI_TOAST_CHALLENGE_COMPLETE;
            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(sound, 1, 0.5f));
        }
    }

    public static void draw(GuiGraphicsExtractor g, float tick) {
        if (now == null) return;
        Font font = Minecraft.getInstance().font;
        float time = age + tick;
        float open = Math.clamp(time / OPEN, 0, 1);
        float close = Math.clamp((time - life) / CLOSE, 0, 1);
        float size = Toasts.overshoot(open) * (1 - close);
        if (size <= 0.01f) return;

        int widest = 110;
        for (FormattedCharSequence line : title) widest = Math.max(widest, font.width(line) * 3 / 2);
        for (FormattedCharSequence line : lines) widest = Math.max(widest, font.width(line));
        int width = widest + 30;
        int head = title.size() * 15;
        int height = 20 + head + (lines.isEmpty() ? 0 : lines.size() * 11 + 4);

        //a bestiary level up is longer than a small window
        float fit = Math.min(1, (g.guiHeight() - TOP - 60f) / height);
        g.pose().pushMatrix();
        g.pose().translate(g.guiWidth() / 2f, TOP);
        g.pose().scale(fit, fit);
        rays(g, time, size);
        g.pose().pushMatrix();
        g.pose().scale(size, Math.min(1, size * 1.2f));
        Ui.sprite(g, Islet.id("popup/box"), -width / 2, 0, width, height);
        //a shine runs over it once
        float shine = (time - OPEN) / 14f;
        if (shine > 0 && shine < 1) {
            int at = (int) (-width / 2f + 4 + shine * (width - 24));
            g.fill(at, 3, at + 12, height - 3, 0x18FFFFFF);
            g.fill(at + 3, 3, at + 9, height - 3, 0x20FFFFFF);
        }
        int y = 15;
        for (FormattedCharSequence line : title) {
            g.pose().pushMatrix();
            g.pose().translate(0, y);
            g.pose().scale(1.5f, 1.5f);
            g.centeredText(font, line, 0, 0, 0xFFFFD84A);
            g.pose().popMatrix();
            y += 15;
        }
        y += 3;
        for (int i = 0; i < lines.size(); i++) {
            float shown = Math.clamp((time - OPEN - i * 3) / 5f, 0, 1);
            if (shown > 0.05f) g.centeredText(font, lines.get(i), 0, y + Math.round((1 - shown) * 5), (int) (shown * 255) << 24 | 0xFFFFFF);
            y += 11;
        }
        g.pose().popMatrix();

        //the icon sits on the top edge
        float pop = Toasts.overshoot(Math.clamp((time - 3) / 8f, 0, 1)) * (1 - close);
        g.pose().scale(pop * 1.75f, pop * 1.75f);
        g.pose().translate(0, (float) Math.sin(time / 9) * 0.6f);
        if (pop > 0.05f) Icons.draw(g, now.icon(), -8, -9);
        g.pose().popMatrix();
    }

    private static void rays(GuiGraphicsExtractor g, float time, float size) {
        for (int i = 0; i < RAYS; i++) {
            g.pose().pushMatrix();
            g.pose().rotate((float) (Math.PI * 2 * i / RAYS) + time * 0.012f);
            int length = (int) ((i % 2 == 0 ? 46 : 34) * size);
            g.fillGradient(-3, 6, 3, length, 0x60FFE28A, 0x00FFE28A);
            g.pose().popMatrix();
        }
    }
}
