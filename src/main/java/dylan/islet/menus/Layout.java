package dylan.islet.menus;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class Layout {
    public int width = 176;
    public int height;
    public int titleX = 8;
    public String title; //shown instead of the servers title when the page number moved to the footer
    public int invX;
    public int invLabelY;
    public int invY = -1; //where the first player slot sits, -1 when the inventory is hidden
    public Rect search; //where the search box goes, null when the menu is too small to need one
    public Rect quests;
    Pedestal pedestal;
    Claim claim;
    Rect claimBox;
    public int searchSlot = -1;
    public Rect scrollArea; //the list that moves with the mouse wheel
    public int scrollMax;
    public int scrollAt;
    public final Set<Integer> hidden = new HashSet<>(); //slots scrolled out of view, they come back when the list moves
    public final Map<Integer, Place> places = new LinkedHashMap<>();
    public final List<Rect> texts = new ArrayList<>(); //where cards put their text, a test checks none of it overlaps
    public final List<Piece> under = new ArrayList<>(); //drawn on the panel, before the slots
    public final List<Piece> over = new ArrayList<>(); //drawn on top of the items

    public boolean showInventory() {
        return invY >= 0;
    }

    int claimControl(int right, int top) {
        if (claim == null) return right;
        int w = Math.min(right - 64, Look.width(Look.tr(claim.key())) + 14);
        claimBox = new Rect(right - w, top, w, 16);
        return claimBox.x() - 5;
    }

    //null when every named slot can be reached, otherwise what is wrong
    public String problem(List<Cell> cells) {
        if (searchSlot >= 0 && search == null) return "auction search unavailable";
        List<Rect> hits = new ArrayList<>();
        for (Cell cell : cells) {
            if (!cell.air() && !cell.blank() && !places.containsKey(cell.slot()) && !hidden.contains(cell.slot())) return "slot " + cell.slot() + " " + cell.name() + " has no place";
        }
        for (var entry : places.entrySet()) {
            Rect hit = entry.getValue().hit;
            if (hit.x() < 0 || hit.y() < 0 || hit.x() + hit.w() > width || hit.y() + hit.h() > height) return "slot " + entry.getKey() + " is outside the window";
            if (search != null && hit.touches(search) || quests != null && hit.touches(quests) || claimBox != null && hit.touches(claimBox))
                return "slot " + entry.getKey() + " overlaps a local control";
            for (Rect other : hits) {
                if (hit.touches(other)) return "slot " + entry.getKey() + " overlaps another";
            }
            hits.add(hit);
        }
        if (showInventory()) {
            Rect inventory = new Rect(invX - 1, invY - 1, 162, 76);
            if (inventory.x() < 0 || inventory.x() + inventory.w() > width || inventory.y() + inventory.h() > height) return "inventory is outside the window";
            for (Rect hit : hits) {
                if (hit.touches(inventory)) return "a slot overlaps the inventory";
            }
        }
        return null;
    }
}
