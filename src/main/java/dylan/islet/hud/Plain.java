package dylan.islet.hud;

//the text without color codes, and where each letter was in the coded text
public class Plain {
    public final String text;
    private final int[] from;
    private final String coded;

    public Plain(String coded) {
        this.coded = coded;
        StringBuilder out = new StringBuilder();
        int[] map = new int[coded.length() + 1];
        for (int i = 0; i < coded.length(); i++) {
            if (coded.charAt(i) == '§' && i + 1 < coded.length()) {
                i++;
                continue;
            }
            map[out.length()] = i;
            out.append(coded.charAt(i));
        }
        map[out.length()] = coded.length();
        this.text = out.toString();
        this.from = map;
    }

    //start in the coded text, takes the color codes in front of it along
    public int start(int plainIndex) {
        int i = from[plainIndex];
        while (i >= 2 && coded.charAt(i - 2) == '§') i -= 2;
        return i;
    }

    public int end(int plainEnd) {
        return plainEnd == 0 ? 0 : from[plainEnd - 1] + 1;
    }
}
