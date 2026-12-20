package dylan.islet.ui;

import net.minecraft.network.chat.Component;

//a slider for a number field, the Range annotation gives the ends
class Slider extends net.minecraft.client.gui.components.AbstractSliderButton {
    private final Setting setting;
    private final double min, max;

    Slider(Setting setting, double min, double max) {
        super(0, 0, Setting.CONTROL, 20, Component.empty(), (((Number) setting.get()).doubleValue() - min) / (max - min));
        this.setting = setting;
        this.min = min;
        this.max = max;
        updateMessage();
    }

    private double current() {
        return min + value * (max - min);
    }

    @Override
    protected void updateMessage() {
        Class<?> type = setting.field.getType();
        boolean whole = type == int.class || type == long.class;
        setMessage(Component.literal(whole ? String.valueOf(Math.round(current())) : String.format("%.2f", current())));
    }

    @Override
    protected void applyValue() {
        Class<?> type = setting.field.getType();
        if (type == int.class) setting.set((int) Math.round(current()));
        else if (type == long.class) setting.set(Math.round(current()));
        else if (type == float.class) setting.set((float) current());
        else setting.set(current());
    }
}
