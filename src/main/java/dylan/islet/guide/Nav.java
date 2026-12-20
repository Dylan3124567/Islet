package dylan.islet.guide;

import java.util.ArrayList;
import java.util.List;

//where the player is and where they have been. a place is a short string: home, page:ID, item:ID, stage:CHAPTER, npcs or search:WORDS
public class Nav {
    public record Place(String go, int scroll, String find) {
    }

    private final List<Place> before = new ArrayList<>();
    private final List<Place> after = new ArrayList<>();
    public Place now = new Place("home", 0, "");

    public void go(String go, String find) {
        if (go.equals(now.go) && find.equals(now.find)) return;
        if (!isSearch(now.go) || !isSearch(go)) before.add(now); //typing more letters replaces the search instead of piling up
        now = new Place(go, 0, find);
        after.clear();
    }

    //called while scrolling so going back lands on the same spot
    public void scrolled(int scroll) {
        now = new Place(now.go, scroll, now.find);
    }

    public boolean canBack() {
        return !before.isEmpty();
    }

    public boolean canForward() {
        return !after.isEmpty();
    }

    public void back() {
        if (before.isEmpty()) return;
        after.add(now);
        now = before.remove(before.size() - 1);
    }

    public void forward() {
        if (after.isEmpty()) return;
        before.add(now);
        now = after.remove(after.size() - 1);
    }

    //drops the search from the history when the box is cleared
    public void leaveSearch() {
        if (!isSearch(now.go)) return;
        now = before.isEmpty() ? new Place("home", 0, "") : before.remove(before.size() - 1);
    }

    public static boolean isSearch(String go) {
        return go.startsWith("search:");
    }
}
