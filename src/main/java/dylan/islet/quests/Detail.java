package dylan.islet.quests;

import dylan.islet.words.Words;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;

//the right hand page of the quest log. returns where it ended so the screen can scroll it
class Detail {
    private static final Identifier CHECK = Identifier.fromNamespaceAndPath("islet", "quest/check");
    private static final int LINE = 10;

    static int draw(QuestScreen screen, GuiGraphicsExtractor g, Quest quest, int x, int y, int w, int mx, int my) {
        Font font = screen.font();
        Progress progress = Progress.now();
        Progress.State state = progress.quests.get(quest.id());
        Progress.Status status = progress.status(quest.id());

        g.pose().pushMatrix();
        g.pose().translate(x, y);
        String name = Words.text(quest.name());
        float scale = Math.min(1.25f, (float) w / Math.max(1, font.width(name)));
        g.pose().scale(scale, scale);
        g.text(font, name, 0, 0, Parchment.INK, false);
        g.pose().popMatrix();
        y += 14;
        Component sub = Component.translatable("islet.quests.category." + quest.category());
        if (!quest.island().isEmpty()) sub = Component.translatable("islet.quests.subtitle", Words.line(sub), Words.text(Catalog.islandName(quest.island())));
        g.text(font, font.plainSubstrByWidth(sub.getString(), w), x, y, Parchment.FADED, false);
        y += LINE + 3;

        y = status(screen, g, quest, state, status, x, y, w);
        Parchment.divider(g, x, y, w);
        y += 6;

        int next = progress.next(quest);
        if (next >= 0) {
            Quest.Step stop = quest.steps().get(next);
            String heading = progress.pinned(quest.id()) ? "islet.quests.pinned" : screen.recommended(quest) ? "islet.quests.recommended" : "islet.quests.next";
            y = header(screen, g, heading, x, y, w);
            y = paragraph(screen, g, Words.text(stop.text()), x, y, w, Parchment.INK);
            if (state != null && state.objective == next && !state.lastCount.isEmpty())
                y = paragraph(screen, g, Component.translatable("islet.quests.lastCount", state.lastCount).getString(), x, y, w, Parchment.GREEN);
            Npc target = stop.destination(quest.island());
            if (target != null) {
                String place = Words.text(target.name()) + "  " + target.x() + ", " + target.y() + ", " + target.z();
                y = paragraph(screen, g, place, x, y, w, 0xFF2F6080);
            } else {
                y = paragraph(screen, g, Words.text(quest.location(next)), x, y, w, 0xFF2F6080);
            }
            y += 5;
        }
        y = paragraph(screen, g, Words.text(quest.story()), x, y, w, Parchment.INK) + 4;
        y = starts(screen, g, quest, x, y, w);
        y = steps(screen, g, quest, x, y, w, mx, my);
        y = people(screen, g, quest, x, y, w);
        if (!quest.requires().isEmpty()) {
            y = header(screen, g, "islet.quests.requires", x, y, w);
            for (String need : quest.requires()) y = paragraph(screen, g, "• " + Words.text(need), x, y, w, Parchment.INK);
            y += 4;
        }
        if (!quest.rewards().isEmpty()) y = rewards(screen, g, quest, x, y, w, mx, my);
        return y + 4;
    }

    private static int status(QuestScreen screen, GuiGraphicsExtractor g, Quest quest, Progress.State state, Progress.Status status, int x, int y, int w) {
        Font font = screen.font();
        String key = status == Progress.Status.DONE ? "islet.quests.status.done" : status == Progress.Status.ACTIVE ? (state.inferred ? "islet.quests.status.guess" : "islet.quests.status.active") : "islet.quests.status.unknown";
        int color = status == Progress.Status.DONE ? Parchment.GREEN : status == Progress.Status.ACTIVE ? Parchment.GOLD : Parchment.FADED;
        Component text = Component.translatable(key);
        float fraction = Progress.now().fraction(quest);
        int steps = quest.steps().size();
        int barX = x + font.width(text) + 8, barW = w - font.width(text) - 8;
        Component count = steps == 0 ? null : Component.translatable("islet.quests.stepCount", Progress.now().quests.containsKey(quest.id()) ? (status == Progress.Status.DONE ? steps : state.steps.size()) : 0, steps);
        if (count != null) barW -= font.width(count) + 6;
        g.text(font, font.plainSubstrByWidth(text.getString(), w - (count == null ? 0 : font.width(count) + 4)), x, y, color, false);
        if (barW > 20) Parchment.bar(g, barX, y + 2, barW, 5, fraction, color);
        if (count != null) g.text(font, count, x + w - font.width(count), y, Parchment.INK, false);
        return y + LINE + 3;
    }

    private static int paragraph(QuestScreen screen, GuiGraphicsExtractor g, String text, int x, int y, int w, int color) {
        for (FormattedCharSequence line : screen.wrap(text, w)) {
            g.text(screen.font(), line, x, y, color, false);
            y += LINE;
        }
        return y;
    }

