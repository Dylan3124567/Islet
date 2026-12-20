package dylan.islet.talk;

import dylan.islet.Range;

public class TalkSettings {
    public boolean enabled = true;
    public boolean keepInChat = false;
    public boolean voices = true;
    @Range(min = 10, max = 200)
    public int textSpeed = 60;
}
