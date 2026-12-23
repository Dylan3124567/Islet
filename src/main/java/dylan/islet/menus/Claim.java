package dylan.islet.menus;

import java.util.List;
import java.util.regex.Pattern;

//One user press maps to one advertised action. Hypixel confirms a Bestiary tier
//together with all previous tiers, even when the list is scrolled.
record Claim(Cell target, int mouse, boolean all, boolean through) {
    private static final Pattern BESTIARY = Pattern.compile("(?i)^(?:\\(\\d+/\\d+\\) )?Bestiary.*Milestone");
    private static final Pattern REWARDS = Pattern.compile("(?i)\\b(?:milestones?|rewards?|commissions?|collections?|levels?|slayer|contests?|advent calendar|goals?)\\b");
    private static final Pattern BULK = Pattern.compile("(?i)(?:claim|collect) all(?: (?:available |unclaimed )?(?:rewards|milestones))?!?");
    private static final Pattern ACTION = Pattern.compile("(?i)(?:(left|right)[ -]?)?click to (?:claim|collect)( all)?(?: (?:this |these |your |available |unclaimed |milestone |completed )*(?:rewards?|milestones?|commissions?))?[!.]?");
    private static final Pattern UNAVAILABLE = Pattern.compile("(?i)^(?:[✓✔] )?(?:(?:already |(?:you )?have |rewards? )?claimed\\b|locked\\b|(?:you )?(?:have )?not (?:unlocked|reached)\\b|nothing to (?:claim|collect)\\b)");

    static Claim action(Cell cell) {
        if (cell.air() || cell.blank() || cell.lore().stream().anyMatch(s -> UNAVAILABLE.matcher(s.strip()).find())) return null;
        boolean bulk = BULK.matcher(cell.name()).matches();
        Claim single = null;
        for (String line : cell.lore()) {
            var m = ACTION.matcher(line.strip());
            if (!m.matches()) continue;
            int mouse = "right".equalsIgnoreCase(m.group(1)) ? 1 : 0;
            if (bulk || m.group(2) != null) return new Claim(cell, mouse, true, false);
            single = new Claim(cell, mouse, false, false);
        }
        return bulk && !cell.real() && cell.lore().isEmpty() ? new Claim(cell, 0, true, false) : single;
    }

    static Claim find(String title, List<Cell> cells) {
        boolean bestiary = BESTIARY.matcher(title).find();
        boolean rewards = bestiary || REWARDS.matcher(title).find();
        Claim next = null;
        int highest = -1;
        for (Cell cell : cells) {
            //NPCs may title the page after themselves. Require explicit reward
            //language there so bids, orders and ordinary items are left alone.
            if (!rewards && (cell.real() || cell.lore().isEmpty()
                    || cell.lore().stream().noneMatch(s -> ACTION.matcher(s.strip()).matches() && REWARDS.matcher(s).find()))) continue;
            Claim action = action(cell);
            if (action == null) continue;
            if (action.all) return action;
            if (!bestiary) {
                if (next == null) next = action;
                continue;
            }
            int tier = Rank.of(cell.name());
            if (tier > highest) {
                highest = tier;
                next = new Claim(cell, action.mouse, true, true);
            }
        }
        return bestiary && next == null ? new Claim(null, 0, true, false) : next;
    }

    String key() {
        return all ? "islet.menus.claim.all" : "islet.menus.claim.next";
    }
}
