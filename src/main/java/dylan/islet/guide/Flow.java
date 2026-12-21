package dylan.islet.guide;

import dylan.islet.SkyItem;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;

//a paragraph. words wrap, items show their icon in the line and open their page, **bold** and [[#page]] work too
public class Flow extends Box {
    public static final int LINE = 14;
    private static final int ICON = 10;

    private record Seg(int x, int y, Component text, int color, int width, String go, String icon) {
    }

    private record Token(String text, boolean bold, boolean gap, int color, String go, String icon, String tip) {
    }

    private record Piece(String text, boolean bold, String link) {
    }

    private final List<Seg> segs = new ArrayList<>();
    private final String plain;
    private final String marker;
    private final int indent;

    public Flow(Font font, String markup, int width, int color, String marker, int indent) {
        this.marker = marker;
        this.indent = indent;
        Book book = Guide.book();
        Component text = Markup.read(markup, book);
        plain = Search.plain(markup, book.lib()) + " " + text.getString();
        layout(font, tokens(pieces(text), color, book), width);
    }

    public Flow(Font font, String markup, int width, int color) {
        this(font, markup, width, color, "", 0);
    }

    //the runs of the translated component: where a click goes sits in the insertion of the style
    private static List<Piece> pieces(Component text) {
        List<Piece> list = new ArrayList<>();
        text.visit((style, part) -> {
            list.add(new Piece(part, style.isBold(), style.getInsertion() == null ? "" : style.getInsertion()));
            return java.util.Optional.empty();
        }, Style.EMPTY);
        return list;
    }

    private static List<Token> tokens(List<Piece> pieces, int color, Book book) {
        List<Token> list = new ArrayList<>();
        boolean gap = true;
        for (Piece piece : pieces) {
            String go = "", icon = "", tip = "";
            int tint = piece.bold ? Look.BOLD : color;
            if (!piece.link.isEmpty()) {
                tint = Look.LINK;
                if (piece.link.startsWith("#")) {
                    go = piece.link.startsWith("#items_") ? "stage:" + piece.link.substring(7) : "page:" + piece.link.substring(1);
                } else {
                    go = "item:" + piece.link;
                    icon = piece.link;
                    tip = piece.link;
                    var info = book.lib().items.get(piece.link);
                    tint = info == null ? Look.TEXT : info.rarity == 0 ? Look.BOLD : SkyItem.Rarity.values()[info.rarity].color | 0xFF000000;
                }
            }
            StringBuilder word = new StringBuilder();
            boolean first = true;
            String text = piece.text;
            for (int i = 0; i <= text.length(); i++) {
                boolean end = i == text.length();
                if (!end && text.charAt(i) != ' ') {
                    word.append(text.charAt(i));
                    continue;
                }
                if (!word.isEmpty()) {
                    list.add(new Token(word.toString(), piece.bold, gap, tint, go, first ? icon : "", tip));
                    first = false;
                    gap = false;
                    word.setLength(0);
                }
                if (!end) gap = true;
            }
        }
        return list;
    }

    private void layout(Font font, List<Token> tokens, int width) {
        int space = font.width(" ");
        int x = indent, y = 0, right = Math.max(indent + ICON + 10, width);
        for (Token token : tokens) {
            Style style = token.bold ? Style.EMPTY.withBold(true) : Style.EMPTY;
            String word = token.text, icon = token.icon;
            if (token.gap && x > indent) x += space;
            while (!word.isEmpty()) {
                Component text = Component.literal(word).withStyle(style);
                int extra = icon.isEmpty() ? 0 : ICON + 2;
                int w = font.width(text) + extra;
                if (x + w > right && x > indent) {
                    x = indent;
                    y += LINE;
                }
                if (x + w > right) {
                    String part = font.substrByWidth(text, right - x - extra).getString();
                    if (part.isEmpty()) part = word.substring(0, word.offsetByCodePoints(0, 1));
                    text = Component.literal(part).withStyle(style);
                    w = font.width(text) + extra;
                }
                segs.add(new Seg(x, y, text, token.color, w, token.go, icon));
                if (!token.go.isEmpty()) hots.add(new Hot(x, y, w, LINE - 1, token.go, token.tip));
                x += w;
                word = word.substring(text.getString().length());
                icon = "";
            }
        }
        height = y + LINE;
    }

    @Override
    public String plain() {
        return plain;
    }

    public boolean listed() {
        return !marker.isEmpty();
    }

    @Override
    public void draw(Paint p, int x, int y) {
        if (!marker.isEmpty()) p.g.text(p.font, marker, x + Math.max(0, indent - p.font.width(marker) - 3), y + 2, Look.DIM, false);
        for (Seg seg : segs) {
            int sy = y + seg.y;
            if (sy + LINE < p.top || sy > p.bottom) continue;
            boolean hover = !seg.go.isEmpty() && p.over(x + seg.x, sy, seg.width, LINE - 1);
            int tx = x + seg.x;
            if (!seg.icon.isEmpty()) {
                Icons.draw(p.g, seg.icon, tx, sy + 1, ICON);
                tx += ICON + 2;
            }
            p.g.text(p.font, seg.text, tx, sy + 2, seg.color, false);
            if (hover) p.g.fill(x + seg.x, sy + LINE - 2, x + seg.x + seg.width, sy + LINE - 1, seg.color);
            else if (!seg.go.isEmpty()) p.g.fill(tx, sy + LINE - 2, x + seg.x + seg.width, sy + LINE - 1, seg.color & 0x66FFFFFF);
        }
    }
}
