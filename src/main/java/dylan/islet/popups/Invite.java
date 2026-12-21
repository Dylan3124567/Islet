package dylan.islet.popups;

import dylan.islet.Runs;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;

//a message about another player, taken apart into who its about, what it says and what you can press
public record Invite(String who, List<Component> text, List<Choice> choices, int seconds) {
    //name is the end of a translation key. without a command it only closes the popup
    public record Choice(String name, String command) {
        public boolean no() {
            return name.equals("deny") || name.equals("later");
        }
    }

    //a message from the co-op chat, those are in the players own words
    public boolean chat() {
        return !choices.isEmpty() && choices.get(0).name().equals("reply");
    }

    private static final int LINES = 5; //longer ones are lists you want to read
    private static final int CHOICES = 3;
    private static final int WAIT = 60; //seconds, when hypixel doesnt say how long you have
    private static final int LONGEST = 300;
    private static final Map<String, String> WORDS = Map.of("accept", "accept", "deny", "deny", "decline", "deny", "ignore", "block", "join", "join", "view", "view", "open", "view", "visit", "visit");
    private static final Pattern CLICK = Pattern.compile("(?i)\\W*\\bclick (?:here |this )?to [^.!]*[.!]?");
    private static final Pattern BUTTON = Pattern.compile("\\s*\\[[^]]+]\\s*");
    private static final Pattern TIME = Pattern.compile("\\b(\\d{1,6}) (second|minute)");
    private static final Pattern ACTION = Pattern.compile("(?i)/(?:trade \\w{1,16}|(?:party|p|friend|f|guild|g|coop|duel|trade) (?:accept|deny|decline|join|view|visit)(?: \\w{1,16})?|ignore add \\w{1,16}|visit \\w{1,16})");
    private static final Pattern ARGUMENT = Pattern.compile("^/\\S+(?: \\S+)? (\\w{1,16})$");
    private static final Pattern[] NAMES = {
        Pattern.compile("\\[[A-Z]{2,8}\\+*] (\\w{1,16})"),
        Pattern.compile("^(?:Party Finder > )?(?!(?:You|Your|The|That|This|Party)\\b)(\\w{3,16}) (?:has|joined|left|is|was|invited|accepted|sent)\\b", Pattern.MULTILINE),
        Pattern.compile("\\b(?:from|to|with|by|joined) (?!(?:the|your|join)\\b)(\\w{3,16})(?:'s|[!.]?$| has| expired)", Pattern.MULTILINE)
    };

    //null when its better off in chat, like a list or a link
    public static Invite read(List<Component> lines) {
        List<Component> text = new ArrayList<>();
        Map<String, String> clicks = new LinkedHashMap<>();
        for (Component line : lines) {
            Runs runs = Runs.of(line);
            for (Runs.Run run : runs.runs()) {
                ClickEvent click = run.style().getClickEvent();
                if (click == null) continue;
                if (!(click instanceof ClickEvent.RunCommand command) || !ACTION.matcher(command.command()).matches()) return null;
                clicks.merge(command.command(), run.text(), String::concat);
            }
            Runs rest = says(runs).trim();
            if (rest.plain().codePoints().anyMatch(Character::isLetterOrDigit)) text.add(rest.text());
        }
        if (text.isEmpty() || text.size() > LINES || clicks.size() > CHOICES) return null;

        List<Choice> choices = new ArrayList<>();
        clicks.forEach((command, said) -> choices.add(new Choice(name(command, said), command)));
        if (!choices.isEmpty() && choices.stream().noneMatch(Choice::no)) choices.add(new Choice("later", ""));
        if (choices.size() > CHOICES) return null;
        String plain = String.join("\n", text.stream().map(Component::getString).toList());
        return new Invite(who(plain, clicks.keySet()), text, choices, choices.isEmpty() ? 0 : seconds(plain));
    }

    //the buttons say it already, so Click here to join! and [ACCEPT] go
    private static Runs says(Runs line) {
        Runs rest = new Runs(line.runs().stream().filter(run -> run.style().getClickEvent() == null || !BUTTON.matcher(run.text()).matches()).toList());
        String plain = rest.plain();
        Matcher click = CLICK.matcher(plain);
        if (!click.find()) return rest;
        int from = plain.startsWith(".", click.start()) || plain.startsWith("!", click.start()) ? click.start() + 1 : click.start(); //the sentence before it keeps its full stop
        List<Runs.Run> kept = new ArrayList<>(rest.cut(0, from).runs());
        kept.addAll(rest.cut(click.end(), plain.length()).runs());
        return new Runs(kept);
    }

    //the command knows best, a player can be called Accept
    private static String name(String command, String said) {
        String[] words = command.toLowerCase(Locale.ROOT).split(" ");
        if (words[0].equals("/ignore")) return "block";
        if (words[0].equals("/visit")) return "visit";
        if (words[0].equals("/trade") && words.length == 2) return "accept";
        if (words.length > 1 && WORDS.containsKey(words[1])) return WORDS.get(words[1]);
        for (String word : said.toLowerCase(Locale.ROOT).split("[^a-z]+")) {
            if (WORDS.containsKey(word)) return WORDS.get(word);
        }
        return "view";
    }

    private static String who(String plain, Iterable<String> commands) {
        for (String command : commands) {
            Matcher m = ARGUMENT.matcher(command);
            if (m.find()) return m.group(1);
        }
        for (Pattern name : NAMES) {
            Matcher m = name.matcher(plain);
            if (m.find()) return m.group(1);
        }
        return "";
    }

    private static int seconds(String plain) {
        Matcher m = TIME.matcher(plain);
        if (!m.find()) return WAIT;
        return Math.min(LONGEST, Integer.parseInt(m.group(1)) * (m.group(2).equals("minute") ? 60 : 1));
    }
}
