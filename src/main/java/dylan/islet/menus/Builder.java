package dylan.islet.menus;

import com.google.gson.JsonObject;
import dylan.islet.ui.Ui;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

//puts the panel around the blocks: the title row, the footer with the buttons and pages, and the player inventory
public class Builder {
    public static final int MARGIN = 7;
    private static final int GAP = 5;
    private static final int TOP = 19;
    private static final int FOOT = 14;
    private static final Pattern PAGE = Pattern.compile("\\((\\d+)/(\\d+)\\)");

    //cell is null for the page counter, which is only text
    private record Foot(Cell cell, String label, int width, boolean right, boolean newRow) {
        Foot onNewRow() {
            return new Foot(cell, label, width, right, true);
        }
    }

    private record Button(Cell cell, String label) {
    }

    public final Layout out = new Layout();
    public boolean stateUsed;
    public int scroll; //how many rows the list has moved, kept by the screen
    private final List<Cell> cells;
    private final String title;
    private final int screenWidth;
    private final Set<Integer> used = new HashSet<>();
    private final Map<String, List<Button>> roles = new LinkedHashMap<>();
    private int chrome;
    private String state = "";

    public Builder(List<Cell> cells, String title, int screenWidth) {
        this.screenWidth = screenWidth;
        this.cells = cells;
        this.title = title;
        out.claim = Claim.find(title, cells);
        findState();
        for (Cell cell : cells) {
            if (cell.slot() == 48 && (title.equals("Auctions Browser") || title.startsWith("Auctions: "))
                    && cell.item().endsWith("_sign") && cell.name().equalsIgnoreCase("Search")) {
                out.searchSlot = cell.slot();
                used.add(cell.slot());
                out.hidden.add(cell.slot());
                continue;
            }
            Designs.Role role = Designs.role(cell);
            if (role != null) roles.computeIfAbsent(role.role(), key -> new ArrayList<>()).add(new Button(cell, role.label()));
            else if (!cell.pane() || !cell.blank()) continue;
            used.add(cell.slot());
            chrome++;
        }
    }

    //a row of blank panes in one color that isnt black or gray is a status, like the red and green under the crafting grid
    private void findState() {
        String color = "";
        int row = -1;
        int count = 0;
        for (Cell cell : cells) {
            if (!cell.pane() || !cell.blank() || cell.neutral()) continue;
            if (count > 0 && (!cell.color().equals(color) || cell.row() != row)) return;
            color = cell.color();
            row = cell.row();
            count++;
        }
        if (count >= 2) state = color;
    }

    public boolean hasChrome() {
        return chrome > 0;
    }

    public Cell cell(int slot) {
        return slot >= 0 && slot < cells.size() ? cells.get(slot) : null;
    }

    //a slot by its name, it stays free for whatever else wants it
    public Cell find(Pattern name) {
        for (Cell cell : cells) {
            if (!cell.air() && name.matcher(cell.name()).find()) return cell;
        }
        return null;
    }

    //false when something else already has the slot
    public boolean claim(int slot) {
        return used.add(slot);
    }

    public void scroll(Rect area, int max, int at) {
        if (out.scrollArea != null) {
            //A server can add a second list. Let the wheel advance both until the longer reaches the end.
            int top = Math.min(area.y(), out.scrollArea.y());
            int bottom = Math.max(area.y() + area.h(), out.scrollArea.y() + out.scrollArea.h());
            out.scrollArea = new Rect(MARGIN, top, out.width - 2 * MARGIN, bottom - top);
        } else out.scrollArea = area;
        out.scrollMax = Math.max(max, out.scrollMax);
        out.scrollAt = Math.max(at, out.scrollAt);
        int thumb = Math.clamp(area.h() * area.h() / (area.h() + max * 26), 10, area.h());
        int top = area.y() + (area.h() - thumb) * at / max;
        out.under.add((g, font, mx, my) -> {
            Ui.inset(g, area.x() + area.w() + 1, area.y(), 4, area.h());
            g.fill(area.x() + area.w() + 2, top + 1, area.x() + area.w() + 4, top + thumb - 1, Ui.TEXT);
        });
    }

