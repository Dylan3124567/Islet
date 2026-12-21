package dylan.islet.popups;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.List;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import org.junit.jupiter.api.Test;

class RulesTest {
    private final Rules rules = new Rules();

    private Popup find(String line) {
        return rules.find(Component.literal(line));
    }

    @Test
    void readsDrops() {
        Popup drop = find("§b§lRARE DROP! §r§7(§r§f§r§7512x §r§f§r§9Revenant Viscera§r§7) §r§b(+203% §r§b✯ Magic Find§r§b)");
        assertEquals("Revenant Viscera", drop.lines().get(0).getString());
        assertEquals(512, drop.count());
        assertEquals("Enchanted Ender Pearl", find("§6§lRARE DROP! §r§aEnchanted Ender Pearl (+20% ✯ Magic Find)").icon());
        assertEquals("VERY RARE DROP!", find("§5§lVERY RARE DROP!  §r§7(§r§f§r§5Revenant Catalyst§r§7) §b(+10 ✯ Magic Find)").title().getString());
        assertEquals("CRAZY RARE DROP!", find("§d§lCRAZY RARE DROP!  §r§7(§r§f§r§fPocket Espresso Machine§r§7) (+1% ✯ Magic Find)").title().getString());
        assertEquals("+5,000 Coins", find("RARE! +5,000 Coins gift with Juniper!").lines().get(0).getString());
        assertEquals(3, find("§d§lPRISTINE! §r§fYou found §r§a☘ Flawed Jade Gemstone §r§8x3§r§f!").count());
    }

    @Test
    void knowsTheGameLines() {
        assertEquals("+173 GEXP + 346 Event EXP", find("You earned 173 GEXP + 346 Event EXP from playing SkyBlock!").lines().getFirst().getString());
        assertEquals("3 leveling rewards", find("You have 3 unclaimed leveling rewards!").lines().getFirst().getString());
        for (String line : new String[] {
            "You earned 173 GEXP + 346 Event EXP from playing SkyBlock!", "You have 1 unclaimed leveling reward!", "Sending to server mini8BP...", "Warping...",
            "§aYou are playing on profile: §eWatermelon§b (Co-op)", "Profile ID: 1b6f8cd9-3a5e-4f6a-9c2d-0a1b2c3d4e5f", "Mushroom Soup Flight expires in 60s",
            "Mushroom Soup Flight has expired!", " ☠ Juniper was killed by Crypt Ghoul.", "You haven't claimed your Holidays Rewards yet!", "Friend > Robin joined.",
            "You do not have the Sack of Sacks unlocked!", "You Supercrafted Enchanted Redstone Dust!", "You are missing some ingredients to execute this Supercraft!", "Your pet is now holding Ore Laser.", "The Redstone Piglins are unhappy with you stealing their ores! Look out!", "The Redstone Piglins have forgiven you for now.", "[Bazaar] Claiming order...", "§6§l+50 Kill Combo", "§cThere are blocks in the way!", "§aMining Speed Boost is now available!",
            "You can disable this in the Settings in your SkyBlock Menu!", "You must double tap the drop button to drop this item!", "Inventory full? Don't forget to check out your Storage inside the SkyBlock Menu!",
            "QUIVER! You have run out of Gold-tipped Arrows!", "You may now Fast Travel to Deep Caverns!", "You enchanted your Golemheart Extractor with Efficiency I!", "You have already found that Fairy Soul!",
            "You picked up all items from your item stash!", "                     You have 1 item stashed away!", "Your Iron Golem leveled up to level 2!", "You are being transferred to the HUB for being AFK!",
            "a>>   Achievement Unlocked: Suited Up   <<a", "You died and lost 127.9 coins!", "You equipped a Speckled Belt!", " ⚑ The Better Together event starts in 20 seconds!\n This is a passive event! It's happening everywhere in the Dwarven Mines!",
            "From stash: Undead Sword", "EXTRA! +5 North Stars", "✦ You earned 32 Mystery Dust!", "Watchdog has banned 1,234 players in the last 7 days."}) {
            assertNotNull(find(line), line);
        }
    }

