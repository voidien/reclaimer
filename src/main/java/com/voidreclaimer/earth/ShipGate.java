package com.voidreclaimer.earth;

import com.voidreclaimer.station.StationMath;
import dev.ryanhcode.sable.companion.math.BoundingBox3ic;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaterniond;
import org.joml.Quaterniondc;
import org.joml.Vector3d;

/** Pure maths for a ship at an Atmospheric Portal: does it fit the gate, and how does it turn to come out the far one. */
public final class ShipGate {
    /** A ship may be this much wider or taller than the gate's opening and still pass (blocks are measured whole). */
    static final double SLACK = 0.5;

    private ShipGate() {}

    /** How many quarter turns about Y take south (+Z) to {@code direction}: south 0, east 1, north 2, west 3. */
    public static int quarterTurnsOf(Direction direction) {
        return switch (direction) {
            case EAST -> 1;
            case NORTH -> 2;
            case WEST -> 3;
            default -> 0;
        };
    }

    /** The quarter turns that take the way a ship leaves one portal ({@code from}) to the way it comes out of the other ({@code to}). */
    public static int turnsBetween(Direction from, Direction to) {
        return Math.floorMod(quarterTurnsOf(to) - quarterTurnsOf(from), 4);
    }

    /** A rotation of {@code quarterTurns} about Y, matching {@link StationMath#rotateY}. */
    public static Quaterniond turn(int quarterTurns) {
        return new Quaterniond().rotateY(Math.floorMod(quarterTurns, 4) * (Math.PI / 2.0));
    }

    /**
     * The exact orientation the far side gives a hull built grid-aligned: the old ship's {@code orientation} turned by the {@code gateTurns}
     * between the portals, less the {@code quarterTurns} its blocks were already turned by as they were laid down. A point of the old
     * ship's frame, turned with the blocks and then by this, lies where the old pose turned by the gate puts it.
     */
    public static Quaterniond exact(int gateTurns, Quaterniondc orientation, int quarterTurns) {
        return turn(gateTurns).mul(orientation).mul(turn(-quarterTurns));
    }

    /**
     * The turn in the world that sets a crew member down by the grid-aligned hull as its spot is set down: out of the old ship's frame (its
     * {@code orientation}) and turned with the blocks by {@code quarterTurns}. Its look goes by this (stations PR 3, the owner's answer
     * n1201d-tilted-crew-look), so it looks at the same thing aboard; followed by the hull's turn to its {@link #exact} orientation
     * ({@link #between}), the whole crossing turns the look by the gate's turn alone.
     */
    public static Quaterniond setDown(Quaterniondc orientation, int quarterTurns) {
        return turn(quarterTurns).mul(new Quaterniond(orientation).conjugate());
    }

    /** The turn in the world that takes a hull at orientation {@code from} to {@code to}: what its crew's spots and looks are turned by. */
    public static Quaterniond between(Quaterniondc from, Quaterniondc to) {
        return new Quaterniond(to).mul(new Quaterniond(from).conjugate());
    }

    /** The ship's extent across the gate (along {@code across}) and up, in blocks, from its block bounds turned by its pose. */
    public static Vec3 worldExtents(BoundingBox3ic blocks, Pose3dc pose) {
        AABB box = worldBox(blocks, pose);
        return new Vec3(box.getXsize(), box.getYsize(), box.getZsize());
    }

    /** The box in the world round a ship's block bounds turned by its pose. */
    static AABB worldBox(BoundingBox3ic blocks, Pose3dc pose) {
        double minX = Double.MAX_VALUE, minY = Double.MAX_VALUE, minZ = Double.MAX_VALUE;
        double maxX = -Double.MAX_VALUE, maxY = -Double.MAX_VALUE, maxZ = -Double.MAX_VALUE;
        // Block bounds are inclusive block coordinates: the far faces are one block further.
        double[] xs = {blocks.minX(), blocks.maxX() + 1.0}, ys = {blocks.minY(), blocks.maxY() + 1.0}, zs = {blocks.minZ(), blocks.maxZ() + 1.0};
        for (double x : xs) {
            for (double y : ys) {
                for (double z : zs) {
                    Vector3d corner = pose.transformPosition(new Vector3d(x, y, z));
                    minX = Math.min(minX, corner.x); maxX = Math.max(maxX, corner.x);
                    minY = Math.min(minY, corner.y); maxY = Math.max(maxY, corner.y);
                    minZ = Math.min(minZ, corner.z); maxZ = Math.max(maxZ, corner.z);
                }
            }
        }
        return new AABB(minX, minY, minZ, maxX, maxY, maxZ);
    }

