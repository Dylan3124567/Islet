package dylan.islet.menus;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dylan.islet.Islet;
import dylan.islet.ui.Ui;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

//slots at exact spots, for menus that copy a vanilla screen like the crafting table
public class Fixed implements Block {
    private static final Identifier ARROW = Islet.id("arrow");

    private final JsonObject spec;
    private final Builder builder;
    private boolean compact;

    //it takes its slots right away so nothing else grabs them
    public Fixed(Builder builder, JsonObject spec) {
        this.builder = builder;
        this.spec = spec;
        for (JsonElement element : spec.getAsJsonArray("parts")) {
            JsonObject part = element.getAsJsonObject();
            if (part.has("slot")) builder.claim(part.get("slot").getAsInt());
        }
    }

    @Override
    public int width() {
        return spec.get("width").getAsInt();
    }

    @Override
    public int height() {
        return spec.get(compact && spec.has("compactHeight") ? "compactHeight" : "height").getAsInt();
    }

    @Override
    public void compact() {
        compact = true;
    }

    @Override
    public void place(Builder ignored, int x, int y) {
        for (JsonElement element : spec.getAsJsonArray("parts")) {
            JsonObject part = element.getAsJsonObject();
            int px = x + part.get("x").getAsInt();
            int py = y + part.get("y").getAsInt();
            if (part.has("arrow")) arrow(builder, part, px, py);
            else if (part.has("text")) {
                if (py < y + height()) builder.out.under.add(label(part, px, py, x + width() - px, y + height() - py));
            } else slot(builder, part, px, py);
        }
    }

    //a caption. with a width it wraps and sits in the middle of it
    private static Piece label(JsonObject spec, int x, int y, int available, int height) {
        String text = Look.tr(spec.get("text").getAsString());
        int width = spec.has("w") ? spec.get("w").getAsInt() : 0;
        return (g, font, mx, my) -> {
            if (width == 0) {
                g.text(font, Look.fit(font, text, Math.min(spec.has("max") ? spec.get("max").getAsInt() : available, available)), x, y, Look.SECONDARY, false);
                return;
            }
            if (height < 17) {
                String shown = Look.fit(font, text, width);
                g.text(font, shown, x + (width - font.width(shown)) / 2, y, Look.SECONDARY, false);
                return;
            }
            int line = y;
            for (var part : font.split(Component.literal(text), width)) {
                if (line + 8 > y + height) break;
                g.text(font, part, x + (width - font.width(part)) / 2, line, Look.SECONDARY, false);
                line += 9;
            }
        };
    }

    private void slot(Builder builder, JsonObject part, int x, int y) {
        int slot = part.get("slot").getAsInt();
        Cell cell = builder.cell(slot);
        if (cell == null) return;
        if (cell.pane() && cell.blank()) {
            builder.out.under.add((g, font, mx, my) -> Ui.slot(g, x + 1, y + 1));
            return;
        }
        boolean big = part.has("big");
        Place place = big ? new Place(x + 5, y + 5).frame(Place.Frame.BIG).hit(new Rect(x, y, 26, 26)) : new Place(x + 1, y + 1);
        Rule.apply(Rule.read(part), cell, place);
        place.real = part.has("real");
        builder.out.places.put(slot, place);
    }

    //the arrow is red or green like the pane row the server sends under the grid
    private void arrow(Builder builder, JsonObject part, int x, int y) {
        Cell state = part.has("state") ? builder.cell(part.get("state").getAsInt()) : null;
        builder.stateUsed = part.has("state");
        int color = state == null ? 0xFF8B8B8B : state.item().contains("red") ? 0xFFC04040 : state.item().contains("lime") || state.item().contains("green") ? 0xFF40B040 : 0xFF8B8B8B;
        builder.out.under.add((g, font, mx, my) -> g.blitSprite(RenderPipelines.GUI_TEXTURED, ARROW, x, y, 24, 16, color));
    }
}
