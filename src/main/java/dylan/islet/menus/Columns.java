package dylan.islet.menus;

import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;

//blocks side by side, each as wide as the others. they line up on the top
public class Columns implements Block {
    private static final int GAP = 6;

    private final List<Block> parts;
    private final List<Integer> weights = new ArrayList<>();
    private int[] widths;
    private int width;

    //weights say how the free width is shared, blocks that cant stretch keep their own
    public Columns(JsonObject spec, List<Block> parts) {
        this.parts = parts;
        for (int i = 0; i < parts.size(); i++) weights.add(spec.has("weights") && i < spec.getAsJsonArray("weights").size() ? spec.getAsJsonArray("weights").get(i).getAsInt() : 1);
        widths = new int[parts.size()];
        for (int i = 0; i < parts.size(); i++) width += (widths[i] = parts.get(i).width()) + GAP;
        width -= GAP;
    }

    @Override
    public boolean flexible() {
        return parts.stream().anyMatch(Block::flexible);
    }

    @Override
    public int width() {
        return width;
    }

    @Override
    public int height() {
        int tallest = 0;
        for (Block part : parts) tallest = Math.max(tallest, part.height());
        return tallest;
    }

    @Override
    public void stretch(int total) {
        width = total;
        int free = total - GAP * (parts.size() - 1);
        int share = 0;
        for (int i = 0; i < parts.size(); i++) {
            if (parts.get(i).flexible()) share += weights.get(i);
            else free -= parts.get(i).width();
        }
        for (int i = 0; i < parts.size(); i++) {
            if (!parts.get(i).flexible()) continue;
            widths[i] = free * weights.get(i) / Math.max(1, share);
            parts.get(i).stretch(widths[i]);
        }
    }

    @Override
    public int shrink(int excess) {
        int before = height();
        int target = before - excess;
        for (Block part : parts) {
            if (!part.flexible() || part instanceof Cards cards && !cards.canShrink()) target = Math.max(target, part.height());
        }
        for (Block part : parts) {
            int remove = part.height() - target;
            if (remove > 0) part.shrink(remove);
        }
        return before - height();
    }

    @Override
    public void compact() {
        parts.forEach(Block::compact);
    }

    @Override
    public void place(Builder builder, int x, int y) {
        int at = x;
        for (int i = 0; i < parts.size(); i++) {
            parts.get(i).place(builder, at, y);
            at += widths[i] + GAP;
        }
    }
}
