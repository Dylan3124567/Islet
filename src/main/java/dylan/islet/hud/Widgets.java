package dylan.islet.hud;

import java.util.ArrayList;
import dylan.islet.popups.Xp;
import dylan.islet.words.Words;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

//the list of widgets and what each one says
public class Widgets {
    private static final int MAX_MINIONS = 5;

    public static List<Widget> all() {
        return List.of(
            new Bar("health", Anchor.BOTTOM, -50, -30, Draw.own("hud/health"), 0xFFD8231E, 0xFFFFD21F, s -> s.health, s -> s.maxHealth, s -> s.absorption),
            new Bar("mana", Anchor.BOTTOM, 50, -30, Draw.own("hud/mana"), 0xFF2F7BFF, 0xFF55E6E6, s -> s.mana, s -> s.maxMana, s -> s.overflow),
            new Defense(Anchor.BOTTOM, 144, -13),
            new Compass(Anchor.TOP, 0, 3),
            new Xp(Anchor.BOTTOM, 0, -78),
            new ActionText(Anchor.BOTTOM, 0, -63),
            new Lines("gauges", Anchor.CENTER, 70, 0, Widgets::gauges),
            new Lines("info", Anchor.TOP_RIGHT, -3, 3, Widgets::info),
            new Purse(Anchor.TOP_RIGHT, -3, 54),
            new Lines("board", Anchor.RIGHT, -3, 20, Widgets::board),
            new Lines("pickups", Anchor.BOTTOM_RIGHT, -3, -40, Widgets::pickups),
            new Rows("pet", Anchor.LEFT, 3, -70, Widgets::pet),
            new Rows("minions", Anchor.LEFT, 3, -28, Widgets::minions),
            new Rows("events", Anchor.LEFT, 3, 32, Widgets::events)
        );
    }

    private static MutableComponent text(String text, ChatFormatting color) {
        return Component.literal(text).withStyle(color);
    }

    private static Component pair(String key, String value, ChatFormatting color) {
        return Component.translatable(key).append(": ").withStyle(ChatFormatting.GRAY).append(text(value, color));
    }

    private static List<Component> info(Stats s) {
        List<Component> lines = new ArrayList<>();
        if (!s.location.isEmpty()) lines.add(text(Words.text(s.location), ChatFormatting.GREEN));
        if (!s.date.isEmpty()) lines.add(text(Words.text(s.date) + (s.time.isEmpty() ? "" : "  " + s.time), ChatFormatting.WHITE));
        boolean own = Hud.widget("purse").place.on;
        if (!own && !s.purse.isEmpty()) lines.add(pair("islet.hud.purse", s.purse, ChatFormatting.GOLD));
        if (!own && !s.bits.isEmpty()) lines.add(pair("islet.hud.bits", s.bits, ChatFormatting.AQUA));
        if (!s.level.isEmpty()) lines.add(pair("islet.hud.level", s.level + (s.levelXp.isEmpty() ? "" : " (" + s.levelXp + ")"), ChatFormatting.GREEN));
        if (!s.server.isEmpty()) lines.add(text(s.server, ChatFormatting.DARK_GRAY));
        return lines;
    }

    private static List<Component> board(Stats s) {
        return Hud.editing ? List.of(text("Slayer Quest", ChatFormatting.LIGHT_PURPLE), text("Boss slain!", ChatFormatting.GREEN), text("Objective: Mine", ChatFormatting.YELLOW)) : Hud.board.stream().map(Words::line).toList();
    }

    private static final Pattern SKILL = Pattern.compile("(.+?) (\\d+|[IVXL]+): (\\d{1,3}(?:\\.\\d+)?)%");
    private static final Pattern MINION = Pattern.compile("(\\d+)x (.+?) \\[(.+)]");
    private static final Pattern PERCENT = Pattern.compile("(.*?)\\(?(\\d{1,3})%\\)?");
    private static final Pattern STAT = Pattern.compile("(.+?): ?(.+)");
    private static final Map<String, String> ICONS = Map.of("Skills", "skills", "Event", "calendar", "Fire Sales", "calendar", "Election", "calendar", "Stats", "equipment");

    private static List<Row> pet(Stats s) {
        if (s.petName.isEmpty()) return List.of();
        Component name = Component.translatable("islet.hud.pet", s.petLevel).append(" ").append(Words.line(Component.literal(s.petName)));
        List<Row> rows = new ArrayList<>();
        rows.add(Row.header(name.copy().withStyle(ChatFormatting.GREEN), "pets"));
        if (!s.petXp.isEmpty()) rows.add(Row.of(Component.literal(s.petXp + " XP"), Component.literal(s.petPercent >= 0 ? (int) s.petPercent + "%" : ""), s.petPercent >= 0 ? (float) s.petPercent / 100 : -1, 0xFF55CC33));
        return rows;
    }

