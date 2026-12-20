package dylan.islet.menus;

import com.google.gson.JsonObject;
import dylan.islet.ui.Ui;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

//a button for each slot: its icon in a frame, its name and a useful line from the lore. the whole card is the slot
public class Cards implements Block {
    private static final int GAP = 3;
    private static final int HEADER = 12;
    private static final int SIDE = 28; //frame on the left and a little room on the right
    private static final Pattern LEVEL = Pattern.compile("^\\[Lvl (\\d+)\\] (.+)$");
    private static final Pattern STAT = Pattern.compile("^\\s*[\\ue000-\\uf8ff]\\s+\\S.*$");
    private static final Pattern ACTION = Pattern.compile("^(?:Click|Right.?click|Left.?click|Shift|Middle|Drop|Use|Press|Select)\\b.*", Pattern.CASE_INSENSITIVE);

    private final List<Cell> cells;
    private final String title;
    private final int cols;
    private final int cardH;
    private final boolean compact;
    private final boolean fill;
    private final boolean bars;
    private final boolean desc;
    private final boolean real;
    private final boolean reserve;
    private final boolean levels;
    private final int stats;
    private final int accent;
    private final String value;
    private final Pattern active;
    private final String lineRegex;
    private final Pattern skip;
    private final double purse;
    private final boolean center;
    private final String empty;
    private final String[] names;
    private int shown;
    private int room;
    private int cardW;

    public Cards(JsonObject spec, List<Cell> cells, int screenWidth) {
        this.cells = cells;
        title = spec.has("title") ? Look.tr(spec.get("title").getAsString()) : "";
        compact = spec.has("compact");
        bars = spec.has("bars");
        fill = spec.has("fill");
        real = spec.has("real");
        reserve = spec.has("reserve");
        levels = spec.has("levels");
        desc = !compact && (!spec.has("desc") || spec.get("desc").getAsBoolean());
        stats = spec.has("stats") ? spec.get("stats").getAsInt() : 0;
        accent = spec.has("accent") ? Look.dye(spec.get("accent").getAsString()) : 0;
        skip = spec.has("skip") ? Pattern.compile(spec.get("skip").getAsString()) : ACTION;
        lineRegex = spec.has("line") ? spec.get("line").getAsString() : null;
        active = spec.has("active") ? Pattern.compile(spec.get("active").getAsString()) : null;
        value = spec.has("value") ? spec.get("value").getAsString() : "";
        center = spec.has("center");
        empty = spec.has("empty") ? Look.tr(spec.get("empty").getAsString()) : "";
        names = shownNames(cells);
        purse = value.equals("price") || value.equals("auto") ? Money.purse() : -1;
        cardW = spec.has("cardWidth") ? spec.get("cardWidth").getAsInt() : needed();
        cardH = spec.has("cardHeight") ? spec.get("cardHeight").getAsInt() : compact ? 20 : bars ? 32 : itemCosts() ? 36 : 26;
        int want = Math.max(1, Math.min(spec.has("columns") ? spec.get("columns").getAsInt() : 2, cells.size()));
        //fewer columns when the window is small, the room on the right is for jei
        while (want > 1 && want * (cardW + GAP) - GAP > screenWidth - 100) want--;
        cols = want;
        int all = (cells.size() + cols - 1) / cols;
        shown = spec.has("visible") ? reserve ? spec.get("visible").getAsInt() : Math.min(all, spec.get("visible").getAsInt()) : all;
        if (!empty.isEmpty()) shown = Math.max(shown, 1);
    }

    private boolean itemCosts() {
        if (!value.equals("price")) return false;
        for (Cell cell : cells) {
            Money money = Money.of(cell.lore());
            if (money != null && !money.isCoins()) return true;
        }
        return false;
    }

    //the word every name ends with, like Collections, is said once by the heading instead of on every card
    private static String[] shownNames(List<Cell> cells) {
        String[] out = new String[cells.size()];
        for (int i = 0; i < out.length; i++) out[i] = Look.server(cells.get(i).name());
        String last = null;
        int count = 0;
        for (int i = 0; i < out.length; i++) {
            if (cells.get(i).air()) continue;
            int space = out[i].lastIndexOf(' ');
            if (space < 0 || last != null && !out[i].substring(space + 1).equals(last)) return out;
            last = out[i].substring(space + 1);
            count++;
        }
        if (count < 3) return out;
        for (int i = 0; i < out.length; i++) {
            if (!cells.get(i).air()) out[i] = out[i].substring(0, out[i].lastIndexOf(' '));
        }
        return out;
    }

    //wide enough that every name fits on two lines without breaking a word, with room for the widest price beside it
    private int needed() {
        int widest = 0;
        int extra = 0;
        for (int i = 0; i < cells.size(); i++) {
            int width = compact ? Look.width(names[i]) : Look.longest(names[i]);
            while (!compact && Look.wrap(names[i], width).size() > 2) width += 2;
            widest = Math.max(widest, width);
            extra = Math.max(extra, extra(cells.get(i)));
        }
        return Math.max(compact ? 120 : 70, widest + SIDE + 4 + extra);
    }

