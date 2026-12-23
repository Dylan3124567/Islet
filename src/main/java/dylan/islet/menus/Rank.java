package dylan.islet.menus;

import java.util.regex.Pattern;

//Compare the server's Roman and decimal ranks before translating the label.
final class Rank {
    private static final Pattern SUFFIX = Pattern.compile("(?:^| #?)([IVXLCDM]{1,15}|\\d{1,4})$");
    private static final String[] ONES = {"", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX"};
    private static final String[] TENS = {"", "X", "XX", "XXX", "XL", "L", "LX", "LXX", "LXXX", "XC"};

    static int of(String name) {
        var match = SUFFIX.matcher(name);
        if (!match.find()) return -1;
        String rank = match.group(1);
        if (Character.isDigit(rank.charAt(0))) return Integer.parseInt(rank);
        int sum = 0, previous = 0;
        for (int i = rank.length() - 1; i >= 0; i--) {
            int value = switch (rank.charAt(i)) {
                case 'I' -> 1;
                case 'V' -> 5;
                case 'X' -> 10;
                case 'L' -> 50;
                case 'C' -> 100;
                case 'D' -> 500;
                default -> 1000;
            };
            sum += value < previous ? -value : value;
            previous = value;
        }
        return sum;
    }

    static String skill(Cell cell) {
        int level = of(cell.name());
        if (level < 0 && cell.lore().stream().anyMatch(line -> line.strip().matches("Progress to Level (?:I|1):.*"))) level = 0;
        if (level < 0 || level > 100) return Look.server(cell.name());
        String name = Look.server(SUFFIX.matcher(cell.name()).replaceFirst(""));
        if (level == 0) return name + " (0)";
        String roman = level == 100 ? "C" : TENS[level / 10] + ONES[level % 10];
        return name + " " + roman + " (" + level + ")";
    }
}
