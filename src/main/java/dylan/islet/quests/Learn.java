package dylan.islet.quests;

import dylan.islet.Skyblock;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

//Chat and the server's own quest log supply evidence. Neither movement nor a nearby kill does.
public class Learn {
    private static final Pattern HEADER = Pattern.compile("(?i)^(NEW OBJECTIVE|NEW QUEST|QUEST STARTED|(?:OBJECTIVE|QUEST) COMPLETED?)!?(?:\\s*[:»➜-]\\s*|\\s+|$)(.*)$");
    private static final Pattern TALK = Pattern.compile("^\\[NPC] (.+?):");
    private static final String PAGE = "\\s*[\\[(]\\d+\\s*/\\s*\\d+[\\])]\\s*";
    private static final Pattern LOG_TITLE = Pattern.compile("(?i)(?:" + PAGE + ")?(?:Quest Log\\s*[»➜:→-]\\s*)?(Quest Log|Quests & Chapters|Quests and Chapters|Completed Quests|Active Quests)(?:" + PAGE + ")?");
    private static final Pattern DONE = Pattern.compile("(?i)(?:Status:\\s*)?(?:[✔✓☑]\\s*)?(?:Quest )?Completed?!?(?:\\s*[✔✓☑])?");
    private static final Pattern ACTIVE = Pattern.compile("(?i)(?:Status:\\s*)?(?:Quest )?(?:In progress|Active)!?");
    private static final Pattern CHECK = Pattern.compile("^[✔✓☑]\\s*|\\s*[✔✓☑]$");
    private static final Pattern STEP = Pattern.compile("(?i)^(?:[➜➤►→▶◆▸]|(?:Current )?Objective:)\\s*(.+)");
    private static String pending = "";
    private static Objectives.Match candidate;
    private static int remaining;

    static void reset() {
        pending = "";
        candidate = null;
        remaining = 0;
    }

    public static void chat(String message) {
        for (String line : message.split("\\R")) read(line);
    }

    private static void read(String line) {
        String text = line.strip().replace('’', '\'');
        String event = pending;
        Objectives.Match previous = candidate;
        reset();
        if (previous != null && (text.isEmpty() || text.startsWith("+") || text.startsWith("REWARD") ||
            HEADER.matcher(text).matches() || previous.quest().rewards().stream().anyMatch(reward -> reward.text().equalsIgnoreCase(line.strip())))) {
            anonymous(previous, event);
            event = "";
        }
        Matcher talk = TALK.matcher(text);
        if (talk.find()) {
            Progress progress = Progress.now();
            String name = talk.group(1).trim();
            if (progress.talked.add(name)) progress.touch();
            if (Current.located() != null && Current.located().name().equalsIgnoreCase(name)) Current.locate(null);
            contact(progress, name);
            String dialogue = text.substring(talk.end()).strip();
            if (name.equals("Shaggy") && dialogue.startsWith("Wow, you actually challenged"))
                progress.finish("shaggys_quest");
            if (name.equals("Lone Adventurer") && dialogue.startsWith("Alright, not bad, not bad"))
                objective("Return to the Lone Adventurer");
            if (name.equals("Lazy Miner")) {
                if (dialogue.startsWith("Gotten your hands on any ") && dialogue.endsWith("Mining Fortune yet?")
                    || dialogue.startsWith("I wonder what happens past 100 ") && dialogue.endsWith("Mining Fortune?"))
                    progress.finish("cobblestone_quota");
                else if (dialogue.startsWith("Thanks for the Cobblestone!")) objective("Return to the Lazy Miner");
                else if (dialogue.contains("x16 Cobblestone")) objective("Mine 16 Cobblestone");
            }
            return;
        }
        Matcher header = HEADER.matcher(text);
        if (header.matches()) {
            event = header.group(1).toUpperCase(java.util.Locale.ROOT);
            text = header.group(2).trim();
            if (text.isEmpty()) {
                //Bind a bare completion to the live server objective before the bars can change.
                pending = event;
                if (event.contains("COMPLETE")) candidate = liveStep();
                remaining = 20;
                return;
            }
        } else {
            if (event.isEmpty() || text.isEmpty()) return;
            if ((text.contains(":") || !line.startsWith("  ")) && Objectives.match(text) == null && byName(text) == null) return;
        }

        Progress progress = Progress.now();
        if (event.equals("NEW OBJECTIVE")) {
            Current.announce(text);
        } else if (event.startsWith("OBJECTIVE")) {
            Objectives.Match match = Objectives.current(text);
            if (match != null) confirm(match);
        } else {
            Quest quest = byName(text);
            if (quest == null) return;
            if (event.contains("COMPLETE")) progress.finish(quest.id());
            else {
                progress.start(quest.id(), false);
                progress.suggest(quest);
            }
        }
    }

