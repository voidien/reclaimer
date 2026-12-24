package com.voidreclaimer.body;

import com.voidreclaimer.api.VoidReclaimerRegistries;
import com.voidreclaimer.api.body.Chassis;
import com.voidreclaimer.api.body.SizeClass;
import com.voidreclaimer.api.event.BodyCollisionEvent;
import com.voidreclaimer.link.BodyHost;
import dev.ryanhcode.sable.companion.SableCompanion;
import dev.ryanhcode.sable.companion.SubLevelAccess;
import dev.ryanhcode.sable.companion.math.BoundingBox3d;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.SectionPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.common.NeoForge;
import org.joml.Vector3d;
import org.joml.Vector3dc;

/**
 * Big bodies against blocks and ships: the move a body's hit boxes allow, for flight. A body with no boxes counts as its vanilla box, and
 * only big bodies can stop it here, as vanilla stops it at the rest. The vanilla box still runs afterwards, for everything else that reads it.
 */
public final class BoxCollision {
    private static final double MARGIN = 1.0E-3;
    /** How long the last check took, for the overlay. */
    private static volatile long lastMicros;
    private static volatile int lastBlocks;
    /** {@link #longestReach} and the registry it was worked out from: a new world or datapack has new chassis. */
    private static volatile Registry<Chassis> reachOf;
    private static volatile double longest;

    private BoxCollision() {}

    public static long lastMicros() {
        return lastMicros;
    }

    public static int lastBlocks() {
        return lastBlocks;
    }

    /** {@code velocity} if nothing is in the way, the same object, or as much of it as the body's boxes allow. */
    public static Vec3 resolve(Player player, Vec3 velocity) {
        return move(player, velocity).move();
    }

    /** What a tick of flight at {@code velocity} comes to. A big body stops at what its boxes hit, and a small one only at big bodies, as vanilla does the rest. */
    /** Where {@code player}'s body is now: a big body's hit boxes, or the one box any other body has. */
    public static List<BodyBoxes.Box> footprint(LivingEntity player) {
        List<BodyBoxes.Box> boxes = boxes(player);
        return boxes.isEmpty() ? List.of(BodyBoxes.Box.of(player.getBoundingBox())) : boxes;
    }

    /**
     * Whether {@code body} rests on something along {@code down}, a unit vector: its boxes, or its one box, would meet a block in the world
     * or on a ship within {@code depth}. Vanilla's {@code onGround} sees only world-down, so a body landed on a wall that a field pulls it
     * toward asks this (held bodies, plan step 2.9).
     */
    public static boolean restsAlong(LivingEntity body, Vec3 down, double depth) {
        // A walker lands on its vanilla box: an arm touching a crate is no landing (Colossus PR 3a).
        List<BodyBoxes.Box> boxes = BodyBoxes.kind(Bodies.view(body).chassis()) == BodyBoxes.Kind.BOXES ? footprint(body)
                : List.of(BodyBoxes.Box.of(body.getBoundingBox()));
        Vec3 probe = down.scale(depth);
        List<BodyBoxes.Box> solids = blocksNear(body.level(), boxes, probe, MARGIN);
        return !solids.isEmpty() && BodyBoxes.move(boxes, solids, probe).move().dot(down) < depth - MARGIN;
    }

    public static BodyBoxes.Moved move(LivingEntity player, Vec3 velocity) {
        ShipMotion.watch(player);
        if (velocity.lengthSqr() == 0.0) {
            return new BodyBoxes.Moved(velocity, velocity);
        }
        long start = System.nanoTime();
        BodyView view = Bodies.view(player);
        BodyBoxes.Kind kind = BodyBoxes.kind(view.chassis());
        boolean big = kind != BodyBoxes.Kind.VANILLA;
        List<BodyBoxes.Box> body = big ? BodyTurning.place(player, view, BodyTurning.of(player)) : List.of(BodyBoxes.Box.of(player.getBoundingBox()));
        List<BodyBoxes.Box> solids = big ? blocksNear(player.level(), body, velocity, MARGIN) : new ArrayList<>();
        BodyBoxes.Moved moved;
        if (kind == BodyBoxes.Kind.EXTRA) {
            moved = extra(player, body, solids, velocity);
        } else {
            bodies(player, body, velocity, MARGIN, solids, big);
            moved = BodyBoxes.move(body, solids, velocity);
        }
        if (moved.move() != velocity && player instanceof Player flown) {
            NeoForge.EVENT_BUS.post(new BodyCollisionEvent(flown, velocity, moved.speed()));
        }
        lastBlocks = solids.size();
        lastMicros = (System.nanoTime() - start) / 1000L;
        return moved;
    }

