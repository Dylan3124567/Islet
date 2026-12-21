package dylan.islet.talk;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.Test;

class LineTest {
    @Test
    void readsNameAndPage() {
        Line line = Line.of(Component.literal("§e[NPC] Doorman Dave§f: Come talk to me at the entrance of the Hotel.§7 [§a2/§a2§7]"));
        assertEquals("Doorman Dave", line.name());
        assertEquals("Come talk to me at the entrance of the Hotel.", line.text().getString());
        assertEquals(2, line.page());
        assertEquals(2, line.pages());
        assertEquals("I've seen it all: every island!", Line.of(Component.literal("[NPC] Combat Merchant: §fI've seen it all: every island!")).text().getString());
        assertNull(Line.of(Component.literal("[60] someone: [NPC] Jacob: hi")));
        assertNull(Line.of(Component.literal("[NPC]  : hi")));
        assertNull(Line.of(Component.literal("[NPC] Jacob: [1/2]")));
        assertEquals("hi [1/9999999999999]", Line.of(Component.literal("[NPC] Jacob: hi [1/9999999999999]")).text().getString());
    }

    @Test
    void handlesModernInlineAndSplitRepliesWithoutTakingUnrelatedCommands() {
        var custom = new ClickEvent.Custom(net.minecraft.resources.Identifier.parse("example:reply"), java.util.Optional.empty());
        Component message = Component.literal("[NPC] Robin: Ready?\nSelect an option: ")
            .append(Component.literal("[Sure]").withStyle(s -> s.withClickEvent(custom)))
            .append(option(" [Nah, I'm good] ", "/selectnpcoption robin no"));
        assertEquals("Ready?", Line.of(message).text().getString());
        var answers = Line.choices(message);
        assertEquals(2, answers.size());
        assertEquals(custom, answers.getFirst().click());
        assertEquals("Sure", answers.getFirst().label().getString());
        assertEquals("Nah, I'm good", answers.getLast().label().getString());
        assertEquals(1, Line.choices(option("  ➜ [Sure]", "/selectnpcoption robin yes")).size());
        assertEquals(0, Line.choices(option("[Sure]", "/party join stranger")).size());
        assertEquals(0, Line.choices(option("[42] Jay: Select an option: [Sure]", "/selectnpcoption robin yes")).size());
    }

    @Test
    void findsTheChoices() {
        Component message = Component.literal("§eSelect an option: \n").append(option("  §a➜ §a[Sure thing, partner!] ", "/selectnpcoption jacob r_1")).append(Component.literal("\n"))
            .append(option("  §a➜ §c[Could ya tell me the rules again?] ", "/selectnpcoption jacob r_2"));
        var choices = Line.choices(message);
        assertEquals(2, choices.size());
        assertEquals("Sure thing, partner!", choices.get(0).label().getString());
        assertEquals("Could ya tell me the rules again?", choices.get(1).label().getString());
        assertEquals(new ClickEvent.RunCommand("/selectnpcoption jacob r_2"), choices.get(1).click());
    }

    private static Component option(String text, String command) {
        return Component.literal(text).withStyle(style -> style.withClickEvent(new ClickEvent.RunCommand(command)));
    }
}
