package dylan.islet.popups;

import dylan.islet.Range;

//what happens with each kind of chat line
public class PopupSettings {
    public enum Show { POPUP, BOTH, CHAT, HIDDEN }

    public boolean enabled = true;
    public boolean sounds = true;
    @Range(min = 2, max = 15)
    public int seconds = 5;
    public Show drops = Show.POPUP;
    public Show progress = Show.POPUP;
    public Show combat = Show.POPUP;
    public Show money = Show.POPUP;
    public Show travel = Show.POPUP;
    public Show reminders = Show.POPUP;
    public Show social = Show.POPUP;
    public Show warnings = Show.POPUP;

    //the group names come from popups.json
    public Show of(String group) {
        return switch (group) {
            case "drops" -> drops;
            case "progress" -> progress;
            case "combat" -> combat;
            case "money" -> money;
            case "travel" -> travel;
            case "reminders" -> reminders;
            case "social" -> social;
            case "warnings" -> warnings;
            default -> Show.CHAT;
        };
    }
}
