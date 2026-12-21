package dylan.islet.hud;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

//reads the action bar and remembers which parts of it were stats, so those can be cut out
public class ActionBar {
    public enum Kind { HEALTH, DEFENSE, MANA, SKILL, ABILITY, DRILL, SECRETS, RIFT }

    private record Part(Kind kind, int from, int to) {
    }

    private static final Pattern HEALTH = Pattern.compile("([\\d,]+)/([\\d,]+)[❤\ue010]");
    private static final Pattern DEFENSE = Pattern.compile("([\\d,]+)[❈\ue008]( Defense)?");
    private static final Pattern MANA = Pattern.compile("([\\d,]+)/([\\d,]+)[✎\ue003]( Mana)?( ([\\d,]+)[ʬ\ue017])?");
    private static final String DECIMAL = "\\d[\\d,]*(?:\\.\\d+)?";
    private static final Pattern SKILL = Pattern.compile("\\+(" + DECIMAL + ") ([A-Za-z]+(?: [A-Za-z]+)?)(?: \\([^()]*[A-Za-z][^()]*\\))? \\((?:(" + DECIMAL + ")/(" + DECIMAL + "[kKmMbB]?)|(" + DECIMAL + ")%)\\)");
    private static final Pattern ABILITY = Pattern.compile("-[\\d,]+ Mana \\(([^)]+)\\)");
    private static final Pattern DRILL = Pattern.compile("([\\d,]+/[\\d,.]+[kKmM]?) Drill Fuel");
    private static final Pattern SECRETS = Pattern.compile("(\\d+/\\d+) Secrets");
    private static final Pattern RIFT = Pattern.compile("((?:\\d+m ?)?\\d+s) ?[ф\ue020]? Left");

    private final String coded;
    private final List<Part> parts = new ArrayList<>();

    //fills stats from the text, coded is the text with § color codes
    public ActionBar(String coded, Stats stats, long tick) {
        this.coded = coded;
        Plain plain = new Plain(coded);
        Matcher m = HEALTH.matcher(plain.text);
        while (m.find()) {
            int health = number(m.group(1));
            stats.maxHealth = Math.max(1, number(m.group(2)));
            stats.absorption = Math.max(0, health - stats.maxHealth); //hypixel shows the shield on top of the max
            stats.health = Math.min(health, stats.maxHealth);
            stats.seenBars = true;
            add(plain, Kind.HEALTH, m);
        }
        m = DEFENSE.matcher(plain.text);
        while (m.find()) {
            stats.defense = number(m.group(1));
            add(plain, Kind.DEFENSE, m);
        }
        m = MANA.matcher(plain.text);
        while (m.find()) {
            stats.mana = number(m.group(1));
            stats.maxMana = Math.max(1, number(m.group(2)));
            stats.overflow = m.group(5) == null ? 0 : number(m.group(5));
            add(plain, Kind.MANA, m);
        }
        m = SKILL.matcher(plain.text);
        while (m.find()) {
            stats.skill = m.group(2);
            stats.skillGain = Double.parseDouble(m.group(1).replace(",", ""));
            stats.skillPercent = percent(m);
            stats.skillTick = tick;
            add(plain, Kind.SKILL, m);
        }
        m = ABILITY.matcher(plain.text);
        while (m.find()) {
            stats.ability = m.group(1);
            stats.abilityTick = tick;
            add(plain, Kind.ABILITY, m);
        }
        m = DRILL.matcher(plain.text);
        while (m.find()) {
            stats.drillFuel = m.group(1);
            add(plain, Kind.DRILL, m);
        }
        m = SECRETS.matcher(plain.text);
        while (m.find()) {
            stats.secrets = m.group(1);
            add(plain, Kind.SECRETS, m);
        }
        m = RIFT.matcher(plain.text);
        while (m.find()) {
            stats.riftTime = m.group(1);
            add(plain, Kind.RIFT, m);
        }
    }

    //what is left once the hidden kinds are cut out, empty when nothing but spaces is left
    public String rest(Predicate<Kind> hidden) {
        List<Part> cut = new ArrayList<>(parts.stream().filter(p -> hidden.test(p.kind)).toList());
        cut.sort((a, b) -> a.from - b.from);
        StringBuilder out = new StringBuilder();
        int at = 0;
        for (Part part : cut) {
            if (part.from < at) continue;
            out.append(coded, at, part.from);
            at = part.to;
            while (at < coded.length() && coded.charAt(at) == ' ') at++; //so the gap goes with it
        }
        out.append(coded.substring(at));
        return new Plain(out.toString()).text.isBlank() ? "" : out.toString().strip();
    }

    private void add(Plain plain, Kind kind, Matcher m) {
        parts.add(new Part(kind, plain.start(m.start()), plain.end(m.end())));
    }

    private static double percent(Matcher m) {
        if (m.group(5) != null) return Double.parseDouble(m.group(5).replace(",", ""));
        double have = Double.parseDouble(m.group(3).replace(",", ""));
        double need = Double.parseDouble(m.group(4).replaceAll("[^\\d.]", ""));
        char unit = Character.toLowerCase(m.group(4).charAt(m.group(4).length() - 1));
        if (unit == 'k') need *= 1000;
        if (unit == 'm') need *= 1000000;
        if (unit == 'b') need *= 1000000000;
        return need <= 0 ? -1 : Math.min(100, have * 100 / need);
    }

    public static int number(String text) {
        try {
            return Integer.parseInt(text.replace(",", ""));
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}
