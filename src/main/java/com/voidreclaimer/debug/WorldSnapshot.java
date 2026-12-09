package com.voidreclaimer.debug;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.station.StationAssembly;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.BoundingBox3i;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.loading.FMLEnvironment;
import org.joml.Quaterniond;
import org.joml.Vector3d;

/**
 * A test spot saved and put back ({@code debug snapshot save|restore}, plan n1207a-physics-tools): the blocks of a cube round a point,
 * with their block entities whole, the vessels whose middle is in it (their blocks, name, place, turn and speeds) and the players in it
 * (place, look and speed), to a file under the world's own folder, and back. Callable without the command ({@link #capture},
 * {@link #restore}, {@link #write}, {@link #read}) for the experiment runner to come.
 *
 * <p>Only in a dev run (the test client's runs and the GameTest server): a released game refuses it, as a restore overwrites blocks.
 * A restore touches the cube, and outside it only air where a vessel is set down to be assembled (a vessel whose spot outside the cube is
 * taken is left out, and said). A vessel still in the level with its blocks as saved is kept (snapshot-keep-ids): it is moved back, turned
 * and set moving as it was, keeping its id and so what is kept by it (a Docking Clamp's hold, a link, a held body's frame). Any other
 * comes back as a new vessel with a new id, and what was kept about the old one by its id is not. Entities other than players are neither
 * saved nor taken away.
 */
public final class WorldSnapshot {
    /** The cube's half-size with none given, in blocks. */
    public static final int DEFAULT_RADIUS = 12;
    /** The largest half-size: a 49-block cube, about 118,000 blocks. */
    public static final int MOST_RADIUS = 24;
    /** The format of the file, written in it. */
    static final int VERSION = 2;
    /** Ticks after a kept vessel is moved back that its speeds are set: a speed given in the tick of a teleport is lost. */
    static final int SPEED_TICKS = 2;
    private static final Pattern NAME = Pattern.compile("[a-z0-9_-]{1,40}");

    /**
     * A vessel as saved: its id (null in a file of version 1), its blocks in its own frame, and where the corner of its lowest block stood
     * in the world, turned and moving.
     */
    public record Vessel(@Nullable UUID id, String name, CompoundTag blocks, Vector3d corner, Quaterniond orientation, Vector3d linear, Vector3d angular) {}

    /** A player as saved: place, look and speed in blocks a tick. */
    public record Body(UUID player, Vec3 at, float yaw, float pitch, Vec3 motion) {}

    /** A saved test spot. */
    public record Snapshot(ResourceKey<Level> dimension, BlockPos centre, int radius, CompoundTag blocks, List<Vessel> vessels, List<Body> bodies) {
        /** The cube's corners, both inside it. */
        public BoundingBox box() {
            return WorldSnapshot.box(centre, radius);
        }
    }

    /**
     * What a restore did: vessels taken away and put back (of which {@code kept} were the same vessels, moved back with their ids), players
     * moved, and a line for each vessel it left out.
     */
    public record Restored(int blocks, int removed, int vessels, int kept, int bodies, List<String> skipped) {}

    private WorldSnapshot() {}

    /**
     * Why a snapshot is refused, or null when it may go ahead: outside a dev run ({@code production}), a name that is not 1 to 40 of
     * a-z, 0-9, _ and -, or a radius past {@link #MOST_RADIUS}. Pure, unit tested.
     */
    @Nullable
    public static String refusal(boolean production, String name, int radius) {
        if (production) {
            return "Snapshots work only in a dev run (the test client or the GameTest server): a restore overwrites blocks, so a released game has none";
        }
        if (!NAME.matcher(name).matches()) {
            return "A snapshot's name is 1 to 40 of a-z, 0-9, _ and -: " + name;
        }
        if (radius < 1 || radius > MOST_RADIUS) {
            return "A snapshot's radius is 1 to " + MOST_RADIUS + " blocks: " + radius;
        }
        return null;
    }

    /** {@link #refusal(boolean, String, int)} for this run. */
    @Nullable
    public static String refusal(String name, int radius) {
        return refusal(FMLEnvironment.production, name, radius);
    }

