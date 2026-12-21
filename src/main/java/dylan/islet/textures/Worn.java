package dylan.islet.textures;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import dylan.islet.Islet;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.rendertype.LayeringTransform;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import org.joml.Quaternionf;
import org.joml.Vector3f;

//crowns, horns, skirts and whatever else doesnt fit in the flat armor pictures. one json per item in parts/
public class Worn {
    private static final FileToIdConverter FILES = FileToIdConverter.json("parts");

    //armor is drawn a bit closer to the camera than the eyes of mobs, without the offset the glow ends up behind it
    private static final Function<Identifier, RenderType> GLOW = Util.memoize(texture -> RenderType.create("islet_glow",
        RenderSetup.builder(RenderPipelines.EYES).setOitPipelines(RenderPipelines.OIT_EYES).withTexture("Sampler0", texture).setLayeringTransform(LayeringTransform.VIEW_OFFSET_Z_LAYERING).sortOnUpload().createRenderSetup()));

    private static Map<String, Worn> all = Map.of();

    private final JsonObject json;
    private final Identifier texture;
    //how many groups of glowing spots take turns, and how dark they get
    private final int glows;
    private final float low;
    private final boolean alone;
    final float tall; //pixels it sticks out over the head
    //every entity renderer has its own armor models
    private final Map<HumanoidModel<?>, WornModel> models = new HashMap<>();

    private Worn(Identifier id, JsonObject json) {
        this.json = json;
        texture = picture(json.get("texture").getAsString());
        glows = json.has("glow") ? json.get("glow").getAsInt() : 0;
        low = json.has("low") ? json.get("low").getAsFloat() : 0;
        alone = json.has("alone");
        tall = tall(json);
    }

    private static float tall(JsonObject json) {
        float top = 0;
        for (JsonElement entry : json.getAsJsonArray("cubes")) {
            JsonObject cube = entry.getAsJsonObject();
            String on = cube.get("on").getAsString();
            if (!on.equals("head") && !on.equals("halo")) continue;
            float[] from = WornModel.floats(cube, "from"), box = WornModel.floats(cube, "box"), turn = WornModel.floats(cube, "turn"), pivot = WornModel.floats(cube, "pivot");
            Quaternionf turned = new Quaternionf().rotationZYX(turn[2] * Mth.DEG_TO_RAD, turn[1] * Mth.DEG_TO_RAD, turn[0] * Mth.DEG_TO_RAD);
            for (int i = 0; i < 8; i++) {
                Vector3f corner = turned.transform(new Vector3f(from[0] + (i & 1) * box[0], from[1] + (i >> 1 & 1) * box[1], from[2] + (i >> 2) * box[2])).add(pivot[0], pivot[1], pivot[2]);
                top = Math.max(top, -8 - Math.min(corner.y, corner.rotateX(-0.35f).y)); //what hangs in front goes up when it looks up
            }
        }
        return top;
    }

    static Worn get(String id) {
        return all.get(id);
    }

    private static Identifier picture(String name) {
        return Islet.id("textures/entity/parts/" + name + ".png");
    }

    //true when the flat armor shouldnt be drawn as well
    boolean submit(HumanoidModel<?> body, HumanoidRenderState state, boolean foil, PoseStack pose, SubmitNodeCollector out, int light) {
        WornModel model = models.computeIfAbsent(body, b -> WornModel.build(json, body));
        model.swing(state);
        out.order(2).submitModel(model, state, pose, foil ? RenderTypes.armorCutoutNoCullGlint(texture) : RenderTypes.armorCutoutNoCull(texture), light, OverlayTexture.NO_OVERLAY, -1, null, state.outlineColor);
        for (int i = 0; i < glows; i++) {
            float shine = Mth.lerp(0.5f + 0.5f * Mth.sin(state.ageInTicks * 0.09f + i * Mth.TWO_PI / glows), low, 1);
            out.order(3 + i).submitModel(model, state, pose, GLOW.apply(picture(json.get("texture").getAsString() + "_glow" + i)), light, OverlayTexture.NO_OVERLAY, ARGB.white(shine), null, 0);
        }
        return alone;
    }

    static void load(ResourceManager manager) {
        Map<String, Worn> found = new HashMap<>();
        FILES.listMatchingResources(manager).forEach((file, resource) -> {
            if (!file.getNamespace().equals("islet")) return;
            Identifier id = FILES.fileToId(file);
            try (var in = new InputStreamReader(resource.open(), StandardCharsets.UTF_8)) {
                found.put(id.getPath().toUpperCase(java.util.Locale.ROOT), new Worn(id, JsonParser.parseReader(in).getAsJsonObject()));
            } catch (IOException | RuntimeException e) {
                Islet.LOG.warn("couldnt read the worn model " + id, e);
            }
        });
        all = found;
    }
}
