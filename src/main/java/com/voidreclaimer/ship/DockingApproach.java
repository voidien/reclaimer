package com.voidreclaimer.ship;

import com.voidreclaimer.ship.motion.ShipHistory;
import com.voidreclaimer.station.DockingClampBlockEntity;
import com.voidreclaimer.station.StationMath;
import dev.ryanhcode.sable.companion.math.BoundingBox3ic;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import io.netty.buffer.ByteBuf;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaterniond;
import org.joml.Vector3d;

/**
 * How a ship's approach to the nearest free Docking Clamp looks, for the pilot's docking mode (UI 5.3) and CC's {@code getApproach}.
 * Worked out on the server from Sable's handle and {@link ShipHistory}, never from a client's poses.
 *
 * @param station   the clamp's ship's name, "" when it has none
 * @param distance  blocks from this ship's hull to the cell in front of the clamp's face, 0 when touching
 * @param closing   how fast the hull nears the face, blocks a second; negative when backing off. The station's own spin counts.
 * @param drift     the relative speed in the Helm's frame: forward, right, up, blocks a second
 * @param yaw       how far the ship's heading is from a quarter turn of the station's, degrees (0 to 45)
 * @param level     how far the ship's up leans from the station's, degrees (0 to 180)
 * @param tolerance how far yaw and level may be off for the clamp to take the ship ({@link DockingClampBlockEntity#ALIGN_DEGREES})
 * @param powered   whether the clamp has a redstone signal, so it takes a ship that touches it
 * @param faceClear whether the cell in front of the clamp is empty, which the clamp needs
 * @param heldOff   whether a release by hand while powered holds the clamp off ({@link DockingClampBlockEntity#heldOff}): it takes no
 *                  ship until its power goes off or nothing touches its face
 * @param refused   why the clamp turned this ship away in the last two seconds: MISALIGNED, BLOCKED, or IDLE for not at all
 * @param point     the middle of the cell in front of the face, in the world, for the HUD's marker
 */
