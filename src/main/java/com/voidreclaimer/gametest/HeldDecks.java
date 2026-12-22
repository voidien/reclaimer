package com.voidreclaimer.gametest;

import com.voidreclaimer.mixin.DistanceManagerAccessor;
import com.voidreclaimer.space.hold.Holds;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaterniond;
import org.joml.Vector3d;

/**
 * A deck for the held-body spike: a square of iron assembled as a Sable ship and turned, with its top in the ship's own coordinates so a
 * test can put bodies on it and read how far they rest above it. Shared by {@code HeldFrameGameTests} and {@code HeldFrameBench}.
 */
public final class HeldDecks {
    /** Normal gravity, as a Gravity Generator's full strength pulls. */
    public static final double PULL = 0.08;

    /** The deck as a ship, and the middle of its top face in the ship's coordinates, where up is {@link Direction#UP}. */
    public record Deck(ServerSubLevel ship, Vec3 top) {
        /** A point at {@code along} across the deck and {@code above} its top, in the ship's coordinates. */
        public Vec3 local(double x, double above, double z) {
            return top.add(x, above, z);
        }

        public Vec3 world(Vec3 local) {
            return ship.logicalPose().transformPosition(local);
        }

        /** How far {@code entity}'s feet are above the deck, in the ship's coordinates. */
        public double above(Entity entity) {
            var hold = Holds.of(entity);
            Vec3 feet = hold != null ? hold.feet : ship.logicalPose().transformPositionInverse(entity.position());
            return feet.y - top.y;
        }

        public void remove(ServerLevel level) {
            SubLevelContainer.getContainer(level).removeSubLevel(ship, SubLevelRemovalReason.REMOVED);
        }

        /** The deck's speed, as Sable gives it; fails saying the deck was driven away when it is gone ({@link #speedOf}). */
        public Vec3 speed() {
            return speedOf(ship);
        }

        /** How fast the deck turns, in radians a second; fails as {@link #speed} does. */
        public double turning() {
            return RigidBodyHandle.of(alive(ship)).getAngularVelocity(new Vector3d()).length();
        }
    }

    /**
     * {@code ship}'s linear velocity, as Sable gives it. When the ship is gone (a broken build drove it out of its chunks, and Sable removed it), the
     * test fails with {@link #goneLine} instead of Sable's bare "Body has been removed", so the failure says what happened
     * (n1116z-speed-helper-gone).
     */
    public static Vec3 speedOf(ServerSubLevel ship) {
        Vector3d v = RigidBodyHandle.of(alive(ship)).getLinearVelocity(new Vector3d());
        return new Vec3(v.x, v.y, v.z);
    }

    /** {@code ship}, or a failed test saying it was driven away when Sable has removed it. */
    public static ServerSubLevel alive(ServerSubLevel ship) {
        if (ship.isRemoved()) {
            throw new GameTestAssertException(goneLine(ship.getName(), ship.logicalPose().position()));
        }
        return ship;
    }

    /** The failure for a removed deck: its name and where Sable last had it. */
    public static String goneLine(String name, org.joml.Vector3dc at) {
        return String.format(java.util.Locale.ROOT, "the deck was driven away: %s is gone (removed by Sable, last at %.1f %.1f %.1f), so its speed can't be read",
                name == null ? "the vessel" : "\"" + name + "\"", at.x(), at.y(), at.z());
    }

    private HeldDecks() {}

    /**
     * The ships of {@code level}, not removed, whose middle is within {@code reach} blocks of {@code pos} along each axis: a test that built
     * its decks there finds none once it has removed them, a piece broken off one included.
     */
    public static List<ServerSubLevel> shipsNear(ServerLevel level, BlockPos pos, double reach) {
        List<ServerSubLevel> near = new ArrayList<>();
        for (ServerSubLevel ship : List.copyOf(SubLevelContainer.getContainer(level).getAllSubLevels())) {
            var at = ship.logicalPose().position();
            if (!ship.isRemoved() && Math.abs(at.x() - pos.getX()) <= reach && Math.abs(at.y() - pos.getY()) <= reach
                    && Math.abs(at.z() - pos.getZ()) <= reach) {
                near.add(ship);
            }
        }
        return near;
    }