    //what the value on the right of a card takes
    private int extra(Cell cell) {
        if (value.equals("price")) {
            Money money = Money.of(cell.lore());
            return money == null || !money.isCoins() ? 0 : Look.priceWidth(money) + 6;
        }
        if (value.equals("both")) return Look.pairWidth(Money.pair(cell.lore())) + 6;
        if (value.isEmpty()) return 0;
        String other = value.equals("selected") || value.equals("auto") ? Selected.of(cell.lore()) : find(cell, value);
        return other == null ? 0 : Math.min(90, Look.width(Look.server(other))) + 6;
    }

    private int total() {
        return (cells.size() + cols - 1) / cols;
    }

    private int header() {
        return title.isEmpty() ? 0 : HEADER;
    }

    @Override
    public boolean flexible() {
        return fill;
    }

    @Override
    public int width() {
        return cols * (cardW + GAP) - GAP;
    }

    @Override
    public int height() {
        return header() + shown * (cardH + GAP) - GAP;
    }

    @Override
    public void stretch(int width) {
        room = width;
        if (fill) cardW = (width - (total() > shown ? 6 : 0) + GAP) / cols - GAP;
    }

    @Override
    public int shrink(int excess) {
        int rows = Math.min(shown - 3, (excess + cardH + GAP - 1) / (cardH + GAP));
        if (rows <= 0) return 0;
        shown -= rows;
        stretch(room);
        return rows * (cardH + GAP);
    }

    @Override
    public void place(Builder builder, int x, int y) {
        if (!title.isEmpty()) builder.out.under.add((g, font, mx, my) -> Look.heading(g, font, title, x, y, width()));
        int offset = Math.clamp(builder.scroll, 0, Math.max(0, total() - shown));
        int top = y + header();
        for (int i = 0; i < cells.size(); i++) {
            int row = i / cols - offset;
            Cell cell = cells.get(i);
            if (row < 0 || row >= shown) {
                builder.out.hidden.add(cell.slot());
                continue;
            }
            int missing = center && i / cols == total() - 1 ? cols - (cells.size() - i / cols * cols) : 0;
            Rect rect = new Rect(x + i % cols * (cardW + GAP) + missing * (cardW + GAP) / 2, top + row * (cardH + GAP), cardW, cardH);
            if (cell.air()) continue;
            Place place = new Place(rect.x() + 5, rect.y() + (cardH - 16) / 2).hit(rect);
            place.real = real;
            place.hideCount = levels;
            place.text = cell.name().toLowerCase();
            builder.out.places.put(cell.slot(), place);
            builder.out.under.add(card(i, cell, rect, builder.out.texts));
        }
        int free = cells.size() - offset * cols;
        if (!empty.isEmpty() && free < shown * cols && free % cols == 0) {
            int row = Math.max(0, free + cols - 1) / cols;
            Rect rect = new Rect(x, top + row * (cardH + GAP), width(), cardH);
            builder.out.under.add((g, font, mx, my) -> g.text(font, empty, rect.x() + (rect.w() - font.width(empty)) / 2, rect.y() + (rect.h() - 8) / 2, Ui.FAINT, false));
        }
        if (total() > shown) builder.scroll(new Rect(x, top, width(), height() - header()), total() - shown, offset);
    }