    /**
     * A tick of flight for a walker with extra boxes (a Colossus's arms, Colossus PR 3a): its boxes meet blocks and other bodies, and its
     * trunk, its vanilla box, meets only other bodies here, as a Mech's box does. Vanilla's move then takes the trunk against blocks, so it
     * sees the body land (its {@code onGround}) and steps it up a ledge; clipping the trunk here first would hide both from vanilla.
     */
    private static BodyBoxes.Moved extra(LivingEntity player, List<BodyBoxes.Box> arms, List<BodyBoxes.Box> blocks, Vec3 velocity) {
        BodyBoxes.Box trunk = BodyBoxes.Box.of(player.getBoundingBox());
        List<BodyBoxes.Box> whole = new ArrayList<>(arms);
        whole.add(trunk);
        List<BodyBoxes.Box> others = new ArrayList<>();
        bodies(player, whole, velocity, MARGIN, others, true);
        List<BodyBoxes.Box> solids = new ArrayList<>(blocks);
        solids.addAll(others);
        BodyBoxes.Moved byArms = BodyBoxes.move(arms, solids, velocity);
        if (others.isEmpty()) {
            return byArms;
        }
        BodyBoxes.Moved byTrunk = BodyBoxes.move(List.of(trunk), others, byArms.move());
        if (byTrunk.normals().isEmpty()) {
            return byArms;
        }
        // What the trunk met takes its share of the speed too: the part of it going into each thing, as the arms' pass took theirs.
        Vec3 speed = byArms.speed();
        for (Vec3 normal : byTrunk.normals()) {
            double into = speed.dot(normal);
            if (into < 0.0) {
                speed = speed.subtract(normal.scale(into));
            }
        }
        List<Vec3> normals = new ArrayList<>(byArms.normals());
        normals.addAll(byTrunk.normals());
        return new BodyBoxes.Moved(byTrunk.move(), speed, normals, byArms.creased() || byTrunk.creased());
    }

    /** How deep {@code player}'s boxes are in the world's blocks where the server thinks it is. A body with no boxes is never in anything here. */
    public static double overlap(Player player) {
        BodyView view = Bodies.view(player);
        List<BodyBoxes.Box> body = BodyTurning.place(player, view, BodyTurning.of(player));
        return body.isEmpty() ? 0.0 : BodyBoxes.deepest(body, worldBlocksNear(player.level(), reaches(body, Vec3.ZERO, 0.0)));
    }

    /** How deep {@code player}'s boxes would be in the world's blocks with the body at {@code spot}, turned as it is now: {@link #overlap} somewhere else. */
    public static double overlapAt(Player player, Vec3 spot) {
        BodyView view = Bodies.view(player);
        Vec3 by = spot.subtract(player.position());
        List<BodyBoxes.Box> body = BodyTurning.place(player, view, BodyTurning.of(player)).stream().map(box -> box.moved(by)).toList();
        return body.isEmpty() ? 0.0 : BodyBoxes.deepest(body, worldBlocksNear(player.level(), reaches(body, Vec3.ZERO, 0.0)));
    }