    /**
     * Removes every ship {@link #shipsNear} finds: for a batch's {@code @AfterBatch}, which runs after a failed test too, so the decks a test
     * did not get to remove do not stay loaded for the rest of the run.
     */
    public static void removeShipsNear(ServerLevel level, BlockPos pos, double reach) {
        for (ServerSubLevel ship : shipsNear(level, pos, reach)) {
            SubLevelContainer.getContainer(level).removeSubLevel(ship, SubLevelRemovalReason.REMOVED);
        }
    }

    /**
     * How many chunks within {@code radius} chunks of {@code pos} Sable still holds for a ship (its {@code sable_sub_level_loaded} ticket,
     * which a ship that moves puts on the chunks it passes through). The ticket has no timeout of the game's own: Sable takes it away by its
     * own count, 20 ticks after a ship last held the chunk, so a test that ends on the tick it removes a moved deck leaves these behind for
     * the batch.
     */
    public static int shipHeldChunksNear(ServerLevel level, BlockPos pos, int radius) {
        ChunkPos middle = new ChunkPos(pos);
        int held = 0;
        var tickets = ((DistanceManagerAccessor) level.getChunkSource().chunkMap.getDistanceManager()).void_reclaimer$tickets();
        for (var entry : tickets.long2ObjectEntrySet()) {
            if (Math.abs(ChunkPos.getX(entry.getLongKey()) - middle.x) <= radius && Math.abs(ChunkPos.getZ(entry.getLongKey()) - middle.z) <= radius
                    && entry.getValue().stream().anyMatch(ticket -> SHIP_TICKET.equals(ticket.getType().toString()))) {
                held++;
            }
        }
        return held;
    }

    /** The name of the ticket Sable holds a moving ship's chunks with. */
    private static final String SHIP_TICKET = "sable_sub_level_loaded";

    /** How far past the deck's own half-width {@link #build} clears each way when it is not told: room for a deck turned a little. */
    public static final int CLEAR = 4;

    /**
     * Clears around {@code pos}, lays a deck {@code 2 * half + 1} blocks square on it (and whatever {@code extra} adds on its top, at
     * offsets from the middle block above it), assembles it and turns it by {@code turn} about its middle. Clears {@link #CLEAR} blocks
     * past the deck's half-width each way, up and down too.
     */
    public static Deck build(ServerLevel level, BlockPos pos, int half, Quaterniond turn, BiConsumer<ServerLevel, BlockPos> extra) {
        return build(level, pos, half, CLEAR, turn, extra);
    }

    /**
     * As {@link #build(ServerLevel, BlockPos, int, Quaterniond, BiConsumer)}, clearing {@code clear} blocks past the deck's half-width each
     * way, up and down too, for a deck that turns to swing its corners further (a turned deck under a leviathan's own reach): the default four
     * leaves whatever the world holds beyond it for the corners to run into (n1117f-heldecks-clear-height).
     */
    public static Deck build(ServerLevel level, BlockPos pos, int half, int clear, Quaterniond turn, BiConsumer<ServerLevel, BlockPos> extra) {
        int reach = half + clear;
        for (BlockPos at : BlockPos.betweenClosed(pos.offset(-reach, -reach, -reach), pos.offset(reach, reach, reach))) {
            if (!level.getBlockState(at).isAir()) {
                level.setBlock(at, Blocks.AIR.defaultBlockState(), 2);
            }
        }
        for (BlockPos at : BlockPos.betweenClosed(pos.offset(-half, 0, -half), pos.offset(half, 0, half))) {
            level.setBlock(at, Blocks.IRON_BLOCK.defaultBlockState(), 3);
        }
        extra.accept(level, pos.above());
        var gathered = SubLevelAssemblyHelper.gatherConnectedBlocks(pos, level, 4000, null);
        ServerSubLevel ship = SubLevelAssemblyHelper.assembleBlocks(level, pos, gathered.blocks(), gathered.boundingBox());
        ship.setName("Held deck " + pos.getX());
        Vec3 top = ship.logicalPose().transformPositionInverse(new Vec3(pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5));
        RigidBodyHandle handle = RigidBodyHandle.of(ship);
        handle.teleport(new Vector3d(ship.logicalPose().position()), turn);
        return new Deck(ship, top);
    }

