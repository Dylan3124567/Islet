package dylan.islet.quests;

//The log displays block positions. The marker also uses any known offset from the block center.
public record Npc(String name, String island, int x, int y, int z, double dx, double dz) {
    public Npc(String name, String island, int x, int y, int z) {
        this(name, island, x, y, z, 0, 0);
    }
}