    /**
     * The nearest spot to where the server thinks {@code player} is, a whole number of blocks off and within {@link BodyHarm#RELIEF_RADIUS} each way,
     * where its boxes are clear of the world's blocks (touching is clear), or empty if there is none. Nearest by distance, then the higher one
     * ({@link BodyHarm#wideOffsets}). The blocks are gathered once and each spot is tried against them, so a body in the open finds its spot in a few steps
     * and a body in rock pays for gathering the rock ({@link BodyBoxes.Blocks} keeps the blocks by cell and ends each try at the first block it is too
     * deep in: a freighter among 79,000 blocks of stone took 16 seconds without it, 2026-11-24). Ships and other bodies are not asked, as {@link #overlap} does not: this is where the server's own check of
     * a body stuck in blocks (ServerFlightHandler.checkOverlap) sends it.
     */
    public static Optional<Vec3> nearestClear(Player player) {
        BodyView view = Bodies.view(player);
        List<BodyBoxes.Box> body = BodyTurning.place(player, view, BodyTurning.of(player));
        if (body.isEmpty()) {
            return Optional.empty();
        }
        BodyBoxes.Blocks blocks = new BodyBoxes.Blocks(worldBlocksNear(player.level(), reaches(body, Vec3.ZERO, BodyHarm.RELIEF_RADIUS + 1.0)));
        for (BlockPos offset : BodyHarm.wideOffsets()) {
            Vec3 by = Vec3.atLowerCornerOf(offset);
            if (!blocks.deeperThan(body.stream().map(box -> box.moved(by)).toList(), MARGIN)) {
                return Optional.of(player.position().add(by));
            }
        }
        return Optional.empty();
    }

    /** The world's blocks {@code player}'s boxes would be in if they moved by {@code ahead}: what a crash reaches. Ships are not here. */
    static List<BlockPos> blocksAhead(Player player, Vec3 ahead) {
        BodyView view = Bodies.view(player);
        List<BodyBoxes.Box> body = withTrunk(player, view, BodyTurning.place(player, view, BodyTurning.of(player)));
        List<BodyBoxes.Box> moved = body.stream().map(box -> box.moved(ahead)).toList();
        List<BlockPos> found = new ArrayList<>();
        LongSet seen = new LongOpenHashSet();
        LongSet kept = new LongOpenHashSet();
        for (AABB reach : reaches(moved, Vec3.ZERO, 0.0)) {
            scan(player.level(), reach, seen, (pos, part) -> {
                if (!kept.contains(pos.asLong()) && BodyBoxes.deepest(moved, List.of(BodyBoxes.Box.of(part.move(pos)))) > 0.0) {
                    kept.add(pos.asLong());
                    found.add(pos);
                }
            });
        }
        return found;
    }

    /** Whether the world's blocks lie where {@code player}'s body would be if it moved by {@code ahead}. Only a big body has boxes, so the vanilla box counts too. */
    public static boolean rockAhead(Player player, Vec3 ahead) {
        return !player.level().noBlockCollision(player, player.getBoundingBox().move(ahead)) || !blocksAhead(player, ahead).isEmpty();
    }

    /** All a body can hit this tick: blocks, ships and other bodies. */
    static List<BodyBoxes.Box> solidsNear(Player player, List<BodyBoxes.Box> body, Vec3 velocity, double margin) {
        List<BodyBoxes.Box> solids = blocksNear(player.level(), body, velocity, margin);
        bodies(player, body, velocity, margin, solids, true);
        return solids;
    }

    /**
     * Other bodies near this one: a big one by its own boxes, and anything smaller by its vanilla box if {@code small} says so. A big body
     * is much longer than its vanilla box, so the search looks as far as the longest body could reach, and only then at the real boxes.
     */
    private static void bodies(LivingEntity player, List<BodyBoxes.Box> body, Vec3 velocity, double margin, List<BodyBoxes.Box> solids, boolean small) {
        AABB all = null;
        for (AABB reach : reaches(body, velocity, margin)) {
            all = all == null ? reach : all.minmax(reach);
        }
        if (all == null) {
            return;
        }
        AABB near = all;
        for (LivingEntity other : player.level().getEntitiesOfClass(LivingEntity.class, near.inflate(longestReach(player.level().registryAccess())),
                entity -> entity != player && isBody(entity))) {
            List<BodyBoxes.Box> boxes = boxes(other);
            if (boxes.isEmpty() && small && other.getBoundingBox().intersects(near)) {
                solids.add(BodyBoxes.Box.of(other.getBoundingBox()));
            }
            boxes.stream().filter(box -> box.bounds().intersects(near)).forEach(solids::add);
        }
    }

