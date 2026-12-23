package dylan.islet.quests;

import dylan.islet.guide.Book;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

class NpcSearch {
    private record Result(Npc npc, int rank) {}

    static List<Npc> find(String query, String here, Book book) {
        List<Result> matches = new ArrayList<>();
        String[] words = Catalog.key(query).split("\\s+");
        for (var group : Catalog.npcs().entrySet()) for (Npc npc : group.getValue()) {
            String name = group.getKey();
            String terms = name + " " + Catalog.key(Catalog.islandName(npc.island()));
            if (book != null) terms += " " + book.search().npcTerms(npc.name(), npc.island());
            int rank = npc.equals(Current.located()) ? -1 : 0;
            for (String word : words) {
                if (name.startsWith(word)) continue;
                if (name.equals("jax") && " archer archery arqueiro arquero стрелец лучник".contains(" " + word)) continue;
                if (terms.contains(" " + word)) rank += 1;
                else if (terms.contains(word)) rank += 2;
                else {
                    rank = Integer.MAX_VALUE;
                    break;
                }
            }
            if (rank != Integer.MAX_VALUE) matches.add(new Result(npc, rank));
        }
        if (matches.stream().anyMatch(r -> r.rank == 0)) matches.removeIf(r -> r.rank > 1);
        matches.sort(Comparator.comparingInt(Result::rank)
            .thenComparing(r -> !r.npc.island().equals(here)).thenComparing(r -> r.npc.name()));
        return matches.stream().map(Result::npc).toList();
    }
}
