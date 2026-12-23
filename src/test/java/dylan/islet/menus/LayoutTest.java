package dylan.islet.menus;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

public class LayoutTest {
    private static final int[] HEIGHTS = {240, 450, 900};
    private static final String PANE = "minecraft:black_stained_glass_pane";

    @BeforeAll
    static void loadDesigns() throws IOException {
        Map<String, JsonObject> files = new TreeMap<>();
        try (Stream<Path> list = Files.list(Path.of("src/main/resources/assets/islet/menus"))) {
            for (Path path : list.toList()) {
                String name = path.getFileName().toString();
                files.put(name.substring(0, name.length() - 5), JsonParser.parseString(Files.readString(path)).getAsJsonObject());
            }
        }
        Designs.load(files);
    }

    private static String plain(JsonElement element) {
        if (element.isJsonPrimitive()) return element.getAsString();
        if (element.isJsonArray()) {
            StringBuilder text = new StringBuilder();
            for (JsonElement part : element.getAsJsonArray()) text.append(plain(part));
            return text.toString();
        }
        JsonObject object = element.getAsJsonObject();
        StringBuilder text = new StringBuilder(object.has("text") ? object.get("text").getAsString() : "");
        if (object.has("extra")) text.append(plain(object.get("extra")));
        return text.toString();
    }

    private static String name(JsonObject components, JsonObject stack) {
        if (components.has("minecraft:custom_name")) return plain(components.get("minecraft:custom_name")).trim();
        return stack.get("id").getAsString().replace("minecraft:", "");
    }

    private record Recorded(String title, List<Cell> cells) {
    }

    private static List<Recorded> recorded() throws IOException {
        List<Recorded> menus = new ArrayList<>();
        try (Stream<Path> list = Files.list(Path.of("src/gametest/resources/menus"))) {
            for (Path path : list.toList()) {
                JsonObject json = JsonParser.parseString(Files.readString(path, StandardCharsets.UTF_8)).getAsJsonObject();
                int size = json.get("size").getAsInt() - 36;
                Cell[] cells = new Cell[size];
                for (JsonElement element : json.getAsJsonArray("slots")) {
                    JsonObject slot = element.getAsJsonObject();
                    int index = slot.get("slot").getAsInt();
                    if (index >= size) continue;
                    JsonObject stack = slot.getAsJsonObject("stack");
                    JsonObject components = stack.has("components") ? stack.getAsJsonObject("components") : new JsonObject();
                    List<String> lore = new ArrayList<>();
                    JsonArray lines = components.has("minecraft:lore") ? components.getAsJsonArray("minecraft:lore") : new JsonArray();
                    for (JsonElement line : lines) lore.add(plain(line));
                    JsonObject data = components.getAsJsonObject("minecraft:custom_data");
                    cells[index] = new Cell(index, false, stack.get("id").getAsString(), name(components, stack), lore, data != null && data.has("id") && !data.get("id").getAsString().isEmpty());
                }
                List<Cell> list2 = new ArrayList<>();
                for (int i = 0; i < size; i++) list2.add(cells[i] == null ? new Cell(i, true, "", "", List.of()) : cells[i]);
                menus.add(new Recorded(json.get("title").getAsString().replaceAll("§.", "").trim(), list2));
            }
        }
        return menus;
    }

    private static Cell item(int slot, String item, String name) {
        return new Cell(slot, false, "minecraft:" + item, name, List.of());
    }

    //a menu the way skyblocker describes it: panes everywhere except the named slots
    private static List<Cell> fake(int rows, Cell... named) {
        List<Cell> cells = new ArrayList<>();
        for (int i = 0; i < rows * 9; i++) cells.add(new Cell(i, false, PANE, "", List.of()));
        for (Cell cell : named) cells.set(cell.slot(), cell);
        return cells;
    }

    private static Cell air(int slot) {
        return new Cell(slot, true, "", "", List.of());
    }