    @Test
    void knowsBigLines() {
        assertEquals("islet:icon/quests", rules.head("  NEW OBJECTIVE"));
        assertEquals("islet:icon/confirm", rules.head("  OBJECTIVE COMPLETE"));
        assertNotNull(rules.head("  NEW AREA DISCOVERED!"));
        assertNotNull(rules.head("NEW AREA DISCOVERED!"));
        assertEquals("islet:icon/collections", rules.head("  COLLECTION LEVEL UP Bone II➜III"));
        assertEquals("islet:icon/collections", rules.head("COLLECTION UNLOCKED! Raw Porkchop"));
        assertNull(rules.head("[20] Robin: COLLECTION LEVEL UP Bone II➜III"));
        assertNotNull(rules.head("  TASK COMPLETE"));
        assertNotNull(rules.head("  TASKS COMPLETE"));
        assertNull(rules.head("  Kill Zombies"));
        assertNull(rules.head("NEW OBJECTIVE hunters wanted"));
    }

    @Test
    void showsWhatWentIntoTheSacks() {
        Component tooltip = Component.literal("§aAdded items:\n  §a+20 §fCobblestone §8(Mining Sack)\n  §a+1,032 §9Wheat §8(Agronomy Sack)\n\n§7This message can be disabled in the settings.");
        Component line = Component.literal("§6[Sacks] ").append(Component.literal("§a+1,052§e items").withStyle(style -> style.withHoverEvent(new HoverEvent.ShowText(tooltip)))).append("§e.§8 (Last 30s.)");
        assertEquals(List.of("+20 Cobblestone", "+1,032 Wheat"), rules.find(line).lines().stream().map(Component::getString).toList());
        assertEquals("-4 items", find("[Sacks] -4 items. (Last 5s.)").lines().get(0).getString());
    }

    //twenty sales in a row are one popup that counts up
    @Test
    void addsUpSales() {
        Popup first = find("You sold Wheat x64 for 160 Coins!");
        assertEquals("Wheat", first.icon());
        assertEquals(64, first.count());
        assertEquals(first.key(), find("You sold Wheat x2 for 5 Coins!").key());
        assertEquals(1, find("You sold Stick for 0.5 Coins!").count());
        assertNull(find("You received 999999999999999 Wheat."));
    }

    @Test
    void onlyRepresentableInvitesBecomeButtons() {
        Component text = Component.literal("Sunny sent you a trade request. You have 9999999999999 seconds to accept.");
        assertNull(Invite.read(List.of(text.copy().withStyle(s -> s.withClickEvent(new ClickEvent.RunCommand("/something else"))))));
        Invite invite = Invite.read(List.of(text.copy().withStyle(s -> s.withClickEvent(new ClickEvent.RunCommand("/trade Sunny")))));
        assertEquals(60, invite.seconds());
        assertEquals(List.of(new Invite.Choice("accept", "/trade Sunny"), new Invite.Choice("later", "")), invite.choices());
    }

    //these look like game lines but a player typed them
    @Test
    void leavesPlayersAlone() {
        for (String line : new String[] {
            "«2747⚝» [MVP++] MossyOak: RARE DROP! Necron's Handle", "[60] Wren64: is it worth buying a ruby or jasper drill?", "[64] [MVP+] PixelPat: god potion /ah PixelPat",
            "[223] [MVP] CaseyPlays: You can't use divans yet", "Party > [MVP+] Someone: Warping...", "Guild > Someone: You don't have that", "From [VIP] Someone: You received 5 coins.",
            "Someone: RARE DROP! (Warden Heart)", "[MVP+] Juniper slid into the lobby!", "§e[NPC] Doorman Dave§f: You don't have a room"}) {
            assertNull(find(line), line);
        }
    }
}
