package dylan.islet.textures;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.ArrayList;
import java.util.Map;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;

//cubes and cloth on top of worn armor, they copy the pose of the armor model they belong to
public class WornModel extends Model<HumanoidRenderState> {
    private final HumanoidModel<?> body;
    private final Cloth cloth;
    private final List<ModelPart> chain; //what hangs on a spring, the last one is the weight

    private WornModel(ModelPart root, Cloth cloth, List<ModelPart> chain, HumanoidModel<?> body) {
        super(root, RenderTypes::armorCutoutNoCull);
        this.cloth = cloth;
        this.chain = chain;
        this.body = body;
    }

    static WornModel build(JsonObject json, HumanoidModel<?> body) {
        JsonArray size = json.getAsJsonArray("size");
        int width = size.get(0).getAsInt(), height = size.get(1).getAsInt();
        Map<String, Map<String, ModelPart>> limbs = new HashMap<>();
        List<ModelPart> chain = new ArrayList<>();
        for (JsonElement entry : json.getAsJsonArray("cubes")) {
            JsonObject cube = entry.getAsJsonObject();
            float[] from = floats(cube, "from"), box = floats(cube, "box"), uv = floats(cube, "uv"), grow = floats(cube, "grow"), pivot = floats(cube, "pivot"), turn = floats(cube, "turn");
            ModelPart part = new ModelPart(List.of(new ModelPart.Cube((int) uv[0], (int) uv[1], from[0], from[1], from[2], box[0], box[1], box[2], grow[0], grow[1], grow[2], cube.has("mirror"), width, height, EnumSet.allOf(Direction.class))), Map.of());
            part.setInitialPose(PartPose.offsetAndRotation(pivot[0], pivot[1], pivot[2], turn[0] * Mth.DEG_TO_RAD, turn[1] * Mth.DEG_TO_RAD, turn[2] * Mth.DEG_TO_RAD));
            Map<String, ModelPart> limb = limbs.computeIfAbsent(cube.get("on").getAsString(), k -> new HashMap<>());
            limb.put("" + limb.size(), part);
            if (cube.has("swing")) chain.add(part);
        }
        Map<String, ModelPart> parts = new HashMap<>();
        limbs.forEach((name, cubes) -> parts.put(name, new ModelPart(List.of(), cubes)));
        Cloth cloth = null;
        if (json.has("cloth")) {
            JsonObject c = json.getAsJsonObject("cloth");
            cloth = new Cloth(c.get("kind").getAsString().equals("skirt"), c.get("length").getAsFloat(), c.get("flare").getAsFloat(), width, height);
        }
        List<ModelPart.Cube> loose = new ArrayList<>();
        if (cloth != null) loose.add(cloth);
        return new WornModel(new ModelPart(loose, parts), cloth, chain, body);
    }

    static float[] floats(JsonObject json, String name) {
        float[] out = new float[3];
        if (!json.has(name)) return out;
        JsonArray array = json.getAsJsonArray(name);
        for (int i = 0; i < array.size(); i++) out[i] = array.get(i).getAsFloat();
        return out;
    }

    @Override
    @SuppressWarnings("unchecked")
    public void setupAnim(HumanoidRenderState state) {
        super.setupAnim(state);
        ((HumanoidModel<HumanoidRenderState>) body).setupAnim(state);
        place("head", body.head);
        place("body", body.body);
        place("rightArm", body.rightArm);
        place("leftArm", body.leftArm);
        place("rightLeg", body.rightLeg);
        place("leftLeg", body.leftLeg);
        if (root.hasChild("halo")) {
            //circles over the head and bobs a little
            ModelPart halo = root.getChild("halo");
            halo.setPos(body.head.x, body.head.y + Mth.sin(state.ageInTicks * 0.08f) * 0.6f, body.head.z);
            halo.yRot = state.ageInTicks * 0.04f;
        }
        if (cloth != null) cloth.follow(body, state);
        Swing swing = state.getData(Swing.KEY);
        if (swing != null && !chain.isEmpty()) swing.bend(chain);
    }

    void swing(HumanoidRenderState state) {
        Swing swing = state.getData(Swing.KEY);
        if (swing != null && !chain.isEmpty()) swing.move(state, chain.getLast().getInitialPose());
    }

    private void place(String name, ModelPart from) {
        if (root.hasChild(name)) root.getChild(name).loadPose(from.storePose());
    }
}
