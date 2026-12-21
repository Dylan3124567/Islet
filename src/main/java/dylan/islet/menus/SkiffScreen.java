package dylan.islet.menus;

import com.mojang.blaze3d.platform.InputConstants;
import dylan.islet.Settings;
import java.nio.file.Path;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Util;

public final class SkiffScreen extends Screen {
    private static final int W = 280, H = 212, GOLD = 0xFFFFDB6B, ICE = 0xFF87F4F2, INK = 0xFF141633;
    private static final Rect BACK = new Rect(201, 191, 76, 18);
    private static final Rect PAUSE = new Rect(103, 191, 96, 18);
    private static final Path FILE = FabricLoader.getInstance().getGameDir().resolve("islet/skiff.json");
    private static final int[] COLORS = {INK, 0xFFFDF8DF, GOLD, 0xFFE78B33, 0xFFAA462F, 0xFFFB485C,
        0xFF922F53, 0xFF502951, ICE, 0xFF28B9CB, 0xFF27649A, 0xFFBAC9FF};
    private static final String[] SHIP = {
        "......00000......", "......055650.....", "......03000......", ".....0030........",
        "....010310.......", "...01103110......", "..0111031110.....", ".0BB1103111B0....",
        ".0000003BBBBB0...", "0.....03000000000", "02222222222222230", ".033333333333340.",
        "..04A88A99A8840..", "...00000000000...", "....89....98.....", "....8......8....."};
    private static final String[] STAR = {
        ".....4.....", "....424....", "....414....", "...42124...", "44421112444", "32111111123",
        ".321111123.", "..4211124..", "..4222224..", "..4223224..", ".4324.4234.", ".44.....44."};
    private static final String[] FIRE = {
        ".....5.....", "..5..25....", "..35525.5..", "..5232255..", ".532333235.", ".536777635.",
        "55755567755", "56756B57665", ".675557776.", ".677677776.", "..6777776..", "...66666..."};
    private static final String[] HEART = {".55.55.", "5155555", "5555555", ".55556.", "..556..", "...6..."};

    private static void sprite(GuiGraphicsExtractor g, String[] art, int x, int y, int scale) {
        for (String row : art) {
            for (int i = 0; i < row.length();) {
                int j = i + 1;
                while (j < row.length() && row.charAt(j) == row.charAt(i)) j++;
                int color = Character.digit(row.charAt(i), 16);
                if (color >= 0) g.fill(x + i * scale, y, x + j * scale, y + scale, COLORS[color]);
                i = j;
            }
            y += scale;
        }
    }

    static final class Launch extends Button {
        Launch(OnPress press) {
            super(0, 0, 23, 24, text("hint"), press, DEFAULT_NARRATION);
            setTooltip(Tooltip.create(getMessage()));
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor g, int mx, int my, float a) {
            if (isHoveredOrFocused()) g.outline(getX(), getY() + 1, 23, 21, GOLD);
            sprite(g, SHIP, getX() + 3, getY() + 4 + (int) Math.round(1.5 * Math.sin(Util.getMillis() / 275.0)), 1);
        }
    }

    private final MenuScreen parent;
    private Skiff game = new Skiff();
    private int left, top, scale, best, direction, repeat, flash, points, actionKey;
    private boolean playing, record;

    SkiffScreen(MenuScreen parent) {
        super(text("title"));
        this.parent = parent;
        var value = Settings.read(FILE).get("best");
        if (value != null && value.isJsonPrimitive() && value.getAsJsonPrimitive().isNumber())
            best = Math.max(0, value.getAsInt());
    }

    private static Component text(String name, Object... args) {
        return Component.translatable("islet.skiff." + name, args);
    }

