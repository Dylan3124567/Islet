package dylan.islet;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.PlayerScoreEntry;
import net.minecraft.world.scores.Scoreboard;

public class Skyblock {
    private static final String PINS = "\ue067⏣ф"; //the first one is from hypixels resource pack, the last is the rift
    private static final List<Consumer<Boolean>> LISTENERS = new ArrayList<>();
    private static boolean on;
    private static int missing;
    private static String area = "";
    private static List<Component> sidebar = List.of();

    public static void setup() {
        ClientTickEvents.END_CLIENT_TICK.register(Skyblock::tick);
        ClientPlayConnectionEvents.DISCONNECT.register((listener, mc) -> mc.execute(() -> set(false)));
    }

    public static boolean on() {
        return on;
    }

    //what the scoreboard shows next to the pin, like Your Island or Village
    public static String area() {
        return area;
    }

    public static boolean onIsland() {
        return on && area.equals("Your Island");
    }

    //top line first, without the title
    public static List<Component> sidebar() {
        return sidebar;
    }

    public static void onChange(Consumer<Boolean> listener) {
        LISTENERS.add(listener);
    }

    public static void set(boolean value) {
        missing = 0;
        if (on == value) return;
        on = value;
        if (!value) {
            area = "";
            sidebar = List.of();
        }
        for (Consumer<Boolean> listener : LISTENERS) listener.accept(value);
    }

    private static void tick(Minecraft mc) {
        if (mc.level == null || mc.player == null || mc.hasSingleplayerServer()) return;
        if (mc.player.tickCount % 10 != 0) return; //the scoreboard barely changes

        Scoreboard board = mc.level.getScoreboard();
        Objective objective = board.getDisplayObjective(DisplaySlot.SIDEBAR);
        if (objective == null) {
            if (on && ++missing >= 4) set(false); //allow brief gaps during island transfers
            return;
        }

        String brand = mc.player.connection.serverBrand();
        boolean hypixel = brand != null && brand.toLowerCase(java.util.Locale.ROOT).contains("hypixel");
        set(hypixel && plain(objective.getDisplayName()).contains("SKYBLOCK"));
        if (on) readSidebar(board, objective);
    }

    private static void readSidebar(Scoreboard board, Objective objective) {
        List<PlayerScoreEntry> scores = new ArrayList<>(board.listPlayerScores(objective));
        scores.removeIf(PlayerScoreEntry::isHidden);
        scores.sort(Comparator.comparingInt(PlayerScoreEntry::value).reversed());

        List<Component> lines = new ArrayList<>();
        area = "";
        for (PlayerScoreEntry score : scores) {
            var team = board.getPlayersTeam(score.owner());
            Component line = team == null ? score.ownerName() : Component.empty().append(team.getPlayerPrefix()).append(team.getPlayerSuffix());
            lines.add(line);

            String text = plain(line).trim();
            if (!text.isEmpty() && PINS.indexOf(text.charAt(0)) >= 0) area = text.substring(1).trim();
        }
        sidebar = lines;
    }

    public static String plain(Component text) {
        return ChatFormatting.stripFormatting(text.getString());
    }
}
