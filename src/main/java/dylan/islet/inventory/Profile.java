package dylan.islet.inventory;

import dylan.islet.Chat;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;

//hypixel prints the profile id in chat every time you join a profile
public class Profile {
    private static final Pattern ID = Pattern.compile("^Profile ID: ([a-f0-9]{32}|[a-f0-9]{8}(?:-[a-f0-9]{4}){3}-[a-f0-9]{12})(?=\\s|$)", Pattern.CASE_INSENSITIVE);
    private static final List<Consumer<String>> LISTENERS = new ArrayList<>();
    private static String id = "";

    public static void setup() {
        Chat.onLine((text, plain) -> read(plain));
        ClientPlayConnectionEvents.DISCONNECT.register((listener, mc) -> set(""));
    }

    //empty until the chat line shows up
    public static String id() {
        return id;
    }

    public static void onChange(Consumer<String> listener) {
        LISTENERS.add(listener);
    }

    static void read(String line) {
        Matcher match = ID.matcher(line.trim());
        if (match.find()) set(match.group(1).toLowerCase(java.util.Locale.ROOT));
    }

    public static void set(String value) {
        if (!value.isEmpty() && value.equals(id)) return; //unidentified sessions also end on disconnect
        id = value;
        for (Consumer<String> listener : LISTENERS) listener.accept(value);
    }
}
