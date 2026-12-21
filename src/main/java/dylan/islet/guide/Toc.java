package dylan.islet.guide;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.Font;

//the table of contents on the left: the journey in order with how far you are, the systems, the item lists
public class Toc {
    private static final int ROW = 18;

    private record Row(String title, String go, String icon, int indent, float progress, int pip, boolean header, boolean current) {
    }

    private final List<Row> rows = new ArrayList<>();
    public int scroll;

    public void build(Font font, Book book, Progress progress, String current, int width) {
        rows.clear();
        Doc doc = book.doc();
        Doc.Page page = current.startsWith("page:") ? doc.find(current.substring(5)) : null;
        String here = page != null ? page.chapter() : current.startsWith("stage:") ? current.substring(6) : "";
        if (page != null) current = "page:" + page.id();
        rows.add(new Row(fit(font, L.t("toc.start"), width - 10), "home", "", 0, 0, 0, false, current.equals("home")));
        int hereIndex = progress.here(doc), nextIndex = progress.next(doc);
        boolean journey = current.equals("journey") || page != null && doc.chapters.get(here).journey();
        boolean systems = current.equals("systems") || page != null && !journey;
        boolean items = current.equals("items") || current.startsWith("stage:") || current.startsWith("item:");
        section(font, "part.journey", "journey", journey, width);
        if (journey) chapters(font, doc, doc.journey, progress, here, hereIndex, nextIndex, current, width);
        section(font, "part.systems", "systems", systems, width);
        if (systems) chapters(font, doc, doc.systems, progress, here, -1, -1, current, width);
        section(font, "home.itemsHead", "items", items, width);
        if (items) for (Doc.Chapter chapter : doc.journey) rows.add(new Row(fit(font, L.t("stage.items", chapter.title()), width - 21), "stage:" + chapter.id(), chapter.icon(), 0, 0, 0, false, current.equals("stage:" + chapter.id())));
        rows.add(new Row(L.p("home.npcs"), "npcs", "", 0, 0, 0, false, current.equals("npcs")));
    }

    private void section(Font font, String label, String go, boolean active, int width) {
        rows.add(new Row(fit(font, (active ? "- " : "+ ") + L.p(label), width - 10), go, "", 0, 0, 0, true, false));
    }

    private void chapters(Font font, Doc doc, List<Doc.Chapter> list, Progress progress, String here, int hereIndex, int nextIndex, String current, int width) {
        for (int i = 0; i < list.size(); i++) {
            Doc.Chapter chapter = list.get(i);
            int pip = i == hereIndex ? 1 : i == nextIndex && nextIndex != hereIndex ? 2 : 0;
            boolean open = chapter.id().equals(here);
            rows.add(new Row(fit(font, chapter.title(), width - 30), "page:" + chapter.id(), chapter.icon(), 0, progress.ratio(chapter), pip, false, open && current.startsWith("page:") && doc.find(chapter.id()).id().equals(current.substring(5))));
            if (!open) continue;
            for (Doc.Page page : chapter.pages().subList(1, chapter.pages().size())) {
                rows.add(new Row(fit(font, page.title(), width - 26), "page:" + page.id(), "", 1, progress.visited.contains(page.id()) ? 1 : 0, 0, false, current.equals("page:" + page.id())));
            }
        }
    }

    private static String fit(Font font, String text, int room) {
        String done = Markup.plain(text);
        return font.width(done) <= room ? done : font.plainSubstrByWidth(done, room - font.width("...")) + "...";
    }

    public int height() {
        return rows.size() * ROW;
    }

    //the row you can see for the place you are at, so the list can scroll to it
    public int where(String go) {
        for (int i = 0; i < rows.size(); i++) if (rows.get(i).current || !go.isEmpty() && rows.get(i).go.equals(go)) return i * ROW;
        return -1;
    }

    public String at(int ly) {
        int i = (ly + scroll) / ROW;
        if (ly + scroll < 0 || i >= rows.size()) return null;
        return rows.get(i).go;
    }

    public void draw(Paint p, int x, int y, int w, int h) {
        p.g.enableScissor(x, y, x + w, y + h);
        int first = Math.max(0, scroll / ROW);
        for (int i = first; i < rows.size(); i++) {
            Row row = rows.get(i);
            int ry = y + i * ROW - scroll;
            if (ry > y + h) break;
            if (row.header) {
                if (p.over(x, ry, w, ROW)) p.g.fill(x, ry, x + w, ry + ROW - 1, Look.RAISED_HOVER);
                p.g.text(p.font, row.title, x + 4, ry + 5, Look.HEAD, false);
                p.g.fill(x + 4, ry + ROW - 2, x + w - 4, ry + ROW - 1, Look.LINE);
                continue;
            }
            boolean hover = p.over(x, ry, w, ROW) && p.my >= y && p.my < y + h;
            if (row.current) p.g.fill(x, ry, x + w, ry + ROW - 1, 0xFF2B3550);
            else if (hover) p.g.fill(x, ry, x + w, ry + ROW - 1, Look.RAISED_HOVER);
            int tx = x + 4 + row.indent * 10;
            if (!row.icon.isEmpty()) {
                Icons.draw(p.g, row.icon, tx, ry + 4, 10);
                tx += 13;
            }
            boolean read = row.indent > 0 && row.progress > 0;
            p.g.text(p.font, row.title, tx, ry + 5, row.current ? Look.BOLD : read ? Look.DIM : Look.TEXT, false);
            if (row.indent == 0 && row.progress > 0) p.g.fill(x + 4, ry + ROW - 2, x + 4 + (int) ((w - 8) * row.progress), ry + ROW - 1, Look.GOOD);
            if (row.pip > 0) p.g.fill(x + w - 8, ry + 4, x + w - 3, ry + 9, row.pip == 1 ? Look.HEAD : Look.GOOD);
        }
        p.g.disableScissor();
    }
}
