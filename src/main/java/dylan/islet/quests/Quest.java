package dylan.islet.quests;

import java.util.List;

public record Quest(String id, String name, String category, String island, String npc, String story, String place,
                    List<String> npcs, List<String> requires, List<Step> steps, List<Reward> rewards, boolean ordered) {
    public String area(int step) {
        return steps.get(step).island() == null ? island : steps.get(step).island();
    }

    public String location(int step) {
        Step stop = steps.get(step);
        if (stop.place() != null) return stop.place();
        if (stop.island() == null && !place.isEmpty()) return place;
        return Catalog.islandName(area(step));
    }

    public Npc person(String name) {
        for (Step stop : steps) {
            if (name.equals(stop.npc()) && stop.at() != null && stop.place() == null) return stop.destination(island);
        }
        return Catalog.npc(name, island);
    }

    //A step may point to a place instead of an NPC. Objectives are the shorter labels sent by Hypixel.
    public record Step(String text, String npc, String island, int[] at, String place, List<String> objectives) {
        public Npc destination(String home) {
            String area = island == null ? home : island;
            if (at != null) return new Npc(place == null ? npc : place, area, at[0], at[1], at[2]);
            if (!npc.isEmpty()) return Catalog.npc(npc, area);
            return null;
        }
    }

    public record Reward(String text, String icon) {
    }
}