    private static List<Recorded> fakes() {
        return List.of(
            new Recorded("Anvil", fake(6, air(29), air(33), item(13, "anvil", "Combine Items"), item(22, "barrier", "Anvil"), item(49, "barrier", "Close"))),
            new Recorded("Reforge Item", fake(6, air(13), item(22, "anvil", "Reforge Item"), item(48, "arrow", "Go Back"), item(49, "barrier", "Close"))),
            new Recorded("Enchant Item", fake(6, air(19), item(20, "book", "Sharpness"), item(21, "book", "Looting"), item(23, "book", "Fire Aspect"), item(49, "barrier", "Close"))),
            new Recorded("Bazaar", fake(6, item(10, "wheat", "Farming"), item(19, "cobblestone", "Mining"), item(28, "iron_sword", "Combat"), item(48, "arrow", "Go Back"), item(49, "barrier", "Close"), item(50, "oak_sign", "Search"))),
            new Recorded("Auction House", fake(6, item(11, "gold_ingot", "Browse Auctions"), item(13, "golden_horse_armor", "Create Auction"), item(15, "book", "Manage Auctions"), item(49, "barrier", "Close"))),
            new Recorded("Large Chest", fake(6, item(0, "stone", "Stone"))),
            new Recorded("Minion Storage", real(2, item(0, "cobblestone", "Cobblestone"), item(5, "stick", "Stick"))),
            new Recorded("Chest", real(3, item(4, "diamond", "Diamond")))
        );
    }

    private static List<Cell> real(int rows, Cell... named) {
        List<Cell> cells = new ArrayList<>();
        for (int i = 0; i < rows * 9; i++) cells.add(air(i));
        for (Cell cell : named) cells.set(cell.slot(), cell);
        return cells;
    }

    @Test
    void everyNamedSlotIsReachable() throws IOException {
        List<Recorded> menus = recorded();
        menus.addAll(fakes());
        for (Recorded menu : menus) {
            for (int height : HEIGHTS) {
                int width = height * 16 / 9;
                Designs.Design design = Designs.find(menu.title(), menu.cells());
                if (design != null) {
                    Layout layout = Layouts.design(design.spec(), new Builder(menu.cells(), menu.title(), width), height);
                    assertNotNull(layout, menu.title());
                    assertNull(layout.problem(menu.cells()), menu.title() + " own at " + height);
                    //the button that does it has the name of the menu sometimes, it cant turn into the title
                    for (Cell cell : menu.cells()) {
                        Place place = layout.places.get(cell.slot());
                        if (place != null && cell.row() > 0 && cell.name().equals(menu.title())) assertTrue(place.y > 24, menu.title() + " button at " + height);
                    }
                }
                Layout plain = Layouts.plain(new Builder(menu.cells(), menu.title(), width), height);
                if (plain != null) assertNull(plain.problem(menu.cells()), menu.title() + " plain at " + height);
            }
        }
    }

    @Test
    void compactMenusKeepTheirDesignAndLeaveSpaceForTabsAndJei() throws IOException {
        var all = recorded();
        all.addAll(fakes());
        for (var menu : all) {
            if (!new Builder(menu.cells(), menu.title(), 320).hasChrome()) continue;
            for (int width : new int[]{320, 427}) {
                Layout layout = Layouts.pick(menu.cells(), menu.title(), width, 240, true, true);
                assertNotNull(layout, menu.title());
                assertTrue(layout.width <= width - 100 && layout.height <= 240, menu.title());
                assertNull(layout.problem(menu.cells()), menu.title());
                if (Designs.find(menu.title(), menu.cells()) != null) assertEquals("", layout.title, menu.title());
                if (menu.title().equals("SkyBlock Menu")) {
                    assertNotNull(layout.quests);
                    assertTrue(layout.quests.x() + layout.quests.w() <= layout.width - Builder.MARGIN - 23);
                    assertTrue(layout.places.values().stream().anyMatch(place -> place.text.contains("quests & chapters")));
                }
                if (Set.of("Create BIN Auction", "Farm Merchant", "Trades", "Accessory Bag (1/2)", "Enchant Item").contains(menu.title()))
                    assertTrue(layout.showInventory(), menu.title());
            }
        }
    }

