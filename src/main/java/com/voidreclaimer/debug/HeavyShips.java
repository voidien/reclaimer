package com.voidreclaimer.debug;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.kinetics.base.DirectionalKineticBlock;
import com.simibubi.create.content.kinetics.base.RotatedPillarKineticBlock;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.registry.ModBlocks;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import org.joml.Vector3d;

/**
 * The worst cases for Sable we know of, built with the real assembly code, for the ship-cost spike (`debug shipcost`): a big hollow
 * station, a field of rock pieces drifting into each other as a fractured asteroid would, a shuttle flying to and fro through a 16 x 16
 * frame, and a station with Create machines running aboard. Each is its own {@link Case} at its own spot; all of them together is the
 * test scene {@code heavy}. Every ship's name starts {@link #PREFIX}, so building again removes the last ones first.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class HeavyShips {
    public static final String PREFIX = "Heavy ";
    public static final String SHUTTLE = PREFIX + "shuttle";
    /** The big station's outside, in blocks: a hollow box this wide and long, {@link #STATION_HEIGHT} tall. */
    public static final int STATION_SIZE = 48;
    public static final int STATION_HEIGHT = 8;
    public static final int ROCKS = 40;
    /** The shuttle flies this far either side of its frame, at {@link #SHUTTLE_SPEED} blocks a second. */
    private static final int SHUTTLE_RUN = 24;
    private static final double SHUTTLE_SPEED = 8.0;
    private static final int FANS = 16;
    private static final int MOST_BLOCKS = 60_000;
    /** The cases sit this far apart along z, so none is near another. */
    private static final int CASE_SPACING = 160;

    public enum Case {
        STATION, ROCKS, SHUTTLE, MACHINES;

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    private HeavyShips() {}

    /** Where a case stands, from the scene's centre. */
    public static BlockPos spot(BlockPos origin, Case which) {
        return origin.offset(0, 0, which.ordinal() * CASE_SPACING);
    }

    /** Removes every heavy ship in the level. */
    public static void removeAll(ServerLevel level) {
        SubLevelContainer container = SubLevelContainer.getContainer(level);
        for (var ship : List.copyOf(container.getAllSubLevels())) {
            if (!ship.isRemoved() && ship.getName() != null && ship.getName().startsWith(PREFIX)) {
                HOME.remove(ship.getUniqueId());
                container.removeSubLevel(ship, dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason.REMOVED);
            }
        }
    }

    /** Builds one case at {@code at} and returns its ships. */
    public static List<ServerSubLevel> build(ServerLevel level, BlockPos at, Case which) {
        return switch (which) {
            case STATION -> List.of(station(level, at, STATION_SIZE));
            case ROCKS -> rocks(level, at, ROCKS);
            case SHUTTLE -> List.of(shuttle(level, at));
            case MACHINES -> List.of(machines(level, at));
        };
    }

    private static ServerSubLevel assemble(ServerLevel level, BlockPos seed, String name) {
        var gathered = SubLevelAssemblyHelper.gatherConnectedBlocks(seed, level, MOST_BLOCKS, null);
        ServerSubLevel ship = SubLevelAssemblyHelper.assembleBlocks(level, seed, gathered.blocks(), gathered.boundingBox());
        if (ship == null) {
            throw new IllegalStateException("Sable would not assemble " + name + " at " + seed);
        }
        ship.setName(name);
        return ship;
    }

    private static void set(ServerLevel level, BlockPos pos, BlockState state) {
        level.setBlock(pos, state, Block.UPDATE_CLIENTS);
    }

    /** A hollow box of iron, {@code size} square and {@link #STATION_HEIGHT} tall: about 5,800 blocks at the usual 48. */
    public static ServerSubLevel station(ServerLevel level, BlockPos at, int size) {
        int half = size / 2;
        BlockState iron = Blocks.IRON_BLOCK.defaultBlockState();
        for (int x = -half; x < half; x++) {
            for (int z = -half; z < half; z++) {
                for (int y = 0; y < STATION_HEIGHT; y++) {
                    boolean shell = y == 0 || y == STATION_HEIGHT - 1 || x == -half || x == half - 1 || z == -half || z == half - 1;
                    if (shell) {
                        set(level, at.offset(x, y, z), iron);
                    }
                }
            }
        }
        return assemble(level, at.offset(-half, 0, -half), PREFIX + "station");
    }

    /** {@code count} rough pieces of rock, 27 blocks each, set drifting and turning into each other. */
    public static List<ServerSubLevel> rocks(ServerLevel level, BlockPos at, int count) {
        RandomSource random = RandomSource.create(at.asLong());
        BlockState rock = ModBlocks.ASTEROID_SILICATE.get().defaultBlockState();
        List<ServerSubLevel> out = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            BlockPos corner = at.offset((i % 8) * 6 - 24, (i / 8 % 2) * 6, (i / 16) * 6 - 6 + (i / 8 % 2) * 3);
            for (BlockPos pos : BlockPos.betweenClosed(corner, corner.offset(2, 2, 2))) {
                set(level, pos, rock);
            }
            ServerSubLevel piece = assemble(level, corner, PREFIX + "rock " + i);
            Vector3d toward = new Vector3d(at.getX() - corner.getX(), at.getY() + 3 - corner.getY(), at.getZ() - corner.getZ()).normalize(0.6);
            RigidBodyHandle handle = RigidBodyHandle.of(piece);
            if (handle != null) {
                handle.addLinearAndAngularVelocity(toward, new Vector3d(random.nextGaussian(), random.nextGaussian(), random.nextGaussian()).mul(0.3));
            }
            out.add(piece);
        }
        return out;
    }

    /** An 18 x 18 frame of world blocks around a 16 x 16 hole, and a 6 x 4 x 10 hull ship that {@link #onLevelTick} flies through it. */
    private static ServerSubLevel shuttle(ServerLevel level, BlockPos at) {
        BlockState frame = Blocks.POLISHED_DEEPSLATE.defaultBlockState();
        for (int a = -9; a <= 8; a++) {
            for (int b = -9; b <= 8; b++) {
                if (a == -9 || a == 8 || b == -9 || b == 8) {
                    set(level, at.offset(a, b, 0), frame);
                }
            }
        }
        BlockPos start = at.offset(-3, -2, -SHUTTLE_RUN);
        BlockState hull = Blocks.IRON_BLOCK.defaultBlockState();
        for (int x = 0; x < 6; x++) {
            for (int y = 0; y < 4; y++) {
                for (int z = 0; z < 10; z++) {
                    if (x == 0 || x == 5 || y == 0 || y == 3 || z == 0 || z == 9) {
                        set(level, start.offset(x, y, z), hull);
                    }
                }
            }
        }
        ServerSubLevel ship = assemble(level, start, SHUTTLE);
        HOME.put(ship.getUniqueId(), at.getZ() + 0.5);
        return ship;
    }

    /** A 20 x 7 deck with a creative motor, shafts and gearboxes, and {@link #FANS} Encased Fans running on it. */
    private static ServerSubLevel machines(ServerLevel level, BlockPos at) {
        BlockState iron = Blocks.IRON_BLOCK.defaultBlockState();
        for (int x = -1; x <= 18; x++) {
            for (int z = -3; z <= 3; z++) {
                set(level, at.offset(x, -1, z), iron);
            }
        }
        set(level, at, AllBlocks.CREATIVE_MOTOR.get().defaultBlockState().setValue(DirectionalKineticBlock.FACING, Direction.EAST));
        for (int i = 0; i < FANS / 2; i++) {
            set(level, at.offset(2 * i + 1, 0, 0), AllBlocks.SHAFT.get().defaultBlockState().setValue(RotatedPillarKineticBlock.AXIS, Direction.Axis.X));
            BlockPos box = at.offset(2 * i + 2, 0, 0);
            set(level, box, AllBlocks.GEARBOX.get().defaultBlockState().setValue(RotatedPillarKineticBlock.AXIS, Direction.Axis.Y));
            set(level, box.north(), AllBlocks.ENCASED_FAN.get().defaultBlockState().setValue(DirectionalKineticBlock.FACING, Direction.NORTH));
            set(level, box.south(), AllBlocks.ENCASED_FAN.get().defaultBlockState().setValue(DirectionalKineticBlock.FACING, Direction.SOUTH));
        }
        return assemble(level, at.offset(0, -1, 0), PREFIX + "machines");
    }

    /** Flies the shuttle to and fro through its frame: toward the far side at its speed, then back, turning round at each end. */
    @SubscribeEvent
    static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.getGameTime() % 5 != 0) {
            return;
        }
        SubLevelContainer container = SubLevelContainer.getContainer(level);
        if (container == null) {
            return;
        }
        for (var sub : container.getAllSubLevels()) {
            if (!(sub instanceof ServerSubLevel ship) || ship.isRemoved() || !SHUTTLE.equals(ship.getName()) || !HOME.containsKey(ship.getUniqueId())) {
                continue;
            }
            RigidBodyHandle handle = RigidBodyHandle.of(ship);
            if (handle == null || !handle.isValid()) {
                continue;
            }
            Vector3d velocity = handle.getLinearVelocity(new Vector3d());
            double z = ship.logicalPose().position().z();
            double home = HOME.get(ship.getUniqueId());
            double way = velocity.z >= 0 ? 1.0 : -1.0;
            if (z - home > SHUTTLE_RUN) {
                way = -1.0;
            } else if (home - z > SHUTTLE_RUN) {
                way = 1.0;
            }
            Vector3d wanted = new Vector3d(0, 0, way * SHUTTLE_SPEED);
            handle.addLinearAndAngularVelocity(wanted.sub(velocity), handle.getAngularVelocity(new Vector3d()).negate());
        }
    }

    /** Each shuttle's frame, by its z, set when it is built: one loaded from a save stays where it is. */
    private static final java.util.Map<java.util.UUID, Double> HOME = new java.util.concurrent.ConcurrentHashMap<>();
}
