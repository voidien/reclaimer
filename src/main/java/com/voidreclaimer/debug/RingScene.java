package com.voidreclaimer.debug;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.ship.HelmBlock;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.space.GravityField;
import com.voidreclaimer.station.DockingClampBlock;
import com.voidreclaimer.station.DockingClampBlockEntity;
import com.voidreclaimer.station.StationAssembly;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.joml.Quaterniond;
import org.joml.Vector3d;

/**
 * The test scene {@code ring} (n1116z-scene-spin-ring): a spin-gravity ring and four vessels docked to it, turning, to read what the sweep of
 * fast ships costs before a ring in play gets big. A ring about the vertical axis whose floor is {@link #RADIUS} from the axis, three deep,
 * a kerb along both edges of its floor, of stone (nothing magnetic); a Docking Clamp on its outside at each of the four compass points with a
 * small vessel (a keel of iron with a Helm) docked to it by the clamp's own {@code dock}, one clamp every {@link #DOCK_GAP} ticks from {@link #SETTLE_TICKS} ticks after the build; and
 * its spin {@link #SPIN}, set then, which pulls full normal gravity on the floor. A ring that no one is near is unloaded, as the {@code scene}
 * command's is (it builds, then moves the player there): it docks and turns {@link #SETTLE_TICKS} ticks after it is loaded again. At that size and spin the floor goes {@link #floorSpeed()} blocks a second: past what a ship may go in one physics step
 * at two steps a tick, so the ring is swept for its turn alone, on every step, and the vessels at its rim go faster. Read it with
 * {@code debug sweep}, {@code debug shipcost} and {@code debug spin}. Building again takes the ring and any vessel left over away, and
 * builds the new ring {@link #SETTLE_TICKS} ticks later, once they are gone.
 *
 * <p>Either size may be built tilted ({@code scene ring tilted [degrees]}, {@code scene ring inverted}; plan n1207a-physics-tools, the
 * owner's "scenario D"): the ring and its vessels are built as ever, then turned together about the east-west line through the ring's middle
 * by {@code tilt} degrees before they dock, and the ring spins about its own axis, which then points {@link #axis(double)}. {@link #INVERTED}
 * is the ring upside down: the same floor, its vessels' Helms under their keels, its spin the other way round the world's up.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class RingScene {
    public static final String NAME = "Test Ring";
    public static final String VESSEL = "Ring Vessel ";
    /** How far the floor's blocks are from the axis, in blocks. */
    public static final int RADIUS = 39;
    /** How many blocks thick the ring's wall is, so each block of it touches the next by a face. */
    public static final int THICK = 2;
    /** Half the ring's depth along its axis: it is 2 * HALF + 1 blocks deep. */
    public static final int HALF = 1;
    /** How far from the axis a vessel's keel runs, in blocks: the clamp's front, one past the clamp on the ring's outside. */
    public static final int KEEL = RADIUS + THICK + 1;
    /** Half a vessel's keel, in blocks. */
    private static final int KEEL_HALF = 2;
    /** Radians a second squared times blocks that pull normal gravity, since {@code SpinGravity} divides it by 20 twice. */
    private static final double FULL = GravityField.NORMAL * 400.0;
    /** The ring's spin, in radians a second: its floor is pulled outward by normal gravity, and not more. */
    public static final double SPIN = Math.sqrt(FULL / RADIUS);

    /**
     * A ring's size: how far its floor is from the axis, in blocks, and the most blocks its assembly gathers (more than it has). The scene
     * {@code ring} is {@link #RING}; {@code bigring} is {@link #BIG}, to see where the sweep's cost stops being small (the owner's yes of
     * 2026-11-23, row t1122c-ring-choices: "Add a big ring too, and raise the assembly cap for it"). Both are built of the same names, so
     * building one takes the other away.
     */
    public record Size(String id, int radius, int blocks) {
        public static final Size RING = new Size("ring", RADIUS, 4000);
        /** Twice the ring's radius, about four times the blocks of its wall (a cap of 8,000 is more than it has). */
        public static final Size BIG = new Size("bigring", 79, 8000);

        /** How far from the axis a vessel's keel runs: the clamp's front, one past the clamp on the ring's outside. */
        public int keel() {
            return radius + THICK + 1;
        }

        /** The ring's spin, in radians a second: its floor is pulled outward by normal gravity, and not more. */
        public double spin() {
            return Math.sqrt(FULL / radius);
        }

        /** How fast the floor goes, in blocks a second. */
        public double floorSpeed() {
            return spin() * radius;
        }
    }

    /**
     * Ticks the ring and its vessels run before the clamps take the vessels in and the ring starts to turn. Sable's own checks of a new
     * ship's blocks (it splits a ship whose blocks are not in one piece) run on its first ticks, and a vessel taken in the tick it was
     * assembled is gone before they run: the server stopped on "assembly inside the plot of an already removed sub-level". A ring that
     * replaces another waits as long before it is built, for the same reason the other way: vessels assembled in the tick the old ring was
     * removed were pushed off their clamps (up to 0.9 of a block, one rolled 8 degrees) before the first clamp looked, and a clamp whose
     * vessel is more than half a block off finds no block in front of it.
     */
    public static final int SETTLE_TICKS = 10;
    /**
     * Ticks between one clamp taking its vessel in and the next, as a player's clamps take theirs in: one at a time, each changing the
     * ring's mass and its centre. (Four in one tick was not found to fail on its own, and was not tried again once the real cause of a
     * missing vessel was found, see {@link #SETTLE_TICKS}.)
     */
    public static final int DOCK_GAP = 3;
    /** How many docking rounds the ring tries before it gives up on a clamp, says so in the log and starts to turn anyway. */
    public static final int MAX_ROUNDS = 12;
    /**
     * A level's ring that is waiting: for the old ring to be gone before the new one is built at {@code rebuildAt} (when that is not null),
     * or to dock. The game time of its next step, and how many docking rounds it has had.
     */
    private record Waiting(long due, int rounds, BlockPos rebuildAt, long awaySince, Size size, double tilt) {}

    /** The tilt of {@code scene ring tilted} with no degrees given: half way between upright and on its side. */
    public static final double DEFAULT_TILT = 45.0;
    /** The tilt of {@code scene ring inverted}: upside down. */
    public static final double INVERTED = 180.0;

    /** The turn of a ring tilted by {@code degrees}: about the world's east-west (x) line, so its east and west clamps stay where they are. */
    public static Quaterniond turn(double degrees) {
        return new Quaterniond().rotateX(Math.toRadians(degrees));
    }

    /** The axis a ring tilted by {@code degrees} spins about, a unit vector: straight up at 0, straight down at {@link #INVERTED}. */
    public static Vec3 axis(double degrees) {
        Vector3d up = turn(degrees).transform(new Vector3d(0, 1, 0));
        return new Vec3(up.x, up.y, up.z);
    }

    /** {@link Waiting#awaySince}: the ring has not been missing. */
    private static final long HERE = -1L;
    /**
     * How many ticks the scene waits for a ring that is not loaded, as one built where no one stands is (the {@code scene} command builds,
     * then moves the player there: the ring and its vessels were all unloaded the tick after, and came back 55 ticks later), before it gives
     * up on docking and turning it. A minute.
     */
    public static final int MAX_AWAY = 1200;

    private static final Map<ResourceKey<Level>, Waiting> WAITING = new HashMap<>();

    private RingScene() {}

    /** How fast the ring's floor goes, in blocks a second. */
    public static double floorSpeed() {
        return SPIN * RADIUS;
    }

    /** The compass points the ring has a clamp at, east first. */
    public static final Direction[] SIDES = {Direction.EAST, Direction.SOUTH, Direction.WEST, Direction.NORTH};

    /** Whether the ring has a block of its wall at {@code (x, y, z)} from its middle: the floor's {@code THICK} blocks outward, or a kerb. */
    public static boolean wall(int x, int y, int z) {
        return wall(Size.RING, x, y, z);
    }

    /** {@link #wall(int, int, int)} for a ring of {@code size}. */
    public static boolean wall(Size size, int x, int y, int z) {
        int radius = size.radius();
        int out = x * x + z * z;
        if (Math.abs(y) > HALF) {
            return false;
        }
        if (out >= radius * radius && out < (radius + THICK) * (radius + THICK)) {
            return true;
        }
        return Math.abs(y) == HALF && out >= (radius - THICK) * (radius - THICK) && out < radius * radius;
    }

    /**
     * Builds the scene with the ring's middle at {@code origin}; returns where to look from. A ring that replaces one takes the old ring
     * away now and is built {@link #SETTLE_TICKS} ticks later: ships assembled in the tick another is removed are pushed about by it.
     */
    public static TestScenes.View build(ServerLevel level, BlockPos origin) {
        return build(level, origin, Size.RING);
    }

    /** {@link #build(ServerLevel, BlockPos)} for a ring of {@code size}; one that is looked at from as far as its radius is more than the ring's. */
    public static TestScenes.View build(ServerLevel level, BlockPos origin, Size size) {
        return build(level, origin, size, 0.0);
    }

    /** {@link #build(ServerLevel, BlockPos, Size)} with the ring tilted by {@code tilt} degrees about the east-west line (0 upright). */
    public static TestScenes.View build(ServerLevel level, BlockPos origin, Size size, double tilt) {
        boolean replacing = !ships(level).isEmpty() || WAITING.containsKey(level.dimension());
        remove(level, origin, size);
        if (replacing) {
            WAITING.put(level.dimension(), new Waiting(level.getGameTime() + SETTLE_TICKS, 0, origin, HERE, size, tilt));
        } else {
            place(level, origin, size, tilt);
        }
        return view(origin, size, tilt);
    }

    /**
     * Where the scene puts the player for a ring of {@code size} at {@code origin} tilted by {@code tilt} degrees: above the upright ring and to
     * its south, looking down at its middle; a tilted ring's spot is turned with the ring, so the player sees it along its own axis as they see an
     * upright one, not edge-on or from below (idea n1208b-ring-tilt-view, the owner's Build it of 2026-12-08). The camera keeps no roll.
     */
    public static TestScenes.View view(BlockPos origin, Size size, double tilt) {
        double far = size.radius() / (double) RADIUS;
        Vec3 middle = Vec3.atCenterOf(origin);
        if (tilt == 0.0) {
            return new TestScenes.View(middle.add(0, 90 * far, 55 * far), 180f, 60f);
        }
        Vector3d out = turn(tilt).transform(new Vector3d(0, 90 * far, 55 * far));
        Vec3 look = new Vec3(-out.x, -out.y, -out.z).normalize();
        float yaw = (float) Math.toDegrees(Math.atan2(-look.x, look.z));
        float pitch = (float) Math.toDegrees(-Math.asin(look.y));
        return new TestScenes.View(middle.add(out.x, out.y, out.z), yaw, pitch);
    }

    /** Puts the ring and its vessels at {@code origin}, and waits for them to settle before the clamps take the vessels in. */
    private static void place(ServerLevel level, BlockPos origin, Size size, double tilt) {
        int radius = size.radius();
        for (BlockPos at : BlockPos.betweenClosed(origin.offset(-radius - THICK, -HALF, -radius - THICK), origin.offset(radius + THICK, HALF, radius + THICK))) {
            if (wall(size, at.getX() - origin.getX(), at.getY() - origin.getY(), at.getZ() - origin.getZ())) {
                level.setBlock(at, Blocks.SMOOTH_STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
        for (Direction side : SIDES) {
            BlockPos clamp = origin.relative(side, radius + THICK);
            level.setBlock(clamp, ModBlocks.DOCKING_CLAMP.get().defaultBlockState().setValue(DockingClampBlock.FACING, side), Block.UPDATE_ALL);
        }
        var gathered = SubLevelAssemblyHelper.gatherConnectedBlocks(origin.east(radius), level, size.blocks(), null);
        ServerSubLevel ring = SubLevelAssemblyHelper.assembleBlocks(level, origin.east(radius), gathered.blocks(), gathered.boundingBox());
        ring.setName(NAME);
        List<ServerSubLevel> built = new ArrayList<>(List.of(ring));
        // The vessels stand in front of their clamps; the clamps take them in, and the ring starts to turn, once the ships have settled.
        for (int i = 0; i < SIDES.length; i++) {
            built.add(vessel(level, origin, SIDES[i], i + 1, size));
        }
        if (tilt != 0.0) {
            // All of them turned together about the ring's middle, so each vessel still stands in front of its clamp.
            Vec3 middle = Vec3.atCenterOf(origin);
            Quaterniond turn = turn(tilt);
            for (ServerSubLevel ship : built) {
                var pose = ship.logicalPose();
                Vector3d at = turn.transform(new Vector3d(pose.position()).sub(middle.x, middle.y, middle.z)).add(middle.x, middle.y, middle.z);
                RigidBodyHandle.of(ship).teleport(at, new Quaterniond(turn).mul(pose.orientation()));
            }
        }
        WAITING.put(level.dimension(), new Waiting(level.getGameTime() + SETTLE_TICKS, 0, null, HERE, size, tilt));
    }

    /** A keel of iron along the ring's edge, five long, with a Helm over its middle, its middle in front of the clamp at {@code side}. */
    private static ServerSubLevel vessel(ServerLevel level, BlockPos origin, Direction side, int number, Size size) {
        BlockPos middle = origin.relative(side, size.keel());
        Direction along = side.getClockWise();
        for (int step = -KEEL_HALF; step <= KEEL_HALF; step++) {
            level.setBlock(middle.relative(along, step), Blocks.IRON_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
        }
        level.setBlock(middle.above(), ModBlocks.HELM.get().defaultBlockState().setValue(HelmBlock.FACING, Direction.NORTH), Block.UPDATE_ALL);
        var gathered = SubLevelAssemblyHelper.gatherConnectedBlocks(middle, level, 64, null);
        ServerSubLevel vessel = SubLevelAssemblyHelper.assembleBlocks(level, middle, gathered.blocks(), gathered.boundingBox());
        vessel.setName(VESSEL + number);
        return vessel;
    }

    @SubscribeEvent
    static void onTick(ServerTickEvent.Post event) {
        if (WAITING.isEmpty()) {
            return;
        }
        for (ResourceKey<Level> key : List.copyOf(WAITING.keySet())) {
            Waiting waiting = WAITING.get(key);
            ServerLevel level = event.getServer().getLevel(key);
            if (level == null) {
                WAITING.remove(key);
            } else if (level.getGameTime() >= waiting.due()) {
                if (waiting.rebuildAt() != null) {
                    WAITING.remove(key);
                    place(level, waiting.rebuildAt(), waiting.size(), waiting.tilt());
                } else {
                    dockOrWait(key, level, waiting);
                }
            }
        }
    }

    /**
     * A ring that waits to dock: while it is not loaded (nobody is near it) it is waited for, up to {@link #MAX_AWAY}; once it is back it
     * has {@link #SETTLE_TICKS} to settle, as a new one does; then it docks, a round at a time.
     */
    private static void dockOrWait(ResourceKey<Level> key, ServerLevel level, Waiting waiting) {
        long now = level.getGameTime();
        ServerSubLevel ring = ring(level);
        if (ring == null) {
            long since = waiting.awaySince() == HERE ? now : waiting.awaySince();
            if (givenUp(since, now)) {
                WAITING.remove(key);
                VoidReclaimer.LOGGER.warn("ring scene: the ring was not loaded for {} ticks, so its vessels are not docked and it does not turn; stand near it and build it again", MAX_AWAY);
            } else {
                WAITING.put(key, new Waiting(now + DOCK_GAP, waiting.rounds(), null, since, waiting.size(), waiting.tilt()));
            }
        } else if (waiting.awaySince() != HERE) {
            WAITING.put(key, new Waiting(now + SETTLE_TICKS, waiting.rounds(), null, HERE, waiting.size(), waiting.tilt()));
        } else if (dockRound(level, ring, waiting.rounds(), waiting.size(), waiting.tilt())) {
            WAITING.remove(key);
        } else {
            WAITING.put(key, new Waiting(now + DOCK_GAP, waiting.rounds() + 1, null, HERE, waiting.size(), waiting.tilt()));
        }
    }

    /** Whether the level's ring is still to be built, dock its vessels and start turning; a test that reads the ring waits for this to be false. */
    public static boolean docking(ServerLevel level) {
        return WAITING.containsKey(level.dimension());
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        WAITING.clear();
    }

    /**
     * One round of docking: the first clamp of the ring that has no vessel and finds one takes it in, one clamp a round. When every clamp
     * holds a vessel, or {@link #MAX_ROUNDS} rounds have gone by, the ring is set turning about its own axis. Returns whether that is done.
     */
    private static boolean dockRound(ServerLevel level, ServerSubLevel ring, int rounds, Size size, double tilt) {
        List<DockingClampBlockEntity> open = new ArrayList<>();
        for (BlockPos block : Ships.blocksOf(level, ring)) {
            if (level.getBlockEntity(block) instanceof DockingClampBlockEntity clamp && !clamp.isDocked()) {
                open.add(clamp);
            }
        }
        List<String> missed = new ArrayList<>();
        int left = open.size();
        for (DockingClampBlockEntity clamp : open) {
            DockingClampBlockEntity.Status status = clamp.dock();
            if (status == DockingClampBlockEntity.Status.DOCKED) {
                left--;
                break;
            }
            missed.add(clamp.getBlockPos() + " " + status);
        }
        if (left > 0 && rounds + 1 < MAX_ROUNDS) {
            return false;
        }
        if (left > 0) {
            VoidReclaimer.LOGGER.warn("ring scene: {} clamps did not take a vessel in after {} rounds: {}; {}", left, rounds + 1, missed, where(level, ring, open));
        }
        ShipSpeed.spin(ring, axis(tilt).scale(Math.toDegrees(size.spin())));
        return true;
    }

    /**
     * For the warning of a clamp that found no vessel: where each ship is, and what each vessel finds where each open clamp's front is
     * (the block cell, whether it is the vessel's own plot, whether it holds a block), as {@code DockingClampBlockEntity.dock()} looks.
     */
    private static String where(ServerLevel level, ServerSubLevel ring, List<DockingClampBlockEntity> open) {
        List<String> parts = new ArrayList<>();
        for (ServerSubLevel ship : ships(level)) {
            var at = ship.logicalPose().position();
            parts.add(String.format("%s at %.1f %.1f %.1f with %d blocks", ship.getName(), at.x(), at.y(), at.z(), StationAssembly.blocksOf(level, ship).size()));
        }
        for (DockingClampBlockEntity clamp : open) {
            Vec3 point = ring.logicalPose().transformPosition(Vec3.atCenterOf(clamp.front()));
            parts.add(String.format("front of %s is %.1f %.1f %.1f", clamp.getBlockPos(), point.x, point.y, point.z));
            for (ServerSubLevel ship : ships(level)) {
                if (ship != ring) {
                    var local = ship.logicalPose().transformPositionInverse(point);
                    BlockPos cell = BlockPos.containing(local.x(), local.y(), local.z());
                    var turn = ship.logicalPose().orientation();
                    parts.add(String.format("%s finds %s (%.2f %.2f %.2f) plot %s air %s, turn %.3f %.3f %.3f %.3f", ship.getName(), cell, local.x(), local.y(), local.z(),
                            Ships.shipAt(level, cell) == ship, level.getBlockState(cell).isAir(), turn.w(), turn.x(), turn.y(), turn.z()));
                }
            }
        }
        return String.join("; ", parts);
    }

    /** Whether a ring missing since game time {@code since} has been waited for long enough at {@code now}: {@link #MAX_AWAY} ticks. */
    static boolean givenUp(long since, long now) {
        return now - since >= MAX_AWAY;
    }

    /** The level's ring, or null while it is not loaded (a ring that nobody is near is unloaded) or gone. */
    private static ServerSubLevel ring(ServerLevel level) {
        return ships(level).stream().filter(ship -> NAME.equals(ship.getName())).findFirst().orElse(null);
    }

    /** The ring and the vessels the scene built that are still ships. */
    public static List<ServerSubLevel> ships(ServerLevel level) {
        return SubLevelContainer.getContainer(level).getAllSubLevels().stream()
                .filter(ship -> ship instanceof ServerSubLevel && !ship.isRemoved() && ship.getName() != null
                        && (ship.getName().equals(NAME) || ship.getName().startsWith(VESSEL)))
                .map(ship -> (ServerSubLevel) ship).toList();
    }

    private static void remove(ServerLevel level, BlockPos origin, Size size) {
        WAITING.remove(level.dimension());
        SubLevelContainer container = SubLevelContainer.getContainer(level);
        for (ServerSubLevel ship : ships(level)) {
            container.removeSubLevel(ship, SubLevelRemovalReason.REMOVED);
        }
        int reach = size.radius() + THICK + 4;
        for (BlockPos at : BlockPos.betweenClosed(origin.offset(-reach, -HALF - 2, -reach), origin.offset(reach, HALF + 3, reach))) {
            if (!level.getBlockState(at).isAir()) {
                level.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
    }
}