    @Test
    void mountainAndMilestonesKeepTheServerSlots() {
        List<Cell> tree = fake(6, item(0, "lime_stained_glass_pane", "Tier 5"), item(4, "diamond", "Peak of the Mountain"),
            item(13, "emerald", "Mining Speed"), item(14, "coal", "Mining Fortune"), item(40, "coal", "Mole"),
            item(45, "chest", "Loadouts"), item(46, "arrow", "Above"), item(47, "arrow", "Below"),
            item(48, "arrow", "Go Back"), item(49, "barrier", "Close"), item(50, "book", "Heart of the Mountain"),
            item(51, "emerald", "Crystals"), item(52, "ruby", "Reset Heart of the Mountain"));
        List<Cell> milestones = fake(6, item(10, "book", "Bestiary Milestone 1"), item(11, "book", "Bestiary Milestone 2"),
            item(12, "book", "Bestiary Milestone 3"), item(45, "arrow", "Previous Page"), item(53, "arrow", "Next Page"));
        for (int width : new int[]{320, 427, 960}) {
            int height = width == 960 ? 540 : 240;
            Layout layout = Layouts.pick(tree, "Heart of the Mountain", width, height, true, false);
            assertNotNull(layout);
            assertEquals(Place.Frame.NONE, layout.places.get(4).frame);
            assertEquals(layout.places.get(13).x, layout.places.get(4).x);
            assertTrue(layout.places.get(14).x > layout.places.get(13).x);
            assertTrue(layout.places.get(40).y > layout.places.get(13).y);
            Layout bestiary = Layouts.pick(milestones, "(2/4) Bestiary Milestones", width, height, true, false);
            assertNotNull(bestiary);
            assertTrue(bestiary.places.containsKey(45) && bestiary.places.containsKey(53));
            assertTrue(bestiary.places.get(10).hit.h() >= 37);
            assertTrue(bestiary.places.get(10).hit.w() >= 145);
        }
    }

    @Test
    void bestiaryTargetsTheHighestClaimableTierOnTheWholeServerPage() {
        var cells = fake(6, item(48, "arrow", "Go Back"), item(53, "arrow", "Next Page"));
        for (int i = 0; i < 25; i++) cells.set(i, item(i, "book", "Milestone " + (i + 1)));
        cells.set(2, new Cell(2, false, "book", "Milestone IX", List.of("Click to claim!")));
        cells.set(21, new Cell(21, false, "book", "Milestone XIX", List.of("Click to claim your rewards!")));
        cells.set(22, new Cell(22, false, "book", "Milestone 18", List.of("Click to claim!")));
        cells.set(23, new Cell(23, false, "book", "Milestone 20", List.of("Locked!", "Click to claim!")));
        cells.set(24, new Cell(24, false, "book", "Milestone 21", List.of("Already claimed!")));
        for (int width : new int[]{320, 427, 960}) {
            var layout = Layouts.pick(cells, "(2/4) Bestiary Milestones", width, 240, true, false);
            assertEquals(new Claim(cells.get(21), 0, true, true), layout.claim);
            assertTrue(layout.hidden.contains(21));
            assertNotNull(layout.claimBox);
            assertTrue(layout.search == null || !layout.claimBox.touches(layout.search));
            assertNull(layout.problem(cells));
        }
        assertEquals(new Claim(cells.get(2), 0, false, false), Claim.find("Commission Milestones", cells));
        assertNull(Claim.find("Backpack", List.of(cells.get(2))));
        assertEquals(new Claim(cells.get(21), 0, false, false), Claim.find("Starlyn Sisters", cells));
        cells.set(51, new Cell(51, false, "chest", "Rewards", List.of("Right-Click to claim all!")));
        assertEquals(new Claim(cells.get(51), 1, true, false), Claim.find("Commission Milestones", cells));
        assertNull(Claim.find("Bestiary Milestones", fake(6)).target());
    }

