package dylan.islet.popups;

import com.mojang.blaze3d.platform.InputConstants;
import dylan.islet.Islet;
import dylan.islet.inventory.Commands;
import dylan.islet.ui.Ender;
import dylan.islet.words.Words;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.fabricmc.fabric.api.event.Event;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ResolvableProfile;

//parties, friends, trades and the co-op, a window into the end on the bottom right. what you can click in chat is a button here
public class Social {
    private static final int MAX = 4;
    private static final int WRAP = 168;
    private static final int FACE = 24;
    private static final int PAD = 8;
    private static final int BUTTON = Ender.BUTTON;
    private static final int GAP = 4;
    private static final int OPEN = 7; //ticks
    private static final int CLOSE = 5;
    private static final int SPARKS = 14; //ticks they fly
    private static final int RISE = 14;

    private static final Identifier FIRST = Islet.id("first");

    private static class Card {
        final Invite invite;
        final List<Component> original;
        final List<FormattedCharSequence> lines = new ArrayList<>();
        final int life;
        int age;
        int closing = -1; //ticks since it started to close
        float y = -1;

        Card(Invite invite, List<Component> original) {
            this.invite = invite;
            this.original = original;
            for (Component line : invite.text()) lines.addAll(font().split(invite.chat() ? line : Words.line(line), WRAP));
            if (invite.chat() && lines.size() > 5) {
                lines.subList(4, lines.size()).clear();
                lines.add(Component.literal("…").getVisualOrderText());
            }
            life = (invite.seconds() > 0 ? invite.seconds() : Popups.settings.seconds) * 20;
        }

        boolean asks() {
            return !invite.choices().isEmpty();
        }

        int width() {
            int widest = 0;
            for (FormattedCharSequence line : lines) widest = Math.max(widest, font().width(line));
            int buttons = -GAP;
            for (Invite.Choice choice : invite.choices()) buttons += buttonWidth(this, choice) + GAP;
            return Math.max(widest + FACE + PAD * 3, buttons + PAD * 2);
        }

        int body() {
            return Math.max(FACE, lines.size() * 10 - 1);
        }

        int height() {
            return PAD * 2 + body() + (asks() ? BUTTON + GAP + 3 : 0);
        }

        void close() {
            if (closing < 0) closing = 0;
        }
    }

    private static final List<Card> CARDS = new ArrayList<>(); //newest first
    private static KeyMapping accept;
    private static KeyMapping deny;

    public static void setup() {
        accept = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.islet.accept", InputConstants.KEY_J, Islet.KEYS));
        deny = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.islet.deny", InputConstants.KEY_K, Islet.KEYS));
        //over the screen when one is open, so nothing covers the buttons
        ScreenEvents.AFTER_INIT.register((mc, screen, width, height) -> {
            ScreenEvents.afterExtract(screen).register((open, g, mx, my, tick) -> {
                if (CARDS.isEmpty()) return;
                g.nextStratum();
                draw(g, mx, my, tick);
            });
            //first in line, jei would take the click for the item under the card
            var clicks = ScreenMouseEvents.allowMouseClick(screen);
            clicks.addPhaseOrdering(FIRST, Event.DEFAULT_PHASE);
            clicks.register(FIRST, (open, event) -> !click(event.x(), event.y(), event.button()));
        });
    }

    private static Font font() {
        return Minecraft.getInstance().font;
    }

    public static boolean busy() {
        return !CARDS.isEmpty();
    }

    public static void clear() {
        CARDS.clear();
    }

    public static void add(Invite invite) {
        add(invite, List.of());
    }

