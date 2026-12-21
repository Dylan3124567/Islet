package dylan.islet.talk;

import dylan.islet.Skyblock;
import dylan.islet.items.Items;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.ItemStack;
import org.joml.Quaternionf;
import org.joml.Vector3f;

//who is talking: the npc itself when its close, its head from the item repo when its not
public class Portrait {
    private static final double REACH = 20;
    private static String name = "";
    private static LivingEntity entity;
    private static ItemStack head = ItemStack.EMPTY;

    static void clear() {
        entity = null;
        head = ItemStack.EMPTY;
        name = "";
    }

    public static void find(String npc) {
        if (npc.equals(name) && entity != null && !entity.isRemoved() && entity.level() == Minecraft.getInstance().level) return;
        name = npc;
        entity = near(npc);
        ItemStack found = Items.get(npc.toUpperCase(Locale.ROOT).replace("'", "").replace('.', ' ').trim().replaceAll("[^A-Z0-9]+", "_") + "_NPC");
        head = found == null ? ItemStack.EMPTY : found;
    }

    //hypixel names its npcs with an invisible armor stand that floats over them
    private static LivingEntity near(String npc) {
        Minecraft mc = Minecraft.getInstance();
        for (Entity tag : mc.level.entitiesForRendering()) {
            if (tag.getCustomName() == null || tag.distanceTo(mc.player) > REACH) continue;
            if (!Skyblock.plain(tag.getCustomName()).trim().equals(npc)) continue;
            if (tag instanceof LivingEntity living && !(tag instanceof ArmorStand)) return living;
            LivingEntity best = null;
            for (Entity other : mc.level.entitiesForRendering()) {
                if (!(other instanceof LivingEntity living) || other instanceof ArmorStand || other == mc.player) continue;
                double dx = other.getX() - tag.getX();
                double dz = other.getZ() - tag.getZ();
                if (dx * dx + dz * dz > 1 || Math.abs(other.getY() - tag.getY()) > 4) continue;
                if (best == null || other.distanceToSqr(tag) < best.distanceToSqr(tag)) best = living;
            }
            if (best != null) return best;
        }
        return null;
    }

    public static void draw(GuiGraphicsExtractor g, int x, int y, int width, int height, float nod) {
        if (entity != null && !entity.isRemoved() && entity.level() == Minecraft.getInstance().level) {
            body(g, entity, x, y, width, height, nod);
            return;
        }
        if (head.isEmpty()) {
            var font = Minecraft.getInstance().font;
            g.pose().pushMatrix();
            g.pose().translate(x + width / 2f, y + height / 2f);
            g.pose().scale(3, 3);
            g.centeredText(font, name.substring(0, name.offsetByCodePoints(0, 1)), 0, -4, 0xFFE8D8B0);
            g.pose().popMatrix();
            return;
        }
        float scale = width / 18f;
        g.pose().pushMatrix();
        g.pose().translate(x + width / 2f, y + height / 2f + nod);
        g.pose().scale(scale, scale);
        g.item(head, -8, -8);
        g.pose().popMatrix();
    }

    //head and shoulders, turned a little towards the text
    private static void body(GuiGraphicsExtractor g, LivingEntity entity, int x, int y, int width, int height, float nod) {
        EntityRenderer<? super LivingEntity, ?> renderer = Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(entity);
        EntityRenderState state = renderer.createRenderState(entity, 1);
        state.shadowPieces.clear();
        state.outlineColor = 0;
        state.nameTag = null;
        if (state instanceof LivingEntityRenderState living) {
            living.bodyRot = 160;
            living.yRot = -12;
            living.xRot = nod * 4;
            living.boundingBoxHeight /= living.scale;
            living.scale = 1;
        }
        float size = width * 0.95f;
        Quaternionf turn = new Quaternionf().rotateZ((float) Math.PI);
        g.entity(state, size, new Vector3f(0, state.boundingBoxHeight - 0.45f, 0), turn, null, x, y, x + width, y + height);
    }
}
