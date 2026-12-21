package dylan.islet.popups;

import dylan.islet.Islet;
import dylan.islet.hud.Anchor;
import dylan.islet.hud.Draw;
import dylan.islet.hud.Hud;
import dylan.islet.hud.Stats;
import dylan.islet.hud.Widget;
import dylan.islet.ui.Ui;
import dylan.islet.words.Words;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

//skill xp, adds up while you keep going and the bar fills as you watch
public class Xp extends Widget {
    private record Gain(double amount, float born, int side) {
    }

    private static final int WIDTH = 148;
    private static final int HEIGHT = 25;
    private static final int SHOW = 80;
    private static final int OUT = 8;

    private String skill = "";
    private double sum;
    private double counted; //what the number shows, it runs after sum
    private double bar;
    private float born;
    private float last;
    private float flash = -100;
    private long seen = -1000;
    private final List<Gain> gains = new ArrayList<>();
    private Stats source;

    public Xp(Anchor anchor, int dx, int dy) {
        super("skill", anchor, dx, dy);
    }

    @Override
    public boolean shows() {
        return Hud.editing || Hud.ticks - Hud.stats.skillTick < SHOW + OUT;
    }

    @Override
    public int width() {
        return WIDTH;
    }

    @Override
    public int height() {
        return HEIGHT;
    }

    private void read(Stats s, float time) {
        if (source == s && s.skillTick == seen) return;
        boolean fresh = source != s || !s.skill.equals(skill) || s.skillTick - seen > SHOW;
        source = s;
        seen = s.skillTick;
        if (fresh) {
            skill = s.skill;
            sum = 0;
            counted = Hud.editing ? s.skillGain : 0;
            born = time;
            flash = -100;
            bar = Math.max(0, s.skillPercent);
            gains.clear();
        }
        sum += s.skillGain;
        last = time;
        if (Hud.editing) return;
        if (s.skillPercent >= 0 && s.skillPercent < bar - 1) {
            flash = time; //the bar started over, so thats a level
            bar = 0;
        }
        gains.add(new Gain(s.skillGain, time, gains.size() % 3 - 1));
        if (gains.size() > 5) gains.remove(0);
    }

    @Override
    public void draw(GuiGraphicsExtractor g, float tick) {
        Stats s = Hud.view();
        float time = Hud.ticks + tick;
        read(s, time);
        counted += (sum - counted) * 0.15;
        if (sum - counted < 0.05) counted = sum;
        bar += (Math.max(0, s.skillPercent) - bar) * 0.08;

        float in = Hud.editing ? 1 : Toasts.overshoot(Math.clamp((time - born) / 6, 0, 1));
        float out = Hud.editing ? 0 : Math.clamp((time - last - SHOW) / OUT, 0, 1);
        float bump = Math.max(0, 1 - (time - last) / 5);
        g.pose().pushMatrix();
        g.pose().translate(0, (1 - in) * 14 + out * out * 14);
        g.pose().scaleAround(Math.max(0.01f, in * (1 - out)), WIDTH / 2f, HEIGHT / 2f);

        Ui.sprite(g, Islet.id("popup/box"), 0, 0, WIDTH, HEIGHT);
        g.pose().pushMatrix();
        g.pose().translate(5, 4.5f);
        g.pose().scaleAround(1 + bump * 0.2f, 8, 8);
        Icons.draw(g, Popups.rules.skills.getOrDefault(skill, "minecraft:experience_bottle"), 0, 0);
        g.pose().popMatrix();

        String name = Words.text(skill);
        Component gain = skill.endsWith("XP") ? Component.literal("+" + amount(counted) + " " + name) : Component.translatable("islet.popups.xp", amount(counted), name);
        int room = WIDTH - 32;
        if (s.skillPercent >= 0) {
            String percent = String.format("%.1f%%", s.skillPercent);
            Draw.text(g, Component.literal(percent), WIDTH - 6 - Draw.font().width(percent), 5, 0xFFA8A8A8);
            room -= Draw.font().width(percent) + 3;
            bar(g, time);
        }
        if (Draw.font().width(gain) > room) gain = Component.literal(Draw.font().plainSubstrByWidth(gain.getString(), room - 6) + "…");
        Draw.text(g, gain, 26, 5, 0xFFFFFFFF);
        if (time - flash < 20) g.fill(2, 2, WIDTH - 2, HEIGHT - 2, (int) ((1 - (time - flash) / 20) * 200) << 24 | 0xFFF3B0);
        g.pose().popMatrix();

        gains.removeIf(old -> time - old.born > 22);
        for (Gain old : gains) {
            float age = (time - old.born) / 22;
            int alpha = (int) ((1 - age) * 255);
            if (alpha < 10) continue;
            String text = "+" + amount(old.amount);
            g.text(Draw.font(), text, WIDTH / 2 - Draw.font().width(text) / 2 + old.side * 26, (int) (-4 - age * 16), alpha << 24 | 0x7CFF6B, true);
        }
    }

    private void bar(GuiGraphicsExtractor g, float time) {
        int left = 26;
        int right = WIDTH - 6;
        g.fill(left - 1, 15, right + 1, 21, 0xFF0B0B0B);
        g.fill(left, 16, right, 20, 0xFF24331C);
        int filled = left + (int) Math.round((right - left) * Math.clamp(bar, 0, 100) / 100);
        g.fillGradient(left, 16, filled, 20, 0xFF9CF25A, 0xFF3FA62B);
        g.fill(left, 16, filled, 17, 0x60FFFFFF);
        int glint = left + (int) (time * 3 % (right - left + 40)) - 20;
        int from = Math.max(left, glint);
        int to = Math.min(filled, glint + 8);
        if (from < to) g.fill(from, 16, to, 20, 0x50FFFFFF);
        for (int i = 1; i < 10; i++) g.fill(left + (right - left) * i / 10, 16, left + (right - left) * i / 10 + 1, 20, 0x30000000);
    }

    private static String amount(double value) {
        return value >= 100 || Math.abs(value - Math.round(value)) < 0.05 ? String.format("%,d", Math.round(value)) : String.format("%,.1f", value);
    }
}