    static void add(Invite invite, List<Component> original) {
        //an answer or a newer one takes the place of what you were asked
        CARDS.removeIf(card -> card.invite.equals(invite) || card.asks() && !invite.who().isEmpty()
            && card.invite.who().equalsIgnoreCase(invite.who()) && (card.invite.chat() && invite.chat() || !card.invite.chat() && invite.choices().isEmpty()));
        CARDS.addFirst(new Card(invite, original));
        fit();
        if (Popups.settings.sounds && !CARDS.isEmpty()) Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.END_PORTAL_FRAME_FILL, invite.choices().isEmpty() ? 1.5f : 1.1f, 0.5f));
    }

    //A window resize or a new dialogue can take away space after a request arrived.
    private static void fit() {
        if (CARDS.isEmpty()) return;
        int room = bottom() - GAP;
        int shown = 0;
        for (var it = CARDS.iterator(); it.hasNext();) {
            Card card = it.next();
            if (shown >= MAX || card.height() > room || left(card) < GAP) {
                if (card.closing < 0) Popups.keep(card.original);
                it.remove();
                continue;
            }
            shown++;
            room -= card.height() + GAP;
        }
    }

    public static void tick(Minecraft mc) {
        for (Card card : CARDS) {
            card.age++;
            if (card.closing >= 0) card.closing++;
            else if (card.age > card.life) card.close();
        }
        CARDS.removeIf(card -> card.closing > CLOSE);
        fit();
        boolean walking = mc.gui.screen() == null && !mc.gui.hud.isHidden();
        boolean yes = accept.consumeClick(), no = deny.consumeClick();
        while (accept.consumeClick() || deny.consumeClick()) { }
        if (walking && yes != no) answer(yes ? Social::yes : Invite.Choice::no);
    }

    //the keys answer the newest one
    private static void answer(Predicate<Invite.Choice> wanted) {
        Card card = asking();
        if (card != null) card.invite.choices().stream().filter(wanted).findFirst().ifPresent(choice -> pick(card, choice));
    }

    private static Card asking() {
        for (Card card : CARDS) {
            if (card.closing < 0 && card.asks()) return card;
        }
        return null;
    }

    private static void pick(Card card, Invite.Choice choice) {
        if (choice.command().isEmpty() || Commands.run(choice.command())) card.close();
    }

    //true when it was ours. the right button closes a card without an answer
    private static boolean click(double mx, double my, int button) {
        for (Card card : CARDS) {
            int x = left(card);
            int y = Math.round(card.y);
            if (card.y < 0 || mx < x || mx >= x + card.width() || my < y || my >= y + card.height()) continue;
            if (card.closing >= 0 || card.age < OPEN) return true;
            if (button == InputConstants.MOUSE_BUTTON_RIGHT || !card.asks()) {
                card.close();
                return true;
            }
            if (button != InputConstants.MOUSE_BUTTON_LEFT) return true;
            int at = x + PAD;
            for (Invite.Choice choice : card.invite.choices()) {
                if (over(card, at, choice, mx, my)) pick(card, choice);
                at += buttonWidth(card, choice) + GAP;
            }
            return true;
        }
        return false;
    }

    //the middle of a button, for tests
    public static int[] spot(int index, String name) {
        Card card = CARDS.get(index);
        int x = left(card) + PAD;
        for (Invite.Choice choice : card.invite.choices()) {
            if (choice.name().equals(name)) return new int[] {x + buttonWidth(card, choice) / 2, Math.round(card.y) + card.height() - PAD - BUTTON / 2 - 2};
            x += buttonWidth(card, choice) + GAP;
        }
        return null;
    }

    private static boolean over(Card card, int x, Invite.Choice choice, double mx, double my) {
        int y = Math.round(card.y) + card.height() - PAD - BUTTON - 2;
        return mx >= x && mx < x + buttonWidth(card, choice) && my >= y && my < y + BUTTON;
    }

    private static int left(Card card) {
        return Minecraft.getInstance().getWindow().getGuiScaledWidth() - card.width() - 4;
    }

    private static Component label(Invite.Choice choice) {
        return Component.translatable("islet.social." + choice.name());
    }

    private static boolean yes(Invite.Choice choice) {
        return !choice.no() && !choice.name().equals("block");
    }

    private static String hint(Card card, Invite.Choice choice) {
        if (card != asking()) return "";
        KeyMapping key = yes(choice) ? accept : choice.no() ? deny : null;
        if (key == null || key.isUnbound()) return "";
        String label = key.getTranslatedKeyMessage().getString().toUpperCase(Locale.ROOT);
        return font().width(label) > 32 ? "" : label;
    }

    private static int buttonWidth(Card card, Invite.Choice choice) {
        String hint = hint(card, choice);
        return font().width(label(choice)) + 14 + (hint.isEmpty() ? 0 : font().width(hint) + 9);
    }

    private static int bottom() {
        return Toasts.floor(CARDS.stream().mapToInt(Card::width).max().orElse(0));
    }

    //the top of the pile, the other popups go on top of it
    static float top(float tick) {
        float top = bottom();
        for (Card card : CARDS) top -= (card.height() + GAP) * (1 - out(card, tick));
        return top;
    }

    private static float out(Card card, float tick) {
        return card.closing < 0 ? 0 : Math.min(1, (card.closing + tick) / CLOSE);
    }

    //the hud draws it while you walk around, with the mouse nowhere
    public static void draw(GuiGraphicsExtractor g, float tick) {
        if (Minecraft.getInstance().gui.screen() == null) draw(g, -1, -1, tick);
    }

    private static void draw(GuiGraphicsExtractor g, int mx, int my, float tick) {
        float bottom = bottom();
        //the oldest stays at the bottom, so a new one never slides under your mouse
        for (int i = CARDS.size() - 1; i >= 0; i--) {
            Card card = CARDS.get(i);
            float y = bottom - card.height();
            card.y = card.y < 0 ? y + RISE : Math.min(y + RISE, card.y + (y - card.y) * 0.2f);
            if (Math.abs(card.y - y) < 0.5f) card.y = y;
            float out = out(card, tick);
            one(g, card, mx, my, tick, out);
            bottom -= (card.height() + GAP) * (1 - out);
        }
    }

    //opens from a slit like a portal, and closes back into it
    private static void one(GuiGraphicsExtractor g, Card card, int mx, int my, float tick, float out) {
        int width = card.width();
        int height = card.height();
        float in = Math.min(1, (card.age + tick) / OPEN);
        float wide = in < 1 ? Math.max(0.03f, Toasts.overshoot(in)) : 1 - out * 0.97f;
        g.pose().pushMatrix();
        g.pose().translate(left(card), Math.round(card.y));
        g.pose().pushMatrix();
        g.pose().scaleAround(wide, 1, width / 2f, height / 2f);

        Ender.back(g, width, height, card.age + tick);
        if (in > 0.6f && out < 0.4f) {
            face(g, card.invite.who());
            int textY = PAD + (card.body() - card.lines.size() * 10 + 1) / 2 + 1;
            for (FormattedCharSequence line : card.lines) {
                g.text(font(), line, PAD * 2 + FACE, textY, Ender.TEXT, true);
                textY += 10;
            }
            buttons(g, card, mx, my);
        }
        Ender.frame(g, width, height);
        if (card.asks()) time(g, card, width, height, tick);
        g.pose().popMatrix();
        sparks(g, width, height, card.closing < 0 ? (card.age + tick) / SPARKS : 1 - out);
        g.pose().popMatrix();
    }

    private static void face(GuiGraphicsExtractor g, String who) {
        g.fill(PAD, PAD, PAD + FACE, PAD + FACE, 0xFF2A1548);
        g.outline(PAD, PAD, FACE, FACE, 0xFF8A4FD0);
        if (who.isEmpty()) {
            g.item(new ItemStack(Items.ENDER_EYE), PAD + 4, PAD + 4);
            return;
        }
        var server = Minecraft.getInstance().getConnection();
        var here = server == null ? null : server.getPlayerInfoIgnoreCase(who);
        if (here != null) PlayerFaceExtractor.extractRenderState(g, here.getSkin(), PAD + 2, PAD + 2, FACE - 4);
        else PlayerFaceExtractor.extractRenderState(g, ResolvableProfile.createUnresolved(who), PAD + 2, PAD + 2, FACE - 4);
    }

    private static void buttons(GuiGraphicsExtractor g, Card card, int mx, int my) {
        int x = PAD;
        int y = card.height() - PAD - BUTTON - 2;
        for (Invite.Choice choice : card.invite.choices()) {
            int width = buttonWidth(card, choice);
            Ender.button(g, font(), label(choice), x, y, width, yes(choice), over(card, left(card) + x, choice, mx, my));
            String hint = hint(card, choice);
            if (!hint.isEmpty()) {
                int at = x + width - font().width(hint) - 7;
                g.fill(at - 3, y + 3, at + font().width(hint) + 2, y + BUTTON - 3, 0x70000000);
                g.text(font(), hint, at, y + 4, 0xFFCFC0E8, false);
            }
            x += width + GAP;
        }
    }

    //how long you have left to answer
    private static void time(GuiGraphicsExtractor g, Card card, int width, int height, float tick) {
        float left = Math.clamp(1 - (card.age + tick) / card.life, 0, 1);
        boolean late = left < 0.2f;
        int right = PAD + Math.round((width - PAD * 2) * left);
        g.fill(PAD, height - 8, width - PAD, height - 6, 0xFF1F1136);
        g.fill(PAD, height - 8, right, height - 7, late ? 0xFFFF8AD0 : 0xFF8FF0DC);
        g.fill(PAD, height - 7, right, height - 6, late ? 0xFFC04A98 : 0xFF3FA898);
    }

    //the purple bits an enderman leaves behind. they fly out of a card that opens and into one that closes
    private static void sparks(GuiGraphicsExtractor g, int width, int height, float far) {
        if (far <= 0 || far >= 1) return;
        int alpha = (int) (255 * (1 - far * 0.9f));
        for (int i = 0; i < 26; i++) {
            float angle = i * 2.399f;
            float reach = (0.35f + i % 5 * 0.16f) * far;
            int x = Math.round(width / 2f + (float) Math.cos(angle) * reach * width * 0.62f);
            int y = Math.round(height / 2f + (float) Math.sin(angle) * reach * height * 0.95f);
            int size = i % 3 == 0 ? 2 : 1;
            g.fill(x, y, x + size, y + size, alpha << 24 | (i % 4 == 0 ? 0xF0C8FF : i % 2 == 0 ? 0xC060F0 : 0x8030C0));
        }
    }
}