    public static Set<Integer> slots(String text) {
        Set<Integer> found = new HashSet<>();
        for (String part : text.split(",")) {
            String[] range = part.trim().split("-");
            int first = Integer.parseInt(range[0].trim());
            int last = range.length > 1 ? Integer.parseInt(range[1].trim()) : first;
            for (int slot = first; slot <= last; slot++) found.add(slot);
        }
        return found;
    }

    //the unclaimed cells a block asked for by slot, name or item
    public List<Cell> take(JsonObject spec) {
        Set<Integer> wanted = spec.has("slots") ? slots(spec.get("slots").getAsString()) : null;
        Pattern name = spec.has("match") ? Pattern.compile(spec.get("match").getAsString()) : null;
        Pattern item = spec.has("item") ? Pattern.compile(spec.get("item").getAsString()) : null;
        Pattern lore = spec.has("lore") ? Pattern.compile(spec.get("lore").getAsString()) : null;
        boolean dense = spec.has("dense");
        Set<Integer> bar = spec.has("skipBar") ? chromeRows() : Set.of();
        List<Cell> taken = new ArrayList<>();
        if (wanted == null && name == null && item == null && lore == null) return taken;
        for (Cell cell : cells) {
            if (used.contains(cell.slot()) || bar.contains(cell.row()) || wanted != null && !wanted.contains(cell.slot())) continue;
            if ((wanted == null || dense) && (cell.air() || cell.pane() && cell.blank())) continue;
            if (name != null && !name.matcher(cell.name()).find()) continue;
            if (item != null && !item.matcher(cell.item()).find()) continue;
            if (lore != null && cell.lore().stream().noneMatch(line -> lore.matcher(line.trim()).find())) continue;
            taken.add(cell);
            used.add(cell.slot());
        }
        return taken;
    }

    //whatever is left. empty slots count when they sit in the grid, not in the rows with the buttons
    public List<Cell> takeRest(boolean air) {
        List<Cell> taken = new ArrayList<>();
        for (Cell cell : cells) {
            if (used.contains(cell.slot()) || cell.air() && (!air || chromeRows().contains(cell.row()))) continue;
            taken.add(cell);
            used.add(cell.slot());
        }
        return taken;
    }

    //named slots in the top or bottom row that holds the buttons, they go in the footer
    public List<Cell> takeBar() {
        if (out.pedestal != null) return takeRest(false);
        List<Cell> taken = new ArrayList<>();
        for (Cell cell : cells) {
            if (used.contains(cell.slot()) || cell.air() || cell.blank() || !chromeRows().contains(cell.row())) continue;
            taken.add(cell);
            used.add(cell.slot());
        }
        return taken;
    }

    private Set<Integer> chromeRows() {
        Set<Integer> rows = new HashSet<>();
        int last = cells.size() / 9 - 1;
        for (List<Button> list : roles.values()) {
            for (Button button : list) {
                int row = button.cell.row();
                if (row == 0 || row == last) rows.add(row);
            }
        }
        return rows;
    }

    //a menu can ask for a width of its own so it doesnt change size when the items do
    public int minWidth;
    public Band band;

    //the band at the top is the title, and its cell if the menu has a slot named like it stays clickable
    public Block band(JsonObject spec, List<Cell> titled) {
        band = new Band(this, spec, PAGE.matcher(title).replaceFirst("").trim(), titled.isEmpty() ? null : titled.get(0));
        return band;
    }

    public Block make(JsonObject spec) {
        String type = spec.get("type").getAsString();
        if (type.equals("pedestal") && cells.size() == 54) return new Pedestal(this);
        if (type.equals("fixed")) return new Fixed(this, spec);
        if (type.equals("stat")) return Stat.of(this, spec);
        if (type.equals("lines")) return Lines.of(this, spec);
        if (type.equals("columns")) return columns(spec);
        List<Cell> picked = take(spec);
        return picked.isEmpty() && !spec.has("empty") ? null : block(type, spec, picked);
    }

    private Block columns(JsonObject spec) {
        List<Block> parts = new ArrayList<>();
        for (var part : spec.getAsJsonArray("parts")) {
            Block block = make(part.getAsJsonObject());
            if (block != null) parts.add(block);
        }
        return parts.isEmpty() ? null : parts.size() == 1 ? parts.get(0) : new Columns(spec, parts);
    }

