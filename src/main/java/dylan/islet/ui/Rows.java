package dylan.islet.ui;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.ContainerObjectSelectionList;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.network.chat.Component;

//the scrolling list of settings
class Rows extends ContainerObjectSelectionList<Rows.Row> {
    static final int ROW = 28, RESET = 44;

    Rows(Minecraft mc, int width, int height, int y) {
        super(mc, width, height, y, ROW);
    }

    void clear() {
        clearEntries();
    }

    void add(Row row) {
        addEntry(row);
    }

    @Override
    public int getRowWidth() {
        return Math.min(width - 40, 500);
    }

    //a header when setting is null
    static class Row extends ContainerObjectSelectionList.Entry<Row> {
        private final Setting setting;
        private final Component name, tip;
        private final AbstractWidget control;
        private final Button reset;

        Row(Setting setting, Component name, Component tip, Runnable refill) {
            this.setting = setting;
            this.name = name;
            this.tip = tip;
            this.control = setting == null ? null : setting.control();
            this.reset = setting == null ? null : Button.builder(Component.translatable("islet.ui.reset"), b -> {
                setting.set(setting.fallback);
                refill.run();
            }).size(RESET, 20).build();
        }

        @Override
        public void extractContent(GuiGraphicsExtractor g, int mouseX, int mouseY, boolean hovered, float a) {
            var font = Minecraft.getInstance().font;
            int x = getContentX(), y = getContentY(), w = getContentWidth();
            if (setting == null) {
                g.text(font, name, x + 4, y + 14, 0xFFFFD866, true);
                return;
            }
            control.setPosition(x + w - RESET - 4 - Setting.CONTROL, y + 4);
            control.extractRenderState(g, mouseX, mouseY, a);
            reset.setPosition(x + w - RESET, y + 4);
            reset.active = !setting.isDefault();
            reset.extractRenderState(g, mouseX, mouseY, a);

            int room = w - RESET - Setting.CONTROL - 16;
            boolean hasTip = !tip.getString().isEmpty();
            g.text(font, fit(font, name.getString(), room), x + 4, y + (hasTip ? 5 : 10), 0xFFFFFFFF, true);
            if (hasTip) g.text(font, fit(font, tip.getString(), room), x + 4, y + 16, 0xFFB8B8B8, false);
        }

        //cuts the text with dots, the full tip is in the tooltip of the control
        private static String fit(net.minecraft.client.gui.Font font, String text, int room) {
            if (font.width(text) <= room) return text;
            return font.plainSubstrByWidth(text, room - font.width("...")) + "...";
        }

        @Override
        public List<? extends GuiEventListener> children() {
            return setting == null ? List.of() : List.of(control, reset);
        }

        @Override
        public List<? extends NarratableEntry> narratables() {
            return setting == null ? List.of() : List.of(control, reset);
        }
    }
}
