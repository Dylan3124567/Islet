package dylan.islet.ui;

import dylan.islet.Settings;
import dylan.islet.hud.HudEditor;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

//a tab for every section in Settings, built from the public fields of the section objects
public class SettingsScreen extends Screen {
    private static final int FOOTER = 34;

    private final Screen parent;
    private String tab = "";
    private String query = "";
    private Rows rows;
    private EditBox search;
    private final Map<String, Button> tabs = new HashMap<>();

    public SettingsScreen(Screen parent) {
        this(parent, Settings.sections().isEmpty() ? "" : Settings.sections().keySet().iterator().next());
    }

    public SettingsScreen(Screen parent, String tab) {
        super(Component.translatable("islet.ui.settings"));
        this.parent = parent;
        this.tab = tab;
    }

    @Override
    protected void init() {
        search = new EditBox(font, width / 2 - 100, 20, 200, 18, Component.translatable("islet.ui.search"));
        search.setHint(Component.translatable("islet.ui.search"));
        search.setValue(query);
        search.setResponder(text -> {
            query = text.toLowerCase(Locale.ROOT).trim();
            fill();
        });
        addRenderableWidget(search);
        setInitialFocus(search);

        tabs.clear();
        int y = 40;
        int wide = 0;
        List<String> line = new ArrayList<>();
        for (String section : Settings.sections().keySet()) {
            int each = font.width(sectionName(section)) + 14;
            if (wide + each > width - 16 && !line.isEmpty()) {
                tabLine(line, wide, y);
                line.clear();
                wide = 0;
                y += 19;
            }
            line.add(section);
            wide += each;
        }
        tabLine(line, wide, y);

        rows = addRenderableWidget(new Rows(minecraft, width, height - y - 22 - FOOTER, y + 22));
        fill();
        addRenderableWidget(Button.builder(Component.translatable("islet.ui.hudEditor"), b -> minecraft.gui.setScreen(parent instanceof HudEditor ? parent : new HudEditor(this)))
            .bounds(width / 2 - 154, height - 26, 100, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("islet.ui.windows"), b -> minecraft.gui.setScreen(new WindowEditor(this)))
            .bounds(width / 2 - 50, height - 26, 100, 20).build());
        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, b -> onClose()).bounds(width / 2 + 54, height - 26, 100, 20).build());
    }

    private void tabLine(List<String> sections, int wide, int y) {
        int x = (width - wide) / 2;
        for (String section : sections) {
            int each = font.width(sectionName(section)) + 14;
            Button button = Button.builder(sectionName(section), b -> {
                tab = section;
                search.setValue("");
                rebuildWidgets();
            }).bounds(x, y, each, 18).build();
            tabs.put(section, button);
            addRenderableWidget(button);
            x += each;
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float a) {
        super.extractRenderState(g, mx, my, a);
        g.centeredText(font, title, width / 2, 7, 0xFFFFFFFF);
    }

    @Override
    public void removed() {
        Settings.save();
        dylan.islet.hud.Hud.changed();
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(parent);
    }

    private void fill() {
        rows.clear();
        boolean searching = !query.isEmpty();
        tabs.forEach((section, button) -> button.active = searching || !section.equals(tab)); //the open tab looks pressed
        for (var section : Settings.sections().entrySet()) {
            if (!searching && !section.getKey().equals(tab)) continue;
            boolean headed = false;
            for (Setting setting : Setting.of(section.getKey(), section.getValue())) {
                if (searching && !setting.matches(query)) continue;
                if (searching && !headed) rows.add(new Rows.Row(null, sectionName(section.getKey()), Component.empty(), this::fill));
                headed = true;
                rows.add(new Rows.Row(setting, setting.name, setting.tip, () -> {
                    double scroll = rows.scrollAmount();
                    fill();
                    rows.setScrollAmount(scroll);
                }));
            }
        }
        rows.setScrollAmount(0);
    }

    private static Component sectionName(String section) {
        return Setting.text("islet.settings." + section, Setting.pretty(section));
    }
}
