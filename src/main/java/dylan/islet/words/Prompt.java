package dylan.islet.words;

import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;

//the sign you type prices and searches in, the two lines under the ^^^ say whats asked
public class Prompt {
    private static final int WIDTH = 90;

    public static String line(Font font, String[] lines, int row) {
        if (row < 2 || !lines[1].startsWith("^^")) return lines[row];
        String english = (lines[2] + " " + lines[3]).strip();
        String done = Words.text(english);
        if (done.equals(english)) return lines[row];
        int width = WIDTH;
        List<FormattedText> split = font.getSplitter().splitLines(done, width, Style.EMPTY);
        while (split.size() > 2) split = font.getSplitter().splitLines(done, width += 10, Style.EMPTY);
        return row - 2 < split.size() ? split.get(row - 2).getString().strip() : "";
    }
}
