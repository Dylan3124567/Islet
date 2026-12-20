package dylan.islet.quests;

import dylan.islet.Skyblock;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

//works out quest progress from what the server shows. nothing is marked without a line that says it
public class Learn {
    private static final Pattern STARTED = Pattern.compile("(?i)^\\W*(?:new objective|new quest|quest started)\\W*(.*)$");
    private static final Pattern FINISHED = Pattern.compile("^\\W*(OBJECTIVE COMPLETE|QUEST COMPLETE(?:D)?)\\W*(.*)$");
    private static final Pattern TALK = Pattern.compile("^\\[NPC] (.+?):");
    private static final Pattern LOG_TITLE = Pattern.compile("Quest Log|Quests & Chapters|Quests and Chapters");
    private static final int MENU_EVERY = 20;

    private static String context = ""; //the quest the last objective belonged to

    public static void chat(String line) {
        Progress progress = Progress.now();
        Matcher talk = TALK.matcher(line);
        if (talk.find()) {
            talked(progress, talk.group(1).trim());
            return;
        }
        Matcher done = FINISHED.matcher(line);
        if (done.find()) {
            finished(progress, done.group(1).startsWith("QUEST"), done.group(2));
            return;
        }
        Matcher start = STARTED.matcher(line);
        if (start.find()) {
            Quest quest = byName(start.group(1));
            if (quest != null) {
                progress.start(quest.id(), false);
                context = quest.id();
            }
        }
    }

    private static void talked(Progress progress, String npc) {
        if (progress.talked.add(npc)) progress.touch();
        for (Quest quest : Catalog.quests()) {
            if (progress.status(quest.id()) != Progress.Status.ACTIVE) continue;
            for (int i = 0; i < quest.steps().size(); i++) {
                String step = quest.steps().get(i).text();
                if (step.startsWith("Talk to ") && step.contains(npc) && !progress.done(quest, i)) progress.tick(quest, i);
            }
        }
    }

    private static void finished(Progress progress, boolean wholeQuest, String name) {
        Quest quest = byName(name);
        if (quest == null) quest = Catalog.quest(context);
        if (quest == null) return;
        if (wholeQuest) progress.finish(quest.id());
        else if (quest.steps().size() > 0) {
            int step = Current.nextStep(quest);
            if (step >= 0) progress.tick(quest, step);
        }
    }

    public static Quest byName(String name) {
        String key = Catalog.key(name);
        if (key.isEmpty()) return null;
        for (Quest quest : Catalog.quests()) {
            if (Catalog.key(quest.name()).equals(key)) return quest;
        }
        return null;
    }

    //an objective names an npc, and only one quest has that npc, so that quest is probably the active one
    public static void objective(String text) {
        Quest quest = questFor(text);
        if (quest == null) return;
        context = quest.id();
        Progress.now().start(quest.id(), true);
    }

    public static Quest questFor(String text) {
        Npc npc = Objectives.npcIn(text, Current.island());
        if (npc == null) return null;
        Quest found = null;
        for (Quest quest : Catalog.quests()) {
            if (!quest.npcs().contains(npc.name()) && !quest.npc().equals(npc.name())) continue;
            if (found != null) return null;
            found = quest;
        }
        return found;
    }

    //the quest log menus list quests with their state, read while the player has one open
    public static void tick(Minecraft mc) {
        if (mc.player == null || mc.player.tickCount % MENU_EVERY != 0 || !Skyblock.on()) return;
        if (!(mc.gui.screen() instanceof AbstractContainerScreen<?> screen)) return;
        if (!LOG_TITLE.matcher(Skyblock.plain(screen.getTitle()).trim()).matches()) return;
        Progress progress = Progress.now();
        for (Slot slot : screen.getMenu().slots) {
            ItemStack stack = slot.getItem();
            Quest quest = stack.isEmpty() ? null : byName(Skyblock.plain(stack.getHoverName()));
            if (quest == null) continue;
            String lore = String.join("\n", dylan.islet.SkyItem.lore(stack).stream().map(Skyblock::plain).toList()).toLowerCase();
            if (lore.contains("completed") || lore.contains("✔")) progress.finish(quest.id());
            else if (lore.contains("in progress") || lore.contains("active") || lore.contains("objective")) progress.start(quest.id(), false);
        }
    }
}