    /** Whether a ship is anywhere {@code body} could reach: the cheap look before a closer one. */
    public static boolean nearShip(LivingEntity body) {
        double reach = longestReach(body.level().registryAccess());
        return SableCompanion.INSTANCE.getAllIntersecting(body.level(), new BoundingBox3d(body.getBoundingBox().inflate(reach))).iterator().hasNext();
    }

    /** Whether {@code ship} is the only one with its bounds within a block of where {@code player} goes in a move of {@code ahead}. */
    public static boolean onlyShipNear(Player player, SubLevelAccess ship, Vec3 ahead) {
        BodyView view = Bodies.view(player);
        List<AABB> reaches = new ArrayList<>(reaches(withTrunk(player, view, BodyTurning.place(player, view, BodyTurning.of(player))), ahead, 1.0));
        reaches.add(player.getBoundingBox().expandTowards(ahead).inflate(1.0));
        boolean near = false;
        for (AABB reach : reaches) {
            for (SubLevelAccess other : SableCompanion.INSTANCE.getAllIntersecting(player.level(), new BoundingBox3d(reach))) {
                if (other != ship) {
                    return false;
                }
                near = true;
            }
        }
        return near;
    }

    /** The blocks of the ships near {@code body}, out to {@code margin}. */
    static List<BodyBoxes.Box> shipsNear(Level level, List<BodyBoxes.Box> body, double margin) {
        List<BodyBoxes.Box> blocks = new ArrayList<>();
        List<AABB> reaches = reaches(body, Vec3.ZERO, margin);
        AABB all = null;
        for (AABB reach : reaches) {
            all = all == null ? reach : all.minmax(reach);
        }
        if (all != null) {
            ships(level, all, body, reaches, Vec3.ZERO, margin, blocks);
        }
        return blocks;
    }

    /** A ship a body's boxes would be in, and the middle of the block they'd meet first, in the world. */
    public record ShipContact(SubLevelAccess ship, Vec3 point) {}

    /** The ship {@code player}'s boxes would be deepest in if they moved by {@code ahead}, if any. */
    @javax.annotation.Nullable
    public static ShipContact shipAhead(Player player, Vec3 ahead) {
        BodyView view = Bodies.view(player);
        List<BodyBoxes.Box> body = withTrunk(player, view, BodyTurning.place(player, view, BodyTurning.of(player)));
        List<BodyBoxes.Box> moved = body.stream().map(box -> box.moved(ahead)).toList();
        AABB all = null;
        for (AABB reach : reaches(moved, Vec3.ZERO, MARGIN)) {
            all = all == null ? reach : all.minmax(reach);
        }
        if (all == null) {
            return null;
        }
        ShipContact found = null;
        double[] best = {0.0};
        for (SubLevelAccess ship : SableCompanion.INSTANCE.getAllIntersecting(player.level(), new BoundingBox3d(all))) {
            Pose3dc pose = ship.logicalPose();
            LongSet seen = new LongOpenHashSet();
            Vec3[] point = {null};
            for (BodyBoxes.Box box : moved) {
                scan(player.level(), inPlot(pose, box, Vec3.ZERO, MARGIN), seen, (pos, part) -> {
                    BodyBoxes.Box block = onShip(pose, part.move(pos));
                    double depth = BodyBoxes.deepest(moved, List.of(block));
                    if (depth > best[0]) {
                        best[0] = depth;
                        point[0] = block.bounds().getCenter();
                    }
                });
            }
            if (point[0] != null) {
                found = new ShipContact(ship, point[0]);
            }
        }
        return found;
    }

    /** The first body on the line from {@code from} to {@code to}, by its hit boxes, or its vanilla box if it has none; null if none. */
    @javax.annotation.Nullable
    public static LivingEntity bodyOnLine(Level level, Vec3 from, Vec3 to) {
        return bodyOnLine(level, from, to, body -> true);
    }

