package dylan.islet;

import dylan.islet.popups.Popups;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.network.chat.Component;

//every chat line the server sends, also the ones a popup keeps out of the chat window. dont listen to fabrics GAME event for those, it never sees them
public class Chat {
    public interface Reader {
        void read(Component text, String plain);
    }

    public interface Taker {
        boolean take(Component text, String plain);
    }

    private static final List<Reader> READERS = new ArrayList<>();
    private static final List<Taker> TAKERS = new ArrayList<>();

    public static void setup() {
        ClientReceiveMessageEvents.ALLOW_GAME.register((text, overlay) -> overlay || !taken(text));
        //Some server dialogue uses profileless chat. Never turn a player's signed text into buttons.
        ClientReceiveMessageEvents.ALLOW_CHAT.register((text, signed, sender, type, time) -> {
            if (signed != null || sender != null || !Skyblock.on()) return true;
            String plain = Skyblock.plain(text).stripLeading();
            return !(plain.startsWith("[NPC] ") || plain.startsWith("Select an option:")) || !taken(text);
        });
    }

    public static void onLine(Reader reader) {
        READERS.add(reader);
    }

    //the first one that returns true keeps the line out of the chat window
    public static void take(Taker taker) {
        TAKERS.add(taker);
    }

    private static boolean taken(Component text) {
        String plain = Skyblock.plain(text);
        for (Reader reader : READERS) reader.read(text, plain);
        if (!Skyblock.on()) return Popups.joining(text, plain);
        for (Taker taker : TAKERS) {
            if (taker.take(text, plain)) return true;
        }
        return false;
    }
}
