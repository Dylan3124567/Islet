package dylan.islet.textures;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.Set;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

//a sheet of cloth made of rows of points. the points follow the body, so it never cuts through the legs
public class Cloth extends ModelPart.Cube {
    private static final float WAIST = 9.5f;
    private static final int ROWS = 4;
    //around the waist, starting at the back left
    private static final int[][] RING = {{1, 1}, {1, 0}, {1, -1}, {0, -1}, {-1, -1}, {-1, 0}, {-1, 1}, {0, 1}, {1, 1}};
    private static final float[] RING_U = {0, 3, 6, 11, 16, 19, 22, 27, 32};
    //the blanket is open in front: where it hangs on the head, on the shoulders, over the arms and where it ends
    private static final float[][] HEM = {{3.2f, 0.8f, -5.2f}, {5.3f, 0.2f, -4.6f}, {5.4f, 0.2f, 0.4f}, {5.2f, 0.2f, 5.4f}, {0, 0.2f, 5.6f}};
    private static final float[][] SHOULDER = {{2.8f, 1.6f, -3.9f}, {8.4f, -1.5f, -3.4f}, {9.6f, -1.5f, 0}, {8.2f, -1.4f, 3.5f}, {0, -1.5f, 3.8f}};
    private static final float[][] ARM = {{3.4f, 4.4f, -4.2f}, {9.2f, 3.2f, -3.9f}, {10.2f, 3.4f, 0}, {9, 4.4f, 4}, {0, 5, 4.2f}};
    private static final float[][] END = {{5.2f, 8.4f, -4.3f}, {9.6f, 7.4f, -4}, {10.5f, 7.6f, 0.8f}, {8.6f, 13, 4.6f}, {0, 15, 4.8f}};
    private static final float[] BLANKET_U = {0, 6, 10, 14, 22, 30, 34, 38, 44};

    private final boolean skirt;
    private final float length;
    private final float flare;
    private final float width;
    private final float height;
    private final Vector3f[][] points;
    private final float[] down;

    public Cloth(boolean skirt, float length, float flare, int width, int height) {
        super(0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, false, 1, 1, Set.of());
        this.skirt = skirt;
        this.length = length;
        this.flare = flare;
        this.width = width;
        this.height = height;
        points = new Vector3f[ROWS + 1][skirt ? RING.length : BLANKET_U.length];
        for (Vector3f[] row : points) {
            for (int i = 0; i < row.length; i++) row[i] = new Vector3f();
        }
        down = new float[ROWS + 1];
    }

    void follow(HumanoidModel<?> body, HumanoidRenderState state) {
        if (skirt) hangSkirt(body, state.isPassenger);
        else hangBlanket(body, state);
    }

    private void hangSkirt(HumanoidModel<?> body, boolean sitting) {
        Matrix4f waist = pose(body.body);
        for (int i = 0; i < RING.length; i++) {
            int sideX = RING[i][0], sideZ = RING[i][1];
            waist.transformPosition(points[0][i].set(sideX * 4.6f, WAIST, sideZ * 2.6f));
            float turn = turn(body, sideX, sideZ, sitting);
            for (int row = 1; row <= ROWS; row++) {
                float part = row / (float) ROWS;
                float low = part * length;
                //wider on its way down, more so near the top
                float out = flare * Mth.sqrt(part);
                points[row][i].set(sideX * (4.6f + out), low, sideZ * (2.6f + out)).rotateX(turn);
                points[row][i].add((body.leftLeg.x + body.rightLeg.x) / 2, body.leftLeg.y, body.leftLeg.z);
            }
        }
        for (int row = 0; row <= ROWS; row++) down[row] = row * (length + 12 - WAIST) / ROWS;
    }

    //the leg thats pushing takes the cloth along, the other one lets it hang
    private static float turn(HumanoidModel<?> body, int sideX, int sideZ, boolean sitting) {
        float left = body.leftLeg.xRot, right = body.rightLeg.xRot;
        if (sitting) return (left + right) / 2;
        float near = sideX > 0 ? left : right;
        if (sideX == 0) near = sideZ < 0 ? Math.min(left, right) : Math.max(left, right);
        if (sideZ == 0) return near * 0.35f;
        return near * sideZ > 0 ? near : near * 0.15f;
    }

    private void hangBlanket(HumanoidModel<?> body, HumanoidRenderState state) {
        Matrix4f head = pose(body.head), chest = pose(body.body);
        float blow = Math.min(state.walkAnimationSpeed, 1) * 0.55f + Mth.sin(state.ageInTicks * 0.06f) * 0.03f + 0.04f;
        for (int i = 0; i < BLANKET_U.length; i++) {
            int at = i < 5 ? i : 8 - i, side = i < 5 ? -1 : 1;
            put(points[0][i], HEM[at], side, head);
            put(points[1][i], SHOULDER[at], side, chest);
            put(points[2][i], ARM[at], side, chest);
            //only the back of it blows around
            for (int row = 3; row <= ROWS; row++) {
                float part = (row - 2) / 2f;
                float[] from = ARM[at], to = END[at];
                Vector3f point = points[row][i].set(side * Mth.lerp(part, from[0], to[0]), Mth.lerp(part, from[1], to[1]), Mth.lerp(part, from[2], to[2]));
                if (at > 2) point.sub(0, 0, 3).rotateX(blow * part).add(0, 0, 3);
                chest.transformPosition(point);
            }
        }
        for (int row = 0; row <= ROWS; row++) down[row] = row * length / ROWS;
    }

    private static void put(Vector3f point, float[] at, int side, Matrix4f pose) {
        pose.transformPosition(point.set(side * at[0], at[1], at[2]));
    }

    private static Matrix4f pose(ModelPart part) {
        return new Matrix4f().translation(part.x, part.y, part.z).rotate(new Quaternionf().rotationZYX(part.zRot, part.yRot, part.xRot));
    }

    @Override
    public void compile(PoseStack.Pose pose, VertexConsumer out, int light, int overlay, int color) {
        float[] across = skirt ? RING_U : BLANKET_U;
        Vector3f normal = new Vector3f(), edge = new Vector3f();
        for (int row = 0; row < ROWS; row++) {
            for (int i = 0; i + 1 < across.length; i++) {
                Vector3f a = points[row][i], b = points[row][i + 1], c = points[row + 1][i + 1], d = points[row + 1][i];
                c.sub(a, normal).cross(d.sub(b, edge)).normalize();
                pose.transformNormal(normal, normal);
                corner(pose, out, a, across[i], down[row], light, overlay, color, normal);
                corner(pose, out, b, across[i + 1], down[row], light, overlay, color, normal);
                corner(pose, out, c, across[i + 1], down[row + 1], light, overlay, color, normal);
                corner(pose, out, d, across[i], down[row + 1], light, overlay, color, normal);
            }
        }
    }

    private void corner(PoseStack.Pose pose, VertexConsumer out, Vector3f at, float u, float v, int light, int overlay, int color, Vector3f normal) {
        Vector3f spot = pose.pose().transformPosition(at.x / 16, at.y / 16, at.z / 16, new Vector3f());
        out.addVertex(spot.x, spot.y, spot.z, color, u / width, v / height, overlay, light, normal.x, normal.y, normal.z);
    }
}
