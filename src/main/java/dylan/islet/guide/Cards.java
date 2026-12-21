package dylan.islet.guide;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.Font;

//a grid of big buttons with an icon, a title and a few lines, for the start page
public class Cards extends Box {
    private static final int PAD = 6, GAP = 6, ICON = 22;

    public record Card(String icon, String title, String text, String go, float progress, String mark) {
    }

    private record Made(Card card, Flow title, Flow text, int x, int y, int h) {
    }

    private final List<Made> made = new ArrayList<>();
    private final int cellWidth;

    public Cards(Font font, List<Card> cards, int width) {
        int columns = Math.max(1, Math.min(cards.size(), width / 190));
        cellWidth = (width - (columns - 1) * GAP) / columns;
        int y = 0;
        for (int start = 0; start < cards.size(); start += columns) {
            int rowHeight = 0;
            List<Made> row = new ArrayList<>();
            for (int c = 0; c < columns && start + c < cards.size(); c++) {
                Card card = cards.get(start + c);
                int inner = cellWidth - PAD * 2 - ICON - 6;
                int badge = card.mark.isEmpty() ? 0 : font.width(card.mark) + 12;
                Flow title = new Flow(font, "**" + card.title + "**", inner - badge, Look.BOLD);
                Flow text = new Flow(font, card.text, inner, Look.DIM);
                int h = Math.max(ICON + PAD * 2 + 4, PAD * 2 + title.height + Math.min(text.height, Flow.LINE * 3) + 4);
                row.add(new Made(card, title, text, c * (cellWidth + GAP), y, h));
                rowHeight = Math.max(rowHeight, h);
            }
            for (Made m : row) {
                made.add(new Made(m.card, m.title, m.text, m.x, m.y, rowHeight));
                hots.add(new Hot(m.x, m.y, cellWidth, rowHeight, m.card.go, ""));
            }
            y += rowHeight + GAP;
        }
        height = Math.max(0, y - GAP);
    }

    @Override
    public void draw(Paint p, int x, int y) {
        for (Made m : made) {
            int cx = x + m.x, cy = y + m.y;
            if (cy + m.h < p.top || cy > p.bottom) continue;
            boolean hover = p.over(cx, cy, cellWidth, m.h);
            p.g.fill(cx, cy, cx + cellWidth, cy + m.h, hover ? Look.RAISED_HOVER : Look.RAISED);
            p.g.outline(cx, cy, cellWidth, m.h, hover ? Look.HEAD : Look.LINE);
            p.g.fill(cx + PAD, cy + PAD, cx + PAD + ICON, cy + PAD + ICON, Look.SLOT);
            Icons.draw(p.g, m.card.icon, cx + PAD + 3, cy + PAD + 3, 16);
            m.title.draw(p, cx + PAD * 2 + ICON, cy + PAD);
            clipped(p, m, cx + PAD * 2 + ICON, cy + PAD + m.title.height);
            if (m.card.progress > 0) p.g.fill(cx + 1, cy + m.h - 3, cx + 1 + (int) ((cellWidth - 2) * m.card.progress), cy + m.h - 1, Look.GOOD);
            if (!m.card.mark.isEmpty()) {
                int w = p.font.width(m.card.mark) + 8;
                p.g.fill(cx + cellWidth - w - 4, cy + 4, cx + cellWidth - 4, cy + 16, Look.HEAD);
                p.g.text(p.font, m.card.mark, cx + cellWidth - w, cy + 6, 0xFF1A1200, false);
            }
        }
    }

    //the summary shows three lines at most
    private void clipped(Paint p, Made m, int x, int y) {
        p.g.enableScissor(x, y, x + cellWidth, y + Flow.LINE * 3);
        m.text.draw(p, x, y);
        p.g.disableScissor();
    }
}