public record DockingApproach(String station, double distance, double closing, double[] drift, double yaw, double level,
                              double tolerance, boolean powered, boolean faceClear, boolean heldOff, DockingClampBlockEntity.Status refused, Vec3 point) {
    /** An approach to a clamp no release holds off. */
    public DockingApproach(String station, double distance, double closing, double[] drift, double yaw, double level, double tolerance,
                           boolean powered, boolean faceClear, DockingClampBlockEntity.Status refused, Vec3 point) {
        this(station, distance, closing, drift, yaw, level, tolerance, powered, faceClear, false, refused, point);
    }

    /** How far from a clamp, in blocks from the hull, a Helm starts showing the approach, unless config {@code ship.dockingRange} says otherwise. */
    public static final double DEFAULT_RANGE = 64.0;

    public static final StreamCodec<ByteBuf, DockingApproach> STREAM_CODEC = StreamCodec.of(DockingApproach::write, DockingApproach::read);

    /**
     * Whether the clamp would take the ship if it touched now, but for its landing cells, which only its own try checks (a refusal shows
     * that): powered, not held off by a release by hand, its face clear, and lined up within tolerance.
     */
    public boolean ready() {
        return powered && !heldOff && faceClear && yaw <= tolerance && level <= tolerance;
    }

    /** How long a clamp remembers that it turned a ship away, ticks: {@code DockingClampBlockEntity.REFUSAL_TICKS} ({@code DockingApproachMemoryTest}). */
    public static final int REFUSAL_MEMORY = 40;

    /**
     * Which of {@code blocks} has its middle nearest x, y, z (all in one frame): the block of a docking visitor that a script's
     * approach brings to a clamp's cell. A real block, where the nearest point of the ship's bounds can be air. Null with none.
     */
    @Nullable
    static BlockPos nearestBlock(java.util.List<BlockPos> blocks, double x, double y, double z) {
        BlockPos best = null;
        double least = Double.MAX_VALUE;
        for (BlockPos block : blocks) {
            double far = block.distToCenterSqr(x, y, z);
            if (far < least) {
                least = far;
                best = block;
            }
        }
        return best;
    }

    /**
     * The block of {@code ship} that goes to the cell in front of {@code clamp}, which {@code approach} leads to, in the ship's plot: the one nearest it, but
     * at a Docking Collar the opening of the ship's own collar that faces it. Null for a ship with no blocks.
     */
    @Nullable
    static BlockPos hullBlock(ServerLevel level, ServerSubLevel ship, DockingApproach approach, DockingClampBlockEntity clamp) {
        BlockPos opening = clamp instanceof com.voidreclaimer.station.DockingCollarBlockEntity collar ? collar.openingAboard(level, ship) : null;
        if (opening != null) {
            return opening;
        }
        Vec3 local = ship.logicalPose().transformPositionInverse(approach.point());
        return nearestBlock(com.voidreclaimer.station.StationAssembly.blocksOf(level, ship), local.x, local.y, local.z);
    }

    /**
     * Whether a script's {@code approachDock} sends the hull in to the clamp's face: {@link #ready}, the clamp not having just turned
     * the ship away (it then backs off and lines up again), and, until it is {@code seating}, lined up within half the tolerance. Once
     * it goes in it keeps going until the ship is past the clamp's own tolerance, so a ship at the edge does not go in and out.
     */
    public boolean readyToSeat(boolean seating) {
        double most = seating ? tolerance : tolerance / 2.0;
        return powered && faceClear && refused == DockingClampBlockEntity.Status.IDLE && yaw <= most && level <= most;
    }

    /**
     * Whether the clamp turned a script's {@code approachDock} away for good: a landing cell is taken ({@code BLOCKED}), told to a
     * command that has stood for {@code commandAge} ticks, longer than a clamp remembers a refusal, so one from before the command
     * (a pilot's try) never ends it. Misaligned is not for good: the command lines up and tries again.
     */
    public boolean turnedAway(long commandAge) {
        return refused == DockingClampBlockEntity.Status.BLOCKED && commandAge > REFUSAL_MEMORY;
    }

    /** The nearest clamp within {@code range} blocks of {@code ship}'s hull that holds nothing and stands on another ship; null if none. */
    @Nullable
    static DockingClampBlockEntity nearestClamp(ServerLevel level, ServerSubLevel ship, double range) {
        DockingClampBlockEntity best = null;
        double bestDistance = range;
        for (DockingClampBlockEntity clamp : DockingClampBlockEntity.loaded(level)) {
            if (clamp.isHolding()) {
                continue;
            }
            ServerSubLevel station = Ships.shipAt(level, clamp.getBlockPos());
            if (station == null || station == ship || station.isRemoved()) {
                continue;
            }
            double distance = hullDistance(ship, station.logicalPose().transformPosition(Vec3.atCenterOf(clamp.front())));
            if (distance <= bestDistance) {
                best = clamp;
                bestDistance = distance;
            }
        }
        return best;
    }

    /** The approach to {@code clamp}, or null if it no longer stands on a ship other than {@code ship}. */
    @Nullable
    static DockingApproach of(ServerLevel level, ServerSubLevel ship, ThrustAllocator.Frame frame, DockingClampBlockEntity clamp) {
        if (clamp.isRemoved()) {
            return null;
        }
        BlockPos at = clamp.getBlockPos();
        ServerSubLevel station = Ships.shipAt(level, at);
        if (station == null || station == ship || station.isRemoved()) {
            return null;
        }
        BlockPos front = clamp.front();
        Vec3 point = station.logicalPose().transformPosition(Vec3.atCenterOf(front));
        // The ship's speed where its hull is nearest the face, not at the face: out there a ship turning to line up would read its own
        // turn as closing on the clamp. The station's speed is the face's own.
        Vec3 local = ship.logicalPose().transformPositionInverse(point);
        BoundingBox3ic box = ship.getPlot().getBoundingBox();
        Vector3d near = StationMath.nearestInBlocks(local.x, local.y, local.z, box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ());
        Vec3 hull = ship.logicalPose().transformPosition(new Vec3(near.x, near.y, near.z));
        Vec3 relative = ShipHistory.pointVelocity(ship, hull).subtract(ShipHistory.pointVelocity(station, point));
        // The face's outward normal in the world, turned by the station.
        Vector3d normal = Ships.orientation(station).transform(new Vector3d(clamp.facing().getStepX(), clamp.facing().getStepY(), clamp.facing().getStepZ()));
        Vector3d speed = new Vector3d(relative.x, relative.y, relative.z);
        double closing = -speed.dot(normal);
        Vector3d inShip = Ships.orientation(ship).transformInverse(new Vector3d(speed));
        double[] drift = {inShip.dot(frame.forward()), inShip.dot(frame.right()), inShip.dot(frame.up())};
        Quaterniond turn = new Quaterniond(Ships.orientation(station)).conjugate().mul(new Quaterniond(Ships.orientation(ship)));
        String name = station.getName() == null ? "" : HelmBlockEntity.limited(station.getName());
        return new DockingApproach(name, near.distance(local.x, local.y, local.z), closing, drift, StationMath.yawResidualDegrees(turn),
                StationMath.tiltDegrees(turn), DockingClampBlockEntity.ALIGN_DEGREES, clamp.powered(),
                clamp.faceClear(), clamp.heldOff(), clamp.refusal(ship.getUniqueId(), level.getGameTime()), point);
    }

    /**
     * The way in to {@code clamp} for a script's {@code approachDock}, which {@code approach} (from {@link #of}, this tick) already
     * reads for the pilot; null if the clamp no longer stands on a ship other than {@code ship}. {@code seat} and {@code refused}
     * are the command's own reading of the clamp ({@link #readyToSeat}, {@link #turnedAway}). The hull's point is the middle of
     * {@code hullBlock} ({@link #hullBlock}), brought half a block toward the clamp: sent to the face, that block fills the cell.
     */
    @Nullable
    static Autopilot.Dock dock(ServerLevel level, ServerSubLevel ship, ThrustAllocator.Frame frame, DockingClampBlockEntity clamp, DockingApproach approach,
                               BlockPos hullBlock, boolean seat, boolean refused) {
        ServerSubLevel station = Ships.shipAt(level, clamp.getBlockPos());
        if (clamp.isRemoved() || station == null || station == ship || station.isRemoved()) {
            return null;
        }
        Vec3 faceVelocity = ShipHistory.pointVelocity(station, approach.point());
        Quaterniond turned = new Quaterniond(Ships.orientation(station));
        Vector3d normal = turned.transform(new Vector3d(clamp.facing().getStepX(), clamp.facing().getStepY(), clamp.facing().getStepZ()));
        Vec3 middle = ship.logicalPose().transformPosition(Vec3.atCenterOf(hullBlock));
        Vec3 hull = new Vec3(middle.x - 0.5 * normal.x, middle.y - 0.5 * normal.y, middle.z - 0.5 * normal.z);
        return new Autopilot.Dock(new Vector3d(approach.point().x - hull.x, approach.point().y - hull.y, approach.point().z - hull.z), normal,
                new Vector3d(faceVelocity.x, faceVelocity.y, faceVelocity.z), turned, new Quaterniond(Ships.orientation(ship)).transform(new Vector3d(frame.forward())),
                seat, refused);
    }

    /** Blocks from {@code ship}'s plot bounds to {@code world}, a point in the world. */
    private static double hullDistance(ServerSubLevel ship, Vec3 world) {
        Vec3 local = ship.logicalPose().transformPositionInverse(world);
        BoundingBox3ic box = ship.getPlot().getBoundingBox();
        return StationMath.distanceToBlocks(local.x, local.y, local.z, box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ());
    }

    private static void write(ByteBuf buf, DockingApproach a) {
        ByteBufCodecs.STRING_UTF8.encode(buf, a.station);
        buf.writeFloat((float) a.distance);
        buf.writeFloat((float) a.closing);
        // Exactly three, as read: forward, right, up.
        buf.writeFloat((float) a.drift[0]);
        buf.writeFloat((float) a.drift[1]);
        buf.writeFloat((float) a.drift[2]);
        buf.writeFloat((float) a.yaw);
        buf.writeFloat((float) a.level);
        buf.writeFloat((float) a.tolerance);
        buf.writeBoolean(a.powered);
        buf.writeBoolean(a.faceClear);
        buf.writeBoolean(a.heldOff);
        buf.writeByte(a.refused.ordinal());
        // Doubles: far from the origin a float loses the marker's place.
        buf.writeDouble(a.point.x);
        buf.writeDouble(a.point.y);
        buf.writeDouble(a.point.z);
    }

    private static DockingApproach read(ByteBuf buf) {
        String station = ByteBufCodecs.STRING_UTF8.decode(buf);
        double distance = buf.readFloat();
        double closing = buf.readFloat();
        double[] drift = {buf.readFloat(), buf.readFloat(), buf.readFloat()};
        double yaw = buf.readFloat();
        double level = buf.readFloat();
        double tolerance = buf.readFloat();
        boolean powered = buf.readBoolean();
        boolean faceClear = buf.readBoolean();
        boolean heldOff = buf.readBoolean();
        int ordinal = buf.readByte();
        DockingClampBlockEntity.Status[] all = DockingClampBlockEntity.Status.values();
        DockingClampBlockEntity.Status refused = ordinal >= 0 && ordinal < all.length ? all[ordinal] : DockingClampBlockEntity.Status.IDLE;
        Vec3 point = new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble());
        return new DockingApproach(station, distance, closing, drift, yaw, level, tolerance, powered, faceClear, heldOff, refused, point);
    }
}