    private Piece card(int index, Cell cell, Rect rect, List<Rect> texts) {
        Progress progress = bars ? Progress.of(cell.lore()) : null;
        String name = names[index];
        String level = null;
        if (levels) {
            Matcher match = LEVEL.matcher(name);
            if (match.matches()) {
                level = Look.tr("islet.menus.level", match.group(1));
                name = match.group(2);
            }
        }
        String line = level == null && stats > 0 ? stats(cell) : Look.server(level != null ? level : progress != null || !desc ? "" : lineRegex != null ? orEmpty(find(cell, lineRegex)) : about(cell, skip));
        Money money = value.equals("price") || value.equals("auto") ? Money.of(cell.lore()) : null;
        boolean itemCost = money != null && !money.isCoins();
        Money[] both = value.equals("both") ? Money.pair(cell.lore()) : null;
        String other = money != null || both != null || value.isEmpty() ? null : value.equals("selected") || value.equals("auto") ? Selected.of(cell.lore()) : find(cell, value);
        String shownOther = other == null ? null : Look.server(other);
        boolean on = active != null && cell.lore().stream().anyMatch(text -> active.matcher(text).find());
        boolean enabled = !cell.name().contains("Locked");
        int textX = rect.x() + SIDE - 4;
        int avail = rect.w() - SIDE - 2;
        int priceW = itemCost ? 0 : money != null ? Look.priceWidth(money) : both != null ? Look.pairWidth(both) : shownOther != null ? Math.min(90, Look.width(shownOther)) : 0;
        int besidePrice = avail - (priceW == 0 ? 0 : priceW + 6);
        int nameW = Look.width(name);
        boolean oneLine = nameW <= besidePrice;
        boolean below = !oneLine && priceW > 0 && !compact && progress == null && nameW <= avail;
        boolean twoLines = !oneLine && !below;
        int lineW = below ? avail - priceW - 6 : avail;
        boolean subtitle = !itemCost && !line.isEmpty() && (oneLine || below) && Look.width(line) <= lineW;
        int top = rect.y() + 4;
        int middle = rect.y() + (rect.h() - 8) / 2 + 1;
        int nameY = progress != null || subtitle || below ? top : middle;
        int priceY = below ? rect.y() + 14 : twoLines ? rect.y() + (rect.h() - 18) / 2 + 1 : nameY;
        List<String> lines = twoLines ? Look.wrapTwo(name, besidePrice) : List.of(name);
        int start = twoLines ? progress != null ? top : rect.y() + (rect.h() - lines.size() * 9) / 2 + 1 : nameY;
        //a cost in items sits under the name, with the item before it when the repo knows it
        String cost = itemCost ? Look.server(money.text()) : "";
        int costY = 0;
        if (itemCost) {
            lines = Look.wrapTwo(name, avail);
            start = rect.y() + (rect.h() - (lines.size() + 1) * 9) / 2 + 1;
            costY = start + lines.size() * 9;
            texts.add(new Rect(textX, costY, 11 + Math.min(avail - 11, Look.width(cost)), 8));
        }
        for (int i = 0; i < lines.size(); i++) texts.add(new Rect(textX, start + i * 9, Math.min(avail, Look.width(lines.get(i))), 8));
        if (priceW > 0) texts.add(new Rect(rect.x() + rect.w() - 5 - priceW, priceY, priceW, 8));
        if (progress != null) texts.add(new Rect(textX + avail - Look.width(progress.text()), rect.y() + rect.h() - 11, Look.width(progress.text()), 8));
        else if (subtitle) texts.add(new Rect(textX, rect.y() + 14, Look.width(line), 8));
        List<String> drawn = lines;
        int firstY = start;
        int costAt = costY;
        return (g, font, mx, my) -> {
            Ui.card(g, rect.x(), rect.y(), rect.w(), rect.h(), rect.has(mx, my), enabled);
            if (accent != 0 || on) g.fill(rect.x() + 1, rect.y() + 2, rect.x() + 3, rect.y() + rect.h() - 2, on ? 0xFF3FA83F : accent);
            int right = rect.x() + rect.w() - 5;
            if (itemCost) Look.cost(g, font, cost, textX, costAt, avail);
            else if (money != null) Look.price(g, font, money, right, priceY, purse);
            else if (both != null) Look.pair(g, font, both, right, priceY);
            else if (shownOther != null) {
                String fitted = Look.fit(font, shownOther, 90);
                g.text(font, fitted, right - font.width(fitted), priceY, value.equals("selected") || value.equals("auto") ? Ui.FAINT : Look.GOLD, false);
            }
            for (int i = 0; i < drawn.size(); i++) g.text(font, Look.fit(font, drawn.get(i), twoLines || itemCost ? avail : 9999), textX, firstY + i * 9, Ui.TEXT, false);
            if (progress != null) {
                int percentW = font.width(progress.text());
                g.text(font, progress.text(), textX + avail - percentW, rect.y() + rect.h() - 11, Ui.FAINT, false);
                Look.progress(g, textX, rect.y() + rect.h() - 9, avail - percentW - 3, progress.fraction());
            } else if (subtitle) {
                g.text(font, line, textX, rect.y() + 14, Ui.FAINT, false);
            }
        };
    }

    private static String orEmpty(String text) {
        return text == null ? "" : text;
    }

    private static String find(Cell cell, String regex) {
        Pattern pattern = Pattern.compile(regex);
        for (String line : cell.lore()) {
            Matcher match = pattern.matcher(line.trim());
            if (match.find()) return match.groupCount() > 0 ? match.group(1) : line.trim();
        }
        return null;
    }

    //the first paragraph of the lore that tells what it is, not what a click does
    static String about(Cell cell, Pattern skip) {
        List<String> lore = cell.lore();
        int i = 0;
        while (i < lore.size()) {
            while (i < lore.size() && lore.get(i).isBlank()) i++;
            List<String> paragraph = new ArrayList<>();
            while (i < lore.size() && !lore.get(i).isBlank()) paragraph.add(lore.get(i++).trim());
            if (!paragraph.isEmpty() && !ACTION.matcher(paragraph.get(0)).matches() && !skip.matcher(paragraph.get(0)).find()) return String.join(" ", paragraph);
        }
        return "";
    }

    //the first few stat lines of the lore on one line
    private String stats(Cell cell) {
        List<String> found = new ArrayList<>();
        for (String line : cell.lore()) {
            if (found.size() < stats && STAT.matcher(line).matches()) found.add(Look.server(line.trim()));
        }
        return String.join("  ", found);
    }
}
