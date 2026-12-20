package dylan.islet.quests;

//one thing the player is meant to do right now. quest is null for server objectives we could not match
public record Goal(String text, String step, Target target, Quest quest) {
}