    /**
     * A ship that is one column of {@code height} iron blocks standing up from {@code pos}, lined up with the world's cells (not turned),
     * for a relief or collision test against a hull: one call where such a test bent {@link #build} into a column through its extra
     * blocks (the owner's Build it on n1212c-idea-heldecks-column). The deck's top is the column's top face. Clears as {@link #build}.
     */
    public static Deck column(ServerLevel level, BlockPos pos, int height) {
        if (height < 1) {
            throw new IllegalArgumentException("a column needs at least one block, not " + height);
        }
        Deck base = build(level, pos, 0, new Quaterniond(), (space, above) -> {
            for (int up = 0; up < height - 1; up++) {
                space.setBlock(above.above(up), Blocks.IRON_BLOCK.defaultBlockState(), 3);
            }
        });
        return new Deck(base.ship(), base.top().add(0.0, height - 1, 0.0));
    }

    /**
     * Puts {@code entity} at {@code local} on the deck, held to it and pulled at normal gravity, adding it to {@code level} unless it is
     * there already (a shell, which {@code BodyHost.spawn} adds). A mob loses its goals: it falls but doesn't wander.
     */
    public static <T extends Entity> T heldAt(ServerLevel level, Deck deck, T entity, Vec3 local) {
        Vec3 world = deck.world(local);
        entity.moveTo(world.x, world.y, world.z, 0f, 0f);
        if (entity instanceof Mob mob) {
            mob.goalSelector.removeAllGoals(goal -> true);
        }
        if (!entity.isAddedToLevel()) {
            level.addFreshEntity(entity);
        }
        Holds.hold(entity, deck.ship(), Direction.UP, PULL);
        return entity;
    }

    /**
     * Lays a running plane-mode Gravity Generator on the deck's top at {@code offset} from its middle, facing up, with a full buffer and
     * a field of {@code radius}: for {@link #build}'s {@code extra}, so it is aboard when the deck is assembled.
     */
    public static void generatorOn(ServerLevel level, BlockPos top, BlockPos offset, int radius) {
        BlockPos at = top.offset(offset);
        level.setBlock(at, com.voidreclaimer.registry.ModBlocks.GRAVITY_GENERATOR.get().defaultBlockState(), 3);
        if (level.getBlockEntity(at) instanceof com.voidreclaimer.station.GravityGeneratorBlockEntity generator) {
            generator.setRadius(radius);
            generator.energy().receiveEnergy(generator.energyCapacity(), false);
        }
    }

    /** The Gravity Generator aboard the deck, in its plot, or null. */
    public static com.voidreclaimer.station.GravityGeneratorBlockEntity generatorAboard(ServerLevel level, Deck deck) {
        for (BlockPos at : com.voidreclaimer.ship.Ships.blocksOf(level, deck.ship())) {
            if (level.getBlockEntity(at) instanceof com.voidreclaimer.station.GravityGeneratorBlockEntity generator) {
                return generator;
            }
        }
        return null;
    }

    /** Spins the deck about its own up and moves it along, from now on (nothing slows a ship in deep space). */
    public static void setMoving(Deck deck, double spin, Vec3 drift) {
        RigidBodyHandle handle = RigidBodyHandle.of(deck.ship());
        Vec3 up = deck.ship().logicalPose().transformNormal(new Vec3(0, 1, 0)).normalize();
        handle.addLinearAndAngularVelocity(new Vector3d(drift.x, drift.y, drift.z), new Vector3d(up.x, up.y, up.z).mul(spin));
    }

    /** How far the deck has turned since {@code before}, in degrees. */
    public static double turnedSince(Deck deck, Quaterniond before) {
        Quaterniond now = new Quaterniond(deck.ship().logicalPose().orientation());
        return Math.toDegrees(now.difference(before, new Quaterniond()).angle());
    }
}
