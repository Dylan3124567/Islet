package dylan.islet.quests;

//where an objective points. exact is false when only the server arrow is known, then x y z are unused.
//via is the island the player still has to travel to, island is where the marker stands now
public record Target(String label, String island, double x, double y, double z, boolean exact, String via, String warp, double arrow) {
    public static Target arrow(String label, double relative) {
        return new Target(label, "", 0, 0, 0, false, "", "", relative);
    }

    public static Target at(String label, String island, double x, double y, double z, String via, String warp) {
        return new Target(label, island, x, y, z, true, via, warp, Double.NaN);
    }
}
