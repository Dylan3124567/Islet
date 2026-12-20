package dylan.islet.guide;

import dylan.islet.SkyItem;
import dylan.islet.words.Words;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;

//the tooltip text of an item, wrapped, on a dark card like the game draws it
public class Lore extends Box {
    private final List<FormattedCharSequence> lines = new ArrayList<>();
    private final int width, color;
    private final StringBuilder plain = new StringBuilder();

    public Lore(Font font, ItemStack stack, int width, int color) {
        this.width = width;
        this.color = color;
        List<Component> lore = Words.lore(SkyItem.lore(stack));
        for (Component line : lore) {
            if (line.getString().isBlank()) lines.add(FormattedCharSequence.EMPTY);
            else lines.addAll(font.split(line, width - 12));
            plain.append(line.getString()).append(' ');
        }
        height = lines.size() * 10 + 12;
    }

    @Override
    public String plain() {
        return plain.toString();
    }

    @Override
    public void draw(Paint p, int x, int y) {
        p.g.fill(x, y, x + width, y + height, 0xFF100010);
        p.g.outline(x, y, width, height, color & 0x00FFFFFF | 0xCC000000);
        for (int i = 0; i < lines.size(); i++) {
            int ly = y + 6 + i * 10;
            if (ly + 10 < p.top || ly > p.bottom) continue;
            p.g.text(p.font, lines.get(i), x + 6, ly, 0xFFFFFFFF, true);
        }
    }
}
