package com.voidreclaimer.blackhole;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.event.ShipTornByBlackHoleEvent;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.ship.motion.ShipEvents;
import com.voidreclaimer.space.ModDimensions;
import com.voidreclaimer.space.OrbitMath;
import com.voidreclaimer.station.StationAssembly;
import dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.BoundingBox3dc;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.joml.Vector3dc;

/**
 * A black hole's inner band breaks hull blocks (black holes Phase 2, `docs/design/plans.md`, "Danger" and the bands): between its edge and
 * its kind's {@code inner_band} (two edge radii by default), a vessel's blocks break, the nearest the black hole first, so the side that
 * faces it wears away. How many tears a second goes by how deep the vessel's deepest block lies, from none at the band's outer side to
 * {@code blackHoles.tearsPerSecond} at the edge ({@link OrbitMath#depth}), so an orbit that dips in loses a few blocks each pass and a
 * station falling in loses more and more. A block costs one tear up to {@code blackHoles.tearHardness} (stone's) and more the harder it
 * is ({@link TideMath#cost}): one the tears owed cannot pay for yet holds, and the blocks behind it wait, so a hard hull lasts longer
 * and shields what lies behind it (the owner's answer of 2026-11-14). Each breaks as a crash breaks one, dropping what it holds and drops; what a crash never breaks
 * ({@code #void_reclaimer:crash_proof}, such as a constraint's blocks) or nothing can break stays, and an addon can keep any block
 * ({@link ShipTornByBlackHoleEvent}). Looked at every {@link #EVERY} server ticks at the end of the tick, outside any physics step
 * ({@code ship/motion/CLAUDE.md}), after the edge has taken what crossed it ({@link BlackHoleShips}, which runs first). Only vessels
 * here: the world's rock breaks by chance ({@link BlackHoleRock}), and the bodies in the band wear ({@link BlackHoleBodyTides}).
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class BlackHoleTides {
    /** How often the band is looked at, in server ticks: a quarter of a second. */
    static final int EVERY = 5;
    /** The most blocks one look breaks on one vessel, whatever the config asks. */
    static final int MOST = 64;
    /** The most blocks one look asks addons about on one vessel, so a vessel an addon keeps whole is not asked about block by block. */
    private static final int MOST_ASKED = 4 * MOST;
    /** What each vessel in a band is still owed, under one block, carried to the next look. Server thread only. */
    private static final Map<UUID, Double> OWED = new HashMap<>();

    /** One of a vessel's blocks in the band, in its plot, and how far its middle is from the black hole's. */
    public record InBand(BlockPos pos, double distance) {}

    private BlackHoleTides() {}

    /** At the usual priority, so after {@link BlackHoleShips}: a vessel the edge took this tick is gone already. */
    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        long started = com.voidreclaimer.debug.TickCost.start();
        serverTick(event);
        com.voidreclaimer.debug.TickCost.end(com.voidreclaimer.debug.TickCost.BLACK_HOLE_TIDES, started);
    }

    private static void serverTick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % EVERY != 0) {
            return;
        }
        double perSecond = Config.BLACK_HOLE_TEARS.get();
        double hardness = Config.BLACK_HOLE_TEAR_HARDNESS.get();
        Map<UUID, Double> owed = new HashMap<>();
        if (perSecond > 0) {
            for (ServerLevel level : event.getServer().getAllLevels()) {
                ServerSubLevelContainer container = ModDimensions.isDeepSpace(level) ? SubLevelContainer.getContainer(level) : null;
                if (container == null || container.getAllSubLevels().isEmpty()) {
                    continue;
                }
                // A copy: breaking a vessel's blocks can change the vessels there.
                for (ServerSubLevel ship : new ArrayList<>(container.getAllSubLevels())) {
                    if (ship.isRemoved()) {
                        continue;
                    }
                    Vector3dc at = ship.logicalPose().position();
                    BlackHoles.Hole hole = BlackHolePull.nearest(level, at.x(), at.z());
                    if (hole == null || distance(ship.boundingBox(), hole.centre()) >= hole.innerBand()) {
                        continue;
                    }
                    double left = tear(level, ship, hole, perSecond, hardness, EVERY / 20.0, OWED.getOrDefault(ship.getUniqueId(), 0.0));
                    if (left > 0 && !ship.isRemoved()) {
                        owed.put(ship.getUniqueId(), left);
                    }
                }
            }
        }
        OWED.clear();
        OWED.putAll(owed);
    }

    /**
     * Breaks what {@code hole}'s band owes {@code ship} over {@code seconds}, at {@code perSecond} tears a second at the edge, on top of
     * the {@code owed} carried from the last look: the nearest the black hole first, each costing its hardness over {@code hardness}
     * tears and at least one ({@link TideMath#spend}), past any an addon keeps, which cost none. Returns what is still owed: under the
     * cost of the block that holds, or under one tear. The live look: its line where the vessel is now, and what it breaks dropped.
     */
    static double tear(ServerLevel level, ServerSubLevel ship, BlackHoles.Hole hole, double perSecond, double hardness, double seconds,
            double owed) {
        return spend(level, ship, hole, line(level, ship, hole, ship.logicalPose()), perSecond, hardness, seconds, owed, true);
    }

    /**
     * {@code ship}'s blocks inside {@code hole}'s inner band were it posed at {@code pose} (where it is now, for the live look; where the
     * orbit catch-up has it, for a vessel that was away), nearest the black hole first, each with its place in the plot and its middle's
     * distance from the black hole's. Only those the band can break.
     */
    public static List<InBand> line(ServerLevel level, ServerSubLevel ship, BlackHoles.Hole hole, Pose3dc pose) {
        Vec3 centre = hole.centre();
        double band = hole.innerBand();
        List<InBand> inBand = new ArrayList<>();
        // Every block, not only those with a block entity (Ships.blocksOf).
        for (BlockPos pos : StationAssembly.blocksOf(level, ship)) {
            double distance = pose.transformPosition(Vec3.atCenterOf(pos)).distanceTo(centre);
            if (distance < band && breakable(level, pos)) {
                inBand.add(new InBand(pos.immutable(), distance));
            }
        }
        inBand.sort(Comparator.comparingDouble(InBand::distance));
        return inBand;
    }

    /**
     * Breaks what {@code hole}'s band owes {@code ship}'s blocks in {@code inBand} ({@link #line}) over {@code seconds}, as
     * {@link #tear} tells, each through {@link #tearOne}. Returns what is still owed.
     */
    public static double spend(ServerLevel level, ServerSubLevel ship, BlackHoles.Hole hole, List<InBand> inBand, double perSecond, double hardness,
            double seconds, double owed, boolean drop) {
        if (inBand.isEmpty()) {
            return 0.0;
        }
        owed += perSecond * OrbitMath.depth(inBand.get(0).distance(), hole.edge(), hole.innerBand()) * seconds;
        TideMath.Spent spent = TideMath.spend(owed, Math.min(inBand.size(), MOST_ASKED), i -> {
            BlockPos pos = inBand.get(i).pos();
            return TideMath.cost(level.getBlockState(pos).getDestroySpeed(level, pos), hardness);
        }, i -> tearOne(level, ship, hole, inBand.get(i), drop), MOST, ship::isRemoved);
        if (spent.broken() > 0) {
            VoidReclaimer.LOGGER.debug("A black hole's inner band broke {} blocks of the vessel {} ({}), {} blocks from its middle", spent.broken(),
                    ship.getName(), ship.getUniqueId(), Math.round(inBand.get(0).distance()));
        }
        return spent.owed();
    }

    /**
     * Tears {@code block} off {@code ship}, unless it is gone already or an addon keeps it ({@link ShipTornByBlackHoleEvent}): it leaves
     * its ghost, as a crash's break does. With {@code drop} false the block itself drops nothing, but what it held still spills (a chest's
     * contents, as its removal empties it) and what stood on it pops off as items, as any broken block's do: the orbit catch-up, whose torn
     * loot is lost to the black hole (n1129k-wake-loot), must see to those itself. Returns whether it was torn off.
     */
    public static boolean tearOne(ServerLevel level, ServerSubLevel ship, BlackHoles.Hole hole, InBand block, boolean drop) {
        // Breaking one block can take another with it (a torch on it): that one is gone already, and costs nothing.
        if (!breakable(level, block.pos())) {
            return false;
        }
        ShipTornByBlackHoleEvent asked = ShipEvents.ask(new ShipTornByBlackHoleEvent(level, ship.getUniqueId(), ship.getName(), block.pos(),
                hole.kindId(), hole.centre(), hole.edge(), OrbitMath.depth(block.distance(), hole.edge(), hole.innerBand())),
                "the block breaks as if no addon had answered");
        if (asked != null && asked.isCanceled()) {
            return false;
        }
        // Torn off aboard, it leaves its ghost, as a crash's break does (block wear PR 6a).
        com.voidreclaimer.blockwear.Ghosts.breakLeaving(level, block.pos(), drop, null);
        return true;
    }

    /** Whether the band can break the block at {@code pos}: what a crash could, with no limit on how hard. */
    static boolean breakable(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return !state.isAir() && state.getDestroySpeed(level, pos) >= 0f && !state.is(ModBlocks.CRASH_PROOF);
    }

    /** How far {@code point} is from the nearest point of {@code box}: 0 inside it. */
    static double distance(BoundingBox3dc box, Vec3 point) {
        double x = Math.max(Math.max(box.minX() - point.x, 0.0), point.x - box.maxX());
        double y = Math.max(Math.max(box.minY() - point.y, 0.0), point.y - box.maxY());
        double z = Math.max(Math.max(box.minZ() - point.z, 0.0), point.z - box.maxZ());
        return Math.sqrt(x * x + y * y + z * z);
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        OWED.clear();
    }
}
