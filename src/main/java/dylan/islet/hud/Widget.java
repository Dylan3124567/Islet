package dylan.islet.hud;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

public abstract class Widget {
    public final String id;
    public final Place home;
    public Place place;

    protected Widget(String id, Anchor anchor, int dx, int dy) {
        this.id = id;
        this.home = new Place(anchor, dx, dy);
        this.place = home.copy();
    }

    public Component name() {
        return Component.translatable("islet.hud.widget." + id);
    }

    //extra distance from the top of the screen, for widgets that have to stay clear of other things up there
    public int lift() {
        return 0;
    }

    //false when there is nothing to show right now, the editor shows it anyway
    public abstract boolean shows();

    public abstract int width();

    public abstract int height();

    //draws at 0,0, the layout has already moved and scaled it
    public abstract void draw(GuiGraphicsExtractor g, float tick);
}
