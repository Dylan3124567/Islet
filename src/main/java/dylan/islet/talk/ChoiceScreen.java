package dylan.islet.talk;

import dylan.islet.Islet;
import dylan.islet.ui.Ui;
import dylan.islet.words.Words;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

//the answers an npc gives you, as buttons over the talk box. clicking one is the same as clicking it in chat
public class ChoiceScreen extends Screen {
    private static final int HEIGHT = 20;
    private final List<Line.Choice> choices;

    public ChoiceScreen(List<Line.Choice> choices) {
        super(Component.translatable("islet.talk.choose"));
        this.choices = choices;
    }

    private int buttonWidth() {
        int widest = 120;
        for (Line.Choice choice : choices) widest = Math.max(widest, font.width(Words.line(choice.label())) + 34);
        return Math.min(widest, width - 20);
    }

    private int x() {
        return Talk.showing() ? Talk.right() - buttonWidth() : (width - buttonWidth()) / 2;
    }

    private int y(int i) {
        int bottom = Talk.showing() ? Talk.top() - 14 : height / 2 + choices.size() * (HEIGHT + 2) / 2;
        return bottom - (choices.size() - i) * (HEIGHT + 2);
    }

    private int at(double mx, double my) {
        for (int i = 0; i < choices.size(); i++) {
            if (mx >= x() && mx < x() + buttonWidth() && my >= y(i) && my < y(i) + HEIGHT) return i;
        }
        return -1;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float a) {
        Talk.draw(g);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float a) {
        int over = at(mx, my);
        for (int i = 0; i < choices.size(); i++) {
            Ui.sprite(g, Islet.id("talk/name"), x(), y(i), buttonWidth(), HEIGHT);
            if (i == over) g.fill(x() + 2, y(i) + 2, x() + buttonWidth() - 2, y(i) + HEIGHT - 2, 0x30FFE9B0);
            g.text(font, (i + 1) + "", x() + 8, y(i) + 6, 0xFFC9A86A, true);
            g.text(font, Words.line(choices.get(i).label()).getString(), x() + 22, y(i) + 6, i == over ? 0xFFFFFFFF : 0xFFFFF2D0, true);
        }
    }

    private void pick(int i) {
        Minecraft mc = Minecraft.getInstance();
        mc.gui.setScreen(null);
        defaultHandleGameClickEvent(choices.get(i).click(), mc, null);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean twice) {
        int i = at(event.x(), event.y());
        if (i < 0) return super.mouseClicked(event, twice);
        pick(i);
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        for (int i = 0; i < choices.size() && i < 9; i++) {
            if (minecraft.options.keyHotbarSlots[i].matches(event)) {
                pick(i);
                return true;
            }
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
