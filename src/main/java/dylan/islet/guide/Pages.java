package dylan.islet.guide;

import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.Font;

//makes the boxes of each kind of place
public class Pages {
    public static View of(Font font, Book book, Progress progress, String go, int width) {
        int cut = go.indexOf(':');
        String kind = cut < 0 ? go : go.substring(0, cut);
        String id = cut < 0 ? "" : go.substring(cut + 1);
        List<Box> boxes = switch (kind) {
            case "page" -> page(font, book, id, width);
            case "item" -> ItemPage.build(font, book, id, width);
            case "stage" -> stage(font, book, id, width);
            case "npcs" -> npcs(font, book, width);
            case "journey", "systems", "items" -> index(font, book, progress, kind, width);
            default -> home(font, book, progress, width);
        };
        return new View(boxes);
    }

    private static List<Box> page(Font font, Book book, String id, int width) {
        Doc doc = book.doc();
        Doc.Page page = doc.find(id);
        if (page == null) return List.of(new Flow(font, L.t("page.missing", id), width, Look.WARN));
        Doc.Chapter chapter = doc.chapters.get(page.chapter());
        List<Box> boxes = new ArrayList<>();
        boxes.add(new Flow(font, L.t("trail", L.c(chapter.journey() ? "part.journey" : "part.systems"), "[[#" + chapter.id() + "|" + chapter.title() + "]]"), width, Look.DIM));
        boxes.add(new Heading(font, page.title(), width, true));
        if (!page.summary().isEmpty()) boxes.add(new Flow(font, page.summary(), width, Look.DIM));
        boxes.addAll(Blocks.of(font, book, page, width));
        if (chapter.pages().get(0) == page && chapter.pages().size() > 1) boxes.addAll(contents(font, chapter, width));
        boxes.add(new Pager(font, before(doc, chapter, page), after(doc, chapter, page), width));
        return boxes;
    }

    private static List<Box> contents(Font font, Doc.Chapter chapter, int width) {
        List<Cards.Card> cards = new ArrayList<>();
        for (Doc.Page page : chapter.pages().subList(1, chapter.pages().size())) cards.add(new Cards.Card(chapter.icon(), page.title(), page.summary(), "page:" + page.id(), 0, ""));
        return List.of(new Heading(font, L.p("page.contents"), width, false), new Cards(font, cards, width));
    }

    private static Doc.Page before(Doc doc, Doc.Chapter chapter, Doc.Page page) {
        int at = chapter.pages().indexOf(page);
        if (at > 0) return chapter.pages().get(at - 1);
        List<Doc.Chapter> part = chapter.journey() ? doc.journey : doc.systems;
        int index = part.indexOf(chapter);
        return index > 0 ? part.get(index - 1).pages().get(part.get(index - 1).pages().size() - 1) : null;
    }

    private static Doc.Page after(Doc doc, Doc.Chapter chapter, Doc.Page page) {
        int at = chapter.pages().indexOf(page);
        if (at + 1 < chapter.pages().size()) return chapter.pages().get(at + 1);
        List<Doc.Chapter> part = chapter.journey() ? doc.journey : doc.systems;
        int index = part.indexOf(chapter);
        return index + 1 < part.size() ? part.get(index + 1).pages().get(0) : null;
    }

    private static List<Box> home(Font font, Book book, Progress progress, int width) {
        Doc doc = book.doc();
        List<Box> boxes = new ArrayList<>();
        boxes.add(new Heading(font, L.p("home.title"), width, true));
        int here = progress.here(doc), next = progress.next(doc);
        if (here >= 0) {
            Doc.Chapter chapter = doc.journey.get(here);
            String text = L.t("home.here", progress.level, "[[#" + chapter.id() + "]]");
            if (next >= 0 && next != here) text += " " + L.t("home.next", "[[#" + doc.journey.get(next).id() + "]]");
            boxes.add(new Hint(font, "tip", text, width));
        }
        var journey = chapterCards(doc, doc.journey, progress, here, next);
        var featured = new ArrayList<Cards.Card>();
        if (!journey.isEmpty()) featured.add(journey.get(Math.max(0, here)));
        if (next > here) featured.add(journey.get(next));
        boxes.add(new Cards(font, featured, width));
        boxes.add(new Heading(font, L.p("kind.page"), width, false));
        boxes.add(new Cards(font, List.of(
            new Cards.Card("COMPASS", L.p("part.journey"), L.p("home.count", doc.journey.size()), "journey", 0, ""),
            new Cards.Card("REDSTONE", L.p("part.systems"), L.p("home.count", doc.systems.size()), "systems", 0, ""),
            new Cards.Card("DIAMOND", L.p("home.itemsHead"), L.p("home.count", book.lib().ordered.size()), "items", 0, ""),
            new Cards.Card("AGATHA_NPC", L.p("home.npcs"), L.p("home.count", book.lib().npcs.size()), "npcs", 0, "")), width));
        return boxes;
    }

