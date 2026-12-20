package dylan.islet.hud;

import net.minecraft.network.chat.Component;

//one line of a compact panel. fraction is -1 when there is no bar, header rows have no value
public record Row(Component label, Component value, float fraction, int color, boolean header, String icon) {
    public static Row header(Component label, String icon) {
        return new Row(label, Component.empty(), -1, 0xFFFFCC55, true, icon);
    }

    public static Row of(Component label, Component value, float fraction, int color) {
        return new Row(label, value, fraction, color, false, "");
    }
}