    /** The cube of half-size {@code radius} round {@code centre}. Pure. */
    public static BoundingBox box(BlockPos centre, int radius) {
        return new BoundingBox(centre.getX() - radius, centre.getY() - radius, centre.getZ() - radius,
                centre.getX() + radius, centre.getY() + radius, centre.getZ() + radius);
    }

    /** Whether {@code at} lies in {@code box}, counting its blocks whole (a point on the far face of the last block is in). Pure. */
    public static boolean inside(BoundingBox box, double x, double y, double z) {
        return x >= box.minX() && x <= box.maxX() + 1 && y >= box.minY() && y <= box.maxY() + 1 && z >= box.minZ() && z <= box.maxZ() + 1;
    }

    /** Saves the cube of half-size {@code radius} round {@code centre} in {@code level}: blocks, the vessels whose middle is in it, the players in it. */
    public static Snapshot capture(ServerLevel level, BlockPos centre, int radius) {
        BoundingBox box = box(centre, radius);
        StructureTemplate template = new StructureTemplate();
        // Air is kept, so a restore clears what was built since.
        template.fillFromWorld(level, new BlockPos(box.minX(), box.minY(), box.minZ()), new Vec3i(box.getXSpan(), box.getYSpan(), box.getZSpan()), false, null);
        List<Vessel> vessels = new ArrayList<>();
        for (ServerSubLevel ship : shipsIn(level, box)) {
            Vessel vessel = vessel(level, ship);
            if (vessel != null) {
                vessels.add(vessel);
            }
        }
        List<Body> bodies = new ArrayList<>();
        for (ServerPlayer player : level.players()) {
            if (inside(box, player.getX(), player.getY(), player.getZ())) {
                bodies.add(new Body(player.getUUID(), player.position(), player.getYRot(), player.getXRot(), player.getDeltaMovement()));
            }
        }
        return new Snapshot(level.dimension(), centre.immutable(), radius, template.save(new CompoundTag()), vessels, bodies);
    }

    /** Every live vessel of {@code level} whose middle is in {@code box}. */
    public static List<ServerSubLevel> shipsIn(ServerLevel level, BoundingBox box) {
        List<ServerSubLevel> out = new ArrayList<>();
        for (ServerSubLevel ship : SubLevelContainer.getContainer(level).getAllSubLevels()) {
            if (ship.isRemoved()) {
                continue;
            }
            var at = ship.logicalPose().position();
            if (inside(box, at.x(), at.y(), at.z())) {
                out.add(ship);
            }
        }
        return out;
    }

    @Nullable
    private static Vessel vessel(ServerLevel level, ServerSubLevel ship) {
        List<BlockPos> blocks = StationAssembly.blocksOf(level, ship);
        BoundingBox around = BoundingBox.encapsulatingPositions(blocks).orElse(null);
        if (around == null) {
            return null;
        }
        BlockPos min = new BlockPos(around.minX(), around.minY(), around.minZ());
        StructureTemplate template = new StructureTemplate();
        // Air is left out: only the vessel's own blocks are set down to assemble it again.
        template.fillFromWorld(level, min, new Vec3i(around.getXSpan(), around.getYSpan(), around.getZSpan()), false, Blocks.AIR);
        Pose3dc pose = ship.logicalPose();
        Vector3d corner = pose.transformPosition(new Vector3d(min.getX(), min.getY(), min.getZ()));
        RigidBodyHandle handle = RigidBodyHandle.of(ship);
        boolean moving = handle.isValid();
        Vector3d linear = moving ? handle.getLinearVelocity(new Vector3d()) : new Vector3d();
        Vector3d angular = moving ? handle.getAngularVelocity(new Vector3d()) : new Vector3d();
        String name = ship.getName() == null ? "" : ship.getName();
        return new Vessel(ship.getUniqueId(), name, template.save(new CompoundTag()), corner, new Quaterniond(pose.orientation()), linear, angular);
    }