    /** {@link #bodyOnLine(Level, Vec3, Vec3)} among the bodies {@code wanted} allows. */
    @javax.annotation.Nullable
    public static LivingEntity bodyOnLine(Level level, Vec3 from, Vec3 to, java.util.function.Predicate<LivingEntity> wanted) {
        AABB line = new AABB(from, to);
        LivingEntity first = null;
        double nearest = Double.MAX_VALUE;
        for (LivingEntity body : level.getEntitiesOfClass(LivingEntity.class, line.inflate(longestReach(level.registryAccess())), found -> isBody(found) && wanted.test(found))) {
            List<BodyBoxes.Box> boxes = boxes(body);
            if (boxes.isEmpty()) {
                double along = along(body.getBoundingBox(), from, to);
                if (along < nearest) {
                    nearest = along;
                    first = body;
                }
            }
            for (BodyBoxes.Box box : boxes) {
                double along = along(box.bounds(), from, to);
                if (along < nearest) {
                    nearest = along;
                    first = body;
                }
            }
        }
        return first;
    }

    /** How far along the line from {@code from} to {@code to}, squared, it first meets {@code shape}: 0 from inside, the most a double holds if never. */
    private static double along(AABB shape, Vec3 from, Vec3 to) {
        return shape.contains(from) ? 0.0 : shape.clip(from, to).map(from::distanceToSqr).orElse(Double.MAX_VALUE);
    }

    /** Every box of the big bodies near {@code at}, as plain bounds: what something small should keep out of. */
    public static List<AABB> bigBodiesNear(Level level, AABB at) {
        List<AABB> boxes = new ArrayList<>();
        for (LivingEntity body : level.getEntitiesOfClass(LivingEntity.class, at.inflate(longestReach(level.registryAccess())), BoxCollision::isBody)) {
            boxes(body).stream().map(BodyBoxes.Box::bounds).filter(at::intersects).forEach(boxes::add);
        }
        return boxes;
    }

    private static boolean isBody(LivingEntity entity) {
        return entity.isAlive() && !entity.isSpectator() && (entity instanceof Player || entity instanceof BodyHost);
    }

    /** The boxes of {@code body} where it stands and points, a walker's vanilla box beside its extra ones; none for a body with no boxes. */
    private static List<BodyBoxes.Box> boxes(LivingEntity body) {
        BodyView view = Bodies.view(body);
        // A walker's extra boxes stand upright by its heading's yaw, which is how it flies; on the ground or held in a frame it is the Mech,
        // its vanilla box alone, so nothing meets arms that are not where its model has them (Colossus PR 3a).
        if (BodyBoxes.kind(view.chassis()) == BodyBoxes.Kind.EXTRA && (body.onGround() || com.voidreclaimer.space.hold.Holds.isHeld(body))) {
            return List.of();
        }
        return withTrunk(body, view, BodyTurning.place(body, view, BodyTurning.of(body)));
    }

    /**
     * {@code boxes} with the body's vanilla box beside them when they are a walker's extra boxes ({@link BodyBoxes.Kind#EXTRA}), so the
     * trunk meets what the arms meet: blocks and other bodies in flight, and what a crash breaks (Colossus PR 3a). A big body's boxes are
     * all it has.
     */
    private static List<BodyBoxes.Box> withTrunk(LivingEntity body, BodyView view, List<BodyBoxes.Box> boxes) {
        if (BodyBoxes.kind(view.chassis()) != BodyBoxes.Kind.EXTRA) {
            return boxes;
        }
        List<BodyBoxes.Box> all = new ArrayList<>(boxes);
        all.add(BodyBoxes.Box.of(body.getBoundingBox()));
        return all;
    }