    @Test
    void skillsDisplayBothRanksButNeverInventOneForAMenuLink() {
        assertEquals("Hunting V (5)", Rank.skill(item(33, "bow", "Hunting V")));
        assertEquals("Farming XLIX (49)", Rank.skill(item(20, "hoe", "Farming 49")));
        assertEquals("Runecrafting XXIV (24)", Rank.skill(item(29, "book", "Runecrafting XXIV")));
        assertEquals("Social (0)", Rank.skill(new Cell(32, false, "book", "Social", List.of("Progress to Level I: 36.4%"))));
        assertEquals("Dungeoneering", Rank.skill(item(34, "book", "Dungeoneering")));
    }

    @Test
    void enchantingKeepsTheInputAndInventoryTogether() {
        var cells = fake(6, air(19), item(23, "gray_dye", "Enchant Item"), item(28, "enchanting_table", "Enchanting"),
            item(49, "barrier", "Close"), item(50, "book", "Enchantments"), item(51, "hopper", "Sort"));
        for (int width : new int[]{320, 427, 800}) {
            Layout layout = Layouts.pick(cells, "Enchant Item", width, 240, true, true);
            assertNotNull(layout);
            assertTrue(layout.showInventory(), "hidden player inventory at width " + width);
            assertTrue(layout.places.get(19).real);
            assertNull(layout.problem(cells));
        }
    }

    @Test
    void unknownEnchantInputKeepsTheOriginalChest() {
        var cells = fake(6, air(13), item(23, "gray_dye", "Enchant Item"), item(49, "barrier", "Close"));
        assertNull(Layouts.pick(cells, "Enchant Item", 800, 450, true, true));
    }

    @Test
    void chestsWithoutPanesStayVanilla() {
        for (Recorded menu : fakes()) {
            if (menu.title().equals("Minion Storage") || menu.title().equals("Chest")) assertNull(Layouts.pick(menu.cells(), menu.title(), 1600, 900, true, true), menu.title());
        }
    }

    //the titles look alike, a chapter isnt a bazaar page
    @Test
    void likeTitlesKeepTheirOwnDesign() throws IOException {
        Map<String, String> icons = Map.of("Deep Caverns ➜ Chapter IV", "islet:icon/quests", "Farming ➜ Wheat", "islet:icon/bazaar", "Lift", "islet:icon/travel", "Bank", "islet:icon/bank");
        int seen = 0;
        for (Recorded menu : recorded()) {
            if (!icons.containsKey(menu.title())) continue;
            assertEquals(icons.get(menu.title()), Designs.find(menu.title(), menu.cells()).spec().getAsJsonObject("band").get("icon").getAsString(), menu.title());
            seen++;
        }
        assertTrue(seen >= icons.size());
    }

    @Test
    void menusWithPanesGetALayout() throws IOException {
        for (Recorded menu : recorded()) assertNotNull(Layouts.pick(menu.cells(), menu.title(), 1600, 900, true, true), menu.title());
    }

    //a list that moves with the wheel has to show every named slot at some position
    @Test
    void scrollingReachesEverySlot() throws IOException {
        for (Recorded menu : recorded()) {
            for (int height : HEIGHTS) {
                int width = height * 16 / 9;
                Layout first = Layouts.pick(menu.cells(), menu.title(), width, height, true, true);
                if (first == null || first.scrollArea == null) continue;
                Set<Integer> seen = new HashSet<>();
                for (int at = 0; at <= first.scrollMax; at++) {
                    Layout layout = Layouts.pick(menu.cells(), menu.title(), width, height, true, true, at);
                    assertNotNull(layout, menu.title());
                    seen.addAll(layout.places.keySet());
                    if (layout.searchSlot >= 0) {
                        assertEquals(48, layout.searchSlot);
                        assertNotNull(layout.search);
                        assertFalse(layout.places.containsKey(layout.searchSlot));
                        seen.add(layout.searchSlot);
                    }
                }
                for (Cell cell : menu.cells()) {
                    if (!cell.air() && !cell.blank()) assertTrue(seen.contains(cell.slot()), menu.title() + " " + cell.name() + " at " + height);
                }
            }
        }
    }