    private static List<Box> index(Font font, Book book, Progress progress, String kind, int width) {
        Doc doc = book.doc();
        if (!kind.equals("items")) {
            boolean journey = kind.equals("journey");
            return List.of(new Heading(font, L.p("part." + kind), width, true),
                new Cards(font, chapterCards(doc, journey ? doc.journey : doc.systems, progress,
                    journey ? progress.here(doc) : -1, journey ? progress.next(doc) : -1), width));
        }
        List<Box> boxes = new ArrayList<>();
        boxes.add(new Heading(font, L.p("home.itemsHead"), width, true));
        boxes.add(new Flow(font, L.t("home.items", book.lib().ordered.size()), width, Look.TEXT));
        List<Cards.Card> stages = new ArrayList<>();
        int[] counts = new int[doc.journey.size()];
        for (Info info : book.lib().ordered) counts[Math.min(info.stage, counts.length - 1)]++;
        for (int i = 0; i < doc.journey.size(); i++) {
            Doc.Chapter chapter = doc.journey.get(i);
            stages.add(new Cards.Card(chapter.icon(), L.t("stage.items", chapter.title()), L.p("home.count", counts[i]), "stage:" + chapter.id(), 0, ""));
        }
        stages.add(new Cards.Card(book.lib().npcs.isEmpty() ? "" : book.lib().npcs.get(0).id, L.p("home.npcs"), L.p("home.count", book.lib().npcs.size()), "npcs", 0, ""));
        boxes.add(new Cards(font, stages, width));
        return boxes;
    }

    private static List<Cards.Card> chapterCards(Doc doc, List<Doc.Chapter> chapters, Progress progress, int here, int next) {
        List<Cards.Card> cards = new ArrayList<>();
        for (int i = 0; i < chapters.size(); i++) {
            Doc.Chapter chapter = chapters.get(i);
            String mark = i == here ? L.p("mark.here") : i == next && next != here ? L.p("mark.next") : "";
            String text = chapter.journey() ? L.p("home.level", chapter.from(), chapter.to()) + " " + chapter.summary() : chapter.summary();
            cards.add(new Cards.Card(chapter.icon(), chapter.title(), text, "page:" + chapter.id(), progress.ratio(chapter), mark));
        }
        return cards;
    }

    private static List<Box> stage(Font font, Book book, String id, int width) {
        Doc doc = book.doc();
        Doc.Chapter chapter = doc.chapters.get(id);
        if (chapter == null) return List.of(new Flow(font, L.t("page.missing", id), width, Look.WARN));
        int stage = doc.order().indexOf(id);
        Map<String, List<String>> kinds = new LinkedHashMap<>();
        int total = 0;
        for (Info info : book.lib().ordered) {
            if (info.stage != stage) continue;
            kinds.computeIfAbsent(info.kind.isEmpty() ? L.p("kind.other") : Gen.pretty(info.kind), k -> new ArrayList<>()).add(info.id);
            total++;
        }
        List<Box> boxes = new ArrayList<>();
        boxes.add(new Flow(font, L.t("trail", "[[#" + id + "|" + chapter.title() + "]]", L.c("home.itemsHead")), width, Look.DIM));
        boxes.add(new Heading(font, L.t("stage.items", chapter.title()), width, true));
        boxes.add(new Flow(font, L.t("stage.about", total, "[[#" + id + "]]"), width, Look.TEXT));
        List<BigGrid.Group> groups = new ArrayList<>();
        kinds.forEach((kind, ids) -> groups.add(new BigGrid.Group(kind, ids)));
        boxes.add(new BigGrid(book.lib(), groups, width));
        return boxes;
    }

    private static List<Box> npcs(Font font, Book book, int width) {
        Library lib = book.lib();
        List<Rows.Row> rows = new ArrayList<>();
        int stage = -1;
        for (Info npc : lib.npcs) {
            if (npc.stage != stage) {
                stage = npc.stage;
                rows.add(new Rows.Row("", book.doc().journey.get(Math.min(stage, book.doc().journey.size() - 1)).title(), "", "", Look.HEAD, true));
            }
            JsonObject mark = book.doc().npcs.get(npc.id);
            String sub = mark == null ? Place.of(lib, npc) : L.t("dash", Place.of(lib, npc), L.c("mark." + mark.get("mark").getAsString()));
            rows.add(new Rows.Row(npc.id, npc.name, sub, "item:" + npc.id, Look.BOLD, false));
        }
        List<Box> boxes = new ArrayList<>();
        boxes.add(new Heading(font, L.p("home.npcs"), width, true));
        boxes.add(new Flow(font, L.t("npc.listAbout", lib.npcs.size()), width, Look.TEXT));
        boxes.add(new Rows(font, rows, width));
        return boxes;
    }
}