    /**
     * Puts {@code snapshot} back: each saved vessel still in the level (anywhere in it) with its blocks as saved is kept; every other vessel
     * whose middle is in the cube now is taken away; then, {@link TestScenes#SETTLE_TICKS} ticks later (at once when none was taken away: a
     * vessel assembled in the tick another is removed is pushed about by it), each kept vessel is moved back, turned and set moving as it
     * was, each other saved vessel is set down, assembled, turned and set moving, the cube's blocks are set as saved, and each saved player
     * online in the level is put back. {@code done} hears what it did, in the tick it finished.
     */
    public static void restore(ServerLevel level, Snapshot snapshot, Consumer<Restored> done) {
        BoundingBox box = snapshot.box();
        int removed = 0;
        SubLevelContainer container = SubLevelContainer.getContainer(level);
        Map<UUID, ServerSubLevel> kept = new HashMap<>();
        for (Vessel vessel : snapshot.vessels()) {
            ServerSubLevel ship = vessel.id() != null && container.getSubLevel(vessel.id()) instanceof ServerSubLevel found ? found : null;
            if (ship != null && !ship.isRemoved() && unchanged(level, ship, vessel)) {
                kept.put(vessel.id(), ship);
                // Stopped first: Sable's teleport keeps a vessel's speed, so one still drifting would go on from where it is put back.
                stop(ship);
            }
        }
        for (ServerSubLevel ship : shipsIn(level, box)) {
            if (!kept.containsKey(ship.getUniqueId())) {
                container.removeSubLevel(ship, SubLevelRemovalReason.REMOVED);
                removed++;
            }
        }
        int took = removed;
        String key = level.dimension().location() + " " + snapshot.centre().toShortString();
        Runnable put = () -> {
            List<Runnable> speeds = new ArrayList<>();
            Restored restored = put(level, snapshot, took, kept, speeds);
            if (speeds.isEmpty()) {
                done.accept(restored);
                return;
            }
            // A speed given in the tick of a teleport is lost, so a kept vessel moved back is given its speeds a little later.
            long movedAt = level.getGameTime();
            SceneArrival.whenLoaded("snapshot speeds " + key, () -> level.getGameTime() - movedAt >= SPEED_TICKS, () -> {
                speeds.forEach(Runnable::run);
                done.accept(restored);
            }, () -> {});
        };
        if (removed == 0 && kept.isEmpty()) {
            put.run();
            return;
        }
        long at = level.getGameTime();
        // Taken-away vessels settle; a kept one's stop takes hold only after the tick it was given in.
        int wait = removed > 0 ? TestScenes.SETTLE_TICKS : SPEED_TICKS;
        // Keyed by the cube too: two restores of different spots at once must not take each other's place (SceneArrival keeps one per key).
        SceneArrival.whenLoaded("snapshot " + key, () -> level.getGameTime() - at >= wait, put, () -> {});
    }

    /**
     * Whether {@code ship} is still {@code vessel} as saved: its blocks, with their block entities, are what the snapshot holds, so moving
     * it back is the same as setting it down again. Its blocks are read in its own frame, which keeps its place while it lives.
     */
    static boolean unchanged(ServerLevel level, ServerSubLevel ship, Vessel vessel) {
        Vessel now = vessel(level, ship);
        return now != null && now.blocks().equals(vessel.blocks());
    }