    //Only unambiguous introductions. A shared NPC, a trade or a repeated conversation isn't proof.
    static void contact(Progress progress, String npc) {
        String id = switch (npc) {
            case "Auction Master" -> "auctioneer";
            case "Banker" -> "saving_up";
            case "Master Librarian", "Librarian" -> "library_card";
            case "Smelter Sienna" -> "smelter_sienna";
            case "Farmer Rigby" -> "first_harvest";
            case "Lumber Jack" -> "foraging_tutorial";
            case "Farmhand" -> "back_at_barnyard";
            case "Shaggy" -> "shaggys_quest";
            case "Spider Tamer" -> "arachnes_web";
            case "Lone Adventurer" -> "lone_adventurer";
            case "Marco" -> "marco_artist";
            case "Carpenter" -> "carpentry";
            case "Lapis Miner" -> "helpful_miner";
            case "Guildford" -> "dungeon_hub_racing";
            case "Guber" -> "the_end_race";
            default -> "";
        };
        Quest quest = Catalog.quest(id);
        if (quest != null && progress.status(id) == Progress.Status.UNKNOWN) progress.complete(quest, 0);
        else if (quest != null && !progress.state(id).manual && progress.next(quest) == 0) progress.complete(quest, 0);
    }

    private static Objectives.Match liveStep() {
        if (Current.seen().size() != 1) return null;
        Objectives.Match match = Objectives.current(Current.seen().getFirst().text());
        if (match == null || Progress.now().done(match.quest(), match.step())) return null;
        //An unrelated completion can arrive while an old counter is still displayed.
        String count = Progress.now().state(match.quest().id()).lastCount;
        if (!count.isEmpty()) {
            int slash = count.indexOf('/');
            if (Integer.parseInt(count.substring(0, slash)) + 1 < Integer.parseInt(count.substring(slash + 1))) return null;
        }
        return match;
    }

    private static void anonymous(Objectives.Match match, String event) {
        //Never assign an unnamed quest reward to a pin or an unrelated, unfinished chain.
        if (event.startsWith("QUEST")) {
            if (match.step() + 1 == match.quest().steps().size()) Progress.now().finish(match.quest().id());
        } else confirm(match);
    }

    private static void confirm(Objectives.Match match) {
        Progress progress = Progress.now();
        if (match.quest().ordered()) progress.observe(match.quest(), match.step(), match.count());
        progress.complete(match.quest(), match.step());
    }

    public static Quest byName(String name) {
        String key = Objectives.key(name);
        if (key.isEmpty()) return null;
        Quest found = null;
        for (Quest quest : Catalog.quests()) {
            if (!Catalog.key(quest.name()).equals(key)) continue;
            if (found != null) return null;
            found = quest;
        }
        return found;
    }

    public static void objective(String text) {
        Objectives.Match match = Objectives.current(text);
        if (match != null) Progress.now().observe(match.quest(), match.step(), match.count());
    }

    static Progress.Status status(String line) {
        if (DONE.matcher(line.trim()).matches()) return Progress.Status.DONE;
        if (ACTIVE.matcher(line.trim()).matches()) return Progress.Status.ACTIVE;
        return Progress.Status.UNKNOWN;
    }

    public static void tick(Minecraft mc) {
        if (remaining > 0 && --remaining == 0) {
            if (candidate != null) anonymous(candidate, pending);
            reset();
        }
        if (mc.player == null || mc.player.tickCount % 5 != 0 || !Skyblock.on()) return;
        if (!(mc.gui.screen() instanceof AbstractContainerScreen<?> screen)) return;
        String title = Skyblock.plain(screen.getTitle()).strip();
        if (!LOG_TITLE.matcher(title).matches()) return;
        for (Slot slot : screen.getMenu().slots) {
            if (slot.container instanceof Inventory) continue;
            ItemStack stack = slot.getItem();
            if (stack.isEmpty()) continue;
            entry(title, Skyblock.plain(stack.getHoverName()), dylan.islet.SkyItem.lore(stack).stream().map(Skyblock::plain).toList());
        }
    }

    //Hypixel's Completed Quests pages list old completions without a separate status line.
    static void entry(String title, String name, java.util.List<String> lore) {
        Matcher page = LOG_TITLE.matcher(title);
        if (!page.matches()) return;
        Matcher checked = CHECK.matcher(name.strip());
        Quest quest = byName(checked.replaceAll(""));
        if (quest == null) return;
        Progress progress = Progress.now();
        if (page.group(1).equalsIgnoreCase("Completed Quests") || checked.reset().find()) {
            progress.finish(quest.id());
            return;
        }
        if (page.group(1).equalsIgnoreCase("Active Quests")) progress.start(quest.id(), false);
        for (String line : lore) {
            Progress.Status status = status(line);
            if (status == Progress.Status.DONE) {
                progress.finish(quest.id());
                return;
            }
            if (status == Progress.Status.ACTIVE) progress.start(quest.id(), false);
            Matcher step = CHECK.matcher(line.strip());
            Matcher next = STEP.matcher(line.strip());
            if (step.find()) {
                Objectives.Match match = Objectives.match(step.replaceAll(""));
                if (match != null && match.quest() == quest) confirm(match);
            } else if (next.matches()) {
                Objectives.Match match = Objectives.current(next.group(1));
                if (match != null && match.quest() == quest) progress.observe(quest, match.step(), match.count());
            }
        }
    }
}