    /** How far any body reaches from its feet, at its own scale, for the bodies this world has. */
    private static double longestReach(RegistryAccess access) {
        Registry<Chassis> chassis = access.registryOrThrow(VoidReclaimerRegistries.CHASSIS);
        if (chassis != reachOf) {
            Registry<SizeClass> sizes = access.registryOrThrow(VoidReclaimerRegistries.SIZE_CLASS);
            longest = chassis.stream()
                    .mapToDouble(body -> BodyBoxes.reach(body) * sizes.getOptional(body.sizeClass()).map(SizeClass::scale).orElse(1.0))
                    .max().orElse(0.0);
            reachOf = chassis;
        }
        return longest;
    }

    private static List<AABB> reaches(List<BodyBoxes.Box> body, Vec3 velocity, double margin) {
        return body.stream().map(box -> around(box).expandTowards(velocity).inflate(margin)).toList();
    }

    private static List<BodyBoxes.Box> worldBlocksNear(Level level, List<AABB> reaches) {
        List<BodyBoxes.Box> blocks = new ArrayList<>();
        LongSet seen = new LongOpenHashSet();
        for (AABB reach : reaches) {
            scan(level, reach, seen, (pos, part) -> blocks.add(BodyBoxes.Box.of(part.move(pos))));
        }
        return blocks;
    }

    /** Every solid block any box could reach this tick, in the world and on any ship near it. */
    static List<BodyBoxes.Box> blocksNear(Level level, List<BodyBoxes.Box> body, Vec3 velocity, double margin) {
        List<AABB> reaches = reaches(body, velocity, margin);
        List<BodyBoxes.Box> blocks = worldBlocksNear(level, reaches);
        AABB all = null;
        for (AABB reach : reaches) {
            all = all == null ? reach : all.minmax(reach);
        }
        if (all != null) {
            ships(level, all, body, reaches, velocity, margin, blocks);
        }
        return blocks;
    }

    /**
     * A ship's blocks are in its plot, far from where they are drawn, so each body box is carried into the ship's own coordinates to
     * find them, and each block comes back as a box turned with the ship. A turned box's reach is loose in the plot, so most of what it
     * finds there is nowhere near a box, and that is dropped here.
     */
    private static void ships(Level level, AABB all, List<BodyBoxes.Box> body, List<AABB> reaches, Vec3 velocity, double margin, List<BodyBoxes.Box> blocks) {
        for (SubLevelAccess ship : SableCompanion.INSTANCE.getAllIntersecting(level, new BoundingBox3d(all))) {
            Pose3dc pose = ship.logicalPose();
            LongSet seen = new LongOpenHashSet();
            for (BodyBoxes.Box box : body) {
                scan(level, inPlot(pose, box, velocity, margin), seen, (pos, part) -> {
                    BodyBoxes.Box block = onShip(level, ship, pose, part.move(pos));
                    AABB bounds = block.bounds();
                    if (reaches.stream().anyMatch(bounds::intersects)) {
                        blocks.add(block);
                    }
                });
            }
        }
    }

    /** What {@code box} could reach this tick, in the ship's own coordinates. */
    private static AABB inPlot(Pose3dc pose, BodyBoxes.Box box, Vec3 velocity, double margin) {
        AABB plot = null;
        for (Vec3 corner : BodyBoxes.corners(box)) {
            for (Vec3 at : List.of(corner, corner.add(velocity))) {
                Vec3 local = pose.transformPositionInverse(at);
                AABB point = new AABB(local, local);
                plot = plot == null ? point : plot.minmax(point);
            }
        }
        return plot.inflate(margin);
    }

    /** A block's shape on a ship, as it is now and moving as the ship has been. */
    private static BodyBoxes.Box onShip(Level level, SubLevelAccess ship, Pose3dc pose, AABB part) {
        BodyBoxes.Box block = onShip(pose, part);
        Vec3 speed = ShipMotion.of(level).perTick(ship, level.getGameTime(), part.getCenter());
        return new BodyBoxes.Box(block.socket(), block.middle(), block.half(), block.turn(), new Vector3d(speed.x, speed.y, speed.z));
    }