    private static List<Row> minions(Stats s) {
        if (s.minionCount.isEmpty()) return List.of();
        List<Row> rows = new ArrayList<>();
        rows.add(Row.header(Component.translatable("islet.hud.minions").append(" " + s.minionCount), "home"));
        for (String minion : s.minions.stream().limit(MAX_MINIONS).toList()) {
            Matcher m = MINION.matcher(minion);
            if (!m.matches()) {
                rows.add(Row.of(Words.line(Component.literal(minion)), Component.empty(), -1, 0));
                continue;
            }
            Component full = Component.literal(Words.text(m.group(3))).withStyle(m.group(3).equals("FULL") ? ChatFormatting.RED : ChatFormatting.GRAY);
            rows.add(Row.of(Component.literal(m.group(1) + "× ").append(Words.line(Component.literal(m.group(2)))), full, -1, 0));
        }
        return rows;
    }

    //every tab list section, as a header and a few aligned rows. the long ones can be switched off in the settings
    private static List<Row> events(Stats s) {
        List<Row> rows = new ArrayList<>();
        s.sections.forEach((name, lines) -> {
            if (!wanted(name)) return;
            String shown = Words.text(name);
            boolean first = !lines.isEmpty() && !name.equals("Skills") && !name.equals("Stats") && !name.equals("Election");
            rows.add(Row.header(first ? Component.literal(shown + ": " + Words.text(lines.get(0))) : Component.literal(shown), ICONS.getOrDefault(name, "calendar")));
            for (String line : lines.stream().skip(first ? 1 : 0).toList()) rows.add(section(name, line));
        });
        return rows;
    }

    private static boolean wanted(String name) {
        return switch (name) {
            case "Skills" -> Hud.settings.showSkills;
            case "Stats" -> Hud.settings.showStats;
            case "Election" -> Hud.settings.showElection;
            default -> true;
        };
    }

    private static Row section(String name, String line) {
        Matcher m = SKILL.matcher(line);
        if (m.matches()) return Row.of(Words.line(Component.literal(m.group(1))), Component.literal(m.group(2) + "  " + m.group(3) + "%"), Float.parseFloat(m.group(3)) / 100, 0xFF55CC33);
        m = PERCENT.matcher(line);
        if (m.matches() && name.equals("Election")) {
            String who = m.group(1).replaceAll("[|:\\s]+$", "");
            return Row.of(Words.line(Component.literal(who)), Component.literal(m.group(2) + "%"), Integer.parseInt(m.group(2)) / 100f, 0xFFFFAA33);
        }
        m = STAT.matcher(line);
        if (m.matches()) return Row.of(Words.line(Component.literal(m.group(1))), Component.literal(m.group(2)), -1, 0);
        return Row.of(Words.line(Component.literal(line)), Component.empty(), -1, 0);
    }

    private static List<Component> gauges(Stats s) {
        List<Component> lines = new ArrayList<>();
        long left = Hud.editing ? 64 : s.abilityEnd - Hud.ticks;
        if (!s.ability.isEmpty() && left > 0) lines.add(text(Words.text(s.ability) + " ", ChatFormatting.AQUA).append(text(String.format("%.1fs", left / 20.0), ChatFormatting.WHITE)));
        else if (!s.ability.isEmpty() && Hud.ticks - s.abilityTick < 40) lines.add(Component.translatable("islet.hud.used", Words.text(s.ability)).withStyle(ChatFormatting.AQUA));
        if (!s.drillFuel.isEmpty()) lines.add(pair("islet.hud.fuel", s.drillFuel, ChatFormatting.DARK_GREEN));
        if (!s.secrets.isEmpty()) lines.add(pair("islet.hud.secrets", s.secrets, ChatFormatting.GREEN));
        if (!s.riftTime.isEmpty()) lines.add(pair("islet.hud.rift", s.riftTime, ChatFormatting.LIGHT_PURPLE));
        return lines;
    }

    private static List<Component> pickups(Stats s) {
        List<Component> lines = new ArrayList<>();
        if (Hud.editing) {
            lines.add(text("+3 ", ChatFormatting.GREEN).append(text("Cobblestone", ChatFormatting.WHITE)));
            lines.add(text("+1 ", ChatFormatting.GREEN).append(text("Wheat", ChatFormatting.WHITE)));
            return lines;
        }
        for (Pickups.Entry entry : Pickups.log()) lines.add(text("+" + entry.count() + " ", ChatFormatting.GREEN).append(Words.name(entry.name())));
        return lines;
    }
}
