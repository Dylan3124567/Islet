package dylan.islet.textures;

import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import org.joml.Quaternionf;
import org.joml.Vector3f;

//a weight that dangles from a springy stalk. the springs live in the world, so turning, running and jumping all shake it
public class Swing {
    public static final RenderStateDataKey<Swing> KEY = RenderStateDataKey.create(() -> "islet swing");
    private static final float STEP = 0.005f; //seconds
    private static final float PIXEL = 1 / 16f;
    private static final float SAG = 22; //blocks per second squared, when the head tips over
    private static final float LONG = 2 * PIXEL; //from the tip to the middle of the weight
    private static final Map<LivingEntity, Swing[]> ALL = new WeakHashMap<>();

    private final Spring tip = new Spring(190, 3, 2.5f, 3.5f * PIXEL);
    private final Spring weight = new Spring(110, 1.2f, 1.2f, 1.7f * PIXEL);
    private final Quaternionf head = new Quaternionf(); //from the head to the world
    private double x, y, z;
    private long last;

    private static class Spring {
        final Vector3f off = new Vector3f(); //from where it wants to be
        final Vector3f speed = new Vector3f();
        final float pull, calm, drag, far;

        Spring(float pull, float calm, float drag, float far) {
            this.pull = pull;
            this.calm = calm;
            this.drag = drag;
            this.far = far;
        }

        //moved is how far the place it wants to be went
        void step(Vector3f moved, Vector3f push, float time) {
            off.sub(moved);
            speed.mul(1 - (calm + drag) * time).fma(-pull * time, off).fma(calm, moved).fma(time, push);
            off.fma(time, speed);
            if (off.length() > far) off.normalize(far);
        }

        void stop() {
            off.zero();
            speed.zero();
        }
    }

    //the inventory has its own, the player looks somewhere else in there
    public static Swing of(LivingEntity entity, boolean inventory) {
        return ALL.computeIfAbsent(entity, e -> new Swing[] {new Swing(), new Swing()})[inventory ? 1 : 0];
    }

    void move(HumanoidRenderState state, PartPose rest) {
        long now = System.nanoTime();
        float time = (now - last) / 1e9f;
        if (time < STEP / 10) return; //shaders draw everybody twice
        last = now;

        Vector3f moved = at(rest).negate();
        head.rotationY((180 - state.bodyRot) * Mth.DEG_TO_RAD).rotateZ(Mth.PI).rotateY(state.yRot * Mth.DEG_TO_RAD).rotateX(state.xRot * Mth.DEG_TO_RAD);
        double eyes = state.y + state.eyeHeight;
        moved.add(at(rest)).add((float) (state.x - x), (float) (eyes - y), (float) (state.z - z));
        x = state.x;
        y = eyes;
        z = state.z;
        if (time > 0.5f || moved.length() > 3) { //just came into view or got teleported
            tip.stop();
            weight.stop();
            return;
        }

        int steps = Mth.ceil(time / STEP);
        moved.div(steps);
        Vector3f down = head.transform(new Vector3f(0, -SAG, 0)).sub(0, SAG, 0), none = new Vector3f();
        for (int i = 0; i < steps; i++) {
            Vector3f before = new Vector3f(tip.off);
            tip.step(moved, down, time / steps);
            weight.step(before.negate().add(tip.off).add(moved), none, time / steps);
        }
    }

    private Vector3f at(PartPose rest) {
        return head.transform(new Vector3f(rest.x(), rest.y(), rest.z()).mul(PIXEL));
    }

    //every piece of the stalk turns a bit more than the one before, so the tip ends up where the spring is
    void bend(List<ModelPart> chain) {
        int count = chain.size() - 1;
        Vector3f end = place(chain.get(count)), arm = new Vector3f();
        for (int i = 0; i < count; i++) arm.add(end).sub(place(chain.get(i)));
        arm.div(Math.max(1, count));
        Vector3f off = head.transformInverse(new Vector3f(tip.off)).div(PIXEL);
        Vector3f turn = new Vector3f(arm).cross(off).div(Math.max(1, arm.lengthSquared()));
        float angle = turn.length();
        if (angle < 1e-5f) turn.set(1, 0, 0); //hangs still, there is no axis then
        else turn.div(angle);

        Vector3f at = place(chain.getFirst());
        for (int i = 0; i < count; i++) {
            Quaternionf by = new Quaternionf().rotationAxis(angle * (i + 1) / count, turn);
            pose(chain.get(i), at, by);
            at.add(by.transform(place(chain.get(i + 1)).sub(place(chain.get(i)))));
        }
        Vector3f hang = head.transformInverse(new Vector3f(0, -LONG, 0).add(weight.off));
        pose(chain.get(count), at, new Quaternionf().rotationTo(new Vector3f(0, 1, 0), hang));
    }

    private static Vector3f place(ModelPart part) {
        PartPose rest = part.getInitialPose();
        return new Vector3f(rest.x(), rest.y(), rest.z());
    }

    private static void pose(ModelPart part, Vector3f at, Quaternionf by) {
        PartPose rest = part.getInitialPose();
        Vector3f turned = new Quaternionf(by).mul(new Quaternionf().rotationZYX(rest.zRot(), rest.yRot(), rest.xRot())).getEulerAnglesZYX(new Vector3f());
        part.setPos(at.x, at.y, at.z);
        part.setRotation(turned.x, turned.y, turned.z);
    }
}
