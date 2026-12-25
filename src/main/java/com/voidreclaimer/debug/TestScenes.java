package com.voidreclaimer.debug;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.kinetics.base.DirectionalKineticBlock;
import com.simibubi.create.content.kinetics.motor.CreativeMotorBlockEntity;
import com.voidreclaimer.Config;
import com.voidreclaimer.compat.cc.CCCompat;
import com.voidreclaimer.compat.cc.DockSceneComputer;
import com.voidreclaimer.helper.HelperDrone;
import com.voidreclaimer.helper.HelperLinks;
import com.voidreclaimer.launch.LaunchComplex;
import com.voidreclaimer.launch.LaunchControllerBlockEntity;
import com.voidreclaimer.launch.LaunchPad;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModFluids;
import com.voidreclaimer.registry.ModMaterials;
import com.voidreclaimer.ship.ChemicalThrusterBlockEntity;
import com.voidreclaimer.ship.ElectricThrusterBlockEntity;
import com.voidreclaimer.ship.HelmBlock;
import com.voidreclaimer.ship.HelmBlockEntity;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.space.ModDimensions;
import com.voidreclaimer.station.DockingClampBlock;
import com.voidreclaimer.station.StationAssembly;
import com.voidreclaimer.station.StationCoreBlock;
import com.voidreclaimer.station.StationCoreBlockEntity;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/**
 * Ready-made setups for checks: one command builds a scene in deep space, far from any play, through the real assembly code, so a
 * check starts at the thing being looked at. Each scene has its own spot and can be built again over itself.
 */
public final class TestScenes {
    /** Half the arena's floor, in blocks: room for the biggest body with the camera at fit distance. */
    public static final int ARENA_HALF = 64;
    public static final int ARENA_WALL = 48;
    private static final int SPACING = 512;
    private static final BlockPos FIRST = new BlockPos(20_000, 200, 20_000);
    private static final Direction PAD_FACING = Direction.SOUTH;
    private static final int STRIPE = 16;
    private static final int LAMP = 8;
    private static final String STATION_NAME = "Test Station";
    private static final String SHIP_NAME = "Test Ship";
    private static final String DOCK_STATION_NAME = "Test Dock";
    private static final String DOCK_SHIP_NAME = "Test Dock Ship";
    /** How far north of the dock scene's ship its Docking Clamp stands, in blocks: a few seconds' flight, well inside the docking range. */
    public static final int DOCK_GAP = 26;
    /** What the ship scene renames a Test Ship with no Helm left, so it is never gone back to. */
    public static final String SHIP_WRECK_NAME = "Test Ship wreck";
    /** How far, in blocks, the ship scene builds from a wreck of its own. */
    public static final int SHIP_CLEARANCE = 24;
    /** The most blocks the ship scene's assembly gathers: far more than it has. */
    private static final int SHIP_BLOCKS = 64;
    private static final int SHIP_FUEL = 4000;
    private static final int SHIP_CHARGE = 2000;
    /** Far enough apart that the fastest body, at 40 m/s, has over two seconds between gates. */
    private static final int GATE_GAP = 96;
    /** Half a gate's hole: every body fits through with room to spare. */
    public static final int GATE_HALF = 12;
    /** Each gate's offset from the line: a straight for top speed, a slalom for handling, a straight to stop in. */
    private static final int[][] GATE_OFFSETS = {{0, 0}, {0, 0}, {32, 0}, {32, 16}, {-32, 16}, {-32, -16}, {0, -16}, {0, 0}, {0, 0}};

    /** The scenes, by name in the command. The {@code PERF_} ones are {@link PerfScenes}, to measure frame and tick costs in, in an area of their own. */
    public enum Scene {
        ARENA, LAUNCH, DRONES, STATION, SPEEDWAY, SHIP, HEAVY, FRAMES, ORBIT, BOOTS, DOCK, RING, BIGRING, PORTAL, PORTAL_LOOSE, OWED, BASE, BALANCE, MK2, PORTAL_FLYER, SHIP_ROCK, TUBES,
        PERF_HATCHES, PERF_HOLO, PERF_SOLAR, PERF_ITEMS, PERF_BODIES, PERF_CLOUD, PERF_ALL, PERF_DISPLAY, PERF_COLLIDE, PERF_FLYBY, PERF_CAMERAS;

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }

