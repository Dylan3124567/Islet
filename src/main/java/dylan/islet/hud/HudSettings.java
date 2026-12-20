package dylan.islet.hud;

import dylan.islet.Range;

public class HudSettings {
    public boolean enabled = true;
    public boolean replaceHearts = true;
    public boolean hideFood = true;
    public boolean replaceScoreboard = true;
    public boolean replaceActionBar = true;
    public boolean smoothBars = true;
    public boolean showPanels = true;
    @Range(min = 0, max = 100)
    public int panelOpacity = 35;
    public boolean pickupLog = true;
    public boolean showSkills = true;
    public boolean showStats = false;
    public boolean showElection = false;
}
