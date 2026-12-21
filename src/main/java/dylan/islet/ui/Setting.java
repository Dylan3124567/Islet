package dylan.islet.ui;

import dylan.islet.Islet;
import dylan.islet.Range;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;

//one public field of a section object, and the widget that changes it
public class Setting {
    public static final int CONTROL = 110;

    final Object holder;
    final Field field;
    final Object fallback;
    final String key;
    final Component name, tip;

    private Setting(String section, Object holder, Field field, Object fallback) {
        this.holder = holder;
        this.field = field;
        this.fallback = fallback;
        this.key = "islet.settings." + section + "." + field.getName();
        this.name = text(key, pretty(field.getName()));
        this.tip = text(key + ".tip", "");
    }

    static List<Setting> of(String section, Object holder) {
        List<Setting> list = new ArrayList<>();
        Object fresh = fresh(holder);
        for (Field field : holder.getClass().getFields()) {
            if (Modifier.isStatic(field.getModifiers()) || Modifier.isFinal(field.getModifiers()) || !supported(field.getType())) continue;
            try {
                list.add(new Setting(section, holder, field, field.get(fresh == null ? holder : fresh)));
            } catch (IllegalAccessException e) {
                Islet.LOG.warn("couldnt read the setting " + field.getName(), e);
            }
        }
        return list;
    }

    //a copy with the default values, so reset knows what to go back to
    private static Object fresh(Object holder) {
        try {
            return holder.getClass().getDeclaredConstructor().newInstance();
        } catch (ReflectiveOperationException e) {
            return null;
        }
    }

    private static boolean supported(Class<?> type) {
        return type == boolean.class || type == int.class || type == long.class || type == float.class || type == double.class
            || type == String.class || type.isEnum();
    }

    static Component text(String key, String fallback) {
        return Language.getInstance().has(key) ? Component.translatable(key) : Component.literal(fallback);
    }

    //panelOpacity becomes Panel opacity
    static String pretty(String name) {
        String words = name.replaceAll("([A-Z][a-z])", " $1").toLowerCase(Locale.ROOT).strip();
        return words.isEmpty() ? words : Character.toUpperCase(words.charAt(0)) + words.substring(1);
    }

    boolean matches(String query) {
        return name.getString().toLowerCase(Locale.ROOT).contains(query) || tip.getString().toLowerCase(Locale.ROOT).contains(query);
    }

    Object get() {
        try {
            return field.get(holder);
        } catch (IllegalAccessException e) {
            return fallback;
        }
    }

    void set(Object value) {
        try {
            field.set(holder, value);
        } catch (IllegalAccessException e) {
            Islet.LOG.warn("couldnt change the setting " + field.getName(), e);
        }
    }

    boolean isDefault() {
        return get().equals(fallback);
    }

    AbstractWidget control() {
        Class<?> type = field.getType();
        AbstractWidget widget;
        if (type == boolean.class) {
            widget = CycleButton.onOffBuilder((boolean) get()).displayOnlyValue().create(0, 0, CONTROL, 20, name, (button, value) -> set(value));
        } else if (type.isEnum()) {
            widget = enumButton();
        } else if (type == String.class) {
            EditBox box = new EditBox(Minecraft.getInstance().font, CONTROL, 20, name);
            box.setMaxLength(Math.max(2048, ((String) get()).length()));
            box.setValue((String) get());
            box.setResponder(this::set);
            widget = box;
        } else {
            Range range = field.getAnnotation(Range.class);
            widget = new Slider(this, range == null ? 0 : range.min(), range == null ? 100 : range.max());
        }
        widget.setTooltip(Tooltip.create(tip.getString().isEmpty() ? name : name.copy().append("\n").append(tip)));
        return widget;
    }

    private AbstractWidget enumButton() {
        return CycleButton.builder((Object value) -> text(key + "." + ((Enum<?>) value).name().toLowerCase(Locale.ROOT), pretty(((Enum<?>) value).name().toLowerCase(Locale.ROOT).replace('_', ' '))), get())
            .withValues((Object[]) field.getType().getEnumConstants()).displayOnlyValue()
            .create(0, 0, CONTROL, 20, name, (button, value) -> set(value));
    }
}