    private static int header(QuestScreen screen, GuiGraphicsExtractor g, String key, int x, int y, int w) {
        g.text(screen.font(), Component.translatable(key), x, y, Parchment.GOLD, false);
        g.fill(x, y + 9, x + w, y + 10, 0x44604020);
        return y + 13;
    }

    private static int starts(QuestScreen screen, GuiGraphicsExtractor g, Quest quest, int x, int y, int w) {
        y = header(screen, g, "islet.quests.starts", x, y, w);
        Npc npc = quest.npc().isEmpty() ? null : quest.person(quest.npc());
        String island = npc == null ? quest.island() : npc.island();
        String where = Words.text(quest.place().isEmpty() ? Catalog.islandName(island) : quest.place());
        if (!quest.npc().isEmpty()) y = paragraph(screen, g, Words.text(quest.npc()) + (npc == null ? "" : "  " + npc.x() + ", " + npc.y() + ", " + npc.z()), x, y, w, Parchment.INK);
        if (!where.isEmpty()) y = paragraph(screen, g, where, x, y, w, Parchment.FADED);
        if (quest.npc().isEmpty() && where.isEmpty()) y = paragraph(screen, g, Component.translatable("islet.quests.nowhere").getString(), x, y, w, Parchment.FADED);
        return y + 4;
    }

    private static int steps(QuestScreen screen, GuiGraphicsExtractor g, Quest quest, int x, int y, int w, int mx, int my) {
        y = header(screen, g, "islet.quests.steps", x, y, w);
        if (quest.steps().isEmpty()) return paragraph(screen, g, Component.translatable("islet.quests.noSteps").getString(), x, y, w, Parchment.FADED) + 4;
        y = paragraph(screen, g, Component.translatable("islet.quests.local").getString(), x, y, w, Parchment.FADED) + 3;
        Progress progress = Progress.now();
        for (int i = 0; i < quest.steps().size(); i++) {
            boolean done = progress.done(quest, i);
            int step = i, boxY = y;
            boolean hover = mx >= x && mx < x + w && my >= y && my < y + LINE + 2;
            Parchment.ring(g, x, boxY, 9, hover ? Parchment.BRIGHT : 0xFF7A6240);
            g.fill(x + 1, boxY + 1, x + 8, boxY + 8, done ? 0x33C9962E : 0x22FFFFFF);
            if (done) g.blitSprite(RenderPipelines.GUI_TEXTURED, CHECK, x, boxY, 9, 9);
            List<FormattedCharSequence> lines = screen.wrap(Words.text(quest.steps().get(i).text()), w - 14);
            int first = y;
            for (FormattedCharSequence line : lines) {
                g.text(screen.font(), line, x + 14, y, done ? Parchment.FADED : Parchment.INK, false);
                y += LINE;
            }
            if (done && !lines.isEmpty()) g.fill(x + 14, first + 4, x + 14 + Math.min(w - 14, screen.font().width(lines.get(0))), first + 5, 0x88604020);
            screen.click(x, first, w, Math.max(LINE, y - first), () -> progress.tick(quest, step));
            y += 3;
        }
        return y + 3;
    }

    private static int people(QuestScreen screen, GuiGraphicsExtractor g, Quest quest, int x, int y, int w) {
        if (quest.npcs().isEmpty()) return y;
        y = header(screen, g, "islet.quests.people", x, y, w);
        Progress progress = Progress.now();
        for (String name : quest.npcs()) {
            Npc npc = quest.person(name);
            String text = Words.text(name) + (npc == null ? "" : "  " + Words.text(Catalog.islandName(npc.island())) + " " + npc.x() + ", " + npc.y() + ", " + npc.z());
            y = paragraph(screen, g, (progress.talked.contains(name) ? "✔ " : "• ") + text, x, y, w, Parchment.INK);
        }
        return y + 4;
    }

    private static int rewards(QuestScreen screen, GuiGraphicsExtractor g, Quest quest, int x, int y, int w, int mx, int my) {
        y = header(screen, g, "islet.quests.rewards", x, y, w);
        for (Quest.Reward reward : quest.rewards()) {
            ItemStack stack = reward.icon() == null || reward.icon().isEmpty() ? ItemStack.EMPTY : screen.icon(reward.icon());
            int rowH = 18;
            g.fill(x, y, x + w, y + rowH - 1, 0x14604020);
            if (!stack.isEmpty()) {
                g.item(stack, x + 1, y);
                if (mx >= x && mx < x + 18 && my >= y && my < y + 16) screen.tipItem(stack, mx, my);
            } else {
                g.text(screen.font(), "✦", x + 5, y + 4, Parchment.GOLD, false);
            }
            String text = Words.text(reward.text());
            List<FormattedCharSequence> lines = screen.wrap(text, w - 24);
            int ty = y + (lines.size() == 1 ? 4 : 1);
            for (FormattedCharSequence line : lines) {
                g.text(screen.font(), line, x + 22, ty, Parchment.INK, false);
                ty += LINE;
            }
            y += Math.max(rowH, ty - y + 1);
        }
        return y;
    }
}