    /**
     * The box in the world a hull swings into once it is given its {@link #exact} way, about its middle, after its blocks were set down as
     * {@code laid} says: {@code blocks} at {@code pose} before it crossed, turned by the gate's {@code turn}.
     */
    static AABB onceTurned(BoundingBox3ic blocks, Pose3dc pose, Quaterniondc turn, Relaid laid) {
        AABB was = worldBox(blocks, pose);
        Vec3 middle = laid.point(new Vec3(pose.rotationPoint().x(), pose.rotationPoint().y(), pose.rotationPoint().z()));
        Vector3d one = turn.transform(new Vector3d(was.minX, was.minY, was.minZ).sub(pose.position())).add(middle.x, middle.y, middle.z);
        Vector3d other = turn.transform(new Vector3d(was.maxX, was.maxY, was.maxZ).sub(pose.position())).add(middle.x, middle.y, middle.z);
        return new AABB(one.x, one.y, one.z, other.x, other.y, other.z);
    }

    /**
     * {@code room} with the box of one of {@code size} who crosses at {@code feet} in the old world: where it is set down with the hull square to
     * the blocks, and where it is swung to with the hull once that is given its {@link #exact} way.
     */
    static AABB withOne(AABB room, net.minecraft.world.entity.EntityDimensions size, Vec3 feet, Pose3dc pose, Quaterniondc turn, Relaid laid) {
        Vec3 middle = laid.point(new Vec3(pose.rotationPoint().x(), pose.rotationPoint().y(), pose.rotationPoint().z()));
        Vector3d swung = turn.transform(new Vector3d(feet.x, feet.y, feet.z).sub(pose.position())).add(middle.x, middle.y, middle.z);
        return room.minmax(size.makeBoundingBox(laid.point(pose.transformPositionInverse(feet)))).minmax(size.makeBoundingBox(swung.x, swung.y, swung.z));
    }

    /**
     * The world's blocks {@code blocks} of a hull reach into once it is given its {@link #exact} way, as {@link #onceTurned} has it: those
     * holding each block's middle and the points near its corners, as the hull lies askew to them.
     */
    static java.util.Set<BlockPos> cellsOnceTurned(java.util.Collection<BlockPos> blocks, Pose3dc pose, Quaterniondc turn, Relaid laid) {
        Vec3 middle = laid.point(new Vec3(pose.rotationPoint().x(), pose.rotationPoint().y(), pose.rotationPoint().z()));
        java.util.Set<BlockPos> cells = new java.util.HashSet<>(blocks.size() * 2);
        Vector3d point = new Vector3d();
        for (BlockPos block : blocks) {
            for (int i = -1; i < 8; i++) {
                point.set(block.getX() + 0.5, block.getY() + 0.5, block.getZ() + 0.5);
                if (i >= 0) {
                    point.add((i & 1) == 0 ? -0.4 : 0.4, (i & 2) == 0 ? -0.4 : 0.4, (i & 4) == 0 ? -0.4 : 0.4);
                }
                turn.transform(pose.transformPosition(point).sub(pose.position())).add(middle.x, middle.y, middle.z);
                cells.add(BlockPos.containing(point.x, point.y, point.z));
            }
        }
        return cells;
    }

    /**
     * Where a crossing hull's centre block is set down, pure: the middle of the hull's own box ({@code minX} to {@code maxZ}, its blocks from
     * the centre block, already turned) goes beyond the gate along {@code arriving} with {@code clearance} whole blocks free between the pane
     * and its near side, the same whichever way it arrives, centred across the gate, and {@code lowest} one above the gate's floor row. Not the centre block itself there: Sable makes the first block it is given the new
     * plot's centre, so after one crossing the whole hull lies on one side of it, and a crossing that turned it half round set it down in the
     * gate: "The far side of the portal is not clear" (portal-lands-clear, the two-player run of 2026-12-24).
     */
    static BlockPos landing(Vec3 gateBase, Direction arriving, int clearance, int minX, int maxX, int minZ, int maxZ, int lowest) {
        boolean alongZ = arriving.getAxis() == Direction.Axis.Z;
        int x = alongZ ? Mth.floor(gateBase.x - (minX + maxX) / 2.0) : beyond(gateBase.x, arriving.getStepX(), clearance, minX, maxX);
        int z = alongZ ? beyond(gateBase.z, arriving.getStepZ(), clearance, minZ, maxZ) : Mth.floor(gateBase.z - (minZ + maxZ) / 2.0);
        return new BlockPos(x, Mth.floor(gateBase.y + 1.0 - lowest), z);
    }

    /** The centre block's place along the way a hull reaching from {@code min} to {@code max} arrives, {@code step} 1 or -1, off a pane at {@code gate}. */
    private static int beyond(double gate, int step, int clearance, int min, int max) {
        int pane = Mth.floor(gate);
        return step > 0 ? pane + clearance + 1 - min : pane - clearance - 1 - max;
    }

    /** Whether a ship of world extents {@code extents} passes a gate {@code width} across along {@code across} and {@code height} tall. */
    public static boolean fits(Vec3 extents, Direction.Axis across, int width, int height) {
        double wide = across == Direction.Axis.X ? extents.x : extents.z;
        return wide <= width + SLACK && extents.y <= height + SLACK;
    }
}