        /** Whether this is one of the {@link PerfScenes}. */
        public boolean perf() {
            return name().startsWith("PERF_");
        }
    }

    /** Where to stand to look at a scene. */
    public record View(Vec3 at, float yaw, float pitch) {}

    private TestScenes() {}

    /** The centre of a scene. */
    public static BlockPos origin(Scene scene) {
        return scene.perf() ? PerfScenes.origin(scene) : FIRST.offset(scene.ordinal() * SPACING, 0, 0);
    }

    /** Builds a scene in deep space. {@code owner} owns its drones and station, and may be null in a test. */
    public static View build(ServerLevel space, Scene scene, @Nullable UUID owner) {
        if (!space.dimension().equals(ModDimensions.DEEP_SPACE)) {
            throw new IllegalArgumentException("scenes are built in deep space");
        }
        BlockPos origin = origin(scene);
        if (scene.perf()) {
            return PerfScenes.build(space, scene, origin);
        }
        return switch (scene) {
            case ARENA -> {
                arena(space, origin, ARENA_HALF, ARENA_WALL);
                yield new View(Vec3.atCenterOf(origin.above(4)), 0f, 0f);
            }
            case LAUNCH -> launch(space, origin);
            case DRONES -> drones(space, origin, owner);
            case STATION -> station(space, origin, owner);
            case SPEEDWAY -> speedway(space, origin);
            case SHIP -> ship(space, origin);
            case FRAMES -> FrameScenes.build(space, origin);
            case ORBIT -> OrbitScene.build(space, origin);
            case BOOTS -> BootsScene.build(space, origin);
            case DOCK -> dock(space, origin, owner);
            case RING -> RingScene.build(space, origin);
            case BIGRING -> RingScene.build(space, origin, RingScene.Size.BIG);
            case PORTAL -> PortalScene.build(space, origin, false);
            case PORTAL_LOOSE -> PortalScene.build(space, origin, true);
            case OWED -> LookWorld.build(space, origin, owner).view();
            case BASE -> BaseScene.build(space, origin, owner == null ? null : space.getServer().getPlayerList().getPlayer(owner)).view();
            case BALANCE -> BalanceScene.build(space, origin);
            case MK2 -> Mk2Scene.build(space, origin, owner == null ? null : space.getServer().getPlayerList().getPlayer(owner)).view();
            case PORTAL_FLYER -> PortalFlyerScene.build(space, origin, owner == null ? null : space.getServer().getPlayerList().getPlayer(owner)).view();
            case SHIP_ROCK -> ShipRockScene.build(space, origin);
            case TUBES -> StationTubeScene.build(space, origin);
            case HEAVY -> {
                HeavyShips.removeAll(space);
                for (HeavyShips.Case which : HeavyShips.Case.values()) {
                    HeavyShips.build(space, HeavyShips.spot(origin, which), which);
                }
                yield new View(Vec3.atCenterOf(origin).add(-70, 30, 0), -90f, 20f);
            }
            default -> throw new IllegalStateException(scene + " is built by PerfScenes");
        };
    }

    /**
     * The name every ship of a scene that takes its old ships away and builds new ones in the same command starts with, or null for a scene
     * that does not (the ring waits for its own, the ship scene leaves its old ones, the others build ships of no scene's name). Ships
     * assembled in the tick another is removed are pushed about by it (the ring's rebuild had a vessel 0.9 of a block up and one rolled 8
     * degrees before its clamps looked): a scene in this list is built {@link #SETTLE_TICKS} ticks after its old ships go (idea
     * t1122b-scene-rebuild-settle), and the `scene` command does that.
     */
    @Nullable
    public static String replacedShipsPrefix(Scene scene) {
        if (scene.perf()) {
            return PerfScenes.hasShips(scene) ? PerfScenes.prefix(scene) : null;
        }
        return switch (scene) {
            case HEAVY -> HeavyShips.PREFIX;
            case FRAMES -> FrameScenes.PREFIX;
            case ORBIT -> OrbitScene.PREFIX;
            case BOOTS -> BootsScene.PREFIX;
            case PORTAL, PORTAL_LOOSE -> PortalScene.PREFIX;
            case BALANCE -> BalanceScene.PREFIX;
            case MK2 -> Mk2Scene.PREFIX;
            case PORTAL_FLYER -> PortalFlyerScene.PREFIX;
            case SHIP_ROCK -> ShipRockScene.PREFIX;
            default -> null;
        };
    }

    /** Ticks between taking a scene's old ships away and building the new ones: the ring's own settle. */
    public static final int SETTLE_TICKS = RingScene.SETTLE_TICKS;

    /** Takes away the old ships of a scene the way its own build would, and returns how many it took: 0 for a scene that has none to take ({@link #replacedShipsPrefix}). */
    public static int removeOldShips(ServerLevel space, Scene scene, BlockPos origin) {
        String prefix = replacedShipsPrefix(scene);
        if (prefix == null) {
            return 0;
        }
        int old = (int) SubLevelContainer.getContainer(space).getAllSubLevels().stream()
                .filter(ship -> !ship.isRemoved() && ship.getName() != null && ship.getName().startsWith(prefix)).count();
        if (scene.perf()) {
            PerfScenes.remove(space, scene, origin);
            return old;
        }
        switch (scene) {
            case HEAVY -> HeavyShips.removeAll(space);
            case FRAMES -> FrameScenes.remove(space, origin);
            case ORBIT -> OrbitScene.removeAll(space);
            case BOOTS -> BootsScene.remove(space, origin);
            case PORTAL, PORTAL_LOOSE -> PortalScene.remove(space);
            case BALANCE -> BalanceScene.remove(space, origin);
            case MK2 -> Mk2Scene.remove(space, origin);
            case PORTAL_FLYER -> PortalFlyerScene.remove(space);
            case SHIP_ROCK -> ShipRockScene.remove(space, origin);
            default -> { }
        }
        return old;
    }

    /** The speedway's gates, first to last. */
    public static List<GateTimer.Gate> speedwayGates(BlockPos origin) {
        List<GateTimer.Gate> gates = new ArrayList<>();
        for (int i = 0; i < GATE_OFFSETS.length; i++) {
            gates.add(new GateTimer.Gate(origin.getX() + 0.5 + GATE_OFFSETS[i][0], origin.getY() + 0.5 + GATE_OFFSETS[i][1], origin.getZ() + i * GATE_GAP, GATE_HALF));
        }
        return gates;
    }

    /** A line of lit gates down +z, timed by {@link Speedway}: green to start, red to finish. */
    private static View speedway(ServerLevel level, BlockPos origin) {
        List<GateTimer.Gate> gates = speedwayGates(origin);
        for (int i = 0; i < gates.size(); i++) {
            GateTimer.Gate gate = gates.get(i);
            BlockPos centre = BlockPos.containing(gate.x(), gate.y(), gate.z());
            Block frame = i == 0 ? Blocks.LIME_CONCRETE : i == gates.size() - 1 ? Blocks.RED_CONCRETE : Blocks.WHITE_CONCRETE;
            int edge = GATE_HALF + 1;
            for (int a = -edge; a <= edge; a++) {
                BlockState state = a % LAMP == 0 ? Blocks.SEA_LANTERN.defaultBlockState() : frame.defaultBlockState();
                set(level, centre.offset(a, edge, 0), state);
                set(level, centre.offset(a, -edge, 0), state);
                set(level, centre.offset(edge, a, 0), state);
                set(level, centre.offset(-edge, a, 0), state);
            }
        }
        Speedway.open(gates);
        return new View(Vec3.atCenterOf(origin.north(GATE_GAP / 2)), 0f, 0f);
    }

    /** A pale floor with a back and a side wall, lit, with a line every 16 blocks to read sizes by. Dark bodies show up against it. */
    public static void arena(ServerLevel level, BlockPos origin, int half, int wall) {
        for (int a = -half; a < half; a++) {
            for (int b = -half; b < half; b++) {
                set(level, origin.offset(a, 0, b), panel(a, b));
            }
            for (int up = 1; up < wall; up++) {
                set(level, origin.offset(a, up, half), panel(a, up));
                set(level, origin.offset(-half, up, a), panel(a, up));
            }
        }
    }

    /** The arena's floor and wall pattern: white concrete, a light grey stripe every 16 blocks, a sea lantern every 8. */
    public static BlockState panel(int a, int b) {
        if (a % LAMP == 0 && b % LAMP == 0) {
            return Blocks.SEA_LANTERN.defaultBlockState();
        }
        return (a % STRIPE == 0 || b % STRIPE == 0 ? Blocks.LIGHT_GRAY_CONCRETE : Blocks.WHITE_CONCRETE).defaultBlockState();
    }

    private static void set(ServerLevel level, BlockPos pos, BlockState state) {
        level.setBlock(pos, state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
    }

    /** A complete launch complex turned by a creative motor, with payloads loaded. */
    private static View launch(ServerLevel level, BlockPos pos) {
        if (level.getBlockEntity(pos) instanceof LaunchControllerBlockEntity old) {
            LaunchComplex.disassemble(old);
        }
        level.setBlock(pos, ModBlocks.LAUNCH_CONTROLLER.get().defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, PAD_FACING), Block.UPDATE_ALL);
        for (BlockPos cell : LaunchPad.ring(pos, PAD_FACING)) {
            level.setBlock(cell, ModBlocks.SCAFFOLD.get().defaultBlockState(), Block.UPDATE_ALL);
        }
        level.setBlock(pos.relative(PAD_FACING.getOpposite()), AllBlocks.CREATIVE_MOTOR.get().defaultBlockState()
                .setValue(DirectionalKineticBlock.FACING, PAD_FACING), Block.UPDATE_ALL);
        // A creative motor starts at 16 RPM, too slow for the complex to ever fire.
        if (level.getBlockEntity(pos.relative(PAD_FACING.getOpposite())) instanceof CreativeMotorBlockEntity motor) {
            motor.generatedSpeed.setValue(Config.MASS_DRIVER_MIN_RPM.get());
        }
        if (level.getBlockEntity(pos) instanceof LaunchControllerBlockEntity controller) {
            LaunchComplex.assemble(controller);
            var slots = level.getCapability(Capabilities.ItemHandler.BLOCK, pos, null);
            if (slots != null) {
                ItemHandlerHelper.insertItem(slots, new ItemStack(ModMaterials.DYSON_SWARM_SATELLITE_PAYLOAD.get(), 16), false);
            }
        }
        return new View(Vec3.atCenterOf(LaunchPad.centre(pos, PAD_FACING)).add(26, 18, 0), 90f, 20f);
    }

    /** A ferry between two chests, and a miner working a line of rock into a third. */
    private static View drones(ServerLevel level, BlockPos pos, @Nullable UUID owner) {
        level.getEntitiesOfClass(HelperDrone.class, new AABB(pos).inflate(32)).forEach(HelperDrone::discard);
        BlockPos from = pos.offset(-8, 0, -4);
        BlockPos to = pos.offset(8, 0, -4);
        BlockPos rockChest = pos.offset(-8, 0, 4);
        for (BlockPos chest : new BlockPos[] {from, to, rockChest}) {
            level.setBlock(chest, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            level.setBlock(chest, Blocks.CHEST.defaultBlockState(), Block.UPDATE_ALL);
        }
        BlockEntity source = level.getBlockEntity(from);
        if (source instanceof Container container) {
            for (int slot = 0; slot < 6; slot++) {
                container.setItem(slot, new ItemStack(Items.STONE, 64));
            }
        }
        BlockPos rock = pos.offset(4, 0, 4);
        for (int i = 0; i < 6; i++) {
            level.setBlock(rock.offset(i, 0, 0), ModBlocks.ASTEROID_SILICATE.get().defaultBlockState(), Block.UPDATE_ALL);
        }
        HelperDrone.spawn(level, Vec3.atCenterOf(from.above(2)), new HelperLinks(Optional.of(from), Optional.of(to)), owner);
        HelperDrone.spawn(level, Vec3.atCenterOf(rockChest.above(2)),
                new HelperLinks(Optional.empty(), Optional.of(rockChest), Optional.of(rock)), owner);
        return new View(Vec3.atCenterOf(pos).add(0, 12, -18), 0f, 30f);
    }

    /**
     * A small ship with a Helm, fuelled and charged, facing north: built once, so building again only goes back to it, wherever it has
     * flown. A ship of that name with no Helm left (a wreck, or a piece that broke off) is no ship to fly: it is renamed
     * {@link #SHIP_WRECK_NAME} and a new ship is built, above the usual spot while a wreck still lies there.
     */
    private static View ship(ServerLevel level, BlockPos origin) {
        List<ServerSubLevel> named = SubLevelContainer.getContainer(level).getAllSubLevels().stream()
                .filter(ship -> !ship.isRemoved() && SHIP_NAME.equals(ship.getName())).toList();
        for (ServerSubLevel ship : named) {
            if (hasHelm(level, ship)) {
                var at = ship.logicalPose().position();
                return new View(new Vec3(at.x(), at.y() + 4.0, at.z() + 4.0), 180f, 30f);
            }
        }
        named.forEach(wreck -> wreck.setName(SHIP_WRECK_NAME));
        List<Vec3> wrecks = SubLevelContainer.getContainer(level).getAllSubLevels().stream()
                .filter(ship -> !ship.isRemoved() && SHIP_WRECK_NAME.equals(ship.getName()))
                .map(ship -> new Vec3(ship.logicalPose().position().x(), ship.logicalPose().position().y(), ship.logicalPose().position().z())).toList();
        BlockPos pos = shipSpot(origin, wrecks);
        buildShip(level, pos, SHIP_NAME);
        return new View(Vec3.atBottomCenterOf(pos.above(4).south(4)), 180f, 30f);
    }

    /**
     * The scene ship: a keel of iron with a Helm on it, an engine with its motor and fuel, and jets to turn it, its bow to the north,
     * assembled with {@code pos} as the keel's middle and named {@code name}. Null if Sable would not assemble it.
     */
    @Nullable
    private static ServerSubLevel buildShip(ServerLevel level, BlockPos pos, String name) {
        for (int along = -3; along <= 1; along++) {
            level.setBlock(pos.offset(0, 0, along), Blocks.IRON_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
        }
        level.setBlock(pos.above(), ModBlocks.HELM.get().defaultBlockState().setValue(HelmBlock.FACING, Direction.NORTH), Block.UPDATE_ALL);
        // The engine takes its shaft from behind, so the motor sits between it and the keel.
        level.setBlock(pos.south(2), AllBlocks.CREATIVE_MOTOR.get().defaultBlockState().setValue(DirectionalKineticBlock.FACING, Direction.SOUTH), Block.UPDATE_ALL);
        BlockPos engine = pos.south(3);
        level.setBlock(engine, ModBlocks.CHEMICAL_THRUSTER.get().defaultBlockState().setValue(DirectionalKineticBlock.FACING, Direction.SOUTH), Block.UPDATE_ALL);
        if (level.getBlockEntity(engine) instanceof ChemicalThrusterBlockEntity thruster) {
            thruster.tank().fill(new FluidStack(ModFluids.NEBULITE_PROPELLANT.source().get(), SHIP_FUEL), IFluidHandler.FluidAction.EXECUTE);
        }
        // A jet each way at the bow and at the stern, so the Helm can yaw and pitch both ways.
        for (BlockPos end : new BlockPos[] {pos.north(3), pos.south()}) {
            for (Direction way : new Direction[] {Direction.WEST, Direction.EAST, Direction.UP, Direction.DOWN}) {
                BlockPos jet = end.relative(way);
                level.setBlock(jet, ModBlocks.RCS_THRUSTER.get().defaultBlockState().setValue(BlockStateProperties.FACING, way), Block.UPDATE_ALL);
                if (level.getBlockEntity(jet) instanceof ElectricThrusterBlockEntity electric) {
                    electric.energy().receiveEnergy(SHIP_CHARGE, false);
                }
            }
        }
        // The jets above sit over and beside the keel's own line and push straight away from it, so none of them can roll the ship.
        // A stub wing each side with a jet over and under it gives the Helm its roll, both ways.
        for (Direction side : new Direction[] {Direction.WEST, Direction.EAST}) {
            BlockPos wing = pos.north().relative(side);
            level.setBlock(wing, Blocks.IRON_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
            for (Direction way : new Direction[] {Direction.UP, Direction.DOWN}) {
                BlockPos jet = wing.relative(way);
                level.setBlock(jet, ModBlocks.RCS_THRUSTER.get().defaultBlockState().setValue(BlockStateProperties.FACING, way), Block.UPDATE_ALL);
                if (level.getBlockEntity(jet) instanceof ElectricThrusterBlockEntity electric) {
                    electric.energy().receiveEnergy(SHIP_CHARGE, false);
                }
            }
        }
        var gathered = SubLevelAssemblyHelper.gatherConnectedBlocks(pos, level, SHIP_BLOCKS, null);
        ServerSubLevel ship = SubLevelAssemblyHelper.assembleBlocks(level, pos, gathered.blocks(), gathered.boundingBox());
        if (ship != null) {
            ship.setName(name);
        }
        return ship;
    }

    private static boolean hasHelm(ServerLevel level, ServerSubLevel ship) {
        for (BlockPos block : Ships.blocksOf(level, ship)) {
            if (level.getBlockEntity(block) instanceof HelmBlockEntity) {
                return true;
            }
        }
        return false;
    }

    /**
     * Where the ship scene builds: {@code origin}, or the first spot above it, in steps of {@link #SHIP_CLEARANCE}, that no wreck lies
     * within that distance of, so a new ship is never assembled inside an old one.
     */
    public static BlockPos shipSpot(BlockPos origin, List<Vec3> wrecks) {
        BlockPos pos = origin;
        for (int step = 0; step < 8; step++) {
            Vec3 centre = Vec3.atCenterOf(pos);
            if (wrecks.stream().noneMatch(wreck -> wreck.distanceTo(centre) < SHIP_CLEARANCE)) {
                return pos;
            }
            pos = pos.above(SHIP_CLEARANCE);
        }
        return pos;
    }

    /**
     * A station and a ship to dock with it (n1116z-ap): the clamp stands {@link #DOCK_GAP} blocks north of the ship's keel, looking south, with
     * a redstone block over it to power it, on a core's station named {@value #DOCK_STATION_NAME}; the ship ({@value #DOCK_SHIP_NAME}) is
     * the scene ship, its bow to the clamp, free to fly in. With CC loaded a computer on the ship beside its Helm runs {@code dock}, the
     * ROM's autopilot program, so the ship docks by itself; without CC, {@code debug sit} and {@code debug helm script <pos> command dock}
     * do the same. Built once, as the other ships are: building again goes back to the station and the ship, wherever it is, docked or not
     * ({@code debug dock off} lets it go). A ship of that name with no Helm left is renamed {@link #SHIP_WRECK_NAME} and a new one built.
     */
    private static View dock(ServerLevel level, BlockPos origin, @Nullable UUID owner) {
        BlockPos clamp = origin.north(DOCK_GAP);
        boolean stationBuilt = SubLevelContainer.getContainer(level).getAllSubLevels().stream()
                .anyMatch(sub -> !sub.isRemoved() && DOCK_STATION_NAME.equals(sub.getName()));
        if (!stationBuilt) {
            level.setBlock(clamp.north(2), ModBlocks.STATION_CORE.get().defaultBlockState().setValue(StationCoreBlock.FACING, Direction.NORTH), Block.UPDATE_ALL);
            level.setBlock(clamp.north(), Blocks.IRON_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
            level.setBlock(clamp, ModBlocks.DOCKING_CLAMP.get().defaultBlockState().setValue(DockingClampBlock.FACING, Direction.SOUTH), Block.UPDATE_ALL);
            level.setBlock(clamp.above(), Blocks.REDSTONE_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
            if (level.getBlockEntity(clamp.north(2)) instanceof StationCoreBlockEntity core) {
                core.setStationName(DOCK_STATION_NAME);
                core.setOwner(owner);
                StationAssembly.assemble(core);
            }
        }
        List<ServerSubLevel> named = SubLevelContainer.getContainer(level).getAllSubLevels().stream()
                .filter(sub -> !sub.isRemoved() && DOCK_SHIP_NAME.equals(sub.getName())).toList();
        if (named.stream().noneMatch(sub -> hasHelm(level, sub))) {
            named.forEach(wreck -> wreck.setName(SHIP_WRECK_NAME));
            ServerSubLevel ship = buildShip(level, origin, DOCK_SHIP_NAME);
            if (ship != null && CCCompat.isLoaded()) {
                for (BlockPos block : Ships.blocksOf(level, ship)) {
                    if (level.getBlockEntity(block) instanceof HelmBlockEntity) {
                        DockSceneComputer.place(level, block.north());
                        break;
                    }
                }
            }
        }
        return new View(Vec3.atCenterOf(origin.north(DOCK_GAP / 2)).add(20, 6, 0), 90f, 12f);
    }

    /** A small assembled station with a core, built once: building again only goes back to it. */
    private static View station(ServerLevel level, BlockPos pos, @Nullable UUID owner) {
        // Asked of Sable directly: the station list only catches up on the next server tick.
        boolean built = SubLevelContainer.getContainer(level).getAllSubLevels().stream()
                .anyMatch(ship -> !ship.isRemoved() && STATION_NAME.equals(ship.getName()));
        if (!built) {
            for (int a = -4; a <= 4; a++) {
                for (int b = -2; b <= 2; b++) {
                    level.setBlock(pos.offset(a, -1, b), Blocks.IRON_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
                }
            }
            level.setBlock(pos, ModBlocks.STATION_CORE.get().defaultBlockState(), Block.UPDATE_ALL);
            level.setBlock(pos.offset(2, 0, 0), ModBlocks.HELM.get().defaultBlockState(), Block.UPDATE_ALL);
            if (level.getBlockEntity(pos) instanceof StationCoreBlockEntity core) {
                core.setStationName(STATION_NAME);
                core.setOwner(owner);
                StationAssembly.assemble(core);
            }
        }
        return new View(Vec3.atCenterOf(pos).add(0, 6, -14), 0f, 20f);
    }
}