    private static Restored put(ServerLevel level, Snapshot snapshot, int removed, Map<UUID, ServerSubLevel> kept, List<Runnable> speeds) {
        BoundingBox box = snapshot.box();
        List<String> skipped = new ArrayList<>();
        int vessels = 0;
        int moved = 0;
        for (Vessel vessel : snapshot.vessels()) {
            ServerSubLevel same = vessel.id() == null ? null : kept.get(vessel.id());
            if (same != null && !same.isRemoved()) {
                moveBack(level, same, vessel);
                speeds.add(() -> {
                    if (!same.isRemoved()) {
                        setSpeeds(same, vessel, true);
                    }
                });
                vessels++;
                moved++;
                continue;
            }
            String left = putVessel(level, box, vessel);
            if (left == null) {
                vessels++;
            } else {
                skipped.add(left);
            }
        }
        // After the vessels: one set down inside the cube to be assembled leaves air where the cube's own blocks go.
        StructureTemplate template = new StructureTemplate();
        template.load(level.holderLookup(Registries.BLOCK), snapshot.blocks());
        BlockPos min = new BlockPos(box.minX(), box.minY(), box.minZ());
        template.placeInWorld(level, min, min, new StructurePlaceSettings(), RandomSource.create(0L), Block.UPDATE_CLIENTS);
        int bodies = 0;
        for (Body body : snapshot.bodies()) {
            if (level.getPlayerByUUID(body.player()) instanceof ServerPlayer player) {
                player.teleportTo(level, body.at().x, body.at().y, body.at().z, body.yaw(), body.pitch());
                player.setDeltaMovement(body.motion());
                player.hurtMarked = true;
                player.connection.send(new ClientboundSetEntityMotionPacket(player));
                bodies++;
            }
        }
        return new Restored(box.getXSpan() * box.getYSpan() * box.getZSpan(), removed, vessels, moved, bodies, skipped);
    }

