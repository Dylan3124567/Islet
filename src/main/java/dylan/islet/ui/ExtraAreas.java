package dylan.islet.ui;

import java.util.List;
import net.minecraft.client.renderer.Rect2i;

//for screens that draw outside their own box, so jei keeps clear of it
public interface ExtraAreas {
    List<Rect2i> extraAreas();
}
