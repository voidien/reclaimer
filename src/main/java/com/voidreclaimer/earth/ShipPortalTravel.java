package com.voidreclaimer.earth;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.flight.FlightAttitude;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.ship.HelmBlockEntity;
import com.voidreclaimer.ship.HelmSeat;
import com.voidreclaimer.ship.MovingParts;
import com.voidreclaimer.ship.ShipChair;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.ship.jump.Jumps;
import com.voidreclaimer.space.ModDimensions;
import com.voidreclaimer.space.SpawnHandler;
import com.voidreclaimer.station.DockHolder;
import com.voidreclaimer.station.StationAssembly;
import com.voidreclaimer.station.StationMath;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.BoundingBox3dc;
import dev.ryanhcode.sable.companion.math.BoundingBox3i;
import dev.ryanhcode.sable.companion.math.Pose3d;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.RelativeMovement;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.joml.Quaterniond;
import org.joml.Quaterniondc;
import org.joml.Vector3d;

/**
 * Ships through the Atmospheric Portal. Sable cannot move a ship between dimensions, so a ship that flies into a portal
 * pane is rebuilt on the far side: its blocks (with their block entities) are copied into the world just beyond the
 * matching gate, turned so it comes out the way it went in, assembled with Sable's own assembler, then turned to its
 * exact orientation and given its velocity back; the seated pilot and anyone standing on it are brought along to their
 * spots, and turned with the hull. A ship crosses only if its turned bounds fit the gate's opening, the far side has a clear spot before the
 * gate (the nearest to its middle, {@link LandingSpots}),
 * nothing is docked to it and no clamp or tug holds anything aboard it or holds it ({@link Jumps#joined}); otherwise it
 * bumps and the crew is told why. The old ship is removed once the new one stands. The parked bodies and Helper Drones aboard go too
 * ({@link PortalRiders}), and a main body its player left aboard through its own Uplink.
 * Create contraptions aboard are set down as blocks before it crosses ({@link MovingParts}).
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class ShipPortalTravel {
    /** What a crew member's seat was before the crossing: a Crew Station's or a Helm's, the Helm its sitter flew by from a Crew Station, and whether the Helm's sitter had let go of the controls. */
    private record SatIn(boolean station, @javax.annotation.Nullable BlockPos flies, boolean letGo) {}

    /** Ticks between looks at ships near portals. */
    static final int LOOK_TICKS = 2;
    /** How far (blocks) from the pane's plane a ship counts as at the portal: before it can hit the frame round the opening. */
    static final double REACH = 1.0;
    /** A ship moves at least this fast (blocks per second) through the plane to cross. */
    static final double MIN_SPEED = 0.05;
    /** After crossing or bumping, a ship is left alone for this long (ticks). */
    static final int COOLDOWN_TICKS = 100;
    /**
     * What keeps a portal's far side loaded once a vessel put away there turned a ship back: for half a minute, well past
     * {@link #COOLDOWN_TICKS}, so the ship can come round and try again while the other's blocks can be asked. Each such try renews it.
     */
    public static final net.minecraft.server.level.TicketType<ChunkPos> FAR_SIDE = net.minecraft.server.level.TicketType.create("void_reclaimer_portal_far_side",
            java.util.Comparator.comparingLong(ChunkPos::toLong), 600);
    /** The most chunks each way {@link #FAR_SIDE} holds. */
    public static final int MOST_FAR_CHUNKS = 12;
    /** Blocks of clear space between the gate and the arriving ship's nearest face. */
    static final int CLEARANCE = 2;
    static final String COOLDOWN_TAG = "void_reclaimer_portal_cooldown";
    /** Where a ship a portal turned back keeps until when its crew is left to it ({@link #leftToItsShip}); one that came out cools down without it. */
    static final String TURNED_BACK_TAG = "void_reclaimer_portal_turned_back";
    /**
     * Names of ships whose far-side assembly fails on purpose. For GameTests and the debug scene {@code portal_loose}
     * ({@code debug/PortalScene}) only: nothing else adds to it, and there is no other way to make the assembler refuse a ship that fits.
     */
    public static final java.util.Set<String> UNASSEMBLED_FOR_TESTS = java.util.concurrent.ConcurrentHashMap.newKeySet();

    /** Ticks after assembly before the arrived ship's body can be turned and pushed. */
    static final int SETTLE_TICKS = 2;

    private ShipPortalTravel() {}

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % LOOK_TICKS != 0) {
            return;
        }
        long started = com.voidreclaimer.debug.TickCost.start();
        look(server);
        com.voidreclaimer.debug.TickCost.end(com.voidreclaimer.debug.TickCost.SHIP_PORTAL_TRAVEL, started);
    }

    /** The look at every level's ships near its portals, every {@link #LOOK_TICKS}: a ship at a portal's plane, moving through it, crosses. */
    private static void look(MinecraftServer server) {
        for (ServerLevel level : server.getAllLevels()) {
            ServerSubLevelContainer container = SubLevelContainer.getContainer(level);
            if (container == null || container.getAllSubLevels().isEmpty()) {
                continue;
            }
            List<ServerSubLevel> ships = new ArrayList<>(container.getAllSubLevels());
            List<PortalShape.Rect> rects = rectsNear(level, ships);
            if (rects.isEmpty()) {
                continue;
            }
            for (ServerSubLevel ship : ships) {
                if (ship.isRemoved() || coolingDown(ship, level.getGameTime())) {
                    continue;
                }
                for (PortalShape.Rect rect : rects) {
                    int sign = approaching(ship, rect);
                    if (sign != 0) {
                        cross(level, ship, rect, sign);
                        break;
                    }
                }
            }
        }
    }

    /**
     * How far (blocks, on each axis) a pane can be from a ship's bounds and still belong to a portal the ship is at: the pane may sit at
     * one end of the widest portal, and the ship counts as at its plane from {@link #REACH} (and a held body's {@link #HELD_NEAR}) off.
     */
    static final double PANE_REACH = PortalShape.MAX_SIZE + REACH + ShipPortalTravel.HELD_NEAR + 1.0;
    /**
     * The ships set down square to the grid and not yet given their exact way, each with the box it will swing into: another crossing in the
     * same look keeps clear of that too. Weak, so a ship whose settle never runs, as when the server stops, is not kept.
     */
    private static final java.util.Map<ServerSubLevel, Settling> TURNING = new java.util.WeakHashMap<>();

    /** A ship of {@link #TURNING}: the box it will swing into, and the speed it will have then, blocks a second. */
    private record Settling(net.minecraft.world.phys.AABB swung, Vec3 speed) {}

    /** Whether {@code pane} is within {@link #PANE_REACH} of any of the ships' bounds ({@link PaneBoxes#near}). */
    static boolean nearAny(List<ServerSubLevel> ships, BlockPos pane) {
        for (ServerSubLevel ship : ships) {
            BoundingBox3dc bounds = ship.boundingBox();
            if (bounds != null && PaneBoxes.near(bounds.minX(), bounds.minY(), bounds.minZ(), bounds.maxX(), bounds.maxY(), bounds.maxZ(),
                    pane.getX(), pane.getY(), pane.getZ(), pane.getX(), pane.getY(), pane.getZ())) {
                return true;
            }
        }
        return false;
    }

    /** Each level's panes in groups with their boxes ({@link PaneBoxes}), kept while the level holds the same list of panes. Server thread. */
    private static final java.util.Map<ServerLevel, PaneBoxes> PANE_BOXES = new java.util.WeakHashMap<>();

    /**
     * {@link #rects(ServerLevel, java.util.function.Predicate)} for the ships' look: the panes near any of {@code ships} ({@link #nearAny}).
     * Each ship is tested against the boxes round the level's groups of panes first ({@link PaneBoxes}), and only the panes of a box a ship
     * is near are tested and read: the same panes, so the same rects, without a test of every pane against every ship while no ship is
     * near any portal (2026-12-01, {@code portal-travel-panes-x-ships}).
     */
    static List<PortalShape.Rect> rectsNear(ServerLevel level, List<ServerSubLevel> ships) {
        PortalPanes panes = level.getExistingDataOrNull(ModAttachments.PORTAL_PANES);
        PaneBoxes boxes = null;
        boolean[] nearBoxes = null;
        if (panes != null) {
            boxes = PaneBoxes.kept(PANE_BOXES.get(level), panes.panes());
            PANE_BOXES.put(level, boxes);
            List<double[]> bounds = new ArrayList<>(ships.size());
            for (ServerSubLevel ship : ships) {
                BoundingBox3dc box = ship.boundingBox();
                if (box != null) {
                    bounds.add(new double[] {box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ()});
                }
            }
            nearBoxes = boxes.nearBounds(bounds);
        }
        return rects(level, panes, pane -> nearAny(ships, pane), boxes, nearBoxes);
    }

    /**
     * The distinct portal rectangles of the level: its registered panes, plus Earth's own gate from the portal links
     * (its panes may date from before panes were registered), as long as it is still lit.
     */
    public static List<PortalShape.Rect> rects(ServerLevel level) {
        return rects(level, pane -> true);
    }

    /**
     * {@link #rects(ServerLevel)} from the panes {@code near} keeps. Only panes in loaded chunks are read, since reading a block in an
     * unloaded chunk loads it, and a portal's frame is found once, from the first of its panes, not again from each of the others: a
     * far portal left lit (a debug scene's) cost every later tick 144 frame searches and a chunk load while any ship existed.
     */
    public static List<PortalShape.Rect> rects(ServerLevel level, java.util.function.Predicate<BlockPos> near) {
        return rects(level, level.getExistingDataOrNull(ModAttachments.PORTAL_PANES), near, null, null);
    }

    /**
     * The rects from {@code panes}, the level's, with a pane passed over at once when its box ({@code boxes}) is not among those
     * {@code nearBoxes} marks: none of the ships {@code near} asks about is near it. Null boxes test every pane; null marks with boxes, no
     * ship near any box, read none.
     */
    private static List<PortalShape.Rect> rects(ServerLevel level, @Nullable PortalPanes panes, java.util.function.Predicate<BlockPos> near,
                                                 @Nullable PaneBoxes boxes, @Nullable boolean[] nearBoxes) {
        List<PortalShape.Rect> rects = new ArrayList<>();
        Set<BlockPos> seen = new HashSet<>();
        if (panes != null && (boxes == null || nearBoxes != null)) {
            List<BlockPos> list = panes.panes();
            for (int i = 0; i < list.size(); i++) {
                BlockPos pane = list.get(i);
                if (boxes != null && !nearBoxes[boxes.boxOf(i)] || within(rects, pane) || !near.test(pane) || !level.isLoaded(pane)) {
                    continue;
                }
                Optional<PortalShape.Rect> rect = AtmosphericPortals.rectAround(level, pane);
                if (rect.isPresent() && seen.add(rect.get().bottomLeft())) {
                    rects.add(rect.get());
                }
            }
        }
        if (RuinedEarth.is(level)) {
            PortalLinks links = level.getExistingDataOrNull(ModAttachments.PORTAL_LINKS);
            if (links != null && links.gate().isPresent()) {
                PortalShape.Rect gate = links.gate().get().rect();
                BlockPos middle = gate.at(gate.width() / 2, gate.height() / 2);
                if (seen.add(gate.bottomLeft()) && near.test(middle) && level.isLoaded(middle)
                        && level.getBlockState(middle).is(com.voidreclaimer.registry.ModBlocks.ATMOSPHERIC_PORTAL.get())) {
                    rects.add(gate);
                }
            }
        }
        return rects;
    }

    /** Whether one of {@code rects} holds {@code pane}. */
    private static boolean within(List<PortalShape.Rect> rects, BlockPos pane) {
        for (PortalShape.Rect rect : rects) {
            if (rect.contains(pane)) {
                return true;
            }
        }
        return false;
    }

    /**
     * The side ({@code +1} south/east, {@code -1} north/west) the ship is about to pass to through {@code rect}, or 0
     * when it is not at the plane or not moving through it.
     */
    static int approaching(ServerSubLevel ship, PortalShape.Rect rect) {
        return approaching(ship, rect, 0.0);
    }

    /**
     * {@link #approaching(ServerSubLevel, PortalShape.Rect)}, with the ship counted as at the plane from {@code more} blocks further off:
     * the pane's own test of whether a crew member is left to its ship ({@link #leftToItsShip}) widens it by {@link #HELD_NEAR}, since a
     * body standing out ahead of the hull (on its bow's face, or a big body at the edge) reaches the pane before the hull is in reach.
     */
    static int approaching(ServerSubLevel ship, PortalShape.Rect rect, double more) {
        BoundingBox3dc bounds = ship.boundingBox();
        if (bounds == null) {
            return 0;
        }
        Vec3 base = rect.centerBottom();
        boolean acrossX = rect.axis() == Direction.Axis.X;
        double planeAt = acrossX ? base.z : base.x;
        if (!within(bounds, rect, REACH + more)) {
            return 0;
        }
        double through = speedThrough(ship, rect);
        if (Math.abs(through) < MIN_SPEED) {
            return 0;
        }
        // Still on the side it is leaving: its centre has not passed the plane yet.
        double centre = acrossX ? ship.logicalPose().position().z() : ship.logicalPose().position().x();
        if (through > 0 ? centre > planeAt + 0.5 : centre < planeAt - 0.5) {
            return 0;
        }
        return through > 0 ? 1 : -1;
    }

    /** Takes {@code ship} through {@code rect} to the other dimension, or bumps it. */
    static void cross(ServerLevel from, ServerSubLevel ship, PortalShape.Rect rect, int sign) {
        MinecraftServer server = from.getServer();
        Direction leaving = rect.normal(sign);
        List<ServerPlayer> crew = crossersOf(from, ship);
        // Everyone in no seat, and whether they hovered: a client enters the far side at rest, so they are given the ship's speed there, once the
        // ship has it. One who stood on the deck or was held to it, only where nothing pulls them down on it again (portal-standing-crew): where
        // something does, as on Earth, the deck carries them, and the ship's speed on top slid them off it as soon as the pilot braked: they keep
        // its frame alone, for a body whose thrusters hold it just over the deck (crossing-keeps-frame).
        java.util.Map<java.util.UUID, Boolean> unseated = new java.util.HashMap<>();
        for (ServerPlayer player : crew) {
            if (!player.isPassenger()) {
                unseated.put(player.getUUID(), hovers(player, ship));
            }
        }
        long now = from.getGameTime();
        // Where to: Earth's gate from anywhere else, or back out through the remembered exit.
        ServerLevel to;
        Direction arriving;
        Vec3 gateBase;
        PortalShape.Rect gate;
        // The way home from Earth, written only once the ship is sure to cross: a ship turned back leaves the old one.
        PortalLinks.Exit way = null;
        if (RuinedEarth.is(from)) {
            Optional<PortalLinks.Exit> exit = from.getData(ModAttachments.PORTAL_LINKS).exit();
            to = exit.map(PortalLinks.Exit::dimension).map(server::getLevel).orElse(server.getLevel(ModDimensions.DEEP_SPACE));
            if (to == null) {
                bump(ship, crew, now, "message.void_reclaimer.ship_portal.no_way_back");
                return;
            }
            arriving = exit.map(PortalLinks.Exit::side).orElse(Direction.SOUTH);
            gateBase = exit.map(PortalLinks.Exit::base).orElse(SpawnHandler.spawnPosition());
            gate = null;
        } else {
            to = server.getLevel(RuinedEarth.DIMENSION);
            if (to == null) {
                bump(ship, crew, now, "message.void_reclaimer.ship_portal.no_way_back");
                return;
            }
            Vec3 extents = ShipGate.worldExtents(ship.getPlot().getBoundingBox(), ship.logicalPose());
            if (!ShipGate.fits(extents, rect.axis(), rect.width(), rect.height())) {
                bump(ship, crew, now, "message.void_reclaimer.ship_portal.too_big");
                return;
            }
            int width = Math.min(PortalShape.MAX_SIZE, Math.max(PortalTravel.MIN_GATE_WIDTH, rect.width()));
            int height = Math.min(PortalShape.MAX_SIZE, Math.max(PortalTravel.MIN_GATE_HEIGHT, rect.height()));
            gate = PortalTravel.ensureGate(to, width, height);
            way = new PortalLinks.Exit(from.dimension(), rect.centerBottom(), leaving);
            arriving = Direction.SOUTH;
            gateBase = gate.centerBottom();
        }
        int delta = ShipGate.turnsBetween(leaving, arriving);
        Quaterniond turn = ShipGate.turn(delta);
        // The ship's blocks, as they are and as they will lie: turned by the ship's own nearest quarter turn plus the
        // turn between the portals, around its plot centre, in the world beyond the far gate.
        List<BlockPos> blocks = StationAssembly.blocksOf(from, ship);
        if (blocks.isEmpty()) {
            return;
        }
        // Another hull joined on by one of Simulated's own blocks (what a swivel bearing turns, a rope, a spring, a docking connector): only this
        // hull's blocks would cross, and the other would stay here for good.
        if (joinedToAnother(ship)) {
            bump(ship, crew, now, "message.void_reclaimer.ship_portal.joined");
            return;
        }
        // A clamp keeps its visitor's blocks by where they lie in this ship's plot, which the far side cannot honour.
        for (BlockPos block : blocks) {
            if (from.getBlockEntity(block) instanceof DockHolder clamp && clamp.dockedShip().isDocked()) {
                bump(ship, crew, now, "message.void_reclaimer.ship_portal.docked");
                return;
            }
        }
        // A joint the crossing would stretch, as a jump would (the same rule): a clamp or tug aboard holding something, a rock a clamp keeps
        // among them, or a clamp or tug holding this vessel. Its other end stays in this level, and the far clamp would let a kept rock go as
        // lost while the rock stayed here (known issue L115).
        if (Jumps.joined(from, ship)) {
            bump(ship, crew, now, "message.void_reclaimer.ship_portal.holding");
            return;
        }
        // What a bearing, piston or pulley aboard moves is an entity, which Sable deletes with the ship: set down first, it crosses as the
        // blocks it is made of. They may reach past the hull, so the gate's fit is asked again.
        boolean partsDown = MovingParts.setDown(from, ship) > 0;
        if (partsDown) {
            if (gate != null && !ShipGate.fits(ShipGate.worldExtents(ship.getPlot().getBoundingBox(), ship.logicalPose()), rect.axis(), rect.width(), rect.height())) {
                bump(ship, crew, now, "message.void_reclaimer.ship_portal.too_big");
                return;
            }
            blocks = StationAssembly.blocksOf(from, ship);
        }
        int turns = Math.floorMod(StationMath.quarterTurns(ship.logicalPose().orientation()) + delta, 4);
        BlockPos centreBlock = ship.getPlot().getCenterBlock();
        List<BlockPos> turned = new ArrayList<>(blocks.size());
        int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, maxY = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
        for (BlockPos block : blocks) {
            BlockPos rel = StationMath.rotateY(block.subtract(centreBlock), turns);
            turned.add(rel);
            minX = Math.min(minX, rel.getX()); maxX = Math.max(maxX, rel.getX());
            minY = Math.min(minY, rel.getY()); maxY = Math.max(maxY, rel.getY());
            minZ = Math.min(minZ, rel.getZ()); maxZ = Math.max(maxZ, rel.getZ());
        }
        // Centre the hull across the gate, lift it so its lowest block, and its crew's lowest feet, clear the gate's floor row, and set it
        // CLEARANCE blocks beyond the plane along the way it arrives. A crew member hung under the hull is set down below it (its clear
        // spot), so by the blocks alone it would land in the floor or the ground (known issue crew-under-hull-lands-in-ground).
        PortalRiders.Aboard aboard = PortalRiders.aboard(from, ship, to);
        int lowest = Math.min(Math.min(minY, lowestFeet(from, ship, crew, centreBlock)), PortalRiders.lowestFeet(ship, aboard.going(), centreBlock));
        BlockPos origin = ShipGate.landing(gateBase, arriving, CLEARANCE, minX, maxX, minZ, maxZ, lowest);
        List<BlockPos> landing = turned.stream().map(origin::offset).toList();
        boolean blocked = landing.stream().anyMatch(where -> blocked(to, where));
        ServerSubLevel lies = blocked ? null : shipInTheWay(to, landing);
        // Those put away with their chunks, nobody being near, are on no list of ships and would come back inside this one. Only their boxes are
        // known. The disk is read for them, so they are asked for once, for this spot and every other the ship could be set down at.
        net.minecraft.world.phys.AABB hull = new net.minecraft.world.phys.AABB(origin.getX() + minX, origin.getY() + minY, origin.getZ() + minZ,
                origin.getX() + maxX + 1, origin.getY() + maxY + 1, origin.getZ() + maxZ + 1);
        net.minecraft.world.phys.AABB swung = ShipGate.onceTurned(ship.getPlot().getBoundingBox(), ship.logicalPose(), turn, new Relaid(centreBlock, origin, turns));
        net.minecraft.world.phys.AABB room = LandingSpots.room(hull, swung, origin.getY() + lowest, RuinedEarth.is(to));
        // One who hovers beside the hull is set down there too, and is no part of the hull's own margin.
        room = withAboard(from, ship, aboard.going(), turn, new Relaid(centreBlock, origin, turns), room);
        room = withAboard(from, ship, crew, turn, new Relaid(centreBlock, origin, turns), room);
        net.minecraft.world.phys.AABB area = LandingSpots.area(room, arriving);
        List<net.minecraft.world.phys.AABB> stored = com.voidreclaimer.ship.StoredShips.touching(to, area);
        net.minecraft.world.phys.AABB putAway = stored.stream().filter(hull::intersects).findFirst().orElse(null);
        boolean full = blocked || lies != null || putAway != null;
        // Free as the blocks are set down, but a hull that comes askew may swing its ends into what lies beside the spot.
        // With no better spot it takes this one all the same, as nothing is lost by it: Sable pushes the two apart.
        boolean swings = !full && !hull.inflate(0.25).minmax(swung).equals(hull.inflate(0.25))
                && swingsInto(to, ShipGate.cellsOnceTurned(blocks, ship.logicalPose(), turn, new Relaid(centreBlock, origin, turns)),
                        RuinedEarth.is(to) ? origin.getY() + lowest : Integer.MIN_VALUE, swung, stored);
        // For debug portal landings alone.
        String inTheWay = blocked ? PortalLandings.blockIn(to, landing) : lies != null ? "the ship \"" + PortalLandings.name(lies) + "\" is in the way"
                : putAway != null ? "a ship put away at " + BlockPos.containing(putAway.getCenter()).toShortString() + " is in the way"
                : swings ? "once turned, its ends would swing into something" : null;
        BlockPos beside = null;
        if (full || swings) {
            List<net.minecraft.world.phys.AABB> taken = taken(to, area, stored, null);
            beside = LandingSpots.next(room, arriving, taken(to, area, stored, speedOf(ship, turn)), taken, where -> blocked(to, where));
            if (beside == null && full) {
                if (lies != null && lies.getName() != null && !lies.getName().isBlank()) {
                    bumpFor(inTheWay, ship, crew, now, "message.void_reclaimer.ship_portal.ship_there", lies.getName());
                    return;
                }
                if (!blocked && lies == null) {
                    // The far side is loaded for the next tries, which ask the blocks of the one put away. It comes back only with those joined
                    // to it, which may lie many chunks off: each is held by itself, not the country between them.
                    holdFarSide(to, putAway.minmax(hull));
                    com.voidreclaimer.ship.StoredShips.comeBackWith(to, hull).forEach(joined -> holdFarSide(to, joined));
                }
                bumpFor(inTheWay, ship, crew, now, "message.void_reclaimer.ship_portal.blocked");
                return;
            }
            if (beside != null) {
                origin = origin.offset(beside);
                swung = swung.move(beside);
                landing = turned.stream().map(origin::offset).toList();
            }
        }
        PortalLandings.landed(ship, to, origin, arriving, beside, inTheWay);
        if (way != null) {
            to.setData(ModAttachments.PORTAL_LINKS, to.getData(ModAttachments.PORTAL_LINKS).withExit(way));
        }
        // Remember the ship, then take it apart here and build it there.
        List<BlockState> states = new ArrayList<>(blocks.size());
        List<CompoundTag> tags = new ArrayList<>(blocks.size());
        for (BlockPos block : blocks) {
            states.add(from.getBlockState(block));
            BlockEntity entity = from.getBlockEntity(block);
            tags.add(entity == null ? null : entity.saveWithoutMetadata(from.registryAccess()));
            if (entity instanceof com.voidreclaimer.core.BackupCoreBlockEntity core) {
                // Its place in this plot is gone with the ship; an owner who is away has it taken off their list at login (the core lists itself again where it lands).
                com.voidreclaimer.core.BackupCores.onCoreLeft(from, block, core.owner());
            }
        }
        String name = ship.getName();
        java.util.UUID was = ship.getUniqueId();
        CompoundTag userData = ship.getUserDataTag() == null ? null : ship.getUserDataTag().copy();
        RigidBodyHandle body = RigidBodyHandle.of(ship);
        Vector3d velocity = body == null ? new Vector3d() : body.getLinearVelocity(new Vector3d());
        Vector3d spin = body == null ? new Vector3d() : body.getAngularVelocity(new Vector3d());
        Quaterniond orientation = new Quaterniond(ship.logicalPose().orientation());
        leaveTheTooBig(from, crew);
        List<Vec3> crewLocal = new ArrayList<>();
        List<BlockPos> crewHelm = new ArrayList<>();
        List<SatIn> crewSeats = new ArrayList<>();
        List<PortalCrewRecord.Member> crewRecord = new ArrayList<>();
        for (ServerPlayer player : crew) {
            // A held body's spot is where a let-go would set it, lifted clear along its up: one held on a wall or underside would
            // otherwise land with its upright box in the arrived hull (known issue held-crew-off-the-deck-crosses-into-the-hull).
            crewLocal.add(ship.logicalPose().transformPositionInverse(com.voidreclaimer.space.hold.Holds.clearSpot(player)));
            crewRecord.add(PortalCrew.before(ship, player, crewLocal.get(crewLocal.size() - 1)));
            crewHelm.add(player.getVehicle() instanceof HelmSeat seat ? seat.helmPos() : null);
            crewSeats.add(player.getVehicle() instanceof HelmSeat seat ? new SatIn(seat.atStation(), seat.flies(), seat.letGo()) : null);
            if (player.getVehicle() != null) {
                player.stopRiding();
            }
        }
        List<PortalRiders.Rider> riders = PortalRiders.letGo(from, ship, aboard.going());
        List<ServerPlayer> uplinked = com.voidreclaimer.link.BodyUplink.leftAboard(from, ship.getUniqueId(),
                home -> !RuinedEarth.is(from) && PortalTravel.tooBig(com.voidreclaimer.body.Bodies.preview(home, from.registryAccess())));
        PortalCrewRecord.Crossing record = PortalCrew.crossing(ship, from, to, turns, crewRecord);
        // Its super glue, item frames, armor stands and carts, which are entities in its plot: Sable would delete the glue and leave the others here.
        List<com.voidreclaimer.ship.AboardEntities.Carried> carried = com.voidreclaimer.ship.AboardEntities.pickUp(from, ship, centreBlock);
        SubLevelContainer.getContainer(from).removeSubLevel(ship, SubLevelRemovalReason.REMOVED);
        net.minecraft.world.level.block.Rotation rotation = StationMath.blockRotation(turns);
        for (int i = 0; i < blocks.size(); i++) {
            BlockPos where = landing.get(i);
            to.setBlock(where, states.get(i).rotate(rotation), 2);
            CompoundTag tag = tags.get(i);
            BlockEntity entity = tag == null ? null : to.getBlockEntity(where);
            if (entity != null) {
                entity.loadWithComponents(tag, to.registryAccess());
                entity.setChanged();
            }
        }
        ServerSubLevel arrived = name != null && UNASSEMBLED_FOR_TESTS.contains(name) ? null
                : SubLevelAssemblyHelper.assembleBlocks(to, landing.get(0), landing, new BoundingBox3i(origin.offset(minX, minY, minZ), origin.offset(maxX, maxY, maxZ)));
        if (arrived == null) {
            // The blocks are through and the ship here is gone, so the crew goes with the blocks: left behind, they would float where
            // their ship was, a dimension away from it. They stand on the loose hull and can assemble it again.
            VoidReclaimer.LOGGER.warn("A ship crossed the portal but could not be assembled on the far side at {}", origin);
        } else {
            if (name != null && !name.isBlank()) {
                arrived.setName(name);
            } else {
                com.voidreclaimer.ship.identity.ShipRegistry.cameBackUnnamed(to.getServer(), was, arrived.getUniqueId());
            }
            CompoundTag data = userData == null ? new CompoundTag() : userData;
            data.putLong(COOLDOWN_TAG, to.getGameTime() + COOLDOWN_TICKS);
            arrived.setUserDataTag(data);
            // Its box is empty until its first tick: worked out now, so another ship crossing in this same look sees it lie here.
            arrived.updateBoundingBox();
            Vector3d speed = turn.transform(new Vector3d(velocity));
            TURNING.put(arrived, new Settling(swung, new Vec3(speed.x, speed.y, speed.z)));
        }
        // Where the old centre block lies now: Sable puts the first block it is given at the new plot's centre. Loose, they stand in the world.
        Relaid world = new Relaid(centreBlock, origin, turns);
        Relaid plot = arrived == null ? world : new Relaid(centreBlock, arrived.getPlot().getCenterBlock().offset(origin.subtract(landing.get(0))), turns);
        if (arrived != null) {
            CompoundTag data = arrived.getUserDataTag();
            FormerShips.crossed(data, was, arrived.getUniqueId(), plot);
            arrived.setUserDataTag(data);
        }
        com.voidreclaimer.ship.AboardEntities.setDown(to, carried, plot.now(), turns);
        // The crew, to their spots on the grid-aligned hull, each looking where it looked in the ship's frame; then the exact orientation and
        // the velocity, and the crew turned with the hull (turnCrew).
        Quaterniond setDown = ShipGate.setDown(orientation, turns);
        List<PortalRiders.Landed> landed = PortalRiders.land(from, to, riders, arrived, world, plot, setDown);
        for (ServerPlayer player : uplinked) {
            com.voidreclaimer.link.BodyUplink.crossed(player, to, arrived, plot::point, plot::way);
        }
        for (int i = 0; i < crew.size(); i++) {
            ServerPlayer player = crew.get(i);
            Vec3 local = crewLocal.get(i);
            BlockPos helmPlot = crewHelm.get(i);
            Vec3 spot = world.point(local);
            FlightAttitude look = FlightAttitude.level(player.getYRot(), player.getXRot()).levelTurnedBy(setDown);
            // Told first, on its own connection, as the crossing's first turn: a flyer's client turns its roll with it (CrewTurnPayload). Not the pilot, seated again
            // just below: its view has no roll, and its new client player is not a passenger till the seat reaches it.
            if (helmPlot == null) {
                com.voidreclaimer.network.CrewTurnPayload.tell(player, setDown, true);
            }
            player.teleportTo(to, spot.x, spot.y, spot.z, look.yaw(), look.pitch());
            ServerPlayer now2 = server.getPlayerList().getPlayer(player.getUUID());
            if (now2 != null) {
                // One aboard behind the hull can be set down in the pane beyond, which sent them back alone: as any other body just through one.
                now2.setPortalCooldown();
            }
            if (arrived != null && helmPlot != null && now2 != null) {
                BlockPos helmWorld = origin.offset(StationMath.rotateY(helmPlot.subtract(centreBlock), turns));
                SatIn sat = crewSeats.get(i);
                BlockPos chair = Ships.chairNearest(to, arrived, Vec3.atCenterOf(helmWorld), sat.station());
                if (chair != null && to.getBlockEntity(chair) instanceof ShipChair seat && seat.seat(now2) && now2.getVehicle() instanceof HelmSeat on) {
                    // Whoever flew flies on.
                    on.setLetGo(sat.letGo());
                    on.fly(sat.flies() == null ? null : Ships.chairNearest(to, arrived,
                            Vec3.atCenterOf(origin.offset(StationMath.rotateY(sat.flies().subtract(centreBlock), turns))), false));
                }
            }
        }
        if (riders.stream().anyMatch(rider -> PortalRiders.isLoad(rider.entity()))) {
            PortalLoads.saveNow(from, to, riders.stream().anyMatch(rider -> rider.entity() instanceof com.voidreclaimer.railgun.CargoCrate));
        }
        if (!riders.isEmpty() || !uplinked.isEmpty()) {
            // Their crash-safe copies are on the disk before any chunk is written without them.
            com.voidreclaimer.link.Links.saveNow(server);
        }
        PortalRiders.tellStaying(from, aboard.staying(), crew);
        if (arrived == null) {
            record.settled("never settled: the far side could not assemble the ship");
            for (ServerPlayer player : crew) {
                ServerPlayer now2 = server.getPlayerList().getPlayer(player.getUUID());
                if (now2 != null) {
                    now2.displayClientMessage(Component.translatable("message.void_reclaimer.ship_portal.unassembled").withStyle(ChatFormatting.RED), false);
                }
            }
            return;
        }
        // The new body exists after Sable's next physics tick: give it its exact orientation and its velocity then, and turn its crew with it.
        Quaterniond exact = ShipGate.exact(delta, orientation, turns);
        Vector3d movingAt = turn.transform(new Vector3d(velocity));
        Vector3d spinningAt = turn.transform(new Vector3d(spin));
        SettleHold.later(server, SETTLE_TICKS, () -> {
            TURNING.remove(arrived);
            RigidBodyHandle newBody = arrived.isRemoved() ? null : RigidBodyHandle.of(arrived);
            if (newBody != null && newBody.isValid()) {
                Pose3d before = new Pose3d(arrived.logicalPose());
                newBody.teleport(new Vector3d(arrived.logicalPose().position()), exact);
                newBody.addLinearAndAngularVelocity(movingAt, spinningAt);
                turnCrew(server, to, crew, arrived.getUniqueId(), before, exact);
                Pose3d after = new Pose3d(before);
                after.orientation().set(exact);
                PortalRiders.settle(to, landed, arrived, plot, before, after, turn, movingAt, spinningAt);
                for (int i = 0; i < crew.size(); i++) {
                    ServerPlayer now2 = server.getPlayerList().getPlayer(crew.get(i).getUUID());
                    Boolean hovered = now2 == null ? null : unseated.get(now2.getUUID());
                    if (hovered != null && now2.level() == to) {
                        var place = new com.voidreclaimer.ship.motion.RejoinPlace.Place(plot.point(crewLocal.get(i)),
                                com.voidreclaimer.ship.motion.ShipKinematics.lookInHull(now2.getLookAngle(), exact));
                        if (hovered || com.voidreclaimer.space.ZeroGravity.isZeroG(now2)) {
                            com.voidreclaimer.ship.motion.RejoinPlace.afterCrossing(now2, arrived.getUniqueId(), place);
                        } else {
                            com.voidreclaimer.ship.motion.RejoinPlace.frameAfterCrossing(now2, arrived.getUniqueId(), place);
                        }
                    }
                }
                PortalCrew.settled(server, to, record, crew, arrived, after, turns);
            } else {
                record.settled("never settled: the arrived ship was gone before the settle");
            }
        });
        for (ServerPlayer player : crew) {
            ServerPlayer now2 = server.getPlayerList().getPlayer(player.getUUID());
            if (now2 != null) {
                now2.displayClientMessage(Component.translatable(partsDown ? "message.void_reclaimer.ship_portal.crossed_parts_down"
                        : "message.void_reclaimer.ship_portal.crossed").withStyle(ChatFormatting.AQUA), true);
            }
        }
    }

    /**
     * The lowest feet of {@code crew} that will go across, in whole blocks from {@code ship}'s centre block (as its blocks' offsets are): each
     * at the spot it is set down by ({@link com.voidreclaimer.space.hold.Holds#clearSpot}), those too big for the portal left out;
     * {@link Integer#MAX_VALUE} for none.
     */
    static int lowestFeet(ServerLevel from, ServerSubLevel ship, List<ServerPlayer> crew, BlockPos centreBlock) {
        int lowest = Integer.MAX_VALUE;
        for (ServerPlayer player : crew) {
            if (!PortalTravel.staysInOrbit(from, player)) {
                Vec3 local = ship.logicalPose().transformPositionInverse(com.voidreclaimer.space.hold.Holds.clearSpot(player));
                lowest = Math.min(lowest, (int) Math.floor(local.y - centreBlock.getY()));
            }
        }
        return lowest;
    }

    /**
     * Turns an arrived ship's crew with its hull as the hull is turned from {@code before} to its exact orientation {@code exact}, about the
     * same middle: the crew was set down by the grid-aligned hull and let go by the crossing's teleport, so nothing else carries it, and a
     * body held on the stern wall of a ship pitched 20° had the hull turn back into it or away from it (known issue
     * held-crew-tilted-ship-turned-after). Each keeps its spot in the ship's frame and its speed, and its view turns with the hull, its
     * pitch and roll too, so it still looks at what it looked at aboard (the owner's answer n1201d-tilted-crew-look, 2026-12-01; it kept
     * its look in the world before). By a teleport relative to where it is, as a jump moves its riders, sent on its own connection (a LAN
     * guest's too): its client adds the turn to its own look, so any look it moved since is kept, and one free to fly is told the turn
     * just before ({@link com.voidreclaimer.network.CrewTurnPayload}, not the crossing's first), so a flyer on thrusters turns its roll with
     * it (idea n1201f-flyer-roll-crossing) if it took the set-down's turn too. One seated at the Helm has its view turned alone, its seat taking it along,
     * and is told nothing: its view has no roll, and after a set-down its client's new player may not sit yet. One held again by then in {@code ship}'s frame (out in deep space, when this task was held
     * up) is not moved: its hold keeps its feet in the ship's frame already (a world teleport of a held body would break {@code space/hold}'s
     * rule), and its own client is told {@code before}'s orientation, by which its hold, if its mouse has not turned a look into it, takes
     * the view it has as its look, so the hold carries its view through the turn ({@code Holds.lookAlong}, idea n1201f-reheld-crew-look).
     * Left alone: one no longer the same living player in {@code level} (died, respawned or gone), which a turn about the
     * hull's middle could throw far; and any other the jump's own rule leaves alone ({@link Jumps#movable}: a spectator, one riding
     * anything but a Helm's seat). Public for its GameTest.
     */
    public static void turnCrew(MinecraftServer server, ServerLevel level, List<ServerPlayer> crew, java.util.UUID ship, Pose3dc before,
            Quaterniondc exact) {
        Pose3d after = new Pose3d(before);
        after.orientation().set(exact);
        Quaterniond turning = ShipGate.between(before.orientation(), exact);
        for (ServerPlayer player : crew) {
            if (server.getPlayerList().getPlayer(player.getUUID()) != player || player.level() != level) {
                continue;
            }
            boolean moves = Jumps.movable(player);
            if (!moves && player.isAlive() && com.voidreclaimer.space.hold.Holds.lookAlong(player, ship, before)) {
                continue;
            }
            if (!moves && !(player.isAlive() && player.getVehicle() instanceof HelmSeat)) {
                continue;
            }
            Vec3 at = moves ? after.transformPosition(before.transformPositionInverse(player.position())) : player.position();
            FlightAttitude look = FlightAttitude.level(player.getYRot(), player.getXRot()).levelTurnedBy(turning);
            if (moves) {
                // Only one free to fly: a pilot's view has no roll, and its client may not know yet it sits (CrewTurnPayload).
                com.voidreclaimer.network.CrewTurnPayload.tell(player, turning, false);
            }
            player.connection.teleport(at.x, at.y, at.z, look.yaw(), look.pitch(), EnumSet.allOf(RelativeMovement.class));
        }
    }

    /**
     * How far from a ship's blocks, in blocks, a body held in its frame still stands on it as crew: past a jump off the deck, far short of a
     * Gravity Generator's field, which holds bodies in the ship's frame up to 64 blocks out (the review of 2026-11-29).
     */
    static final double HELD_NEAR = 2.0;

    /**
     * The players standing on, seated at or held on {@code ship}: Sable never tracks a held body (Mag Boots or a Gravity Generator's field,
     * {@code space/hold}), so one held standing on the deck is crew by its hold, or the ship would cross and leave it behind (known issue
     * crew-ahead-crosses-alone, seen in the test client on 2026-11-29); only one held within {@link #HELD_NEAR} of the ship's blocks, since a
     * field holds bodies in the frame far off the hull, which a crossing would set down off the arrived hull, in the ground or the gate.
     */
    public static List<ServerPlayer> crewOf(ServerLevel level, ServerSubLevel ship) {
        List<ServerPlayer> crew = new ArrayList<>();
        for (ServerPlayer player : level.players()) {
            boolean seated = player.getVehicle() instanceof HelmSeat seat && Ships.shipAt(level, seat.helmPos()) == ship;
            boolean standing = Sable.HELPER.getTrackingOrVehicleSubLevel(player) == ship;
            if (seated || standing || heldOn(player, ship)) {
                crew.add(player);
            }
        }
        return crew;
    }

    /**
     * Who crosses a portal with {@code ship}: its crew ({@link #crewOf}) and those who hover aboard ({@link #hovers}). A Drone has no legs to
     * stand with, so a passenger mostly floats a hand over the deck, where Sable counts them on nothing: the ship crossed and left them
     * behind (hover-crew-crosses, the two-player run of 2026-12-24).
     */
    public static List<ServerPlayer> crossersOf(ServerLevel level, ServerSubLevel ship) {
        List<ServerPlayer> crossers = crewOf(level, ship);
        for (ServerPlayer player : level.players()) {
            if (hovers(player, ship)) {
                crossers.add(player);
            }
        }
        return crossers;
    }

    /**
     * Whether {@code player} hovers aboard {@code ship}: flying in its frame (the ship they were last on, {@code ShipFrame}) within
     * {@link #HELD_NEAR} of its blocks, seated nowhere, held to nothing, tracked to nothing by Sable and not standing on the world's own
     * ground. A logout counts the same player as aboard ({@code CrewAway}); one flying further round the ship, or by a ship that merely passes, is not.
     */
    static boolean hovers(ServerPlayer player, ServerSubLevel ship) {
        return player.isAlive() && !player.isSpectator() && !player.isPassenger() && com.voidreclaimer.space.hold.Holds.of(player) == null
                && Sable.HELPER.getTrackingOrVehicleSubLevel(player) == null && com.voidreclaimer.flight.ShipFrame.ship(player) == ship
                && offBlocks(player, ship) <= HELD_NEAR && !standsOnTheWorld(player);
    }

    /** Whether {@code player} stands on a block of the world, not of a ship: one who stepped off beside a parked ship keeps its frame a while. */
    private static boolean standsOnTheWorld(ServerPlayer player) {
        if (!player.onGround()) {
            return false;
        }
        net.minecraft.world.phys.AABB feet = player.getBoundingBox();
        net.minecraft.world.phys.AABB under = new net.minecraft.world.phys.AABB(feet.minX, feet.minY - 0.1, feet.minZ, feet.maxX, feet.minY, feet.maxZ);
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(under.minX, under.minY, under.minZ), BlockPos.containing(under.maxX, under.maxY, under.maxZ))) {
            for (net.minecraft.world.phys.AABB part : player.level().getBlockState(pos).getCollisionShape(player.level(), pos).toAabbs()) {
                if (part.move(pos).intersects(under)) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * Whether {@code entity} is held in {@code ship}'s frame within {@link #HELD_NEAR} of its blocks, measured in the ship's own frame: its
     * box carried into the ship's coordinates (the box round its corners there) against the box of the ship's blocks. Not the ship's world
     * box, which is loose round a turned ship (a 12-long hull at 45° reaches 2 to 4 blocks past its blocks at the corners), so a body a field
     * held in such a corner counted as crew (known issue held-crew-turned-ship-loose-box).
     */
    static boolean heldOn(net.minecraft.world.entity.Entity entity, ServerSubLevel ship) {
        com.voidreclaimer.space.hold.Hold hold = com.voidreclaimer.space.hold.Holds.of(entity);
        if (hold == null || !ship.getUniqueId().equals(hold.ship)) {
            return false;
        }
        dev.ryanhcode.sable.companion.math.BoundingBox3ic blocks = ship.getPlot().getBoundingBox();
        if (blocks == null) {
            return false;
        }
        net.minecraft.world.phys.AABB local = inShip(entity.getBoundingBox(), ship);
        return local.intersects(blocks.minX() - HELD_NEAR, blocks.minY() - HELD_NEAR, blocks.minZ() - HELD_NEAR,
                blocks.maxX() + 1.0 + HELD_NEAR, blocks.maxY() + 1.0 + HELD_NEAR, blocks.maxZ() + 1.0 + HELD_NEAR);
    }

    /** {@code box} in {@code ship}'s own coordinates: the box round its eight corners, each carried there by the ship's pose. */
    static net.minecraft.world.phys.AABB inShip(net.minecraft.world.phys.AABB box, ServerSubLevel ship) {
        double minX = Double.POSITIVE_INFINITY, minY = Double.POSITIVE_INFINITY, minZ = Double.POSITIVE_INFINITY;
        double maxX = Double.NEGATIVE_INFINITY, maxY = Double.NEGATIVE_INFINITY, maxZ = Double.NEGATIVE_INFINITY;
        for (int corner = 0; corner < 8; corner++) {
            Vec3 at = ship.logicalPose().transformPositionInverse(new Vec3((corner & 1) == 0 ? box.minX : box.maxX,
                    (corner & 2) == 0 ? box.minY : box.maxY, (corner & 4) == 0 ? box.minZ : box.maxZ));
            minX = Math.min(minX, at.x); minY = Math.min(minY, at.y); minZ = Math.min(minZ, at.z);
            maxX = Math.max(maxX, at.x); maxY = Math.max(maxY, at.y); maxZ = Math.max(maxZ, at.z);
        }
        return new net.minecraft.world.phys.AABB(minX, minY, minZ, maxX, maxY, maxZ);
    }

    /**
     * Whether the pane at {@code pane} leaves {@code entity} to the vessel it is aboard rather than sending it on alone: a player that is
     * crew of a ship ({@link #crossersOf}: seated, standing, held or hovering on it) passing through this very portal now, as a crossing would take it
     * (moving through the plane, its middle not past it, no cooldown; at the plane from {@link #HELD_NEAR} further off than a crossing counts
     * it, as a body can stand out ahead of the hull). One standing ahead of its ship's middle reaches the pane before the ship crosses, and
     * was sent alone to the far side of Earth, 500 blocks from where its ship came out (known issue crew-ahead-crosses-alone). Anyone else
     * goes through by itself as before: a body on a ship parked in the pane, one held to the world's blocks or floating free, an animal or an
     * item aboard no ship. A Helper Drone, or a loose thing, that goes with its ship ({@link PortalRiders}) is left to it the same way.
     * <p>
     * The crew of a ship a portal turned back is left to it too, for as long as the ship cools down ({@link #turnedBack}): such a ship keeps its
     * way and drifts on through the pane, and the pane sent whoever was aboard to the far side without it (2026-12-24, portal-crew-stays). So is
     * the crew of any ship that moves while it lies in the opening: a long or slow one is still in the pane once it has cooled down.
     */
    public static boolean leftToItsShip(ServerLevel level, BlockPos pane, net.minecraft.world.entity.Entity entity) {
        boolean loose = entity instanceof com.voidreclaimer.helper.HelperDrone || PortalRiders.isLoad(entity);
        if (!loose && !(entity instanceof ServerPlayer)) {
            return false;
        }
        // Most bodies in a pane are on no ship: they are told so before the portal's frame is walked.
        List<ServerSubLevel> ships = loose ? shipsUnder(level, entity) : aboard(level, (ServerPlayer) entity);
        if (ships.isEmpty()) {
            return false;
        }
        Optional<PortalShape.Rect> rect = AtmosphericPortals.rectAround(level, pane);
        if (rect.isEmpty()) {
            return false;
        }
        long now = level.getGameTime();
        for (ServerSubLevel ship : ships) {
            if (keepsItsCrew(ship, rect.get(), now)
                    && (loose ? !PortalRiders.stays(level, entity) : crossersOf(level, ship).contains(entity))) {
                return true;
            }
        }
        return false;
    }

    /** The ships {@code entity}, a Helper Drone or a loose thing, is aboard ({@link PortalRiders#on}). */
    private static List<ServerSubLevel> shipsUnder(ServerLevel level, net.minecraft.world.entity.Entity entity) {
        ServerSubLevelContainer container = SubLevelContainer.getContainer(level);
        return container == null ? List.of() : container.getAllSubLevels().stream()
                .filter(ship -> !ship.isRemoved() && ship.boundingBox() != null && PortalRiders.on(entity, ship)).toList();
    }

    /** How far in {@link #blocksInside} pulls each face of a box: vanilla's own inset in {@code Entity.checkInsideBlocks}. */
    static final double INSIDE_INSET = 1.0E-7;

    /**
     * The first and last block {@code box} is inside, as vanilla's {@code Entity.checkInsideBlocks} finds them before it calls a block's
     * {@code entityInside} (the pane's crossing): each face pulled in by {@link #INSIDE_INSET}, so a block the box only touches at a face is
     * left out. {@link #whyLines} reads its pane through this, so it says what the pane will do (known issue {@code flyer-look}).
     */
    static BlockPos[] blocksInside(net.minecraft.world.phys.AABB box) {
        return new BlockPos[] {
                BlockPos.containing(box.minX + INSIDE_INSET, box.minY + INSIDE_INSET, box.minZ + INSIDE_INSET),
                BlockPos.containing(box.maxX - INSIDE_INSET, box.maxY - INSIDE_INSET, box.maxZ - INSIDE_INSET)};
    }

    /** How far off a player {@link #whyLines} looks for lit portals, in blocks. */
    static final double WHY_RANGE = 128.0;

    /**
     * {@code debug portal why}: what decides whether {@code player} crosses an Atmospheric Portal with a ship or alone, read only (the
     * reviewer's idea of 2026-11-29, from {@code crew-crosses-with-ship}): each ship it may be crew of and by which way (its seat, Sable's
     * tracking, a hold and how far off the ship's blocks), whether it is crew and too big for the portal, and for each lit portal within
     * {@link #WHY_RANGE} blocks how far that ship is off the portal's plane and how fast it moves through it, whether a crossing would take
     * it now, whether the pane would leave the player to it, and the ship's cooldown; then the pane the player stands in, if any.
     */
    public static List<String> whyLines(ServerLevel level, ServerPlayer player) {
        List<String> lines = new ArrayList<>();
        String who = player.getGameProfile().getName();
        List<ServerSubLevel> ships = aboard(level, player);
        if (PortalTravel.staysInOrbit(level, player)) {
            lines.add(who + ": too big for the portal: it stays in orbit, and a crossing leaves it behind");
        }
        if (ships.isEmpty()) {
            lines.add(who + ": aboard no ship: a pane sends it alone");
        }
        long now = level.getGameTime();
        List<PortalShape.Rect> near = rects(level).stream()
                .filter(rect -> rect.centerBottom().distanceTo(player.position()) <= WHY_RANGE).toList();
        for (ServerSubLevel ship : ships) {
            String name = ship.getName() == null || ship.getName().isBlank() ? "a ship with no name" : ship.getName();
            List<String> ways = new ArrayList<>();
            if (player.getVehicle() instanceof HelmSeat seat && Ships.shipAt(level, seat.helmPos()) == ship) {
                ways.add("seated at its Helm");
            }
            if (Sable.HELPER.getTrackingOrVehicleSubLevel(player) == ship) {
                ways.add("standing on it (Sable tracks it)");
            }
            com.voidreclaimer.space.hold.Hold hold = com.voidreclaimer.space.hold.Holds.of(player);
            if (hold != null && ship.getUniqueId().equals(hold.ship)) {
                ways.add(String.format(java.util.Locale.ROOT, "held in its frame, %.1f off its blocks (crew within %.1f on each axis)", offBlocks(player, ship), HELD_NEAR));
            }
            if (hovers(player, ship)) {
                ways.add(String.format(java.util.Locale.ROOT, "hovering in its frame, %.1f off its blocks (crew within %.1f)", offBlocks(player, ship), HELD_NEAR));
            }
            boolean crew = crossersOf(level, ship).contains(player);
            lines.add(who + ": aboard " + name + ", " + String.join(", ", ways) + ": " + (crew ? "crew" : "not crew"));
            if (near.isEmpty()) {
                lines.add(String.format(java.util.Locale.ROOT, "  no lit portal within %.0f blocks", WHY_RANGE));
            }
            for (PortalShape.Rect rect : near) {
                Vec3 base = rect.centerBottom();
                double through = speedThrough(ship, rect);
                long cooldown = cooldownLeft(ship, now);
                lines.add(String.format(java.util.Locale.ROOT,
                        "  portal at %d %d %d (%d by %d): the ship is %.1f off its plane, moving %.2f b/s through it; a crossing takes it now: %s (within %.1f);"
                                + " the pane leaves %s to it: %s (within %.1f); cooldown %s",
                        (int) Math.floor(base.x), (int) Math.floor(base.y), (int) Math.floor(base.z), rect.width(), rect.height(), offPlane(ship, rect), through,
                        approaching(ship, rect) != 0 && cooldown == 0 ? "yes" : "no", REACH, who,
                        crew && keepsItsCrew(ship, rect, now) ? turnedBack(ship, now) ? "yes, just turned back" : "yes" : "no", REACH + HELD_NEAR,
                        cooldown == 0 ? "none" : String.format(java.util.Locale.ROOT, "%.1f s", cooldown / 20.0)));
            }
        }
        BlockPos[] inside = blocksInside(player.getBoundingBox());
        for (BlockPos at : BlockPos.betweenClosed(inside[0], inside[1])) {
            if (level.getBlockState(at).is(com.voidreclaimer.registry.ModBlocks.ATMOSPHERIC_PORTAL.get())) {
                lines.add("  in the pane at " + at.toShortString() + ": " + (leftToItsShip(level, at, player) ? "left to its ship" : "sent on alone"));
                break;
            }
        }
        return lines;
    }

    /** The loose Helper Drones aboard {@code ship}, on the portal's own reach ({@link PortalRiders#droneNear}): a jump takes the same ones. */
    public static List<net.minecraft.world.entity.Entity> dronesAboard(ServerLevel level, ServerSubLevel ship, net.minecraft.world.phys.AABB hull) {
        return com.voidreclaimer.ship.jump.Jumps.looseIn(level, ship, hull.inflate(PortalRiders.LOOK),
                entity -> entity instanceof com.voidreclaimer.helper.HelperDrone && offBlocks(entity, ship) <= PortalRiders.droneNear());
    }

    /**
     * How far {@code entity}'s box is outside the box of {@code ship}'s blocks along the axis it is farthest out on, in the ship's own frame
     * as {@link #heldOn} measures it (axis by axis): 0 inside or touching it.
     */
    static double offBlocks(net.minecraft.world.entity.Entity entity, ServerSubLevel ship) {
        dev.ryanhcode.sable.companion.math.BoundingBox3ic blocks = ship.getPlot().getBoundingBox();
        if (blocks == null) {
            return Double.POSITIVE_INFINITY;
        }
        net.minecraft.world.phys.AABB box = inShip(entity.getBoundingBox(), ship);
        double dx = Math.max(0, Math.max(blocks.minX() - box.maxX, box.minX - (blocks.maxX() + 1.0)));
        double dy = Math.max(0, Math.max(blocks.minY() - box.maxY, box.minY - (blocks.maxY() + 1.0)));
        double dz = Math.max(0, Math.max(blocks.minZ() - box.maxZ, box.minZ - (blocks.maxZ() + 1.0)));
        return Math.max(dx, Math.max(dy, dz));
    }

    /** How far {@code ship}'s world box is off {@code rect}'s plane, along the plane's normal: 0 where it reaches across it. */
    static double offPlane(ServerSubLevel ship, PortalShape.Rect rect) {
        BoundingBox3dc bounds = ship.boundingBox();
        if (bounds == null) {
            return Double.POSITIVE_INFINITY;
        }
        boolean acrossX = rect.axis() == Direction.Axis.X;
        double planeAt = acrossX ? rect.centerBottom().z : rect.centerBottom().x;
        double min = acrossX ? bounds.minZ() : bounds.minX(), max = acrossX ? bounds.maxZ() : bounds.maxX();
        return planeAt < min ? min - planeAt : planeAt > max ? planeAt - max : 0.0;
    }

    /** The ships {@code player} may be crew of: the one its seat's Helm is on, the one Sable tracks it on, the one whose frame holds it and the one it hovers on. */
    private static List<ServerSubLevel> aboard(ServerLevel level, ServerPlayer player) {
        List<ServerSubLevel> ships = new ArrayList<>(3);
        if (player.getVehicle() instanceof HelmSeat seat && Ships.shipAt(level, seat.helmPos()) instanceof ServerSubLevel seated) {
            ships.add(seated);
        }
        if (Sable.HELPER.getTrackingOrVehicleSubLevel(player) instanceof ServerSubLevel tracked && !ships.contains(tracked)) {
            ships.add(tracked);
        }
        com.voidreclaimer.space.hold.Hold hold = com.voidreclaimer.space.hold.Holds.of(player);
        if (hold != null && com.voidreclaimer.space.hold.Holds.ship(level, hold.ship) instanceof ServerSubLevel held && !ships.contains(held)) {
            ships.add(held);
        }
        if (com.voidreclaimer.flight.ShipFrame.ship(player) instanceof ServerSubLevel flown && !ships.contains(flown) && hovers(player, flown)) {
            ships.add(flown);
        }
        return ships;
    }

    /**
     * Takes out of {@code crew} each body too big for the portal ({@link PortalTravel#staysInOrbit}: a Colossus stays in orbit),
     * telling it the vessel went without it: a big body parked on a hull that fits the gate stays behind, as it did before a held body counted
     * as crew (the review of 2026-11-29). Not in the pane's own words, which send it down aboard a vessel, and in the chat, since the pane it
     * may be left floating in writes those on the action bar every tick (portal-words).
     */
    public static void leaveTheTooBig(ServerLevel from, List<ServerPlayer> crew) {
        crew.removeIf(player -> {
            boolean stays = PortalTravel.staysInOrbit(from, player);
            if (stays) {
                player.displayClientMessage(Component.translatable("message.void_reclaimer.ship_portal.left_behind").withStyle(ChatFormatting.RED), false);
            }
            return stays;
        });
    }

    /**
     * Whether the pane of {@code rect} leaves who is aboard {@code ship} to it now: it is passing through, a portal has just turned it back, or
     * it moves through the opening, or is within {@link #HELD_NEAR} of doing so: a long or slow one still is when its cooldown is over, and a
     * body at its very stern is in the pane a little longer than the hull is.
     */
    private static boolean keepsItsCrew(ServerSubLevel ship, PortalShape.Rect rect, long now) {
        return turnedBack(ship, now) || approaching(ship, rect, HELD_NEAR) != 0 && !coolingDown(ship, now)
                || Math.abs(speedThrough(ship, rect)) >= MIN_SPEED && ship.boundingBox() != null && within(ship.boundingBox(), rect, HELD_NEAR);
    }

    /** Whether a hull's box lies over the opening of {@code rect}, its plane within {@code margin} of the box. */
    private static boolean within(BoundingBox3dc bounds, PortalShape.Rect rect, double margin) {
        Vec3 base = rect.centerBottom();
        boolean acrossX = rect.axis() == Direction.Axis.X;
        double planeAt = acrossX ? base.z : base.x, middle = acrossX ? base.x : base.z, half = rect.width() / 2.0;
        double acrossMin = acrossX ? bounds.minX() : bounds.minZ(), acrossMax = acrossX ? bounds.maxX() : bounds.maxZ();
        double normalMin = acrossX ? bounds.minZ() : bounds.minX(), normalMax = acrossX ? bounds.maxZ() : bounds.maxX();
        return acrossMax > middle - half && acrossMin < middle + half && bounds.maxY() > base.y && bounds.minY() < base.y + rect.height()
                && normalMax > planeAt - margin && normalMin < planeAt + margin;
    }

    /** How fast {@code ship} moves through the plane of {@code rect}, in blocks a second, with its sign; 0 with no body to ask. */
    private static double speedThrough(ServerSubLevel ship, PortalShape.Rect rect) {
        RigidBodyHandle body = RigidBodyHandle.of(ship);
        if (body == null || !body.isValid()) {
            return 0.0;
        }
        Vector3d velocity = body.getLinearVelocity(new Vector3d());
        return rect.axis() == Direction.Axis.X ? velocity.z : velocity.x;
    }

    /** Whether a portal turned {@code ship} back within the last {@link #COOLDOWN_TICKS}. */
    private static boolean turnedBack(ServerSubLevel ship, long now) {
        CompoundTag data = ship.getUserDataTag();
        return data != null && left(data.getLong(TURNED_BACK_TAG), now) > 0;
    }

    static boolean coolingDown(ServerSubLevel ship, long now) {
        return cooldownLeft(ship, now) > 0;
    }

    /** Ticks until a portal takes {@code ship} again: 0 for now. */
    private static long cooldownLeft(ServerSubLevel ship, long now) {
        CompoundTag data = ship.getUserDataTag();
        return data == null ? 0 : left(data.getLong(COOLDOWN_TAG), now);
    }

    /**
     * Ticks from {@code now} to {@code until}, a time a ship keeps in its own save; 0 once it is over, or when it is further off than any
     * cooldown lasts. The ship's save can be newer than the world's clock after a crash, which then starts again from before it was set: the
     * ship flew through the gate for minutes and was not taken (portal-cooldown-clock, the two-player run of 2026-12-24).
     */
    static long left(long until, long now) {
        long left = until - now;
        return left > COOLDOWN_TICKS ? 0 : Math.max(0, left);
    }

    /** Whether a block aboard {@code ship} or aboard a hull joined to it says another hull hangs on it (Sable's chain, which holds the ship too). */
    private static boolean joinedToAnother(ServerSubLevel ship) {
        return dev.ryanhcode.sable.api.SubLevelHelper.getConnectedChain(ship).stream().anyMatch(other -> other != ship);
    }

    /** Whether a block of {@code to}, or the end of the world up or down, keeps a hull from being set down over {@code where}. */
    public static boolean blocked(ServerLevel to, BlockPos where) {
        BlockState there = to.getBlockState(where);
        return !there.isAir() && !there.canBeReplaced() || to.isOutsideBuildHeight(where);
    }

    /**
     * Whether a hull that swings into {@code cells} meets a block there from the row {@code floor} up (the ground a pitched one dips into is
     * under every spot alike), a loaded ship's block, or the box of one put away.
     */
    private static boolean swingsInto(ServerLevel to, java.util.Set<BlockPos> cells, int floor, net.minecraft.world.phys.AABB swung, List<net.minecraft.world.phys.AABB> stored) {
        return stored.stream().anyMatch(swung::intersects) || cells.stream().anyMatch(cell -> cell.getY() >= floor && blocked(to, cell))
                || shipInTheWay(to, List.copyOf(cells)) != null;
    }

    /**
     * What a ship is not set down on beside its own landing spot, besides blocks: {@code stored}, the vessels put away in {@code area}, the
     * loaded ones there, by their boxes and by those they are about to swing into ({@link #TURNING}), and whoever stands there, as the crew of the ship in the way may.
     * For a ship set down at the speed {@code own}, with where the loaded ones come next ({@link LandingSpots#along}); null leaves that out.
     */
    private static List<net.minecraft.world.phys.AABB> taken(ServerLevel to, net.minecraft.world.phys.AABB area, List<net.minecraft.world.phys.AABB> stored,
            @Nullable Vec3 own) {
        List<net.minecraft.world.phys.AABB> taken = new ArrayList<>(stored);
        ServerSubLevelContainer container = SubLevelContainer.getContainer(to);
        if (container != null) {
            for (ServerSubLevel other : container.getAllSubLevels()) {
                var box = other.isRemoved() ? null : other.boundingBox();
                Settling settling = TURNING.get(other);
                Vec3 speed = own == null || box == null ? null : settling != null ? settling.speed() : speedOf(other, new Quaterniond());
                if (box != null) {
                    var lies = new net.minecraft.world.phys.AABB(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ());
                    taken.add(speed == null ? lies : LandingSpots.along(lies, speed, own));
                }
                if (settling != null) {
                    taken.add(speed == null ? settling.swung() : LandingSpots.along(settling.swung(), speed, own));
                }
            }
        }
        to.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, area).forEach(one -> taken.add(one.getBoundingBox()));
        return taken;
    }

    /** The speed of {@code ship}, blocks a second, turned by {@code turn}. */
    private static Vec3 speedOf(ServerSubLevel ship, Quaterniondc turn) {
        RigidBodyHandle body = RigidBodyHandle.of(ship);
        Vector3d speed = body == null || !body.isValid() ? new Vector3d() : turn.transform(body.getLinearVelocity(new Vector3d()));
        return new Vec3(speed.x, speed.y, speed.z);
    }

    /** {@code room} with the boxes of those of {@code aboard} that go along, as the hull is laid down at {@code laid} and then swings ({@link ShipGate#withOne}). */
    private static net.minecraft.world.phys.AABB withAboard(ServerLevel from, ServerSubLevel ship, List<? extends net.minecraft.world.entity.Entity> aboard,
            Quaterniondc turn, Relaid laid, net.minecraft.world.phys.AABB room) {
        for (var one : aboard) {
            if (!(one instanceof ServerPlayer player) || !PortalTravel.staysInOrbit(from, player)) {
                room = ShipGate.withOne(room, one.getDimensions(one.getPose()), com.voidreclaimer.space.hold.Holds.clearSpot(one), ship.logicalPose(), turn, laid);
            }
        }
        return room;
    }

    /**
     * The loaded ship in {@code to} with a block in one of {@code cells}, or null: a ship is no block of the world, so one still lying where it came
     * out was not seen, and the next was put together inside it (portal-ship-in-the-way). Its blocks are asked, not its box, which is loose
     * round a turned ship.
     */
    @Nullable
    private static ServerSubLevel shipInTheWay(ServerLevel to, List<BlockPos> cells) {
        ServerSubLevelContainer container = SubLevelContainer.getContainer(to);
        if (container == null || cells.isEmpty()) {
            return null;
        }
        for (ServerSubLevel other : container.getAllSubLevels()) {
            var box = other.isRemoved() ? null : other.boundingBox();
            if (box == null) {
                continue;
            }
            for (BlockPos cell : cells) {
                if (cell.getX() + 1 > box.minX() && cell.getX() < box.maxX() && cell.getY() + 1 > box.minY() && cell.getY() < box.maxY()
                        && cell.getZ() + 1 > box.minZ() && cell.getZ() < box.maxZ() && hasBlockIn(to, other, cell)) {
                    return other;
                }
            }
        }
        return null;
    }

    /** Whether a block of {@code ship} is at the middle of the world's {@code cell}, or near one of its corners, as the ship may be turned. */
    private static boolean hasBlockIn(ServerLevel level, ServerSubLevel ship, BlockPos cell) {
        Vec3 middle = Vec3.atCenterOf(cell);
        for (int i = -1; i < 8; i++) {
            Vec3 point = i < 0 ? middle : middle.add((i & 1) == 0 ? -0.4 : 0.4, (i & 2) == 0 ? -0.4 : 0.4, (i & 4) == 0 ? -0.4 : 0.4);
            if (!level.getBlockState(BlockPos.containing(ship.logicalPose().transformPositionInverse(point))).isAir()) {
                return true;
            }
        }
        return false;
    }

    /**
     * Keeps the far side loaded round {@code box} for {@link #FAR_SIDE}'s ticks: every chunk under it ticks, or Sable leaves the vessel there
     * put away. A box wider than {@link #MOST_FAR_CHUNKS} each way is held to that.
     */
    private static void holdFarSide(ServerLevel to, net.minecraft.world.phys.AABB box) {
        ChunkPos middle = new ChunkPos(BlockPos.containing(box.getCenter()));
        int reach = 0;
        for (double x : new double[] {box.minX, box.maxX}) {
            for (double z : new double[] {box.minZ, box.maxZ}) {
                reach = Math.max(reach, middle.getChessboardDistance(new ChunkPos(BlockPos.containing(x, 0.0, z))));
            }
        }
        // A region ticket's outermost ring is loaded and does not tick, and the one inside it ticks no entities.
        to.getChunkSource().addRegionTicket(FAR_SIDE, middle, Math.min(reach + 2, MOST_FAR_CHUNKS), middle);
    }

    private static void bump(ServerSubLevel ship, List<ServerPlayer> crew, long now, String message, Object... with) {
        bumpFor(null, ship, crew, now, message, with);
    }

    /** {@code why}: what the message leaves out, for {@code debug portal landings}, or null. */
    private static void bumpFor(@Nullable String why, ServerSubLevel ship, List<ServerPlayer> crew, long now, String message, Object... with) {
        PortalLandings.turnedBack(ship, Component.translatable(message, with).getString(), why);
        CompoundTag data = ship.getUserDataTag() == null ? new CompoundTag() : ship.getUserDataTag();
        data.putLong(COOLDOWN_TAG, now + COOLDOWN_TICKS);
        data.putLong(TURNED_BACK_TAG, now + COOLDOWN_TICKS);
        ship.setUserDataTag(data);
        for (ServerPlayer player : crew) {
            player.displayClientMessage(Component.translatable(message, with).withStyle(ChatFormatting.RED), true);
        }
    }

    @Nullable
    static ServerLevel earth(MinecraftServer server) {
        return server.getLevel(RuinedEarth.DIMENSION);
    }
}
