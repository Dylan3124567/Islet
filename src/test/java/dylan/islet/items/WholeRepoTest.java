package dylan.islet.items;

import static org.junit.jupiter.api.Assumptions.assumeTrue;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

//set ISLET_REPO to a zip of the whole repo to run this
public class WholeRepoTest {
    @Test
    void everyItem() throws Exception {
        String path = System.getenv("ISLET_REPO");
        assumeTrue(path != null && Files.exists(Path.of(path)));
        Boot.once();
        long begin = System.currentTimeMillis();
        int odd = 0, same = 0;
        Map<String, String> seen = new HashMap<>();
        try (Repo repo = new Repo(Path.of(path))) {
            Items.load(repo, net.minecraft.data.registries.VanillaRegistries.createWorldLookup());
            for (Entry entry : Items.entries()) {
                String key = Items.key(entry.stack());
                if (!entry.id().equals(key)) odd++;
                String other = seen.put(key, entry.id());
                if (other != null) {
                    same++;
                    System.out.println("same key " + key + ": " + other + " and " + entry.id());
                }
            }
        }
        Items.entries().stream().limit(8).forEach(entry -> System.out.println("first " + entry.id() + " " + entry.category() + " " + entry.rarity()));
        Items.entries().stream().skip(3000).limit(4).forEach(entry -> System.out.println("later " + entry.id() + " " + entry.category() + " " + entry.rarity()));
        var pages = Items.recipes().stream().filter(recipe -> recipe.kind() == Recipe.Kind.OBTAIN)
            .map(recipe -> recipe.out().getFirst()).collect(java.util.stream.Collectors.toSet());
        for (Entry item : Items.entries()) {
            var routes = Items.sources(item.id());
            if (!item.listed()) assertFalse(pages.contains(item.id()), item.id());
            else if (routes.isEmpty() || routes.stream().anyMatch(route -> !route.method().equals("crafting")))
                assertTrue(pages.contains(item.id()), item.id());
        }
        assertTrue(Items.sources("RECOMBOBULATOR_3000").stream().anyMatch(route -> route.method().equals("catacombs") && route.detail().contains("F1")));
        assertTrue(Items.sources("ENCHANTED_DIAMOND").stream().anyMatch(route -> route.method().equals("crafting")));
        assertTrue(Items.sources("ENCHANTED_DIAMOND").stream().anyMatch(route -> route.method().equals("bazaar")));
        System.out.println("JEI source pages: " + pages.size() + ", missing data: " + pages.stream().filter(id -> Items.sources(id).isEmpty()).count());
        System.out.println("whole repo: " + Items.entries().size() + " items, " + Items.recipes().size() + " recipes, " + odd + " keys differ from the name, " + same + " keys shared, " + (System.currentTimeMillis() - begin) + " ms");
    }
}
