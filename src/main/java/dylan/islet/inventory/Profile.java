package dylan.islet.inventory;

import dylan.islet.Chat;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

//hypixel prints the profile id in chat every time you join a profile
public class Profile {
    private static final Pattern ID = Pattern.compile("^Profile ID: ([0-9a-fA-F-]{32,36})");
    private static final List<Consumer<String>> LISTENERS = new ArrayList<>();
    private static String id = "";

    public static void setup() {
        Chat.onLine((text, plain) -> read(plain));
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
        if (match.find()) set(match.group(1).toLowerCase());
    }

    public static void set(String value) {
        if (value.equals(id)) return;
        id = value;
        for (Consumer<String> listener : LISTENERS) listener.accept(value);
    }
}
