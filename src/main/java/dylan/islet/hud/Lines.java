package dylan.islet.hud;

import java.util.List;
import java.util.function.Function;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

//a widget that is a few lines of text on a panel
public class Lines extends Widget {
    private final Function<Stats, List<Component>> build;
    private List<Component> lines = List.of();
    private int width, builtFor = -1;
    private boolean builtSample;

    public Lines(String id, Anchor anchor, int dx, int dy, Function<Stats, List<Component>> build) {
        super(id, anchor, dx, dy);
        this.build = build;
    }

    private List<Component> lines() {
        if (builtFor != Hud.version || builtSample != Hud.editing) {
            builtFor = Hud.version;
            builtSample = Hud.editing;
            lines = build.apply(Hud.view());
            width = 0;
            for (Component line : lines) width = Math.max(width, Draw.font().width(line));
        }
        return lines;
    }

    @Override
    public boolean shows() {
        return !lines().isEmpty();
    }

    @Override
    public int width() {
        return lines().isEmpty() ? 0 : width + Draw.PAD * 2;
    }

    @Override
    public int height() {
        return lines().isEmpty() ? 0 : lines().size() * Draw.LINE - 1 + Draw.PAD * 2;
    }

    @Override
    public void draw(GuiGraphicsExtractor g, float tick) {
        Draw.panel(g, width(), height());
        int y = Draw.PAD;
        for (Component line : lines()) {
            int free = width - Draw.font().width(line);
            Draw.text(g, line, Draw.PAD + Math.round(free * place.anchor.x), y, 0xFFFFFFFF);
            y += Draw.LINE;
        }
    }
}