    public Block block(String type, JsonObject spec, List<Cell> picked) {
        if (type.equals("mountain")) return new Mountain(picked);
        return type.equals("grid") ? new Grid(spec, picked) : new Cards(spec, picked, available() - 2 * MARGIN);
    }

    //Two columns of tabs on the left, JEI on the right.
    private int available() {
        return Math.max(176, screenWidth - 100);
    }

    //the slot that has the same name as the menu, like Your Skills in Your Skills. only in the top row, further down
    //its a button that does the thing the menu is for, like Reforge Item
    public List<Cell> takeTitled() {
        List<Cell> taken = new ArrayList<>();
        for (Cell cell : cells) {
            if (!taken.isEmpty() || cell.row() > 0 || used.contains(cell.slot()) || !cell.name().equals(title)) continue;
            taken.add(cell);
            used.add(cell.slot());
        }
        return taken;
    }

    private List<Foot> footer(List<Cell> barCells, int inner) {
        List<Foot> extras = new ArrayList<>();
        for (Cell cell : barCells) extras.add(foot(cell, withValue(cell), false));
        List<Foot> back = new ArrayList<>();
        for (Button button : roles.getOrDefault("back", List.of())) back.add(foot(button.cell, button.label, false));
        List<Foot> end = new ArrayList<>();
        for (String role : List.of("prev", "next")) {
            if (role.equals("next") && !pages().isEmpty()) end.add(new Foot(null, pages(), Look.width(pages()) + 8, false, false));
            for (Button button : roles.getOrDefault(role, List.of())) end.add(foot(button.cell, button.label, false));
        }
        for (Button button : roles.getOrDefault("close", List.of())) end.add(foot(button.cell, button.label, true));

        //too many for one row: the first extras go above, back and close stay on the last row in the same two corners
        int room = inner + 3;
        for (Foot foot : back) room -= foot.width + 3;
        for (Foot foot : end) room -= foot.width + 3;
        int above = extras.size();
        while (above > 0 && extras.get(above - 1).width + 3 <= room) {
            above--;
            room -= extras.get(above).width + 3;
        }
        List<Foot> feet = new ArrayList<>(extras.subList(0, above));
        feet.addAll(back);
        feet.addAll(extras.subList(above, extras.size()));
        feet.addAll(end);
        if (above < feet.size()) feet.set(above, feet.get(above).onNewRow());
        return feet;
    }

    //Sort: Highest Level, so a filter shows what it is set to
    private static String withValue(Cell cell) {
        String value = Selected.of(cell.lore());
        return Look.server(cell.name()) + (value == null ? "" : ": " + Look.server(value));
    }

    private Foot foot(Cell cell, String label, boolean right) {
        String shown = Look.tr(label);
        return new Foot(cell, shown, Math.clamp(Look.width(shown) + 12, 34, footLimit), right, false);
    }

    private int footLimit = 150;

    //how many rows of buttons the footer needs at this width
    private int footRows(List<Foot> feet, int width) {
        if (feet.isEmpty()) return 0;
        int rows = 1;
        int x = 0;
        for (Foot foot : feet) {
            if (x > 0 && (x + foot.width > width || foot.newRow)) {
                rows++;
                x = 0;
            }
            x += foot.width + 3;
        }
        return rows;
    }