    /** Sets down, assembles, turns and moves one vessel; null when it is back, else why it is not. */
    @Nullable
    private static String putVessel(ServerLevel level, BoundingBox box, Vessel vessel) {
        String called = vessel.name().isBlank() ? "a vessel with no name" : "vessel " + vessel.name();
        StructureTemplate template = new StructureTemplate();
        template.load(level.holderLookup(Registries.BLOCK), vessel.blocks());
        BlockPos stage = BlockPos.containing(vessel.corner().x, vessel.corner().y, vessel.corner().z);
        List<BlockPos> blocks = new ArrayList<>();
        for (Tag entry : vessel.blocks().getList("blocks", Tag.TAG_COMPOUND)) {
            // A template keeps each block's place as a list of three ints, not the int array NbtUtils reads.
            ListTag pos = ((CompoundTag) entry).getList("pos", Tag.TAG_INT);
            BlockPos at = stage.offset(pos.getInt(0), pos.getInt(1), pos.getInt(2));
            if (!box.isInside(at) && !level.getBlockState(at).isAir()) {
                return called + " was left out: its blocks would be set down at " + at.toShortString() + ", outside the box, where a block stands";
            }
            blocks.add(at);
        }
        BoundingBox around = BoundingBox.encapsulatingPositions(blocks).orElse(null);
        if (around == null) {
            return called + " was left out: it has no blocks";
        }
        template.placeInWorld(level, stage, stage, new StructurePlaceSettings(), RandomSource.create(0L), Block.UPDATE_CLIENTS);
        ServerSubLevel ship = SubLevelAssemblyHelper.assembleBlocks(level, blocks.getFirst(), blocks, new BoundingBox3i(around));
        if (ship == null) {
            blocks.forEach(at -> level.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS));
            return called + " was left out: Sable would not assemble it";
        }
        if (!vessel.name().isBlank()) {
            ship.setName(vessel.name());
        }
        place(level, ship, vessel, around);
        return null;
    }

    /**
     * Moves a kept vessel back where it was saved and turns it as it was. Its speeds come {@link #SPEED_TICKS} later ({@link #setSpeeds}):
     * Sable's teleport keeps the speed it had (so it was stopped first, {@link #stop}), and a speed given in the same tick is lost (seen in
     * {@code aVesselUnchangedSinceTheSnapshotKeepsItsId}).
     */
    private static void moveBack(ServerLevel level, ServerSubLevel ship, Vessel vessel) {
        teleport(level, ship, vessel, null);
    }

    /** Turns {@code ship} as {@code vessel} was and puts the corner of its lowest block where it stood, then sets it moving as it was. */
    private static void place(ServerLevel level, ServerSubLevel ship, Vessel vessel, @Nullable BoundingBox fallback) {
        teleport(level, ship, vessel, fallback);
        setSpeeds(ship, vessel, false);
    }

    /** Stops a kept vessel moving and turning before it is moved back. */
    private static void stop(ServerSubLevel ship) {
        if (ship.getMassTracker() != null) {
            ShipSpeed.set(ship, Vec3.ZERO);
        }
        ShipSpeed.spin(ship, Vec3.ZERO);
    }

    /** Turns {@code ship} as {@code vessel} was and puts the corner of its lowest block where it stood. */
    private static void teleport(ServerLevel level, ServerSubLevel ship, Vessel vessel, @Nullable BoundingBox fallback) {
        BoundingBox local = BoundingBox.encapsulatingPositions(StationAssembly.blocksOf(level, ship)).orElse(fallback);
        if (local == null) {
            return;
        }
        Pose3dc pose = ship.logicalPose();
        // The pose puts a block at position + turn(local - rotation point): solved for the position that puts the lowest corner back.
        Vector3d offset = new Vector3d(local.minX(), local.minY(), local.minZ()).sub(pose.rotationPoint());
        Vector3d position = new Vector3d(vessel.corner()).sub(vessel.orientation().transform(offset));
        RigidBodyHandle handle = RigidBodyHandle.of(ship);
        handle.teleport(position, new Quaterniond(vessel.orientation()));
    }

    /**
     * Sets {@code ship} moving and turning as {@code vessel} was. A new vessel is still, so a speed or spin of nothing is left alone; a kept
     * one ({@code always}) is given its saved speeds whatever they are, stopping a drift.
     */
    private static void setSpeeds(ServerSubLevel ship, Vessel vessel, boolean always) {
        if (ship.getMassTracker() != null && (always || vessel.linear().lengthSquared() > 1e-8)) {
            ShipSpeed.set(ship, new Vec3(vessel.linear().x, vessel.linear().y, vessel.linear().z));
        }
        if (always || vessel.angular().lengthSquared() > 1e-8) {
            ShipSpeed.spin(ship, new Vec3(Math.toDegrees(vessel.angular().x), Math.toDegrees(vessel.angular().y), Math.toDegrees(vessel.angular().z)));
        }
    }

    /** The folder snapshots are kept in: {@code void_reclaimer/snapshots} in the world's own folder. */
    public static Path folder(MinecraftServer server) {
        return server.getWorldPath(LevelResource.ROOT).resolve(VoidReclaimer.MOD_ID).resolve("snapshots").normalize();
    }

    /** The file of the snapshot named {@code name}; the name is checked by {@link #refusal} first. */
    public static Path file(MinecraftServer server, String name) throws IOException {
        Path folder = folder(server);
        Path path = folder.resolve(name + ".nbt").normalize();
        if (!path.startsWith(folder)) {
            throw new IOException("a snapshot's name left its folder: " + name);
        }
        return path;
    }

    /** The names of the snapshots kept for this world, sorted. */
    public static List<String> names(MinecraftServer server) {
        Path folder = folder(server);
        if (!Files.isDirectory(folder)) {
            return List.of();
        }
        try (Stream<Path> files = Files.list(folder)) {
            return files.map(path -> path.getFileName().toString()).filter(file -> file.endsWith(".nbt"))
                    .map(file -> file.substring(0, file.length() - 4)).sorted().toList();
        } catch (IOException e) {
            return List.of();
        }
    }

    /** Writes {@code snapshot} as {@code name}, over one of that name. */
    public static Path write(MinecraftServer server, String name, Snapshot snapshot) throws IOException {
        Path path = file(server, name);
        Files.createDirectories(path.getParent());
        try (OutputStream out = Files.newOutputStream(path)) {
            NbtIo.writeCompressed(save(snapshot), out);
        }
        return path;
    }

    /** Reads the snapshot named {@code name}, or null when there is none. */
    @Nullable
    public static Snapshot read(MinecraftServer server, String name) throws IOException {
        Path path = file(server, name);
        if (!Files.isRegularFile(path)) {
            return null;
        }
        try (InputStream in = Files.newInputStream(path)) {
            return load(NbtIo.readCompressed(in, NbtAccounter.unlimitedHeap()));
        }
    }

    /** The snapshot as a tag, as {@link #write} keeps it. */
    public static CompoundTag save(Snapshot snapshot) {
        CompoundTag tag = new CompoundTag();
        tag.putInt("version", VERSION);
        tag.putString("dimension", snapshot.dimension().location().toString());
        tag.put("centre", NbtUtils.writeBlockPos(snapshot.centre()));
        tag.putInt("radius", snapshot.radius());
        tag.put("blocks", snapshot.blocks());
        ListTag vessels = new ListTag();
        for (Vessel vessel : snapshot.vessels()) {
            CompoundTag one = new CompoundTag();
            if (vessel.id() != null) {
                one.putUUID("id", vessel.id());
            }
            one.putString("name", vessel.name());
            one.put("blocks", vessel.blocks());
            one.put("corner", doubles(vessel.corner().x, vessel.corner().y, vessel.corner().z));
            Quaterniond turn = vessel.orientation();
            one.put("orientation", doubles(turn.x, turn.y, turn.z, turn.w));
            one.put("linear", doubles(vessel.linear().x, vessel.linear().y, vessel.linear().z));
            one.put("angular", doubles(vessel.angular().x, vessel.angular().y, vessel.angular().z));
            vessels.add(one);
        }
        tag.put("vessels", vessels);
        ListTag bodies = new ListTag();
        for (Body body : snapshot.bodies()) {
            CompoundTag one = new CompoundTag();
            one.putUUID("player", body.player());
            one.put("at", doubles(body.at().x, body.at().y, body.at().z));
            one.putFloat("yaw", body.yaw());
            one.putFloat("pitch", body.pitch());
            one.put("motion", doubles(body.motion().x, body.motion().y, body.motion().z));
            bodies.add(one);
        }
        tag.put("bodies", bodies);
        return tag;
    }

    /** A snapshot from its tag. */
    public static Snapshot load(CompoundTag tag) {
        ResourceKey<Level> dimension = ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse(tag.getString("dimension")));
        BlockPos centre = NbtUtils.readBlockPos(tag, "centre").orElse(BlockPos.ZERO);
        List<Vessel> vessels = new ArrayList<>();
        for (Tag entry : tag.getList("vessels", Tag.TAG_COMPOUND)) {
            CompoundTag one = (CompoundTag) entry;
            ListTag turn = one.getList("orientation", Tag.TAG_DOUBLE);
            vessels.add(new Vessel(one.hasUUID("id") ? one.getUUID("id") : null, one.getString("name"), one.getCompound("blocks"), vector(one.getList("corner", Tag.TAG_DOUBLE)),
                    new Quaterniond(turn.getDouble(0), turn.getDouble(1), turn.getDouble(2), turn.getDouble(3)),
                    vector(one.getList("linear", Tag.TAG_DOUBLE)), vector(one.getList("angular", Tag.TAG_DOUBLE))));
        }
        List<Body> bodies = new ArrayList<>();
        for (Tag entry : tag.getList("bodies", Tag.TAG_COMPOUND)) {
            CompoundTag one = (CompoundTag) entry;
            Vector3d at = vector(one.getList("at", Tag.TAG_DOUBLE));
            Vector3d motion = vector(one.getList("motion", Tag.TAG_DOUBLE));
            bodies.add(new Body(one.getUUID("player"), new Vec3(at.x, at.y, at.z), one.getFloat("yaw"), one.getFloat("pitch"), new Vec3(motion.x, motion.y, motion.z)));
        }
        return new Snapshot(dimension, centre, tag.getInt("radius"), tag.getCompound("blocks"), vessels, bodies);
    }

    private static ListTag doubles(double... values) {
        ListTag list = new ListTag();
        for (double value : values) {
            list.add(DoubleTag.valueOf(value));
        }
        return list;
    }

    private static Vector3d vector(ListTag list) {
        return new Vector3d(list.getDouble(0), list.getDouble(1), list.getDouble(2));
    }
}