    /** A block's shape on a ship, as a box in the world that turns with the ship. */
    public static BodyBoxes.Box onShip(Pose3dc pose, AABB part) {
        Vec3 middle = pose.transformPosition(part.getCenter());
        Vector3dc scale = pose.scale();
        return new BodyBoxes.Box("", new Vector3d(middle.x, middle.y, middle.z),
                new Vector3d(part.getXsize() * scale.x() / 2.0, part.getYsize() * scale.y() / 2.0, part.getZsize() * scale.z() / 2.0), pose.orientation());
    }

    /**
     * Calls {@code found} with each solid part in {@code reach}, in the world or in a ship's plot, with its block's position (passed on
     * as it is: copy it to keep it) and the part in that block's own coordinates. For the ship layer's sweep of fast ships.
     */
    public static void solidParts(Level level, AABB reach, java.util.function.BiConsumer<BlockPos, AABB> found) {
        scan(level, reach, new LongOpenHashSet(), found);
    }

    /** The same, skipping the blocks in {@code seen} and adding those it finds, so several reaches find each block once. */
    public static void solidParts(Level level, AABB reach, LongSet seen, java.util.function.BiConsumer<BlockPos, AABB> found) {
        scan(level, reach, seen, found);
    }

    /** Calls {@code found} with each solid part in {@code reach}. Space is mostly empty, so whole empty sections are skipped first. */
    private static void scan(Level level, AABB reach, LongSet seen, java.util.function.BiConsumer<BlockPos, AABB> found) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int fromX = BlockPos.containing(reach.minX, 0, 0).getX();
        int toX = BlockPos.containing(reach.maxX, 0, 0).getX();
        int fromZ = BlockPos.containing(0, 0, reach.minZ).getZ();
        int toZ = BlockPos.containing(0, 0, reach.maxZ).getZ();
        int fromY = Math.max(level.getMinBuildHeight(), BlockPos.containing(0, reach.minY, 0).getY());
        int toY = Math.min(level.getMaxBuildHeight() - 1, BlockPos.containing(0, reach.maxY, 0).getY());
        for (int cx = SectionPos.blockToSectionCoord(fromX); cx <= SectionPos.blockToSectionCoord(toX); cx++) {
            for (int cz = SectionPos.blockToSectionCoord(fromZ); cz <= SectionPos.blockToSectionCoord(toZ); cz++) {
                if (!(level.getChunk(cx, cz, ChunkStatus.FULL, false) instanceof LevelChunk chunk)) {
                    continue;
                }
                for (int sy = SectionPos.blockToSectionCoord(fromY); sy <= SectionPos.blockToSectionCoord(toY); sy++) {
                    LevelChunkSection section = chunk.getSection(level.getSectionIndexFromSectionY(sy));
                    if (section.hasOnlyAir()) {
                        continue;
                    }
                    int minX = Math.max(fromX, SectionPos.sectionToBlockCoord(cx));
                    int maxX = Math.min(toX, SectionPos.sectionToBlockCoord(cx) + 15);
                    int minZ = Math.max(fromZ, SectionPos.sectionToBlockCoord(cz));
                    int maxZ = Math.min(toZ, SectionPos.sectionToBlockCoord(cz) + 15);
                    int minY = Math.max(fromY, SectionPos.sectionToBlockCoord(sy));
                    int maxY = Math.min(toY, SectionPos.sectionToBlockCoord(sy) + 15);
                    for (int x = minX; x <= maxX; x++) {
                        for (int y = minY; y <= maxY; y++) {
                            for (int z = minZ; z <= maxZ; z++) {
                                BlockState state = section.getBlockState(x & 15, y & 15, z & 15);
                                if (!state.isAir() && seen.add(BlockPos.asLong(x, y, z))) {
                                    pos.set(x, y, z);
                                    VoxelShape shape = state.getCollisionShape(level, pos);
                                    if (!shape.isEmpty()) {
                                        for (AABB part : shape.toAabbs()) {
                                            found.accept(pos.immutable(), part);
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private static AABB around(BodyBoxes.Box box) {
        List<Vec3> corners = BodyBoxes.corners(box);
        AABB around = new AABB(corners.get(0), corners.get(7));
        for (Vec3 corner : corners) {
            around = around.minmax(new AABB(corner, corner));
        }
        return around;
    }
}
