package com.voidreclaimer.gametest.perf;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.debug.PerfDisplay;
import com.voidreclaimer.debug.PerfScenes;
import com.voidreclaimer.debug.TestScenes;
import com.voidreclaimer.debug.TestScenes.Scene;
import com.voidreclaimer.display.HoloDisplay;
import com.voidreclaimer.display.HoloProjectorBlockEntity;
import com.voidreclaimer.dust.DustField;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.hull.IrisHatchBlock;
import com.voidreclaimer.hull.SlidingHatchBlock;
import com.voidreclaimer.hull.SlidingHatches;
import com.voidreclaimer.link.BodyHost;
import com.voidreclaimer.marks.display.DisplayChange;
import com.voidreclaimer.network.DisplayScenePayload;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.shipcam.HullCameraBlockEntity;
import com.voidreclaimer.shipcam.VideoScreenBlockEntity;
import com.voidreclaimer.space.ModDimensions;
import com.voidreclaimer.space.hold.Hold;
import com.voidreclaimer.space.hold.Holds;
import com.voidreclaimer.station.GravityGeneratorBlockEntity;
import com.voidreclaimer.weather.DebrisRock;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.BiConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Vector3d;

/**
 * The perf scenes (the owner's ask of 2026-12-01, {@link PerfScenes}): each builds what its note says, and built again as the {@code scene}
 * command builds it (its old ships taken away, half a second to settle, then built) it leaves no second copy of anything. Each in a batch
 * of its own: they are worst cases on purpose, no neighbours for another test.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PerfScenesGameTests {
    private PerfScenesGameTests() {}

    @GameTest(template = "empty", timeoutTicks = 400, batch = "scene_perf_hatches")
    public static void thePerfHatchesSceneIsOneHangarWithItsShutDoorsEvenBuiltTwice(GameTestHelper helper) {
        builtTwice(helper, Scene.PERF_HATCHES, 5, (space, done) -> {
            List<ServerSubLevel> ships = PerfScenes.ships(space, Scene.PERF_HATCHES);
            helper.assertTrue(ships.size() == 1, "the hatches scene has " + ships.size() + " ships, not one hangar: " + names(ships));
            checkHangar(helper, space, ships.get(0));
            done.run();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 400, batch = "scene_perf_holo")
    public static void thePerfHoloSceneShowsItsLatticeOnFourProjectorsAndYourBodyOnTwo(GameTestHelper helper) {
        builtTwice(helper, Scene.PERF_HOLO, 5, (space, done) -> {
            List<ServerSubLevel> ships = PerfScenes.ships(space, Scene.PERF_HOLO);
            helper.assertTrue(ships.size() == 1, "the holo scene has " + ships.size() + " ships, not one lattice: " + names(ships));
            checkProjectors(helper, space, TestScenes.origin(Scene.PERF_HOLO).offset(PerfScenes.HOLO_PROJECTORS), ships.get(0));
            done.run();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 400, batch = "scene_perf_solar")
    public static void thePerfSolarSceneIsAHundredPanelsAndFiftyTrackersEvenBuiltTwice(GameTestHelper helper) {
        builtTwice(helper, Scene.PERF_SOLAR, 5, (space, done) -> {
            checkFarm(helper, space, TestScenes.origin(Scene.PERF_SOLAR));
            helper.assertTrue(PerfScenes.ships(space, Scene.PERF_SOLAR).isEmpty(), "the solar scene made a ship");
            done.run();
        });
    }

    /**
     * The items scene: the bench's loose things, the spinning deck and the fields, once over though built twice; and a rock gone (they last
     * ten seconds) is put back within a second while the scene's items are there.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "scene_perf_items")
    public static void thePerfItemsSceneKeepsItsRocksAndSpinsItsDeck(GameTestHelper helper) {
        builtTwice(helper, Scene.PERF_ITEMS, 5, (space, done) -> {
            List<ServerSubLevel> ships = PerfScenes.ships(space, Scene.PERF_ITEMS);
            helper.assertTrue(ships.size() == 1, "the items scene has " + ships.size() + " ships, not one spinning deck: " + names(ships));
            checkItems(helper, space, Scene.PERF_ITEMS, TestScenes.origin(Scene.PERF_ITEMS), ships.get(0), done);
        });
    }

    /** The bodies scene: eight decks and eight shells, once over though built twice, and the hold rule holds every shell standing. */
    @GameTest(template = "empty", timeoutTicks = 900, batch = "scene_perf_bodies")
    public static void thePerfBodiesSceneHoldsItsEightWalkers(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos origin = TestScenes.origin(Scene.PERF_BODIES);
        List<BlockPos> middles = PerfScenes.bodyDecks(origin).stream().map(PerfScenes.Parking::middle).toList();
        List<ChunkPos> held = ShipCostBench.hold(space, origin, PerfScenes.BODIES_RADIUS);
        untilTicking(helper, space, middles, 0, () -> builtTwice(helper, space, Scene.PERF_BODIES, held, 5, (level, done) -> {
            List<ServerSubLevel> decks = PerfScenes.ships(space, Scene.PERF_BODIES);
            helper.assertTrue(decks.size() == PerfScenes.BODIES, "the bodies scene has " + decks.size() + " decks, not " + PerfScenes.BODIES + ": " + names(decks));
            untilHeld(helper, space, 0, done);
        }));
    }

    /** The cloud scene puts you well inside a cloud near it, the same spot each time, and builds nothing. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void thePerfCloudSceneGoesInsideACloud(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos origin = TestScenes.origin(Scene.PERF_CLOUD);
        DustField field = DustField.of(space);
        helper.assertTrue(field != null, "deep space has no dust field");
        var spot = PerfScenes.cloudSpot(space, origin);
        helper.assertTrue(spot.isPresent(), "no cloud within " + PerfScenes.CLOUD_SEARCH + " blocks of the cloud scene");
        TestScenes.View first = TestScenes.build(space, Scene.PERF_CLOUD, null);
        TestScenes.View again = TestScenes.build(space, Scene.PERF_CLOUD, null);
        helper.assertTrue(first.equals(again), "the cloud scene moves you somewhere else each time: " + first + " then " + again);
        DustField.Sample sample = field.sample(first.at());
        helper.assertTrue(sample.inCloud() && sample.density() >= 0.05, "the cloud scene's spot is not well inside a cloud: " + sample + " at " + first.at());
        helper.assertTrue(first.at().distanceTo(spot.get().at()) < 2.0, "the scene did not go to the spot it names: " + first.at() + " for " + spot.get().at());
        List<String> notes = PerfScenes.notes(space, Scene.PERF_CLOUD, origin, null);
        helper.assertTrue(notes.get(0).contains(spot.get().cloud().kind().getPath()) && notes.get(0).contains(spot.get().inReach() + " clouds"),
                "the cloud scene's note does not say what it found: " + notes);
        helper.succeed();
    }

    /** The all-in-one scene: the hangar, the lattice and its projectors, the farm and the loose things, each once though built twice. */
    @GameTest(template = "empty", timeoutTicks = 500, batch = "scene_perf_all")
    public static void thePerfAllSceneBuildsEveryPartOnce(GameTestHelper helper) {
        builtTwice(helper, Scene.PERF_ALL, 5, (space, done) -> {
            BlockPos origin = TestScenes.origin(Scene.PERF_ALL);
            List<ServerSubLevel> ships = PerfScenes.ships(space, Scene.PERF_ALL);
            helper.assertTrue(ships.size() == 3, "the all-in-one scene has " + ships.size() + " ships, not a hangar, a lattice and a spinning deck: " + names(ships));
            checkHangar(helper, space, named(helper, ships, "hangar"));
            checkProjectors(helper, space, origin.offset(PerfScenes.ALL_PROJECTORS), named(helper, ships, "lattice"));
            checkFarm(helper, space, origin.offset(PerfScenes.ALL_SOLAR));
            checkItems(helper, space, Scene.PERF_ALL, origin.offset(PerfScenes.ALL_ITEMS), named(helper, ships, "spinner"), done);
        });
    }

    /**
     * The collide scene: three pushers, a pair and three crates, once over though built twice; the pushers lean on the wall and slide along
     * it, the pair lean on each other, and they still do five seconds later, with every block of every ship still there.
     */
    @GameTest(template = "empty", timeoutTicks = 600, batch = "scene_perf_collide")
    public static void thePerfCollideScenesShipsKeepLeaningOnTheWallAndEachOther(GameTestHelper helper) {
        builtTwice(helper, Scene.PERF_COLLIDE, 100, (space, done) -> {
            List<ServerSubLevel> ships = PerfScenes.ships(space, Scene.PERF_COLLIDE);
            int wanted = PerfScenes.PUSHERS + 2 + PerfScenes.CRATES;
            helper.assertTrue(ships.size() == wanted, "the collide scene has " + ships.size() + " ships, not " + wanted + ": " + names(ships));
            List<Double> first = checkLeaning(helper, space, ships);
            helper.runAfterDelay(100, () -> {
                List<Double> later = checkLeaning(helper, space, ships);
                double slid = 0;
                for (int i = 0; i < first.size(); i++) {
                    slid = Math.max(slid, Math.abs(later.get(i) - first.get(i)));
                }
                helper.assertTrue(slid > 1.0, "no pusher slid along the wall in five seconds: at most " + slid + " blocks");
                for (ServerSubLevel ship : ships) {
                    int side = ship.getName().contains("crate") ? PerfScenes.CRATE_SIDE : PerfScenes.PUSHER_SIDE;
                    int blocks = com.voidreclaimer.station.StationAssembly.countOf(space, ship);
                    helper.assertTrue(blocks == side * side * side, ship.getName() + " has " + blocks + " blocks, not " + side * side * side + ": a push broke some");
                }
                done.run();
            });
        });
    }

    /** Each pusher against the wall and the pair against each other, within a fraction of a block; gives the pushers' middles along z. */
    private static List<Double> checkLeaning(GameTestHelper helper, ServerLevel space, List<ServerSubLevel> ships) {
        double wall = TestScenes.origin(Scene.PERF_COLLIDE).getX() + PerfScenes.WALL_X;
        List<Double> along = new ArrayList<>();
        for (int lane = 0; lane < PerfScenes.PUSHERS; lane++) {
            net.minecraft.world.phys.AABB box = com.voidreclaimer.ship.motion.ShipCatchUp.box(named(helper, ships, "pusher " + lane));
            helper.assertTrue(Math.abs(box.maxX - wall) < 0.6, String.format(Locale.ROOT, "pusher %d's east side is %.2f blocks off the wall, not leaning on it", lane, wall - box.maxX));
            along.add(box.getCenter().z);
        }
        // By their middles: the one sliding against the other tilts it a little, which widens a box but not the gap between middles.
        Vector3d west = named(helper, ships, "pair west").logicalPose().position();
        Vector3d east = named(helper, ships, "pair east").logicalPose().position();
        double apart = east.x - west.x - PerfScenes.PUSHER_SIDE;
        helper.assertTrue(Math.abs(apart) < 0.6, String.format(Locale.ROOT, "the pair are %.2f blocks apart, not leaning on each other (middles %s and %s)", apart, west, east));
        return along;
    }

    /**
     * The fly-by scene: one hull of its size, which five seconds after it is built flies east at its cruise on its line, and has turned back
     * past the run's east end eight seconds later.
     */
    @GameTest(template = "empty", timeoutTicks = 600, batch = "scene_perf_flyby")
    public static void thePerfFlybysCruiserFliesItsLineAndTurnsBack(GameTestHelper helper) {
        builtTwice(helper, Scene.PERF_FLYBY, 100, (space, done) -> {
            List<ServerSubLevel> ships = PerfScenes.ships(space, Scene.PERF_FLYBY);
            helper.assertTrue(ships.size() == 1, "the fly-by scene has " + ships.size() + " ships, not one cruiser: " + names(ships));
            ServerSubLevel cruiser = named(helper, ships, PerfScenes.CRUISER);
            int blocks = com.voidreclaimer.station.StationAssembly.countOf(space, cruiser);
            helper.assertTrue(blocks == PerfScenes.hullBlocks(), "the cruiser has " + blocks + " blocks, not " + PerfScenes.hullBlocks());
            BlockPos origin = TestScenes.origin(Scene.PERF_FLYBY);
            Vec3 middle = com.voidreclaimer.ship.motion.ShipCatchUp.box(cruiser).getCenter();
            Vec3 line = new Vec3(origin.getX() + 0.5, origin.getY() + PerfScenes.HULL_Y / 2.0, origin.getZ() + 0.5);
            Vector3d going = RigidBodyHandle.of(cruiser).getLinearVelocity(new Vector3d());
            helper.assertTrue(middle.x - (line.x - PerfScenes.RUN) > 30 && Math.abs(going.x - com.voidreclaimer.debug.PerfDrive.FLYBY_SPEED) < 1.0,
                    String.format(Locale.ROOT, "five seconds on, the cruiser is %.1f blocks from where it started going %.2f b/s east, not on its way at its cruise", middle.x - (line.x - PerfScenes.RUN), going.x));
            helper.assertTrue(Math.abs(middle.y - line.y) < 1.0 && Math.abs(middle.z - line.z) < 1.0, "the cruiser is off its line: " + middle + " for " + line);
            helper.runAfterDelay(155, () -> {
                double back = RigidBodyHandle.of(cruiser).getLinearVelocity(new Vector3d()).x;
                helper.assertTrue(back < -6.0, String.format(Locale.ROOT, "past the east end the cruiser goes %.2f b/s along x: it has not turned back", back));
                done.run();
            });
        });
    }

    /**
     * The cameras scene (n1217j-idea-camfeeds-scene): two ships, the camera ship carrying one Hull Camera and one joined 2 x 2 Video Screen
     * fed by it; four cameras in the world, each id its own, each feeding its own screen; the screen near you and the far 2 x 2 one fed by
     * the ship's camera, each screen joined as its spot says; and the rock.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "scene_perf_cameras")
    public static void thePerfCamerasSceneFeedsEachScreenItsCameraAndJoinsTheBigOnes(GameTestHelper helper) {
        builtTwice(helper, Scene.PERF_CAMERAS, 5, (space, done) -> {
            List<ServerSubLevel> ships = PerfScenes.ships(space, Scene.PERF_CAMERAS);
            helper.assertTrue(ships.size() == 2, "the cameras scene has " + ships.size() + " ships, not a camera ship and a target: " + names(ships));
            ServerSubLevel ship = named(helper, ships, PerfScenes.CAMERA_SHIP);
            named(helper, ships, PerfScenes.TARGET_SHIP);
            List<Integer> shipCameras = new ArrayList<>();
            List<String> shipScreens = new ArrayList<>();
            for (BlockPos pos : Ships.blocksOf(space, ship)) {
                if (space.getBlockEntity(pos) instanceof HullCameraBlockEntity camera) {
                    shipCameras.add(camera.existingId());
                } else if (space.getBlockEntity(pos) instanceof VideoScreenBlockEntity screen) {
                    shipScreens.add(screen.wide() + "x" + screen.high() + " feed " + screen.feed());
                }
            }
            helper.assertTrue(shipCameras.size() == 1 && shipCameras.get(0) > 0, "the camera ship has cameras " + shipCameras + ", not one with an id");
            int shipId = shipCameras.get(0);
            helper.assertTrue(shipScreens.equals(java.util.Collections.nCopies(4, "2x2 feed " + shipId)),
                    "the camera ship's screens are " + shipScreens + ", not one 2 x 2 screen showing camera " + shipId);
            BlockPos origin = TestScenes.origin(Scene.PERF_CAMERAS);
            List<Integer> ids = new ArrayList<>(List.of(shipId));
            for (BlockPos spot : PerfScenes.WORLD_CAMERAS) {
                int id = space.getBlockEntity(origin.offset(spot)) instanceof HullCameraBlockEntity camera ? camera.existingId() : 0;
                helper.assertTrue(id > 0 && !ids.contains(id), "the world camera at " + spot + " has id " + id + " among " + ids);
                ids.add(id);
            }
            for (PerfScenes.ScreenSpot spot : PerfScenes.WORLD_SCREENS) {
                for (BlockPos cell : spot.cells()) {
                    var found = space.getBlockEntity(origin.offset(cell));
                    helper.assertTrue(found instanceof VideoScreenBlockEntity screen && screen.wide() == spot.wide() && screen.high() == spot.high()
                            && screen.feed() == ids.get(spot.camera()), "the screen at " + cell + " is " + describe(found) + ", not part of a "
                            + spot.wide() + " x " + spot.high() + " screen showing camera " + ids.get(spot.camera()));
                }
            }
            BlockPos rock = origin.offset(PerfScenes.ROCK);
            helper.assertTrue(space.getBlockState(rock).is(net.minecraft.world.level.block.Blocks.STONE)
                    && space.getBlockState(rock.east(PerfScenes.ROCK_RADIUS)).is(net.minecraft.world.level.block.Blocks.STONE), "the rock is not there, whole, at " + rock);
            done.run();
        });
    }

    private static String describe(@javax.annotation.Nullable net.minecraft.world.level.block.entity.BlockEntity found) {
        return found instanceof VideoScreenBlockEntity screen ? screen.wide() + " x " + screen.high() + " showing " + screen.feed() : String.valueOf(found);
    }

    // ---- what each part has ----

    /** One hangar ship: two whole shut 16 x 16 Sliding Hatch doors and four shut 3 x 3 Iris Hatches, each one iris. */
    private static void checkHangar(GameTestHelper helper, ServerLevel space, ServerSubLevel hangar) {
        int sliding = 0;
        int iris = 0;
        int open = 0;
        List<String> drawers = new ArrayList<>();
        Set<BlockPos> seen = new HashSet<>();
        List<Integer> doors = new ArrayList<>();
        for (BlockPos at : Ships.blocksOf(space, hangar)) {
            BlockState state = space.getBlockState(at);
            if (state.getBlock() instanceof SlidingHatchBlock) {
                sliding++;
                open += state.getValue(SlidingHatchBlock.OPEN) ? 1 : 0;
                if (seen.add(at.immutable())) {
                    List<BlockPos> door = SlidingHatches.door(space, at);
                    seen.addAll(door);
                    doors.add(door.size());
                }
            } else if (state.getBlock() instanceof IrisHatchBlock) {
                iris++;
                open += state.getValue(IrisHatchBlock.OPEN) ? 1 : 0;
                if (space.getBlockEntity(at) instanceof com.voidreclaimer.hull.IrisHatchBlockEntity segment && segment.drawer()) {
                    drawers.add(segment.width() + " x " + segment.height());
                }
            }
        }
        int door = PerfScenes.DOOR * PerfScenes.DOOR;
        helper.assertTrue(sliding == PerfScenes.DOORS * door && doors.equals(List.of(door, door)),
                "the hangar has " + sliding + " Sliding Hatch blocks in doors of " + doors + ", not two doors of " + door);
        helper.assertTrue(iris == PerfScenes.AIRLOCKS * PerfScenes.AIRLOCK * PerfScenes.AIRLOCK, "the hangar has " + iris + " Iris Hatch segments");
        helper.assertTrue(open == 0, open + " hatch blocks are open, where every door is shut");
        // Each airlock sized as a hand placing it sizes it: one iris of AIRLOCK x AIRLOCK, drawn from one segment, not one iris a segment.
        String airlock = PerfScenes.AIRLOCK + " x " + PerfScenes.AIRLOCK;
        helper.assertTrue(drawers.size() == PerfScenes.AIRLOCKS && drawers.stream().allMatch(airlock::equals),
                "the hangar's Iris Hatches draw as " + drawers + ", not " + PerfScenes.AIRLOCKS + " irises of " + airlock);
    }

    /**
     * The projectors' row: four showing a ship and two a body, each on its block, with the lattice ({@code lattice}, all its blocks) the
     * nearest ship to each, within the 64 blocks a projector looks for one.
     */
    private static void checkProjectors(GameTestHelper helper, ServerLevel space, BlockPos middle, ServerSubLevel lattice) {
        // Every block, plain rods included: Ships.blocksOf finds only block entities, and the lattice has none.
        int blocks = com.voidreclaimer.station.StationAssembly.countOf(space, lattice);
        helper.assertTrue(blocks == PerfScenes.latticeBlocks(), "the lattice has " + blocks + " blocks, not " + PerfScenes.latticeBlocks());
        for (int i = 0; i < PerfScenes.SHIP_PROJECTORS + PerfScenes.BODY_PROJECTORS; i++) {
            BlockPos at = PerfScenes.projectorAt(middle, i);
            net.minecraft.resources.ResourceLocation wanted = i < PerfScenes.SHIP_PROJECTORS ? HoloDisplay.Mode.SHIP : HoloDisplay.Mode.BODY;
            helper.assertTrue(space.getBlockEntity(at) instanceof HoloProjectorBlockEntity projector && projector.display().shows(wanted),
                    "no projector showing " + wanted + " at " + at);
            if (i >= PerfScenes.SHIP_PROJECTORS) {
                continue;
            }
            Vec3 from = Vec3.atCenterOf(at);
            ServerSubLevel nearest = null;
            double best = Double.MAX_VALUE;
            for (var sub : SubLevelContainer.getContainer(space).getAllSubLevels()) {
                var pos = sub.logicalPose().position();
                double distance = from.distanceTo(new Vec3(pos.x(), pos.y(), pos.z()));
                if (!sub.isRemoved() && sub instanceof ServerSubLevel ship && distance < best) {
                    nearest = ship;
                    best = distance;
                }
            }
            helper.assertTrue(nearest == lattice && best < 64.0, String.format(Locale.ROOT, "projector %d's nearest ship is %s, %.1f blocks off, not the lattice within the 64 blocks a projector looks",
                    i, nearest == null ? "none" : nearest.getName(), best));
        }
    }

    /** The farm: a hundred panels and fifty trackers where the scene says, and no more in its box. */
    private static void checkFarm(GameTestHelper helper, ServerLevel space, BlockPos at) {
        long panels = PerfScenes.panels(at).stream().filter(pos -> space.getBlockState(pos).is(ModBlocks.SOLAR_PANEL.get())).count();
        long trackers = PerfScenes.trackers(at).stream().filter(pos -> space.getBlockState(pos).is(ModBlocks.SOLAR_TRACKER.get())).count();
        int inBox = 0;
        for (BlockPos pos : BlockPos.betweenClosed(at.offset(-14, -1, -8), at.offset(23, 3, 7))) {
            BlockState state = space.getBlockState(pos);
            inBox += state.is(ModBlocks.SOLAR_PANEL.get()) || state.is(ModBlocks.SOLAR_TRACKER.get()) ? 1 : 0;
        }
        helper.assertTrue(panels == PerfScenes.PANELS && trackers == PerfScenes.TRACKERS && inBox == PerfScenes.PANELS + PerfScenes.TRACKERS,
                "the farm has " + panels + " panels and " + trackers + " trackers in their places and " + inBox + " in all");
    }

    /**
     * The loose things round {@code at}: every item of the scene once, its rocks, the deck spinning, the four generators running with the
     * endless sources under them; then a rock taken away is put back within a second.
     */
    private static void checkItems(GameTestHelper helper, ServerLevel space, Scene scene, BlockPos at, ServerSubLevel spinner, Runnable done) {
        List<Entity> tagged = PerfScenes.tagged(space, scene);
        List<ItemEntity> items = tagged.stream().filter(e -> e instanceof ItemEntity).map(e -> (ItemEntity) e).toList();
        List<DebrisRock> rocks = tagged.stream().filter(e -> e instanceof DebrisRock).map(e -> (DebrisRock) e).toList();
        int wanted = PerfScenes.LOOSE_ITEMS + PerfScenes.SPIN_ITEMS + PerfScenes.FIELD_ITEMS;
        helper.assertTrue(items.size() == wanted, "the scene has " + items.size() + " items, not " + wanted);
        helper.assertTrue(rocks.size() == PerfScenes.LOOSE_ROCKS, "the scene has " + rocks.size() + " rocks, not " + PerfScenes.LOOSE_ROCKS);
        helper.assertTrue(items.stream().allMatch(item -> item.getAge() < 0), "an item of the scene would despawn in five minutes");
        RigidBodyHandle handle = RigidBodyHandle.of(spinner);
        double spin = handle == null ? 0.0 : handle.getAngularVelocity(new Vector3d()).length();
        helper.assertTrue(Math.abs(spin - PerfScenes.SPIN) < 0.1, "the deck turns at " + spin + " rad/s, not " + PerfScenes.SPIN);
        BlockPos floor = at.offset(PerfScenes.FIELD_AT, -2, 0);
        int running = 0;
        for (BlockPos pos : BlockPos.betweenClosed(floor.offset(-6, 1, -6), floor.offset(6, 1, 6))) {
            if (space.getBlockEntity(pos) instanceof GravityGeneratorBlockEntity generator && generator.energy().getEnergyStored() > 0) {
                running++;
            }
        }
        helper.assertTrue(running == PerfScenes.FIELD_GENERATORS, running + " of the scene's " + PerfScenes.FIELD_GENERATORS + " generators have power");
        rocks.subList(0, 10).forEach(Entity::discard);
        helper.runAfterDelay(25, () -> {
            long now = PerfScenes.tagged(space, scene).stream().filter(e -> e instanceof DebrisRock).count();
            helper.assertTrue(now == PerfScenes.LOOSE_ROCKS, "ten rocks gone, a second later the scene has " + now + ", not " + PerfScenes.LOOSE_ROCKS);
            done.run();
        });
    }

    /** Waits for every shell of the bodies scene to be held by the hold rule and standing on its deck, none parked; fails after 300 ticks. */
    private static void untilHeld(GameTestHelper helper, ServerLevel space, int waited, Runnable done) {
        List<BodyHost> shells = PerfScenes.tagged(space, Scene.PERF_BODIES).stream().filter(e -> e instanceof BodyHost).map(e -> (BodyHost) e).toList();
        List<String> sizes = new ArrayList<>(shells.stream().map(shell -> Bodies.view(shell).stats().size().location().getPath()).sorted().toList());
        helper.assertTrue(shells.size() == PerfScenes.BODIES && sizes.equals(List.of("colossus", "colossus", "colossus", "colossus", "colossus", "mech", "mech", "mech")),
                "the bodies scene has shells of " + sizes + ", not five Colossi and three Mechs");
        long standing = shells.stream().filter(shell -> {
            Hold hold = Holds.of(shell);
            return hold != null && hold.byRule && hold.grounded && !hold.big();
        }).count();
        if (standing == PerfScenes.BODIES) {
            done.run();
        } else if (waited > 300) {
            helper.fail(standing + " of the " + PerfScenes.BODIES + " shells are held standing after 300 ticks");
        } else {
            helper.runAfterDelay(5, () -> untilHeld(helper, space, waited + 5, done));
        }
    }

    // ---- building twice, and taking down ----

    private static void builtTwice(GameTestHelper helper, Scene scene, int wait, BiConsumer<ServerLevel, Runnable> check) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos origin = TestScenes.origin(scene);
        List<ChunkPos> held = ShipCostBench.hold(space, origin, PerfScenes.chunkRadius(scene));
        TestAreas.inEntityTickingArea(helper, space, origin, 2, () -> builtTwice(helper, space, scene, held, wait, check));
    }

    /**
     * Builds {@code scene}, then again as the {@code scene} command does (its old ships taken away, {@link TestScenes#SETTLE_TICKS} to
     * settle, then built), waits {@code wait} ticks and hands {@code check} the level and what ends the test: the scene taken down, nothing
     * of it left, the chunks let go.
     */
    private static void builtTwice(GameTestHelper helper, ServerLevel space, Scene scene, List<ChunkPos> held, int wait, BiConsumer<ServerLevel, Runnable> check) {
        BlockPos origin = TestScenes.origin(scene);
        TestScenes.build(space, scene, null);
        helper.runAfterDelay(5, () -> {
            TestScenes.removeOldShips(space, scene, origin);
            helper.runAfterDelay(TestScenes.SETTLE_TICKS, () -> {
                TestScenes.build(space, scene, null);
                helper.runAfterDelay(wait, () -> check.accept(space, () -> {
                    takeDown(helper, space, scene);
                    held.forEach(chunk -> space.setChunkForced(chunk.x, chunk.z, false));
                    helper.succeed();
                }));
            });
        });
    }

    /** Takes {@code scene} down and checks it left no ship, no entity and none of its world blocks. */
    private static void takeDown(GameTestHelper helper, ServerLevel space, Scene scene) {
        BlockPos origin = TestScenes.origin(scene);
        PerfScenes.remove(space, scene, origin);
        helper.assertTrue(PerfScenes.ships(space, scene).isEmpty(), "taking the scene down left ships: " + names(PerfScenes.ships(space, scene)));
        helper.assertTrue(PerfScenes.tagged(space, scene).isEmpty(), "taking the scene down left " + PerfScenes.tagged(space, scene).size() + " entities");
        for (var box : PerfScenes.worldBlocks(scene, origin)) {
            for (BlockPos pos : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
                helper.assertTrue(space.getBlockState(pos).isAir(), "taking the scene down left " + space.getBlockState(pos) + " at " + pos);
            }
        }
    }

    private static ServerSubLevel named(GameTestHelper helper, List<ServerSubLevel> ships, String what) {
        return ships.stream().filter(ship -> ship.getName().endsWith(what)).findFirst().orElseThrow(() -> new net.minecraft.gametest.framework.GameTestAssertException("no " + what + " among " + names(ships)));
    }

    private static List<String> names(List<ServerSubLevel> ships) {
        return ships.stream().map(ship -> String.valueOf(ship.getName())).toList();
    }

    /** Runs {@code then} once every one of {@code places} ticks entities; fails after 300 ticks. */
    private static void untilTicking(GameTestHelper helper, ServerLevel space, List<BlockPos> places, int waited, Runnable then) {
        if (places.stream().allMatch(space::isPositionEntityTicking)) {
            then.run();
        } else if (waited > 300) {
            helper.fail("the bodies scene's decks did not tick entities in 300 ticks");
        } else {
            helper.runAfterDelay(1, () -> untilTicking(helper, space, places, waited + 1, then));
        }
    }

    // A failed test leaves its scene: each batch takes its own down after, failure or not.

    @AfterBatch(batch = "scene_perf_hatches")
    public static void afterHatches(ServerLevel level) {
        takeDownAfter(level, Scene.PERF_HATCHES);
    }

    @AfterBatch(batch = "scene_perf_holo")
    public static void afterHolo(ServerLevel level) {
        takeDownAfter(level, Scene.PERF_HOLO);
    }

    /**
     * The {@code perf_display} scene's load reaches the player who built it as a program's changes would (perf-scene-display): the stand-in
     * cleared first, then its layer and every shape; another scene sends only the clear, so the load never stays into the next scene.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void theDisplaySceneSendsItsLoadAndEveryOtherSceneClearsIt(GameTestHelper helper) {
        BlockPos at = new BlockPos(1_290_000, 80, 0);
        TestAreas.inLoadedArea(helper, at, 1, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
            TestPlayers.Recorder sent = TestPlayers.record(player, DisplayScenePayload.TYPE);
            TestScenes.View view = new TestScenes.View(Vec3.atCenterOf(at), 0f, 0f);
            List<String> said = PerfDisplay.show(player, Scene.PERF_DISPLAY, view);
            List<DisplayChange> changes = sent.all(DisplayScenePayload.class).stream().map(DisplayScenePayload::change).toList();
            helper.assertTrue(changes.size() == 2 + PerfDisplay.SPHERES + PerfDisplay.BOXES && changes.get(0).equals(PerfDisplay.clear())
                    && changes.get(1) instanceof DisplayChange.Layer && changes.stream().skip(2).allMatch(change -> change instanceof DisplayChange.Put),
                    "the display scene sent " + changes.size() + " changes, first " + changes.stream().limit(2).toList());
            helper.assertTrue(said.size() == 1 && said.get(0).startsWith("Drew 42 spheres"), "the display scene said " + said);
            sent.clear();
            List<String> other = PerfDisplay.show(player, Scene.PERF_SOLAR, view);
            List<DisplayChange> after = sent.all(DisplayScenePayload.class).stream().map(DisplayScenePayload::change).toList();
            helper.assertTrue(other.isEmpty() && after.equals(List.of(PerfDisplay.clear())), "another scene sent " + after + " and said " + other);
            TestPlayers.remove(player);
            helper.succeed();
        });
    }

    @AfterBatch(batch = "scene_perf_solar")
    public static void afterSolar(ServerLevel level) {
        takeDownAfter(level, Scene.PERF_SOLAR);
    }

    @AfterBatch(batch = "scene_perf_items")
    public static void afterItems(ServerLevel level) {
        takeDownAfter(level, Scene.PERF_ITEMS);
    }

    @AfterBatch(batch = "scene_perf_bodies")
    public static void afterBodies(ServerLevel level) {
        takeDownAfter(level, Scene.PERF_BODIES);
    }

    @AfterBatch(batch = "scene_perf_all")
    public static void afterAll(ServerLevel level) {
        takeDownAfter(level, Scene.PERF_ALL);
    }

    @AfterBatch(batch = "scene_perf_collide")
    public static void afterCollide(ServerLevel level) {
        takeDownAfter(level, Scene.PERF_COLLIDE);
    }

    @AfterBatch(batch = "scene_perf_flyby")
    public static void afterFlyby(ServerLevel level) {
        takeDownAfter(level, Scene.PERF_FLYBY);
    }

    @AfterBatch(batch = "scene_perf_cameras")
    public static void afterCameras(ServerLevel level) {
        takeDownAfter(level, Scene.PERF_CAMERAS);
    }

    private static void takeDownAfter(ServerLevel level, Scene scene) {
        ServerLevel space = level.getServer().getLevel(ModDimensions.DEEP_SPACE);
        if (space != null) {
            PerfScenes.remove(space, scene, TestScenes.origin(scene));
        }
    }
}
