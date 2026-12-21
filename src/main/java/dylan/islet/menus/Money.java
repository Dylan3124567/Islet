package dylan.islet.menus;

import dylan.islet.Skyblock;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

//the price an item asks for, read from its lore. coins are a number, anything else (items, bits) stays text
public record Money(String text, double coins) {
    private static final Pattern LINE = Pattern.compile("(?i)^\\s*(?:Buy it now|Top order|Top offer|Top bid|Starting bid|Item price|Price per unit|Price|Cost|Buy price|Sell price|Unit price|Your bid|Bid amount|Bid|Offer price|Total price|Per unit)\\s*:\\s*(.+?)\\s*$");
    private static final Pattern COINS = Pattern.compile("(?i)^([\\d,.]+[kmb]?)\\s*coins?$");
    private static final Pattern BUY = Pattern.compile("(?i)^\\s*(?:Insta-?buy|Instant buy|Buy)(?: price)?\\s*:\\s*(.+?)\\s*$");
    private static final Pattern SELL = Pattern.compile("(?i)^\\s*(?:Insta-?sell|Instant sell|Sell)(?: price)?\\s*:\\s*(.+?)\\s*$");
    private static final Pattern PURSE = Pattern.compile("(?:Purse|Piggy):\\s*([\\d,.]+[kKmMbB]?)");

    //null when the lore has no price
    public static Money of(List<String> lore) {
        for (int i = 0; i < lore.size(); i++) {
            String line = lore.get(i).trim();
            Matcher match = LINE.matcher(line);
            if (match.matches()) return read(match.group(1));
            if (line.equals("Cost") || line.equals("Price")) {
                for (int next = i + 1; next < lore.size() && !lore.get(next).isBlank(); next++) return read(lore.get(next).trim());
            }
        }
        for (String line : lore) {
            if (COINS.matcher(line.trim()).matches()) return read(line.trim());
        }
        return null;
    }

    //buy and sell prices, null where the lore has none
    public static Money[] pair(List<String> lore) {
        Money[] found = new Money[2];
        for (String line : lore) {
            Matcher buy = BUY.matcher(line);
            Matcher sell = SELL.matcher(line);
            if (found[0] == null && buy.matches()) found[0] = read(buy.group(1));
            else if (found[1] == null && sell.matches()) found[1] = read(sell.group(1));
        }
        return found;
    }

    private static Money read(String text) {
        Matcher match = COINS.matcher(text);
        if (!match.matches()) return new Money(text, -1);
        return new Money(match.group(1), Progress.number(match.group(1)));
    }

    public boolean isCoins() {
        return coins >= 0;
    }

    //coins in the purse from the scoreboard, -1 when it isnt there
    public static double purse() {
        for (var line : Skyblock.sidebar()) {
            Matcher match = PURSE.matcher(Skyblock.plain(line).trim());
            if (match.find()) return Progress.number(match.group(1));
        }
        return -1;
    }
}