    @Override
    protected void init() {
        scale = Math.max(1, Math.min((width - 8) / W, (height - 8) / H));
        left = (width - W * scale) / 2;
        top = (height - H * scale) / 2;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public Component getNarrationMessage() {
        return title.copy().append(". ").append(text("rules")).append(" ").append(text("move"))
            .append(". ").append(text(playing ? "pause" : game.lives == 0 ? "again" : "start"));
    }

    @Override
    public void onClose() {
        if (minecraft.gui.screen() == this)
            minecraft.gui.setScreen(minecraft.player != null && minecraft.player.containerMenu == parent.getMenu() ? parent : null);
    }

    @Override
    public void removed() {
        saveBest();
    }

    private void saveBest() {
        if (game.score <= best) return;
        record = true;
        best = game.score;
        Settings.write(FILE, "{\"best\":" + best + "}");
    }

    private void toggle() {
        if (game.lives == 0) {
            game = new Skiff();
            record = false;
            flash = 0;
        }
        playing = !playing;
        direction = 0;
    }

    @Override
    public void tick() {
        if (minecraft.player == null || minecraft.player.containerMenu != parent.getMenu()) {
            onClose();
            return;
        }
        if (!playing) return;
        if (direction != 0 && --repeat <= 0) move();
        if (flash > 0) flash--;
        int lives = game.lives, score = game.score;
        game.tick();
        if (game.lives != lives || game.score != score) {
            flash = 10;
            points = game.score - score;
            float pitch = points == 0 ? 0.55f : 1 + points * 0.17f;
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_BIT.value(), pitch, 0.16f));
        }
        if (game.lives == 0) {
            playing = false;
            saveBest();
        }
    }

    private void move() {
        game.target = Math.clamp(game.target + direction, 0, 6);
        repeat = 4;
    }

    private int direction(int key) {
        return switch (key) {
            case InputConstants.KEY_LEFT, InputConstants.KEY_A -> -1;
            case InputConstants.KEY_RIGHT, InputConstants.KEY_D -> 1;
            default -> 0;
        };
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int step = direction(event.key());
        if (event.key() == InputConstants.KEY_SPACE || event.key() == InputConstants.KEY_RETURN) {
            if (actionKey == 0) toggle();
            actionKey = event.key();
        } else if (playing && step != 0) {
            if (direction != step) {
                direction = step;
                move();
            }
        } else return super.keyPressed(event);
        return true;
    }

    @Override
    public boolean keyReleased(KeyEvent event) {
        if (event.key() == actionKey) actionKey = 0;
        if (direction(event.key()) == direction) direction = 0;
        return super.keyReleased(event);
    }

    @Override
    public void mouseMoved(double x, double y) {
        if (playing && y < top + 188 * scale) {
            game.target = Math.clamp((int) ((x - left) / (40 * scale)), 0, 6);
            direction = 0;
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean twice) {
        if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) return false;
        double x = (event.x() - left) / scale, y = (event.y() - top) / scale;
        if (BACK.has(x, y)) onClose();
        else if (!playing || PAUSE.has(x, y)) toggle();
        else mouseMoved(event.x(), event.y());
        return true;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float a) {
        g.pose().pushMatrix();
        g.pose().translate(left, top);
        g.pose().scale(scale, scale);
        g.fill(-3, -3, W + 3, H + 3, INK);
        g.outline(-2, -2, W + 4, H + 4, 0xFF8388CA);
        sky(g, playing ? game.ticks + a : game.ticks);
        int x = playing ? Math.round(game.previousX + a * (game.x - game.previousX)) : game.x;
        int lane = game.target * 40;
        g.fillGradient(lane, 82, lane + 40, 185, 0x0087F4F2, 0x5587F4F2);
        g.fill(lane + 3, 183, lane + 37, 185, ICE);
        sprite(g, SHIP, x - 17, 148, 2);
        for (var wave : game.waves) {
            int y = 22 + Math.round((game.ticks - wave.start() - (playing ? 1 - a : 0)) * 134 / Skiff.FALL);
            for (int i = 0; i < 7; i++) {
                if (wave.in(i)) sprite(g, wave.fire() ? FIRE : STAR, 15 + 40 * i, y, 1);
            }
        }
        if (flash > 0) {
            if (points == 0) g.outline(0, 20, W, 168, 0xFFFF626B);
            g.centeredText(font, points == 0 ? "-1" : "+" + points, x, 126 + flash, points == 0 ? 0xFFFF9B99 : GOLD);
        }
        sprite(g, STAR, 6, 4, 1);
        g.text(font, game.score + "  x" + game.multiplier(), 22, 6, GOLD);
        g.centeredText(font, title, W / 2, 6, ICE);
        Component high = text("best", Math.max(best, game.score));
        g.text(font, high, W - 37 - font.width(high), 6, 0xFFFFFFFF);
        for (int i = 0; i < game.lives; i++) sprite(g, HEART, W - 31 + i * 9, 7, 1);
        g.text(font, text("move"), 6, 196, ICE);
        double px = (mx - left) / (double) scale, py = (my - top) / (double) scale;
        g.centeredText(font, Component.translatable("gui.back").append(" [Esc]"), 239, 196, BACK.has(px, py) ? GOLD : 0xFFFFFFFF);
        if (playing) g.centeredText(font, text("pause"), 151, 196, PAUSE.has(px, py) ? GOLD : 0xFFFFFFFF);
        else {
            g.fill(10, 63, W - 10, 132, 0xEF141633);
            g.outline(10, 63, W - 20, 69, 0xFF8388CA);
            Component heading = game.lives == 0 ? text(record ? "record" : "over", game.score) :
                game.ticks == 0 ? title : text("paused");
            g.centeredText(font, heading, W / 2, 72, GOLD);
            sprite(g, STAR, 19, 89, 1);
            sprite(g, FIRE, W - 30, 89, 1);
            g.centeredText(font, text("rules"), W / 2, 91, 0xFFFFFFFF);
            g.centeredText(font, text(game.lives == 0 ? "again" : "start"), W / 2, 112, ICE);
        }
        g.pose().popMatrix();
    }

    private static void sky(GuiGraphicsExtractor g, float time) {
        g.fillGradient(0, 20, W, 188, 0xFF1B2354, 0xFF995BA4);
        g.fillGradient(0, 132, W, 188, 0x00FF9967, 0xFFFFAA78);
        for (int i = 0; i < 72; i++) {
            int x = (i * 101 + 23) % W, y = 22 + (i * i * 17 + i * 13) % 118;
            int alpha = (int) (128 + 80 * Math.sin(i + time * 0.09));
            g.fill(x, y, x + 1, y + 1, alpha << 24 | 0xD3F5FF);
        }
        for (int y = -11; y <= 11; y++) {
            int edge = (int) Math.sqrt(130 - y * y);
            int cut = 7 - (int) Math.sqrt(Math.max(0, 123 - (y + 3) * (y + 3)));
            g.fill(243 - edge, 44 + y, 243 + Math.min(edge, cut), 45 + y, 0xFFFFE7AC);
        }
        for (int i = 0; i < 7; i++) {
            int x = 17 + (int) ((i * 99 + time * 0.25f) % (W - 34)), y = 72 + i * 13;
            g.fill(x - 16, y, x + 16, y + 2, 0x44FFC5D9);
            g.fill(x - 7, y - 3, x + 4, y, 0x44FFC5D9);
        }
        for (int x = 0; x < W; x += 4) {
            int y = 143 + Math.abs(x % 72 - 36) / 2;
            g.fill(x, y, x + 4, 188, 0xFF634979);
            g.fill(x, 157 + Math.abs(x % 88 - 24) / 3, x + 4, 188, 0xFF383862);
        }
    }
}
