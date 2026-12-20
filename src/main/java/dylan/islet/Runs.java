package dylan.islet;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;

//text as pieces that each have one style. hypixel mixes real styles with § codes, here its all styles
public record Runs(List<Run> runs) {
    public record Run(String text, Style style) {
    }

    public static Runs of(Component text) {
        Builder out = new Builder();
        text.visit((style, part) -> {
            Style now = style;
            for (int i = 0; i < part.length(); i++) {
                char c = part.charAt(i);
                ChatFormatting format = c == '§' && i + 1 < part.length() ? ChatFormatting.getByCode(part.charAt(i + 1)) : null;
                if (format == null) {
                    out.add(c, now);
                    continue;
                }
                i++;
                now = format == ChatFormatting.RESET ? style : now.applyLegacyFormat(format);
            }
            return Optional.empty();
        }, Style.EMPTY);
        return out.done();
    }

    public String plain() {
        StringBuilder out = new StringBuilder();
        for (Run run : runs) out.append(run.text);
        return out.toString();
    }

    public Runs cut(int from, int to) {
        Builder out = new Builder();
        int at = 0;
        for (Run run : runs) {
            for (int i = 0; i < run.text.length(); i++, at++) {
                if (at >= from && at < to) out.add(run.text.charAt(i), run.style);
            }
        }
        return out.done();
    }

    public Runs trim() {
        String text = plain();
        int from = 0;
        int to = text.length();
        while (from < to && Character.isWhitespace(text.charAt(from))) from++;
        while (to > from && Character.isWhitespace(text.charAt(to - 1))) to--;
        return cut(from, to);
    }

    public Component text() {
        MutableComponent out = Component.empty();
        for (Run run : runs) out.append(Component.literal(run.text).withStyle(run.style));
        return out;
    }

    private static class Builder {
        private final List<Run> runs = new ArrayList<>();
        private final StringBuilder part = new StringBuilder();
        private Style style = Style.EMPTY;

        void add(char c, Style next) {
            if (!next.equals(style)) flush();
            style = next;
            part.append(c);
        }

        private void flush() {
            if (!part.isEmpty()) runs.add(new Run(part.toString(), style));
            part.setLength(0);
        }

        Runs done() {
            flush();
            return new Runs(runs);
        }
    }
}
