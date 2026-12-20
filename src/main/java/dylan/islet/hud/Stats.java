package dylan.islet.hud;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

//everything read from the action bar, scoreboard and tab list
public class Stats {
    public int health = 100, maxHealth = 100, absorption, defense, mana = 100, maxMana = 100, overflow;
    public boolean seenBars; //stays false until the first action bar with stats, so bars dont show zeros
    public boolean rift;

    public String drillFuel = "", secrets = "", riftTime = "";
    public String ability = "";
    public long abilityTick = -1000, abilityEnd = -1000;

    public String skill = "";
    public double skillGain, skillPercent = -1;
    public long skillTick = -1000;

    public String date = "", time = "", server = "", location = "", purse = "", bits = "", area = "";
    public String profile = "", bank = "", level = "", levelXp = "";
    public String petName = "", petLevel = "", petXp = "";
    public double petPercent = -1;
    public String minionCount = "";
    public List<String> minions = new ArrayList<>();
    public Map<String, List<String>> sections = new LinkedHashMap<>();

    //how much damage it takes to kill you, defense counts as a percent more health
    public int effectiveHealth() {
        return (int) (maxHealth * (1 + defense / 100.0));
    }

    public static Stats sample() {
        Stats s = new Stats();
        s.health = 172;
        s.maxHealth = 172;
        s.absorption = 24;
        s.defense = 446;
        s.mana = 107;
        s.maxMana = 120;
        s.overflow = 30;
        s.seenBars = true;
        s.drillFuel = "2,400/3k";
        s.ability = "Instant Transmission";
        s.skill = "Mining";
        s.skillGain = 5.2;
        s.skillPercent = 45.5;
        s.date = "Early Winter 1st";
        s.time = "10:20am";
        s.server = "m92BM";
        s.location = "Your Island";
        s.purse = "17,798";
        s.bits = "1,250";
        s.level = "6";
        s.levelXp = "96/100";
        s.petName = "Iron Golem";
        s.petLevel = "20";
        s.petXp = "561.7/600";
        s.petPercent = 93.6;
        s.minionCount = "5/6";
        s.minions = List.of("4x Wheat II [FULL]", "1x Wheat III [FULL]");
        s.sections.put("Event", List.of("Traveling Zoo", "Ends In: 51m"));
        return s;
    }
}
