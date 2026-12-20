package dylan.islet.guide;

import dylan.islet.words.Words;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;

//turns the markup of the guide texts into one component for the translator: **bold** is a bold style and an item or page link is its label with the id as insertion
//the guides own lang texts are marked with private characters so they are not translated twice, only the names inside them are
public class Markup {
    public static final char LANG = '\uE000', LANG_END = '\uE001', ARG = '\uE002', ARG_END = '\uE003';

    private record Part(String text, boolean bold, String link, boolean lang) {
    }

    //needs the data of the guide (the Book), nothing else: no font, no running game
    public static Component read(String text, Book book) {
        List<Part> parts = parse(text, book);
        MutableComponent all = Component.empty();
        int at = 0;
        while (at < parts.size()) {
            boolean lang = parts.get(at).lang;
            MutableComponent group = Component.empty();
            while (at < parts.size() && parts.get(at).lang == lang) group.append(piece(parts.get(at++)));
            all.append(lang ? group : Words.line(group));
        }
        return all;
    }

    private static Component piece(Part part) {
        Style style = part.bold ? Style.EMPTY.withBold(true) : Style.EMPTY;
        if (!part.link.isEmpty()) style = style.withInsertion(part.link);
        return Component.literal(part.text).withStyle(style);
    }

    private static List<Part> parse(String s, Book book) {
        List<Part> parts = new ArrayList<>();
        Deque<Boolean> modes = new ArrayDeque<>();
        StringBuilder buf = new StringBuilder();
        boolean bold = false;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            boolean lang = !modes.isEmpty() && modes.peek();
            if (c == LANG || c == ARG) {
                flush(parts, buf, bold, lang);
                modes.push(c == LANG);
            } else if (c == LANG_END || c == ARG_END) {
                flush(parts, buf, bold, lang);
                if (!modes.isEmpty()) modes.pop();
            } else if (s.startsWith("**", i)) {
                flush(parts, buf, bold, lang);
                bold = !bold;
                i++;
            } else if (s.startsWith("[[", i) && s.indexOf("]]", i) > 0) {
                flush(parts, buf, bold, lang);
                int end = s.indexOf("]]", i);
                parts.add(link(s.substring(i + 2, end), bold, lang, book));
                i = end + 1;
            } else {
                buf.append(c);
            }
        }
        flush(parts, buf, bold, !modes.isEmpty() && modes.peek());
        return parts;
    }

    private static void flush(List<Part> parts, StringBuilder buf, boolean bold, boolean lang) {
        if (buf.isEmpty()) return;
        parts.add(new Part(buf.toString(), bold, "", lang));
        buf.setLength(0);
    }

    private static Part link(String inner, boolean bold, boolean lang, Book book) {
        int bar = inner.indexOf('|');
        String id = bar < 0 ? inner : inner.substring(0, bar);
        String label = bar < 0 ? null : inner.substring(bar + 1);
        if (label == null) {
            if (id.startsWith("#")) {
                var page = book.doc().find(id.substring(1));
                label = page == null ? id : page.title();
            } else {
                label = book.lib().name(id);
            }
        }
        return new Part(lang ? Words.text(label) : label, bold, id, lang);
    }

    //a text for drawing as one plain line: the written parts are translated, the guides own words already are
    public static String plain(String text) {
        StringBuilder out = new StringBuilder();
        StringBuilder written = new StringBuilder();
        Deque<Boolean> modes = new ArrayDeque<>();
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            boolean lang = !modes.isEmpty() && modes.peek();
            if (c == LANG || c == ARG || c == LANG_END || c == ARG_END) {
                if (!written.isEmpty()) out.append(lang ? written : Words.text(written.toString()));
                written.setLength(0);
                if (c == LANG || c == ARG) modes.push(c == LANG);
                else if (!modes.isEmpty()) modes.pop();
            } else {
                written.append(c);
            }
        }
        if (!written.isEmpty()) out.append(!modes.isEmpty() && modes.peek() ? written : Words.text(written.toString()));
        return out.toString();
    }

    public static String strip(String text) {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c != LANG && c != LANG_END && c != ARG && c != ARG_END) out.append(c);
        }
        return out.toString();
    }
}
