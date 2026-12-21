package dylan.islet.hud;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

//the widgets hypixel puts in the tab list, like Profile, Pet and Minions
public class TabList {
    private static final Pattern LEVEL = Pattern.compile("SB Level: \\[(\\d+)] (\\S+) XP");
    private static final Pattern PET = Pattern.compile("\\[Lvl (\\d+)] (.+)");
    private static final Pattern PET_XP = Pattern.compile("(\\S+) XP \\((\\d{1,3}(?:\\.\\d+)?)%\\)");
    private static final Pattern KEY = Pattern.compile("([A-Z][A-Za-z ']*?): ?(.*)");
    private static final int MAX_LINES = 3; //of each section, the election lists every candidate

    public static void read(List<String> lines, Stats stats) {
        stats.petName = stats.petLevel = stats.petXp = stats.minionCount = stats.bank = stats.profile = stats.area = "";
        stats.level = stats.levelXp = "";
        stats.petPercent = -1;
        stats.minions = new ArrayList<>();
        stats.sections = new LinkedHashMap<>();

        String section = "";
        for (String raw : lines) {
            String line = raw.stripTrailing();
            String text = line.strip();
            if (text.isEmpty()) {
                section = "";
            } else if (line.startsWith("     ")) { //centered column titles
                section = "";
            } else if (line.startsWith(" ")) {
                nested(section, text, stats);
            } else {
                section = header(text, stats);
            }
        }
        stats.sections.values().removeIf(List::isEmpty);
    }

    //returns the section name when the line opens one
    private static String header(String text, Stats stats) {
        Matcher m = KEY.matcher(text);
        if (!m.matches()) return "";
        String key = m.group(1), value = m.group(2).strip();
        switch (key) {
            case "Area" -> stats.area = value;
            case "Profile" -> stats.profile = value;
            case "Minions" -> stats.minionCount = value;
            case "Pet", "Info" -> { }
            default -> {
                stats.sections.computeIfAbsent(key, k -> new ArrayList<>());
                if (!value.isEmpty()) stats.sections.get(key).add(value);
            }
        }
        return key;
    }

    private static void nested(String section, String text, Stats stats) {
        Matcher m = LEVEL.matcher(text);
        if (m.matches()) {
            stats.level = m.group(1);
            stats.levelXp = m.group(2);
        } else if (text.startsWith("Bank: ")) {
            stats.bank = text.substring(6);
        } else if (section.equals("Pet")) {
            if ((m = PET.matcher(text)).matches()) {
                stats.petLevel = m.group(1);
                stats.petName = m.group(2);
            } else if ((m = PET_XP.matcher(text)).matches()) {
                stats.petXp = m.group(1);
                stats.petPercent = Double.parseDouble(m.group(2));
            } else if (text.contains("MAX LEVEL")) {
                stats.petPercent = 100;
            }
        } else if (section.equals("Minions")) {
            stats.minions.add(text);
        } else if (stats.sections.containsKey(section)) {
            List<String> rows = stats.sections.get(section);
            if (rows.size() < MAX_LINES) rows.add(text);
        }
    }
}
