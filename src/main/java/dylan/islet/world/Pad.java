package dylan.islet.world;

import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

//where a pad is and which way it shoots you. one arrow goes over the whole width
public record Pad(Direction way, int minX, int minZ, int maxX, int maxZ) {
    public static Pad of(Direction way, Set<BlockPos> blocks) {
        int minX = Integer.MAX_VALUE;
        int minZ = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE;
        int maxZ = Integer.MIN_VALUE;
        for (BlockPos pos : blocks) {
            minX = Math.min(minX, pos.getX());
            minZ = Math.min(minZ, pos.getZ());
            maxX = Math.max(maxX, pos.getX() + 1);
            maxZ = Math.max(maxZ, pos.getZ() + 1);
        }
        return new Pad(way, minX, minZ, maxX, maxZ);
    }

    //blocks from the left edge, seen in the direction you fly
    public float across(float x, float z) {
        return switch (way) {
            case EAST -> z - minZ;
            case SOUTH -> maxX - x;
            case WEST -> maxZ - z;
            default -> x - minX;
        };
    }

    //blocks from the edge you fly over
    public float back(float x, float z) {
        return switch (way) {
            case EAST -> maxX - x;
            case SOUTH -> maxZ - z;
            case WEST -> x - minX;
            default -> z - minZ;
        };
    }

    public int width() {
        return way.getAxis() == Direction.Axis.Z ? maxX - minX : maxZ - minZ;
    }

    //how many blocks one arrow is long, whole blocks so it never ends inside of one
    public int arrow() {
        return Math.max(1, Math.round(width() / 2f));
    }
}
