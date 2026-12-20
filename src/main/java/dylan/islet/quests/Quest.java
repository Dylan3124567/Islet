package dylan.islet.quests;

import java.util.List;

public record Quest(String id, String name, String category, String island, String npc, String story, String place,
                    List<String> npcs, List<String> requires, List<Step> steps, List<Reward> rewards) {
    //at is only there when the step isnt where the npc normally stands
    public record Step(String text, String npc, String island, int[] at) {
    }

    public record Reward(String text, String icon) {
    }
}
