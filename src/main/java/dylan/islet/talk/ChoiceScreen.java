package dylan.islet.talk;

import com.mojang.blaze3d.platform.InputConstants;
import dylan.islet.Islet;
import dylan.islet.ui.Ui;
import dylan.islet.words.Words;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;

//the answers an npc gives you, as buttons over the talk box. clicking one is the same as clicking it in chat
public class ChoiceScreen extends Screen {
    private static final int HEIGHT = 20;
    final List<Line.Choice> choices;
    Component fallback;

    public ChoiceScreen(List<Line.Choice> choices) {
        super(Component.translatable("islet.talk.choose"));
        this.choices = choices;
    }

    static boolean fits(int count) {
        return count * (HEIGHT + 2) + 8 <= Minecraft.getInstance().getWindow().getGuiScaledHeight();
    }

    private boolean besideTalk() {
        return Talk.showing() && Talk.top() >= 18 + choices.size() * (HEIGHT + 2);
    }

    private int buttonWidth() {
        int widest = 120;
        for (Line.Choice choice : choices) widest = Math.max(widest, font.width(Words.line(choice.label())) + 34);
        return Math.min(widest, width - 20);
    }

    private int x() {
        return besideTalk() ? Math.max(10, Talk.right() - buttonWidth()) : (width - buttonWidth()) / 2;
    }

    public net.minecraft.client.renderer.Rect2i bounds() {
        return new net.minecraft.client.renderer.Rect2i(x(), y(0), buttonWidth(), choices.size() * (HEIGHT + 2));
    }

    private int y(int i) {
        int bottom = besideTalk() ? Talk.top() - 14 : height / 2 + choices.size() * (HEIGHT + 2) / 2;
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
        if (besideTalk()) Talk.draw(g);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float a) {
        int over = at(mx, my);
        for (int i = 0; i < choices.size(); i++) {
            Ui.sprite(g, Islet.id("talk/name"), x(), y(i), buttonWidth(), HEIGHT);
            if (i == over) g.fill(x() + 2, y(i) + 2, x() + buttonWidth() - 2, y(i) + HEIGHT - 2, 0x30FFE9B0);
            if (i < 9) {
                var key = minecraft.options.keyHotbarSlots[i];
                String hint = key.getTranslatedKeyMessage().getString();
                if (!key.isUnbound() && font.width(hint) <= 12) g.text(font, hint, x() + 8, y(i) + 6, 0xFFC9A86A, true);
            }
            String label = Words.line(choices.get(i).label()).getString();
            if (font.width(label) > buttonWidth() - 30) {
                if (i == over) g.setTooltipForNextFrame(font, Component.literal(label), mx, my);
                label = font.plainSubstrByWidth(label, buttonWidth() - 36) + "…";
            }
            g.text(font, label, x() + 22, y(i) + 6, i == over ? 0xFFFFFFFF : 0xFFFFF2D0, true);
        }
    }

    private void pick(int i) {
        Minecraft mc = Minecraft.getInstance();
        if (choices.get(i).click() instanceof ClickEvent.SuggestCommand suggestion) {
            mc.gui.setScreen(new ChatScreen(suggestion.command(), false));
            return;
        }
        mc.gui.setScreen(null);
        defaultHandleGameClickEvent(choices.get(i).click(), mc, null);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean twice) {
        if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) return false;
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
    public void onClose() {
        if (fallback != null) minecraft.gui.hud.getChat().addServerSystemMessage(fallback);
        super.onClose();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
