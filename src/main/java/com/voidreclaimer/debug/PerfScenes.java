package com.voidreclaimer.debug;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.body.Chassis;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BuiltinBodies;
import com.voidreclaimer.debug.TestScenes.Scene;
import com.voidreclaimer.display.HoloProjectorBlockEntity;
import com.voidreclaimer.dust.DustCloud;
import com.voidreclaimer.dust.DustField;
import com.voidreclaimer.dust.DustSensor;
import com.voidreclaimer.hull.IrisHatchBlock;
import com.voidreclaimer.hull.SlidingHatchBlock;
import com.voidreclaimer.link.BodyHost;
import com.voidreclaimer.link.HostRole;
import com.voidreclaimer.machine.Sunlight;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.shipcam.HullCameraBlock;
import com.voidreclaimer.shipcam.HullCameraBlockEntity;
import com.voidreclaimer.shipcam.ScreenJoin;
import com.voidreclaimer.shipcam.VideoScreenBlock;
import com.voidreclaimer.shipcam.VideoScreenBlockEntity;
import com.voidreclaimer.space.ModDimensions;
import com.voidreclaimer.weather.DebrisRock;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import org.joml.Vector3d;

/**
 * Test scenes to measure in (the owner's ask of 2026-12-01): each builds, through the real code, a realistic worst case of a cost the perf
 * sweep of that day found, in an area of deep space no other scene, test or showcase uses, and says which readout to run there:
 * {@code /vrclient framecost} for what a frame costs, {@code /void_reclaimer debug tickcost} for what a tick costs. Each scene's ships are
 * named {@link #prefix} and its entities carry {@link #tag}, so building it again takes the old ones away first, wherever they drifted to,
 * and clears the world blocks it set.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class PerfScenes {
    /** The first perf scene's middle; the others follow every {@link #SPACING} blocks east. 40,000 blocks or more from every other scene. */
    static final BlockPos FIRST = new BlockPos(-60_000, 200, 60_000);
    /** Far enough apart that no scene is within the longest render distance (32 chunks) of the next one's things. */
    public static final int SPACING = 1024;

    /** A hangar door's side, in blocks: the largest door there is ({@code DoorGroups.MOST}, 16 x 16), so a shuttle fits through. */
    public static final int DOOR = 16;
    public static final int DOORS = 2;
    /** An airlock's side: a 3 x 3 Iris Hatch. */
    public static final int AIRLOCK = 3;
    public static final int AIRLOCKS = 4;
    private static final int HANGAR_LENGTH = 24;

    /** The lattice ship's size and the spacing of its rods: 3,537 blocks of rods, near the hologram's 4,096-block copy and its vertex cap. */
    public static final int LATTICE_X = 33;
    public static final int LATTICE_Y = 17;
    public static final int LATTICE_Z = 33;
    public static final int LATTICE_STEP = 4;
    public static final int SHIP_PROJECTORS = 4;
    public static final int BODY_PROJECTORS = 2;
    private static final int PROJECTOR_GAP = 4;

    /** A farm of 10 by 10 Solar Panels and, beside it, 10 by 5 Solar Trackers two blocks apart. */
    public static final int PANELS_SIDE = 10;
    public static final int PANELS = PANELS_SIDE * PANELS_SIDE;
    public static final int TRACKERS_ACROSS = 10;
    public static final int TRACKERS_DEEP = 5;
    public static final int TRACKERS = TRACKERS_ACROSS * TRACKERS_DEEP;

    /** As {@code ShipCostBench.manyLooseThingsBench}, the 2.14 ms tick of 2026-12-01: loose items, and still debris rocks kept at this many. */
    public static final int LOOSE_ITEMS = 300;
    public static final int LOOSE_ROCKS = 50;
    /** Items over the spinning deck and in the gravity fields, besides the bench's. */
    public static final int SPIN_ITEMS = 16;
    public static final int FIELD_ITEMS = 16;
    public static final int FIELD_GENERATORS = 4;
    private static final int FIELD_RADIUS = 8;
    /** The spinning deck's turn, as the bench's spinning decks: a radian a second. */
    public static final double SPIN = 1.0;
    public static final int SPINNER_AT = 34;
    public static final int FIELD_AT = -36;
    /** How far round the items' middle the scene's loose things lie (the rocks and the spinner's items reach 39). */
    public static final int ITEMS_REACH = 48;

    /** The bodies scene: five Colossi and three Mechs, each on a deck of its own, on the decks of {@code TickCostBench.parkedBigBodiesBench}. */
    public static final int BODIES = 8;
    /** How far past its half-width one of the smaller decks is cleared each way. */
    public static final int DECK_CLEAR = 4;
    /** The chunks each way round the bodies scene's middle to wait for: its farthest deck corner is 98 blocks out. */
    public static final int BODIES_RADIUS = 7;
    /** The chunks each way round the all-in-one scene's middle to wait for: its farthest blocks are 78 blocks out. */
    public static final int ALL_RADIUS = 5;

    /** The scanner's reach (CloudScannerRenderer.RANGE): clouds whose edge is within it are drawn. */
    public static final double SCANNER_RANGE = 512.0;
    /** How far from the cloud scene's middle a cloud is looked for. */
    public static final double CLOUD_SEARCH = 2048.0;

    /**
     * Where each part of the all-in-one scene stands, from its middle: in view together from {@link #ALL_VIEW}, the projectors within the
     * 48 blocks they are drawn from, and the lattice the nearest ship to each of them (a projector shows the nearest within 64).
     */
    public static final BlockPos ALL_PROJECTORS = new BlockPos(0, 4, -8);
    public static final BlockPos ALL_LATTICE = new BlockPos(-16, 0, 0);
    public static final BlockPos ALL_HANGAR = new BlockPos(-44, 0, 24);
    public static final BlockPos ALL_SOLAR = new BlockPos(36, 0, 40);
    public static final BlockPos ALL_ITEMS = new BlockPos(0, 0, 60);
    private static final BlockPos ALL_VIEW = new BlockPos(0, 20, -40);
    /** The holo scene's lattice corner and the middle of its projectors' row, from its middle: you stand 18 blocks before the row. */
    public static final BlockPos HOLO_LATTICE = new BlockPos(-LATTICE_X / 2, 0, 8);
    public static final BlockPos HOLO_PROJECTORS = new BlockPos(0, 0, -6);

    /** The collide scene: three pushers leaning on a bedrock wall, a pair leaning on each other, three crates resting touching. */
    public static final int PUSHERS = 3;
    public static final int PUSHER_SIDE = 5;
    public static final int CRATES = 3;
    public static final int CRATE_SIDE = 3;
    /** The wall's west face, from the scene's middle: two blocks of bedrock thick, which no crash can break. */
    public static final int WALL_X = 8;
    /** The middle block's z of the pair's lane and the crates' row, from the scene's middle. */
    public static final int PAIR_Z = 12;
    public static final int CRATE_Z = 24;
    public static final int COLLIDE_RADIUS = 4;

    /** The fly-by scene's ship: a hollow hull 21 long, 7 high and 9 wide, flying {@link #RUN} blocks each way of the middle, {@link #PASS} off you. */
    public static final String CRUISER = "cruiser";
    public static final int HULL_X = 21;
    public static final int HULL_Y = 7;
    public static final int HULL_Z = 9;
    public static final int RUN = 50;
    public static final int PASS = 16;
    public static final int FLYBY_RADIUS = 6;

    private static final int MOST_BLOCKS = 60_000;

    private PerfScenes() {}

    /** The middle of a perf scene. */
    public static BlockPos origin(Scene scene) {
        return FIRST.offset((scene.ordinal() - Scene.PERF_HATCHES.ordinal()) * SPACING, 0, 0);
    }

    /** What every ship of {@code scene} is named with first, such as {@code "Perf hatches: "}. */
    public static String prefix(Scene scene) {
        return "Perf " + scene.id().substring("perf_".length()) + ": ";
    }

    /** The tag every entity {@code scene} made carries. */
    public static String tag(Scene scene) {
        return VoidReclaimer.MOD_ID + "." + scene.id();
    }

    /** Whether {@code scene} makes ships, so the {@code scene} command takes its old ones away and waits for them to settle first. */
    public static boolean hasShips(Scene scene) {
        return switch (scene) {
            case PERF_HATCHES, PERF_HOLO, PERF_ITEMS, PERF_BODIES, PERF_ALL, PERF_COLLIDE, PERF_FLYBY, PERF_CAMERAS -> true;
            default -> false;
        };
    }

    /** The chunks each way round {@code scene}'s middle the {@code scene} command waits for. */
    public static int chunkRadius(Scene scene) {
        return switch (scene) {
            case PERF_BODIES -> BODIES_RADIUS;
            case PERF_ALL -> ALL_RADIUS;
            case PERF_COLLIDE -> COLLIDE_RADIUS;
            case PERF_FLYBY -> FLYBY_RADIUS;
            default -> SceneArrival.RADIUS;
        };
    }

    /** Builds {@code scene} at {@code origin}, taking away what an earlier build left first, and returns where to look from. */
    public static TestScenes.View build(ServerLevel level, Scene scene, BlockPos origin) {
        remove(level, scene, origin);
        return switch (scene) {
            case PERF_HATCHES -> {
                hangar(level, origin, scene);
                yield look(origin.offset(32, 14, -16), Vec3.atCenterOf(origin.offset(0, 8, 12)));
            }
            case PERF_HOLO -> {
                holo(level, origin.offset(HOLO_LATTICE), origin.offset(HOLO_PROJECTORS), scene);
                yield look(origin.offset(0, 4, -24), Vec3.atCenterOf(origin.offset(0, 6, 16)));
            }
            case PERF_SOLAR -> {
                solar(level, origin);
                yield look(origin.offset(5, 16, -30), Vec3.atCenterOf(origin.offset(5, 0, 0)));
            }
            case PERF_ITEMS -> {
                items(level, origin, scene);
                yield look(origin.offset(0, 18, -48), Vec3.atCenterOf(origin.offset(0, 2, 0)));
            }
            case PERF_BODIES -> {
                bodies(level, origin, scene);
                yield look(origin.offset(0, 40, 100), Vec3.atCenterOf(origin));
            }
            case PERF_CLOUD -> cloudView(level, origin);
            case PERF_ALL -> {
                items(level, origin.offset(ALL_ITEMS), scene);
                hangar(level, origin.offset(ALL_HANGAR), scene);
                holo(level, origin.offset(ALL_LATTICE), origin.offset(ALL_PROJECTORS), scene);
                solar(level, origin.offset(ALL_SOLAR));
                yield look(origin.offset(ALL_VIEW), Vec3.atCenterOf(origin.offset(0, 4, 30)));
            }
            // Nothing in the world: the scene command puts the display's load up in front of the view (PerfDisplay.show), facing south.
            case PERF_DISPLAY -> new TestScenes.View(Vec3.atCenterOf(origin.above(4)), 0f, 0f);
            case PERF_COLLIDE -> {
                collide(level, origin, scene);
                yield look(origin.offset(-24, 14, -46), Vec3.atCenterOf(origin.offset(0, 2, -6)));
            }
            case PERF_FLYBY -> {
                flyby(level, origin, scene);
                yield look(origin.offset(0, HULL_Y / 2 - 1, PASS), Vec3.atCenterOf(origin.offset(0, HULL_Y / 2, 0)));
            }
            case PERF_CAMERAS -> {
                cameras(level, origin, scene);
                yield look(origin.offset(CAMERAS_VIEW), Vec3.atCenterOf(origin.offset(CAMERAS_LOOK_AT)));
            }
            default -> throw new IllegalArgumentException(scene + " is no perf scene");
        };
    }

    /**
     * Takes away what {@code scene} made: every ship named for it and every entity tagged for it, wherever they are (a body shell or a loose
     * item can drift far), then the world blocks it set (the farm, the projectors, the fields' floor).
     */
    public static void remove(ServerLevel level, Scene scene, BlockPos origin) {
        SubLevelContainer container = SubLevelContainer.getContainer(level);
        for (var ship : List.copyOf(container.getAllSubLevels())) {
            if (!ship.isRemoved() && ship.getName() != null && ship.getName().startsWith(prefix(scene))) {
                container.removeSubLevel(ship, SubLevelRemovalReason.REMOVED);
            }
        }
        for (Entity entity : tagged(level, scene)) {
            com.voidreclaimer.space.hold.Holds.release(entity);
            entity.discard();
        }
        for (BoundingBox box : worldBlocks(scene, origin)) {
            for (BlockPos at : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
                // Only where it is loaded: a test's batch takes its scene down after its chunks may have gone, and asking would load them.
                if (level.isLoaded(at) && !level.getBlockState(at).isAir()) {
                    level.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            }
        }
    }

    /** The boxes of world blocks {@code scene} sets at {@code origin} (its ships' blocks are taken up into them as they are assembled). */
    public static List<BoundingBox> worldBlocks(Scene scene, BlockPos origin) {
        return switch (scene) {
            case PERF_HOLO -> List.of(projectorsBox(origin.offset(HOLO_PROJECTORS)));
            case PERF_SOLAR -> List.of(solarBox(origin));
            case PERF_ITEMS -> List.of(fieldBox(origin.offset(FIELD_AT, -2, 0)));
            case PERF_ALL -> List.of(fieldBox(origin.offset(ALL_ITEMS).offset(FIELD_AT, -2, 0)), projectorsBox(origin.offset(ALL_PROJECTORS)), solarBox(origin.offset(ALL_SOLAR)));
            case PERF_COLLIDE -> List.of(wallBox(origin));
            case PERF_CAMERAS -> List.of(camerasBox(origin));
            default -> List.of();
        };
    }

    /** The ships {@code scene} built that are still there. */
    public static List<ServerSubLevel> ships(ServerLevel level, Scene scene) {
        return SubLevelContainer.getContainer(level).getAllSubLevels().stream()
                .filter(ship -> ship instanceof ServerSubLevel && !ship.isRemoved() && ship.getName() != null && ship.getName().startsWith(prefix(scene)))
                .map(ship -> (ServerSubLevel) ship).toList();
    }

    /** Every entity in the level tagged for {@code scene} and not removed. */
    public static List<Entity> tagged(ServerLevel level, Scene scene) {
        List<Entity> found = new ArrayList<>();
        for (Entity entity : level.getAllEntities()) {
            if (entity != null && !entity.isRemoved() && entity.getTags().contains(tag(scene))) {
                found.add(entity);
            }
        }
        return found;
    }

    private static void set(ServerLevel level, BlockPos pos, BlockState state) {
        level.setBlock(pos, state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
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

    /** Clears every block within {@code reach} each way of {@code middle}: an asteroid there would be taken into a ship assembled after. */
    private static void clear(ServerLevel level, BlockPos middle, int x, int y, int z) {
        for (BlockPos at : BlockPos.betweenClosed(middle.offset(-x, -y, -z), middle.offset(x, y, z))) {
            if (!level.getBlockState(at).isAir()) {
                level.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
    }

    /**
     * Where to stand to look from {@code from} (the feet's block) at {@code at}: Minecraft's yaw is 0 looking south (+z) and 90 looking west,
     * its pitch positive looking down.
     */
    public static TestScenes.View look(BlockPos from, Vec3 at) {
        Vec3 feet = Vec3.atBottomCenterOf(from);
        Vec3 way = at.subtract(feet);
        double flat = Math.sqrt(way.x * way.x + way.z * way.z);
        float yaw = (float) Math.toDegrees(Math.atan2(-way.x, way.z));
        float pitch = (float) Math.toDegrees(Math.atan2(-way.y, flat));
        return new TestScenes.View(feet, yaw, pitch);
    }

    // ---- hatches ----

    /**
     * A hangar ship: an iron tube {@value #DOOR} blocks wide and high inside and {@value #HANGAR_LENGTH} long, shut at each end by a
     * {@value #DOOR} x {@value #DOOR} Sliding Hatch door, with two {@value #AIRLOCK} x {@value #AIRLOCK} Iris Hatch airlocks in each side wall,
     * every door shut. The tube runs south from {@code at}, its floor's middle.
     */
    static ServerSubLevel hangar(ServerLevel level, BlockPos at, Scene scene) {
        int half = DOOR / 2;
        BlockState iron = Blocks.IRON_BLOCK.defaultBlockState();
        clear(level, at.offset(0, DOOR / 2 + 1, HANGAR_LENGTH / 2), half + 3, half + 3, HANGAR_LENGTH / 2 + 3);
        for (int z = 0; z < HANGAR_LENGTH; z++) {
            for (int x = -half - 1; x <= half; x++) {
                set(level, at.offset(x, 0, z), iron);
                set(level, at.offset(x, DOOR + 1, z), iron);
            }
            for (int y = 1; y <= DOOR; y++) {
                set(level, at.offset(-half - 1, y, z), iron);
                set(level, at.offset(half, y, z), iron);
            }
        }
        // The doors, shut, sliding east to open: the default state of a hatch is a shut panel across z.
        BlockState door = ModBlocks.SLIDING_HATCH.get().defaultBlockState().setValue(SlidingHatchBlock.AXIS, Direction.Axis.Z).setValue(SlidingHatchBlock.SLIDE, Direction.EAST);
        for (int end : new int[] {0, HANGAR_LENGTH - 1}) {
            for (int x = -half; x < half; x++) {
                for (int y = 1; y <= DOOR; y++) {
                    set(level, at.offset(x, y, end), door);
                }
            }
        }
        BlockState iris = ModBlocks.IRIS_HATCH.get().defaultBlockState().setValue(IrisHatchBlock.AXIS, Direction.Axis.X);
        for (int wall : new int[] {-half - 1, half}) {
            for (int z0 : new int[] {4, HANGAR_LENGTH - 4 - AIRLOCK}) {
                for (int y = 2; y < 2 + AIRLOCK; y++) {
                    for (int z = z0; z < z0 + AIRLOCK; z++) {
                        set(level, at.offset(wall, y, z), iris);
                    }
                }
                placedByHand(level, at.offset(wall, 2, z0));
            }
        }
        for (int end : new int[] {0, HANGAR_LENGTH - 1}) {
            placedByHand(level, at.offset(0, 1, end));
        }
        return assemble(level, at, prefix(scene) + "hangar");
    }

    /**
     * Tells the block at {@code pos} it was placed, as a hand placing it would: a hatch door set block by block doesn't yet know its size,
     * and each segment of an Iris Hatch would draw an iris of its own (as the {@code HatchesExhibit} does it).
     */
    private static void placedByHand(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        state.getBlock().setPlacedBy(level, pos, state, null, ItemStack.EMPTY);
    }

    // ---- holo ----

    /**
     * Whether a block of the lattice ship stands at {@code x}, {@code y}, {@code z} from its corner: on a rod, where two of the three lie on
     * the {@value #LATTICE_STEP}-block grid. A frame of thin rods shows four faces a block, so its hologram is near the vertex cap.
     */
    public static boolean latticeCell(int x, int y, int z) {
        int onGrid = (x % LATTICE_STEP == 0 ? 1 : 0) + (y % LATTICE_STEP == 0 ? 1 : 0) + (z % LATTICE_STEP == 0 ? 1 : 0);
        return onGrid >= 2;
    }

    /** How many blocks the lattice ship has. */
    public static int latticeBlocks() {
        int count = 0;
        for (int x = 0; x < LATTICE_X; x++) {
            for (int y = 0; y < LATTICE_Y; y++) {
                for (int z = 0; z < LATTICE_Z; z++) {
                    count += latticeCell(x, y, z) ? 1 : 0;
                }
            }
        }
        return count;
    }

    /**
     * A lattice ship with its corner at {@code corner}, and a row of Holo Projectors in the world centred on {@code projectors}, each on an
     * iron block: the first {@value #SHIP_PROJECTORS} show the nearest ship (the lattice, within their 64-block search), the other
     * {@value #BODY_PROJECTORS} the body of whoever looks.
     */
    static ServerSubLevel holo(ServerLevel level, BlockPos corner, BlockPos projectors, Scene scene) {
        clear(level, corner.offset(LATTICE_X / 2, LATTICE_Y / 2, LATTICE_Z / 2), LATTICE_X / 2 + 2, LATTICE_Y / 2 + 2, LATTICE_Z / 2 + 2);
        BlockState iron = Blocks.IRON_BLOCK.defaultBlockState();
        BlockState copper = Blocks.CUT_COPPER.defaultBlockState();
        for (int x = 0; x < LATTICE_X; x++) {
            for (int y = 0; y < LATTICE_Y; y++) {
                for (int z = 0; z < LATTICE_Z; z++) {
                    if (latticeCell(x, y, z)) {
                        set(level, corner.offset(x, y, z), (x + y + z) % 2 == 0 ? iron : copper);
                    }
                }
            }
        }
        ServerSubLevel ship = assemble(level, corner, prefix(scene) + "lattice");
        int count = SHIP_PROJECTORS + BODY_PROJECTORS;
        for (int i = 0; i < count; i++) {
            BlockPos at = projectorAt(projectors, i);
            set(level, at.below(), iron);
            level.setBlock(at, ModBlocks.HOLO_PROJECTOR.get().defaultBlockState(), Block.UPDATE_ALL);
            if (level.getBlockEntity(at) instanceof HoloProjectorBlockEntity projector) {
                if (i < SHIP_PROJECTORS) {
                    projector.setShip();
                } else {
                    projector.setBody();
                }
            }
        }
        return ship;
    }

    /** The {@code i}th projector of a row centred on {@code middle}. */
    public static BlockPos projectorAt(BlockPos middle, int i) {
        int count = SHIP_PROJECTORS + BODY_PROJECTORS;
        return middle.offset(i * PROJECTOR_GAP - (count - 1) * PROJECTOR_GAP / 2, 0, 0);
    }

    private static BoundingBox projectorsBox(BlockPos middle) {
        BlockPos first = projectorAt(middle, 0);
        BlockPos last = projectorAt(middle, SHIP_PROJECTORS + BODY_PROJECTORS - 1);
        return new BoundingBox(first.getX(), first.getY() - 1, first.getZ(), last.getX(), last.getY(), last.getZ());
    }

    // ---- solar ----

    /**
     * A floor of smooth stone with {@value #PANELS} Solar Panels side by side on its west half and {@value #TRACKERS} Solar Trackers two
     * blocks apart on its east half, every one under open sky; {@code at} is the floor's middle, a block below the panels.
     */
    static void solar(ServerLevel level, BlockPos at) {
        BoundingBox box = solarBox(at);
        for (BlockPos pos : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.minY(), box.maxZ())) {
            set(level, pos, Blocks.SMOOTH_STONE.defaultBlockState());
        }
        for (BlockPos panel : panels(at)) {
            level.setBlock(panel, ModBlocks.SOLAR_PANEL.get().defaultBlockState(), Block.UPDATE_ALL);
        }
        for (BlockPos tracker : trackers(at)) {
            level.setBlock(tracker, ModBlocks.SOLAR_TRACKER.get().defaultBlockState(), Block.UPDATE_ALL);
        }
    }

    /** Where the farm's panels stand. */
    public static List<BlockPos> panels(BlockPos at) {
        List<BlockPos> out = new ArrayList<>();
        for (int x = 0; x < PANELS_SIDE; x++) {
            for (int z = 0; z < PANELS_SIDE; z++) {
                out.add(at.offset(x - 11, 1, z - 5));
            }
        }
        return out;
    }

    /** Where the farm's trackers stand: two blocks apart, so no two share a shaft. */
    public static List<BlockPos> trackers(BlockPos at) {
        List<BlockPos> out = new ArrayList<>();
        for (int x = 0; x < TRACKERS_ACROSS; x++) {
            for (int z = 0; z < TRACKERS_DEEP; z++) {
                out.add(at.offset(2 + 2 * x, 1, 2 * z - 4));
            }
        }
        return out;
    }

    private static BoundingBox solarBox(BlockPos at) {
        return new BoundingBox(at.getX() - 12, at.getY(), at.getZ() - 6, at.getX() + 21, at.getY() + 1, at.getZ() + 5);
    }

    // ---- items ----

    /**
     * {@code count} loose items two blocks apart, so no two merge into one stack, in rows of 20 by 3 by 5 round {@code at}: the bench's
     * layout ({@code ShipCostBench.manyLooseThingsBench}).
     */
    public static List<ItemEntity> looseItems(ServerLevel level, BlockPos at, int count) {
        List<ItemStack> kinds = List.of(new ItemStack(Items.COBBLESTONE), new ItemStack(Items.IRON_INGOT), new ItemStack(Items.COPPER_INGOT), new ItemStack(Items.GLASS));
        List<ItemEntity> items = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            items.add(item(level, Vec3.atCenterOf(at.offset((i % 20) * 2 - 20, (i / 20 % 3) * 2, (i / 60) * 2 - 5)), kinds.get(i % kinds.size())));
        }
        return items;
    }

    private static ItemEntity item(ServerLevel level, Vec3 where, ItemStack stack) {
        ItemEntity item = new ItemEntity(level, where.x, where.y, where.z, stack.copy(), 0.0, 0.0, 0.0);
        level.addFreshEntity(item);
        return item;
    }

    /**
     * Tops the debris rocks in {@code area} up to {@code count}, each new one still, 8 blocks over the bench's items round {@code at}, and
     * tagged {@code tag} when it is not null; returns the new ones. A rock lasts ten seconds, so the bench and the items scene call this
     * each second.
     */
    public static List<DebrisRock> topUpRocks(ServerLevel level, BlockPos at, AABB area, int count, @Nullable String tag) {
        int have = level.getEntitiesOfClass(DebrisRock.class, area).size();
        List<DebrisRock> added = new ArrayList<>();
        for (int i = have; i < count; i++) {
            DebrisRock rock = DebrisRock.launch(level, Vec3.atCenterOf(at.offset((i % 10) * 4 - 20, 8, (i / 10) * 4 - 10)), Vec3.ZERO);
            if (tag != null) {
                rock.addTag(tag);
            }
            added.add(rock);
        }
        return added;
    }

    /**
     * The bench's {@value #LOOSE_ITEMS} items and {@value #LOOSE_ROCKS} rocks round {@code at}; {@value #SPIN_ITEMS} more over a deck with a
     * mast {@value #SPINNER_AT} blocks east, spinning at {@value #SPIN} rad/s; and {@value #FIELD_ITEMS} more over a stone floor
     * {@code -FIELD_AT} blocks west with {@value #FIELD_GENERATORS} Gravity Generators running in it. Every item lasts until it is taken.
     */
    static void items(ServerLevel level, BlockPos at, Scene scene) {
        String tag = tag(scene);
        List<ItemEntity> items = new ArrayList<>(looseItems(level, at, LOOSE_ITEMS));
        topUpRocks(level, at, new AABB(at).inflate(ITEMS_REACH), LOOSE_ROCKS, tag);
        // The spinning deck, as the bench's: 11 blocks square with a mast 6 high, its items 2.5 over its top.
        BlockPos deck = at.offset(SPINNER_AT, -2, 0);
        clear(level, deck.above(3), 8, 6, 8);
        for (BlockPos pos : BlockPos.betweenClosed(deck.offset(-5, 0, -5), deck.offset(5, 0, 5))) {
            set(level, pos, Blocks.IRON_BLOCK.defaultBlockState());
        }
        for (int y = 1; y <= 6; y++) {
            set(level, deck.above(y), Blocks.IRON_BLOCK.defaultBlockState());
        }
        ServerSubLevel spinner = assemble(level, deck, prefix(scene) + "spinner");
        RigidBodyHandle handle = RigidBodyHandle.of(spinner);
        if (handle != null) {
            handle.addLinearAndAngularVelocity(new Vector3d(), new Vector3d(0, SPIN, 0));
            com.voidreclaimer.ship.motion.ShipG.reset(spinner);
        }
        Vec3 top = new Vec3(deck.getX() + 0.5, deck.getY() + 1.0, deck.getZ() + 0.5);
        ItemStack iron = new ItemStack(Items.IRON_INGOT);
        for (int i = 0; i < SPIN_ITEMS; i++) {
            items.add(item(level, top.add((i % 4) * 2.5 - 3.75, 2.5, (i / 4) * 2.5 - 3.75), iron));
        }
        // The fields: a floor with a generator in each quarter, its endless FE source under it, and items 4 blocks over the floor.
        BlockPos floor = at.offset(FIELD_AT, -2, 0);
        BoundingBox box = fieldBox(floor);
        for (BlockPos pos : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.minY(), box.maxZ())) {
            set(level, pos, Blocks.SMOOTH_STONE.defaultBlockState());
        }
        for (int i = 0; i < FIELD_GENERATORS; i++) {
            FrameScenes.generator(level, floor.offset(i % 2 == 0 ? -3 : 3, 1, i / 2 == 0 ? -3 : 3), Direction.UP, FIELD_RADIUS);
        }
        ItemStack cobble = new ItemStack(Items.COBBLESTONE);
        for (int i = 0; i < FIELD_ITEMS; i++) {
            items.add(item(level, Vec3.atBottomCenterOf(floor).add((i % 4) * 3 - 4.5, 4.0, (i / 4) * 3 - 4.5), cobble));
        }
        for (ItemEntity item : items) {
            item.setUnlimitedLifetime();
            item.addTag(tag);
        }
    }

    private static BoundingBox fieldBox(BlockPos floor) {
        return new BoundingBox(floor.getX() - 6, floor.getY(), floor.getZ() - 6, floor.getX() + 6, floor.getY() + 1, floor.getZ() + 6);
    }

    /** Where the loose things of {@code scene} lie, which {@link #onLevelTick} keeps the rocks of: null for a scene with none. */
    @Nullable
    static BlockPos itemsAt(Scene scene) {
        return scene == Scene.PERF_ITEMS ? origin(scene) : scene == Scene.PERF_ALL ? origin(scene).offset(ALL_ITEMS) : null;
    }

    /**
     * Keeps the rocks of a scene with loose things at {@value #LOOSE_ROCKS} each second, while its items are there and its middle ticks
     * entities: a rock lasts ten seconds, and the bench's tick had fifty all along.
     */
    @SubscribeEvent
    static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.getGameTime() % 20 != 0 || !ModDimensions.isDeepSpace(level)) {
            return;
        }
        for (Scene scene : new Scene[] {Scene.PERF_ITEMS, Scene.PERF_ALL}) {
            BlockPos at = itemsAt(scene);
            if (at == null || !level.isPositionEntityTicking(at)) {
                continue;
            }
            AABB area = new AABB(at).inflate(ITEMS_REACH);
            String tag = tag(scene);
            if (!level.getEntitiesOfClass(ItemEntity.class, area, item -> item.getTags().contains(tag)).isEmpty()) {
                topUpRocks(level, at, area, LOOSE_ROCKS, tag);
            }
        }
    }

    // ---- bodies ----

    /** A body's deck: its middle from the scene's, its size and clearing, its generator and field, and the body's place on it. */
    public record Parking(ResourceKey<Chassis> size, BlockPos middle, int half, int clear, BlockPos generator, int field, double x, double z) {}

    /**
     * Eight decks round {@code at}, one body each: two {@code large} on decks 61 blocks square cleared 14 past, with a field of 56 (as
     * {@code HeldBigLetGoGameTests} parks one), three {@code medium} on decks of 41 and three {@code small} on decks of 21. The bodies
     * scene stands the mod's own walkers on them, {@code TickCostBench.parkedBigBodiesBench} the test pack's big flying bodies.
     */
    public static List<Parking> parkings(BlockPos at, ResourceKey<Chassis> large, ResourceKey<Chassis> medium, ResourceKey<Chassis> small) {
        List<Parking> parkings = new ArrayList<>();
        for (int x : new int[] {-46, 46}) {
            parkings.add(new Parking(large, at.offset(x, 0, -46), 30, 14, new BlockPos(7, 0, -2), 56, 0.0, 0.0));
        }
        for (int x : new int[] {-78, -26, 26}) {
            parkings.add(new Parking(medium, at.offset(x, 0, 36), 20, DECK_CLEAR, new BlockPos(0, 0, -12), 40, -6.0, -6.0));
        }
        for (int z : new int[] {16, 46, 76}) {
            parkings.add(new Parking(small, at.offset(78, 0, z), 10, DECK_CLEAR, new BlockPos(0, 0, -8), 20, 0.0, 0.0));
        }
        return parkings;
    }

    /** The bodies scene's decks round {@code at}: five Colossi, the biggest body there is, and three Mechs. */
    public static List<Parking> bodyDecks(BlockPos at) {
        return parkings(at, BuiltinBodies.COLOSSUS, BuiltinBodies.COLOSSUS, BuiltinBodies.MECH);
    }

    /**
     * Each of {@link #bodyDecks} as a deck of iron with its Gravity Generator, an endless FE source under it so its field never goes dark,
     * and a shell of its body a block over the deck, which falls onto it and is held by the hold rule (config {@code gravity.holdBodies}).
     */
    static void bodies(ServerLevel level, BlockPos at, Scene scene) {
        BlockState iron = Blocks.IRON_BLOCK.defaultBlockState();
        for (Parking parking : bodyDecks(at)) {
            BlockPos middle = parking.middle();
            int reach = parking.half() + parking.clear();
            clear(level, middle, reach, reach, reach);
            for (BlockPos pos : BlockPos.betweenClosed(middle.offset(-parking.half(), 0, -parking.half()), middle.offset(parking.half(), 0, parking.half()))) {
                set(level, pos, iron);
            }
            FrameScenes.generator(level, middle.above().offset(parking.generator()), Direction.UP, parking.field());
            assemble(level, middle, prefix(scene) + parking.size().location().getPath() + " deck " + middle.getX() + " " + middle.getZ());
            BodyHost shell = BodyHost.spawn(level, new Vec3(middle.getX() + 0.5 + parking.x(), middle.getY() + 2.0, middle.getZ() + 0.5 + parking.z()),
                    HostRole.SHELL, Bodies.preset(parking.size()), null);
            shell.addTag(tag(scene));
        }
    }

    // ---- cloud ----

    /** Where the cloud scene puts you: inside {@code cloud} at {@code at}, with {@code inReach} clouds (it too) the scanner draws from there. */
    public record CloudSpot(DustCloud cloud, Vec3 at, int inReach) {}

    /**
     * The spot inside a cloud within {@link #CLOUD_SEARCH} blocks of {@code from} where the scanner draws the most clouds: halfway from a
     * cloud's middle to its edge on the side toward {@code from}, at its middle's height, kept within {@code minY} and {@code maxY}, and
     * only where {@code allowed} says. Ties go to the denser cloud, then to the nearer. Empty with no cloud in reach.
     */
    public static Optional<CloudSpot> cloudSpot(DustField field, Vec3 from, double minY, double maxY, java.util.function.Predicate<Vec3> allowed) {
        List<CloudSpot> spots = new ArrayList<>();
        for (DustCloud cloud : field.cloudsAround(from, CLOUD_SEARCH)) {
            Vec3 centre = cloud.center();
            if (centre.y < minY + 16 || centre.y > maxY - 16 || from.distanceTo(centre) > CLOUD_SEARCH + cloud.radius()) {
                continue;
            }
            Vec3 toward = new Vec3(from.x - centre.x, 0.0, from.z - centre.z);
            Vec3 way = toward.lengthSqr() < 1.0 ? new Vec3(1, 0, 0) : toward.normalize();
            Vec3 at = centre.add(way.scale(cloud.radius() * 0.5));
            if (!allowed.test(at)) {
                continue;
            }
            int inReach = 0;
            for (DustCloud near : field.cloudsAround(at, SCANNER_RANGE)) {
                if (near.surfaceDistance(at) <= SCANNER_RANGE) {
                    inReach++;
                }
            }
            spots.add(new CloudSpot(cloud, at, inReach));
        }
        return spots.stream().min(Comparator.comparingInt((CloudSpot spot) -> -spot.inReach())
                .thenComparingDouble(spot -> -spot.cloud().intensity())
                .thenComparingDouble(spot -> spot.at().distanceTo(from)));
    }

    /**
     * The cloud scene's spot in {@code level}, or empty with no dust field or no cloud near {@code origin}. Never inside a black hole's
     * pull: it would pull the player in, and it bends the dust there, so the cloud would not be where it is drawn.
     */
    public static Optional<CloudSpot> cloudSpot(ServerLevel level, BlockPos origin) {
        DustField field = DustField.of(level);
        java.util.function.Predicate<Vec3> outsidePulls = at -> {
            var hole = com.voidreclaimer.blackhole.BlackHolePull.nearest(level, at.x, at.z);
            return hole == null || at.distanceTo(hole.centre()) > hole.reach();
        };
        return field == null ? Optional.empty() : cloudSpot(field, Vec3.atCenterOf(origin), level.getMinBuildHeight(), level.getMaxBuildHeight(), outsidePulls);
    }

    /** Where the cloud scene puts you, looking at its cloud's middle; its middle when there is no cloud to go to. */
    private static TestScenes.View cloudView(ServerLevel level, BlockPos origin) {
        return cloudSpot(level, origin).map(spot -> look(BlockPos.containing(spot.at()), spot.cloud().center()))
                .orElse(new TestScenes.View(Vec3.atCenterOf(origin), 0f, 0f));
    }

    // ---- collide ----

    /** The middle block's z of pusher {@code lane}'s lane, from the scene's middle: 12 apart, so two sliding pushers never touch. */
    public static int pusherLaneZ(int lane) {
        return -30 + 12 * lane;
    }

    /**
     * {@value #PUSHERS} pushers, solid {@value #PUSHER_SIDE}-block cubes a block west of the wall, a pair of them a block apart west of it,
     * and {@value #CRATES} crates of {@value #CRATE_SIDE} side by side, touching, the first against the wall; then the wall, last, so no
     * ship is assembled with it. {@link PerfDrive} drives the pushers and the pair; the crates are left to rest.
     */
    static void collide(ServerLevel level, BlockPos at, Scene scene) {
        clear(level, at.offset(-4, 2, -5), 18, 9, 38);
        BlockState iron = Blocks.IRON_BLOCK.defaultBlockState();
        BlockState copper = Blocks.CUT_COPPER.defaultBlockState();
        int half = PUSHER_SIDE / 2;
        for (int lane = 0; lane < PUSHERS; lane++) {
            cube(level, at.offset(WALL_X - 2 - half, 0, pusherLaneZ(lane)), PUSHER_SIDE, iron);
            assemble(level, at.offset(WALL_X - 2 - half, 0, pusherLaneZ(lane)), prefix(scene) + "pusher " + lane);
        }
        cube(level, at.offset(-14, 0, PAIR_Z), PUSHER_SIDE, iron);
        assemble(level, at.offset(-14, 0, PAIR_Z), prefix(scene) + "pair west");
        cube(level, at.offset(-14 + PUSHER_SIDE + 1, 0, PAIR_Z), PUSHER_SIDE, copper);
        assemble(level, at.offset(-14 + PUSHER_SIDE + 1, 0, PAIR_Z), prefix(scene) + "pair east");
        for (int i = 0; i < CRATES; i++) {
            BlockPos middle = at.offset(WALL_X - 1 - CRATE_SIDE / 2 - i * CRATE_SIDE, 0, CRATE_Z);
            cube(level, middle, CRATE_SIDE, i % 2 == 0 ? copper : iron);
            assemble(level, middle, prefix(scene) + "crate " + i);
        }
        BoundingBox wall = wallBox(at);
        for (BlockPos pos : BlockPos.betweenClosed(wall.minX(), wall.minY(), wall.minZ(), wall.maxX(), wall.maxY(), wall.maxZ())) {
            set(level, pos, Blocks.BEDROCK.defaultBlockState());
        }
    }

    /** A solid cube of {@code side} blocks of {@code state}, {@code middle} the middle of its bottom layer. */
    private static void cube(ServerLevel level, BlockPos middle, int side, BlockState state) {
        int half = side / 2;
        for (BlockPos pos : BlockPos.betweenClosed(middle.offset(-half, 0, -half), middle.offset(half, side - 1, half))) {
            set(level, pos, state);
        }
    }

    /** The bedrock wall: two blocks thick, past every lane's slide and the crates' row, a few blocks over and under the ships. */
    public static BoundingBox wallBox(BlockPos at) {
        int half = PUSHER_SIDE / 2;
        return new BoundingBox(at.getX() + WALL_X, at.getY() - 3, at.getZ() + pusherLaneZ(0) - half - (int) PerfDrive.SLIDE - 3,
                at.getX() + WALL_X + 1, at.getY() + PUSHER_SIDE + 3, at.getZ() + CRATE_Z + CRATE_SIDE / 2 + 3);
    }

    // ---- flyby ----

    /** Whether a block of the cruiser's hull stands at {@code x}, {@code y}, {@code z} from its corner: on its shell. */
    public static boolean hullCell(int x, int y, int z) {
        return x == 0 || y == 0 || z == 0 || x == HULL_X - 1 || y == HULL_Y - 1 || z == HULL_Z - 1;
    }

    /** How many blocks the cruiser has. */
    public static int hullBlocks() {
        return HULL_X * HULL_Y * HULL_Z - (HULL_X - 2) * (HULL_Y - 2) * (HULL_Z - 2);
    }

    /** About how long one leg of the fly-by takes, end to end and turning back, in seconds. */
    public static double flybyLegSeconds() {
        return 2.0 * RUN / PerfDrive.FLYBY_SPEED + 2.0 * PerfDrive.FLYBY_SPEED / PerfDrive.FLYBY_PUSH;
    }

    /**
     * The cruiser: a hollow iron hull with a copper band round its middle, its middle at the run's west end, on the line through the
     * scene's middle along x, every block within its turns cleared first (an asteroid on the line would be hit at each pass).
     */
    static void flyby(ServerLevel level, BlockPos at, Scene scene) {
        clear(level, at.offset(0, HULL_Y / 2, 0), RUN + HULL_X + 6, HULL_Y / 2 + 3, HULL_Z / 2 + 3);
        BlockPos corner = at.offset(-RUN - HULL_X / 2, 0, -HULL_Z / 2);
        BlockState iron = Blocks.IRON_BLOCK.defaultBlockState();
        BlockState copper = Blocks.CUT_COPPER.defaultBlockState();
        for (int x = 0; x < HULL_X; x++) {
            for (int y = 0; y < HULL_Y; y++) {
                for (int z = 0; z < HULL_Z; z++) {
                    if (hullCell(x, y, z)) {
                        set(level, corner.offset(x, y, z), y == HULL_Y / 2 ? copper : iron);
                    }
                }
            }
        }
        assemble(level, corner, prefix(scene) + CRUISER);
    }

    // ---- cameras ----

    /** A Video Screen of the cameras scene: its bottom-west corner from the scene's middle, its size, and the camera it shows (an index of {@link #cameraSpots}). */
    public record ScreenSpot(BlockPos corner, int wide, int high, int camera) {
        /** Its cells, bottom row first and each row west to east: the order a hand would place them, each joining the ones before. */
        public List<BlockPos> cells() {
            List<BlockPos> cells = new ArrayList<>();
            for (int row = 0; row < high; row++) {
                for (int column = 0; column < wide; column++) {
                    cells.add(corner.offset(column, row, 0));
                }
            }
            return cells;
        }
    }

    /** The camera ship's Hull Camera, looking north from the north edge of its deck; camera 0 of {@link #cameraSpots}. */
    public static final BlockPos SHIP_CAMERA = new BlockPos(0, 0, 3);
    /** The camera ship's deck: iron, from the middle's {@code (-3, -1, 3)} to {@code (3, -1, 6)}. */
    public static final BlockPos DECK_FROM = new BlockPos(-3, -1, 3);
    public static final BlockPos DECK_TO = new BlockPos(3, -1, 6);
    /** The four cameras standing in the world, looking north at the second ship and the rock; cameras 1 to 4. */
    public static final List<BlockPos> WORLD_CAMERAS = List.of(new BlockPos(-10, 5, 2), new BlockPos(-6, 8, 2), new BlockPos(6, 8, 2), new BlockPos(10, 5, 2));
    /** The 2 x 2 screen on the camera ship's deck, showing its own camera. */
    public static final ScreenSpot SHIP_SCREEN = new ScreenSpot(new BlockPos(-1, 0, 6), 2, 2, 0);
    /**
     * The screens standing in the world, all on walls facing south toward you: the four singles, one a world camera, the last the fifth
     * camera nearest you within 32 blocks, past the 4 live feeds, so it shows its SENSOR picture; then one 4 blocks from you showing the
     * ship's camera (live, shared at no cost) and a 2 x 2 one 47 blocks off, too far for a live feed (SENSOR).
     */
    public static final List<ScreenSpot> WORLD_SCREENS = List.of(
            new ScreenSpot(new BlockPos(-4, 4, 9), 1, 1, 1),
            new ScreenSpot(new BlockPos(4, 4, 9), 1, 1, 2),
            new ScreenSpot(new BlockPos(-8, 4, 9), 1, 1, 3),
            new ScreenSpot(new BlockPos(9, 4, 4), 1, 1, 4),
            new ScreenSpot(new BlockPos(2, 1, 16), 1, 1, 0),
            new ScreenSpot(new BlockPos(-13, 3, -26), 2, 2, 0));
    /** The index in {@link #WORLD_SCREENS} of the single past the live feeds' cap, and of the far screen. */
    public static final int OVER_CAP_SCREEN = 3;
    public static final int FAR_SCREEN = 5;
    /** Where you stand (the feet's block) and what you look at, from the scene's middle. */
    public static final BlockPos CAMERAS_VIEW = new BlockPos(0, 1, 20);
    public static final BlockPos CAMERAS_LOOK_AT = new BlockPos(0, 3, -10);
    /** The second ship: a copper plus 7 across, its middle here; the rock: a stone ball of this radius, its middle here. */
    public static final BlockPos TARGET = new BlockPos(-5, 4, -18);
    public static final int TARGET_ARM = 3;
    public static final BlockPos ROCK = new BlockPos(7, 3, -20);
    public static final int ROCK_RADIUS = 4;
    public static final String CAMERA_SHIP = "camera ship";
    public static final String TARGET_SHIP = "target";

    /** Every camera of the scene in order: the ship's, then the world's. */
    public static List<BlockPos> cameraSpots() {
        List<BlockPos> spots = new ArrayList<>();
        spots.add(SHIP_CAMERA);
        spots.addAll(WORLD_CAMERAS);
        return spots;
    }

    /** Whether the rock has a block at {@code offset} from its middle. */
    public static boolean rockCell(BlockPos offset) {
        return offset.distSqr(BlockPos.ZERO) <= ROCK_RADIUS * ROCK_RADIUS;
    }

    /** Everything the cameras scene sets, and the space round it it clears first (an asteroid there would be in the cameras' view, or a ship). */
    public static BoundingBox camerasBox(BlockPos at) {
        return BoundingBox.fromCorners(at.offset(-14, -3, -30), at.offset(14, 10, 22));
    }

    /**
     * The cameras scene (the owner's yes of 2026-12-17, {@code n1217j-idea-camfeeds-scene}): a ship with a Hull Camera and a 2 x 2 Video
     * Screen it feeds, four cameras in the world each feeding a screen of its own, a screen near you and one far, a second ship and a thick
     * rock in the cameras' view. Every screen is placed as a hand places it ({@link VideoScreenBlock#setPlacedBy}, which joins it to the
     * screens beside it), cell by cell, and fed through {@link ScreenJoin#setFeed}; each camera is given its id as a hand's placing would.
     */
    static void cameras(ServerLevel level, BlockPos at, Scene scene) {
        BoundingBox box = camerasBox(at);
        for (BlockPos pos : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
            if (!level.getBlockState(pos).isAir()) {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
        BlockState iron = Blocks.IRON_BLOCK.defaultBlockState();
        BlockState copper = Blocks.CUT_COPPER.defaultBlockState();
        for (BlockPos pos : BlockPos.betweenClosed(at.offset(DECK_FROM), at.offset(DECK_TO))) {
            set(level, pos, iron);
        }
        List<Integer> ids = new ArrayList<>();
        for (BlockPos spot : cameraSpots()) {
            set(level, at.offset(spot), ModBlocks.HULL_CAMERA.get().defaultBlockState().setValue(HullCameraBlock.FACING, Direction.NORTH));
            ids.add(level.getBlockEntity(at.offset(spot)) instanceof HullCameraBlockEntity camera ? camera.id() : 0);
        }
        screen(level, at, SHIP_SCREEN, ids);
        for (ScreenSpot spot : WORLD_SCREENS) {
            screen(level, at, spot, ids);
        }
        for (int i = -TARGET_ARM; i <= TARGET_ARM; i++) {
            set(level, at.offset(TARGET).offset(i, 0, 0), i == 0 ? iron : copper);
            set(level, at.offset(TARGET).offset(0, i, 0), i == 0 ? iron : copper);
        }
        assemble(level, at.offset(DECK_FROM), prefix(scene) + CAMERA_SHIP);
        assemble(level, at.offset(TARGET), prefix(scene) + TARGET_SHIP);
        BlockState stone = Blocks.STONE.defaultBlockState();
        for (BlockPos offset : BlockPos.betweenClosed(-ROCK_RADIUS, -ROCK_RADIUS, -ROCK_RADIUS, ROCK_RADIUS, ROCK_RADIUS, ROCK_RADIUS)) {
            if (rockCell(offset)) {
                set(level, at.offset(ROCK).offset(offset), stone);
            }
        }
    }

    /** Places {@code spot}'s screens one by one as a hand would, so they join into one, then feeds it its camera's id. */
    private static void screen(ServerLevel level, BlockPos at, ScreenSpot spot, List<Integer> ids) {
        BlockState state = ModBlocks.VIDEO_SCREEN.get().defaultBlockState().setValue(VideoScreenBlock.FACING, Direction.SOUTH).setValue(VideoScreenBlock.FACE, AttachFace.WALL);
        VideoScreenBlockEntity last = null;
        for (BlockPos cell : spot.cells()) {
            BlockPos pos = at.offset(cell);
            set(level, pos, state);
            state.getBlock().setPlacedBy(level, pos, state, null, ItemStack.EMPTY);
            if (level.getBlockEntity(pos) instanceof VideoScreenBlockEntity screen) {
                last = screen;
            }
        }
        if (last != null) {
            ScreenJoin.setFeed(last, ids.get(spot.camera()));
        }
    }

    // ---- what each says ----

    /** What {@code scene} built and what to run there, in chat after it is built; nothing for a scene that is no perf scene. */
    public static List<String> notes(ServerLevel level, Scene scene, BlockPos origin, @Nullable ServerPlayer player) {
        String frames = "Frames: /vrclient framecost (then look away, or build it again with fewer, and compare)";
        String ticks = "Ticks: /void_reclaimer debug tickcost";
        return switch (scene) {
            case PERF_HATCHES -> List.of(String.format(Locale.ROOT, "Built a hangar ship with %d shut %d x %d Sliding Hatch doors (%d hatch blocks) and %d shut %d x %d Iris Hatch airlocks (%d segments): each iris draws its blades each frame from one of its segments; a shut, still Sliding Hatch door is in the chunk mesh, and draws each frame only while it moves or stands open (open one by hand to compare).",
                    DOORS, DOOR, DOOR, DOORS * DOOR * DOOR, AIRLOCKS, AIRLOCK, AIRLOCK, AIRLOCKS * AIRLOCK * AIRLOCK), frames + ".");
            case PERF_HOLO -> List.of(String.format(Locale.ROOT, "Built a lattice ship of %d blocks and %d Holo Projectors in front of you: %d show the ship, %d your body (a bigger body costs more: /void_reclaimer body preset @s colossus).",
                    latticeBlocks(), SHIP_PROJECTORS + BODY_PROJECTORS, SHIP_PROJECTORS, BODY_PROJECTORS), frames + "; stand within 48 blocks of the projectors.");
            case PERF_SOLAR -> List.of(String.format(Locale.ROOT, "Built %d Solar Panels (%d of them in sunlight) and %d Solar Trackers under open sky: each panel looks up at the sky once a second, at a tick of its own by where it stands.",
                    PANELS, sunlit(level, panels(origin)), TRACKERS), ticks + " 200; " + frames + " (the trackers' rotors).");
            case PERF_ITEMS -> List.of(String.format(Locale.ROOT, "Built the loose-things bench's case (%d loose items, %d still rocks kept at %d), %d items over a deck spinning at %.0f rad/s and %d in %d Gravity Generators' fields.",
                    LOOSE_ITEMS, LOOSE_ROCKS, LOOSE_ROCKS, SPIN_ITEMS, SPIN, FIELD_ITEMS, FIELD_GENERATORS), ticks + " (the bench's tick was 2.14 ms); " + frames + ".");
            case PERF_BODIES -> {
                List<String> lines = new ArrayList<>();
                lines.add(String.format(Locale.ROOT, "Built %d decks with a Gravity Generator each and a body shell over each, 5 Colossi and 3 Mechs: the hold rule holds them standing in a few seconds.", BODIES));
                lines.add(ticks + "; " + frames + "; /void_reclaimer debug held @e[tag=" + tag(scene) + "] reads how each is held.");
                if (!Config.HOLD_BODIES.get()) {
                    lines.add("Holding bodies is off, so none is held: /void_reclaimer debug holdbodies on, then build it again.");
                }
                yield lines;
            }
            case PERF_CLOUD -> cloudNotes(level, origin, player, frames);
            case PERF_ALL -> List.of(String.format(Locale.ROOT, "Built the hatches, holo, solar and items scenes round one spot, in view together: %d hatch blocks, %d projectors, %d panels and %d trackers, %d loose items and %d rocks.",
                    DOORS * DOOR * DOOR + AIRLOCKS * AIRLOCK * AIRLOCK, SHIP_PROJECTORS + BODY_PROJECTORS, PANELS, TRACKERS, LOOSE_ITEMS + SPIN_ITEMS + FIELD_ITEMS, LOOSE_ROCKS),
                    frames + "; " + ticks + ".");
            case PERF_DISPLAY -> List.of(frames + "; it draws only while you look at the shapes.");
            case PERF_COLLIDE -> List.of(String.format(Locale.ROOT, "Built %d ships of %d blocks leaning on a bedrock wall at %.1f blocks a second squared and sliding along it, a pair pushed into each other (one sliding), and %d crates resting touching: the contact never rests, and at under %.1f blocks a second no block breaks or wears.",
                    PUSHERS, PUSHER_SIDE * PUSHER_SIDE * PUSHER_SIDE, PerfDrive.LEAN, CRATES, PerfDrive.PRESS), ticks + " 200 (the physics step is in it); " + frames + ".");
            case PERF_FLYBY -> List.of(String.format(Locale.ROOT, "Built a hull of %d blocks flying east and west at %.0f blocks a second, %d blocks each way of the middle, turning back past each end, passing %d blocks in front of you: a pass about every %.0f seconds. Stay still.",
                    hullBlocks(), PerfDrive.FLYBY_SPEED, RUN, PASS, flybyLegSeconds()), ticks + " 200; " + frames + " (a 30 s window sees two or three passes).");
            case PERF_CAMERAS -> List.of(String.format(Locale.ROOT, "Built a ship with a Hull Camera feeding a 2 x 2 Video Screen on its deck, %d cameras in the world each feeding a screen of its own (with the default %d live feeds, the farthest of them shows its SENSOR picture), a screen beside you showing the ship's camera and a 2 x 2 one %d blocks off (SENSOR: past %d blocks, too far for a live feed), and a second ship and a stone ball %d blocks across in the cameras' view.",
                    WORLD_CAMERAS.size(), WORLD_CAMERAS.size(), CAMERAS_VIEW.getZ() - WORLD_SCREENS.get(FAR_SCREEN).corner().getZ(), 32, 2 * ROCK_RADIUS + 1),
                    frames + " (rows render/camera/feed and render/camera/sensor feed); cameraFeeds.liveFeeds in the client config sets the cap.");
            default -> List.of();
        };
    }

    private static List<String> cloudNotes(ServerLevel level, BlockPos origin, @Nullable ServerPlayer player, String frames) {
        Optional<CloudSpot> spot = cloudSpot(level, origin);
        DustField field = DustField.of(level);
        if (spot.isEmpty() || field == null) {
            return List.of("No dust cloud within " + (int) CLOUD_SEARCH + " blocks of the scene's middle, so you are left there.");
        }
        DustCloud cloud = spot.get().cloud();
        List<String> lines = new ArrayList<>();
        lines.add(String.format(Locale.ROOT, "Moved you inside a %s cloud %.0f blocks across, %.0f%% dense here, with %d clouds within the scanner's %d blocks.",
                cloud.kind().getPath(), cloud.radius() * 2, 100.0 * field.sample(spot.get().at()).density(), spot.get().inReach(), (int) SCANNER_RANGE));
        if (player != null && !DustSensor.has(player)) {
            lines.add("Your body has no Dust Sensor, so neither its outlines nor its cloud markers show: /void_reclaimer body fit @s void_reclaimer:dust_sensor");
        }
        lines.add(frames + "; the scanner key (N) turns the outlines off and on to compare.");
        return lines;
    }

    /** How many of {@code panels} the sun reaches. */
    private static int sunlit(ServerLevel level, List<BlockPos> panels) {
        int lit = 0;
        for (BlockPos panel : panels) {
            if (Sunlight.at(level, panel) > 0) {
                lit++;
            }
        }
        return lit;
    }
}