    //a page with fewer listings keeps the window the size it was
    @Test
    void windowStaysTheSameWhenThePageIsShort() throws IOException {
        Map<String, Layout> sizes = new TreeMap<>();
        for (Recorded menu : recorded()) {
            if (menu.title().equals("Auctions Browser")) sizes.put(menu.cells().stream().filter(cell -> !cell.air() && !cell.blank()).count() + "", Layouts.pick(menu.cells(), menu.title(), 1600, 900, true, true));
        }
        assertTrue(sizes.size() >= 2);
        Layout one = null;
        for (Layout layout : sizes.values()) {
            if (one != null) {
                assertEquals(one.width, layout.width);
                assertEquals(one.height, layout.height);
            }
            one = layout;
        }
    }

    //other languages have longer words, 40 percent more letters on every name must not make text overlap
    private static Cell longer(Cell cell) {
        StringBuilder name = new StringBuilder();
        for (String word : cell.name().split(" ")) name.append(word).append("e".repeat((int) Math.ceil(word.length() * 0.4))).append(' ');
        return new Cell(cell.slot(), cell.air(), cell.item(), name.toString().trim(), cell.lore(), cell.real());
    }

    @Test
    void textNeverOverlaps() throws IOException {
        for (Recorded menu : recorded()) {
            for (boolean stretched : new boolean[] {false, true}) {
                List<Cell> cells = stretched ? menu.cells().stream().map(cell -> cell.air() || cell.blank() ? cell : longer(cell)).toList() : menu.cells();
                for (int height : HEIGHTS) {
                    Layout layout = Layouts.pick(cells, menu.title(), height * 16 / 9, height, true, true);
                    if (layout == null) continue;
                    for (int i = 0; i < layout.texts.size(); i++) {
                        Rect text = layout.texts.get(i);
                        assertTrue(text.x() >= 0 && text.y() >= 0 && text.x() + text.w() <= layout.width && text.y() + text.h() <= layout.height, menu.title() + " " + text);
                        for (int k = i + 1; k < layout.texts.size(); k++) {
                            assertFalse(layout.texts.get(i).touches(layout.texts.get(k)), menu.title() + " text " + layout.texts.get(i) + " overlaps " + layout.texts.get(k) + " at " + height + (stretched ? " longer" : ""));
                        }
                    }
                }
            }
        }
    }

    @Test
    void pricesFromLore() {
        assertEquals(9_876_543_211d, Money.of(List.of("Buy it now: 9,876,543,211 coins")).coins());
        assertEquals(2_100_000_000d, Money.of(List.of("Starting bid: 2.1b coins")).coins());
        assertEquals(4350000, Money.of(List.of("Seller: x", "Buy it now: 4,350,000 coins")).coins(), 0.1);
        assertEquals(641.9, Money.of(List.of("Price per unit: 641.9 coins")).coins(), 0.01);
        Money items = Money.of(List.of("Cost", "4 Spider Eyes", "", "Click to trade!"));
        assertEquals("4 Spider Eyes", items.text());
        assertFalse(items.isCoins());
        assertNull(Money.of(List.of("Click to view!")));
        Money[] both = Money.pair(List.of("Buy price: 6.4 coins", "Sell price: 5.7 coins"));
        assertEquals("5.7", both[1].text());
    }

    @Test
    void currentValueFromLore() {
        assertEquals("Highest Price", Selected.of(List.of("Select how to sort.", "", "\u25b6 Highest Price", "  Lowest Price")));
        assertEquals("24 hours", Selected.of(List.of("Duration: 24 hours")));
        assertNull(Selected.of(List.of("Click to view!")));
    }

    @Test
    void progressFromLore() {
        Progress percent = Progress.of(List.of("Fight mobs", "", "Progress to Level XII: 37.2%", "                          2,790.6/7.5k"));
        assertEquals(0.372f, percent.fraction(), 0.001f);
        Progress ratio = Progress.of(List.of("Progress to Level 7:", "                          96/100 XP"));
        assertEquals(0.96f, ratio.fraction(), 0.001f);
        assertNull(Progress.of(List.of("Level XII Rewards:", "  +0.5% Crit Chance")));
    }
}