    //inventory is "true", "false" or "fit" which shows it when the screen is tall enough
    public Layout finish(List<Block> blocks, List<Cell> barCells, String inventory, int screenHeight) {
        int contentW = 162;
        for (Block block : blocks) contentW = Math.max(contentW, block.width());
        out.width = Math.min(available(), Math.max(minWidth, contentW + 2 * MARGIN));
        int inner = out.width - 2 * MARGIN;
        List<Foot> feet = footer(barCells, inner);
        int top = band != null ? 5 : TOP;
        for (Block block : blocks) block.stretch(inner);
        if (band != null) out.title = "";
        else if (!pages().isEmpty() && !feet.isEmpty()) out.title = PAGE.matcher(title).replaceFirst("").trim();

        int rows = footRows(feet, inner);
        boolean keep = inventory.equals("true");
        if (rows > 1 && top + blocksHeight(blocks) + rows * (FOOT + 2) + (keep ? 100 : 10) > screenHeight) {
            footLimit = (inner - 6) / 3;
            feet = footer(barCells, inner);
            rows = footRows(feet, inner);
        }
        int fixed = top + (rows > 0 ? (blocks.isEmpty() ? 0 : GAP) + rows * (FOOT + 2) - 2 : 0);
        int excess = fixed + blocksHeight(blocks) + (inventory.equals("false") ? MARGIN : 95) - screenHeight;
        for (Block block : blocks) {
            if (excess > 0) excess -= block.shrink(excess);
        }
        if (excess > (keep || inventory.equals("false") ? 0 : 95 - MARGIN)) blocks.forEach(Block::compact);

        int y = top;
        for (Block block : blocks) {
            block.place(this, MARGIN + (inner - block.width()) / 2, y);
            y += block.height() + GAP;
        }
        if (!blocks.isEmpty()) y -= GAP;
        if (rows > 0) y = placeFooter(feet, y + (blocks.isEmpty() ? 0 : GAP), inner);
        if (!state.isEmpty() && !stateUsed) y = stateStrip(y + 3);

        boolean show = keep || inventory.equals("fit") && y + 95 <= screenHeight;
        if (show) {
            out.invX = (out.width - 162) / 2 + 1;
            out.invY = y + 15;
            out.invLabelY = y + 3;
            out.height = y + 95;
        } else {
            out.height = y + MARGIN;
        }
        searchBox();
        return out;
    }

    private int blocksHeight(List<Block> blocks) {
        int total = 0;
        for (Block block : blocks) total += block.height() + GAP;
        return blocks.isEmpty() ? 0 : total - GAP;
    }

    //a search box in the title row once there are enough things to look through
    private void searchBox() {
        int count = 0;
        for (Place place : out.places.values()) {
            if (!place.text.isEmpty()) count++;
        }
        count += out.hidden.size();
        boolean searchable = out.searchSlot >= 0 || count >= 20 || out.scrollArea != null;
        if (band != null) {
            band.controls(title.equals("SkyBlock Menu"), searchable);
            return;
        }
        int right = out.claimControl(out.width - MARGIN, 2);
        if (!searchable) return;
        int room = right - 84 - Look.width(Look.server(out.title == null ? title : out.title)) - 16;
        if (room >= 0) out.search = new Rect(right - 84, 3, 84, 12);
    }

    private String pages() {
        Matcher match = PAGE.matcher(title);
        boolean paged = !roles.getOrDefault("prev", List.of()).isEmpty() || !roles.getOrDefault("next", List.of()).isEmpty();
        return paged && match.find() ? match.group(1) + "/" + match.group(2) : "";
    }

    //buttons in a row from the left, close on the right, a new row when one runs out of width
    private int placeFooter(List<Foot> feet, int y, int inner) {
        int left = MARGIN;
        int right = MARGIN + inner;
        int row = y;
        for (Foot foot : feet) {
            int x = foot.right ? right - foot.width : left;
            if (left > MARGIN && (left + foot.width > right || foot.newRow)) {
                row += FOOT + 2;
                left = MARGIN;
                x = foot.right ? right - foot.width : left;
            }
            Rect rect = new Rect(x, row, foot.width, FOOT);
            if (foot.cell == null) {
                out.under.add((g, font, mx, my) -> g.text(font, foot.label, rect.x() + 4, rect.y() + 4, Look.SECONDARY, false));
            } else {
                out.places.put(foot.cell.slot(), new Place(x, row).frame(Place.Frame.NONE).hit(rect));
                out.places.get(foot.cell.slot()).hideItem = true;
                out.under.add((g, font, mx, my) -> Look.button(g, font, rect, foot.label, rect.has(mx, my)));
            }
            if (!foot.right) left += foot.width + 3;
        }
        return row + FOOT;
    }

    private int stateStrip(int y) {
        int color = Look.dye(state);
        out.under.add((g, font, mx, my) -> g.fill(MARGIN, y, out.width - MARGIN, y + 3, color));
        return y + 3;
    }
}
