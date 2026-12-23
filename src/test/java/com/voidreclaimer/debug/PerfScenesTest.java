package com.voidreclaimer.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.ClientConfig;
import com.voidreclaimer.client.render.camera.CameraFeedRules;
import com.voidreclaimer.debug.TestScenes.Scene;
import com.voidreclaimer.dust.DustField;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** The perf scenes' layouts (the owner's ask of 2026-12-01): what they say they build, where, and what the cloud scene picks. */
class PerfScenesTest {
    @Test
    void theLatticeShipIsNearTheHologramsCapsButUnderThem() {
        int blocks = PerfScenes.latticeBlocks();
        assertEquals(3537, blocks, "the lattice's blocks, as its note says");
        assertTrue(blocks < 4096, "the hologram copies 4,096 blocks of a ship at most, so a bigger lattice would be cut");
        // Each face of a lattice block with no lattice block beside it is a quad of four vertices in the hologram's mesh.
        int faces = 0;
        int[][] sides = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};
        for (int x = 0; x < PerfScenes.LATTICE_X; x++) {
            for (int y = 0; y < PerfScenes.LATTICE_Y; y++) {
                for (int z = 0; z < PerfScenes.LATTICE_Z; z++) {
                    if (!PerfScenes.latticeCell(x, y, z)) {
                        continue;
                    }
                    for (int[] side : sides) {
                        int nx = x + side[0], ny = y + side[1], nz = z + side[2];
                        boolean inside = nx >= 0 && ny >= 0 && nz >= 0 && nx < PerfScenes.LATTICE_X && ny < PerfScenes.LATTICE_Y && nz < PerfScenes.LATTICE_Z;
                        if (!inside || !PerfScenes.latticeCell(nx, ny, nz)) {
                            faces++;
                        }
                    }
                }
            }
        }
        int vertices = faces * 4;
        assertTrue(vertices > 45_000 && vertices <= 60_000, "the lattice's hologram is near the mesh's 60,000-vertex cap but under it: " + vertices);
    }

    @Test
    void thePerfScenesHaveAnAreaOfTheirOwn() {
        List<Scene> perf = List.of(Scene.values()).stream().filter(Scene::perf).toList();
        assertEquals(11, perf.size(), "hatches, holo, solar, items, bodies, cloud, all, display, collide, flyby and cameras");
        for (Scene scene : Scene.values()) {
            for (Scene other : Scene.values()) {
                if (scene == other || !scene.perf()) {
                    continue;
                }
                double apart = Math.sqrt(TestScenes.origin(scene).distSqr(TestScenes.origin(other)));
                double least = other.perf() ? PerfScenes.SPACING : 40_000;
                assertTrue(apart >= least, scene + " is " + apart + " blocks from " + other);
            }
            if (scene.perf()) {
                double fromShowcase = Math.sqrt(TestScenes.origin(scene).distSqr(new BlockPos(-48_000, 600, -48_000)));
                assertTrue(fromShowcase > 40_000, scene + " is near the showcase");
                assertEquals(0, TestScenes.origin(scene).getX() & 15, scene + "'s middle starts a chunk, so its chunks are counted evenly round it");
            }
        }
    }

    @Test
    void theScenesThatMakeShipsTakeThemAwayFirst() {
        for (Scene scene : List.of(Scene.PERF_HATCHES, Scene.PERF_HOLO, Scene.PERF_ITEMS, Scene.PERF_BODIES, Scene.PERF_ALL, Scene.PERF_COLLIDE, Scene.PERF_FLYBY, Scene.PERF_CAMERAS)) {
            assertEquals(PerfScenes.prefix(scene), TestScenes.replacedShipsPrefix(scene));
        }
        Set<String> prefixes = new HashSet<>();
        for (Scene scene : Scene.values()) {
            if (scene.perf()) {
                String prefix = PerfScenes.prefix(scene);
                assertTrue(prefixes.stream().noneMatch(other -> other.startsWith(prefix) || prefix.startsWith(other)), "one scene's prefix starts another's: " + prefix);
                prefixes.add(prefix);
            }
        }
        assertEquals("Perf hatches: ", PerfScenes.prefix(Scene.PERF_HATCHES));
        assertEquals("void_reclaimer.perf_items", PerfScenes.tag(Scene.PERF_ITEMS));
    }

    @Test
    void aViewLooksAtWhatItIsAimedAt() {
        BlockPos from = new BlockPos(10, 20, 30);
        for (Vec3 at : List.of(new Vec3(10.5, 20, 60), new Vec3(-30, 0, 30.5), new Vec3(40, 50, -10), new Vec3(10.5, -40, 31))) {
            TestScenes.View view = PerfScenes.look(from, at);
            double yaw = Math.toRadians(view.yaw());
            double pitch = Math.toRadians(view.pitch());
            Vec3 forward = new Vec3(-Math.sin(yaw) * Math.cos(pitch), -Math.sin(pitch), Math.cos(yaw) * Math.cos(pitch));
            Vec3 wanted = at.subtract(view.at()).normalize();
            assertTrue(forward.distanceTo(wanted) < 1e-4, "looking " + forward + " where " + wanted + " was wanted");
        }
    }

    @Test
    void theFarmHasItsPanelsAndTrackersEachOnItsOwnBlockAndTheTrackersShareNoShaft() {
        BlockPos at = new BlockPos(0, 100, 0);
        List<BlockPos> panels = PerfScenes.panels(at);
        List<BlockPos> trackers = PerfScenes.trackers(at);
        assertEquals(PerfScenes.PANELS, new HashSet<>(panels).size());
        assertEquals(PerfScenes.TRACKERS, new HashSet<>(trackers).size());
        BoundingBox farm = PerfScenes.worldBlocks(Scene.PERF_SOLAR, at).get(0);
        for (BlockPos pos : panels) {
            assertTrue(farm.isInside(pos) && !trackers.contains(pos), "a panel outside the farm or on a tracker: " + pos);
        }
        for (BlockPos tracker : trackers) {
            assertTrue(farm.isInside(tracker), "a tracker outside the farm: " + tracker);
            for (BlockPos other : trackers) {
                assertTrue(tracker == other || tracker.distManhattan(other) >= 2, "two trackers touch: " + tracker + " and " + other);
            }
        }
    }

    @Test
    void theBodyDecksDoNotOverlapAndLieInTheChunksWaitedFor() {
        BlockPos at = PerfScenes.origin(Scene.PERF_BODIES);
        List<PerfScenes.Parking> parkings = PerfScenes.bodyDecks(at);
        assertEquals(PerfScenes.BODIES, parkings.size());
        assertEquals(List.of("colossus", "colossus", "colossus", "colossus", "colossus", "mech", "mech", "mech"),
                parkings.stream().map(parking -> parking.size().location().getPath()).toList());
        int reach = PerfScenes.BODIES_RADIUS * 16;
        for (PerfScenes.Parking parking : parkings) {
            BlockPos middle = parking.middle();
            assertTrue(Math.abs(middle.getX() - at.getX()) + parking.half() < reach && Math.abs(middle.getZ() - at.getZ()) + parking.half() < reach,
                    "a deck reaches past the chunks the scene waits for: " + middle);
            for (PerfScenes.Parking other : parkings) {
                if (other == parking) {
                    continue;
                }
                boolean apart = Math.abs(middle.getX() - other.middle().getX()) > parking.half() + other.half()
                        || Math.abs(middle.getZ() - other.middle().getZ()) > parking.half() + other.half();
                assertTrue(apart, "two decks overlap: " + middle + " and " + other.middle());
            }
        }
    }

    @Test
    void theAllInOneScenesBlocksLieInTheChunksWaitedFor() {
        BlockPos at = PerfScenes.origin(Scene.PERF_ALL);
        int reach = PerfScenes.ALL_RADIUS * 16;
        for (BoundingBox box : PerfScenes.worldBlocks(Scene.PERF_ALL, at)) {
            assertTrue(box.minX() - at.getX() >= -reach && box.maxX() - at.getX() < reach + 16 && box.minZ() - at.getZ() >= -reach && box.maxZ() - at.getZ() < reach + 16,
                    "a part of the all-in-one scene lies past its chunks: " + box);
        }
        assertEquals(SceneArrival.RADIUS, SceneArrival.radiusFor("perf_hatches"));
        assertEquals(PerfScenes.BODIES_RADIUS, SceneArrival.radiusFor("perf_bodies"));
        assertEquals(PerfScenes.ALL_RADIUS, SceneArrival.radiusFor("perf_all"));
    }

    @Test
    void theCloudSceneGoesInsideADenseCloudWithOthersInTheScannersReach() {
        Vec3 from = Vec3.atCenterOf(PerfScenes.origin(Scene.PERF_CLOUD));
        for (long seed : new long[] {1L, 1234L, 987_654_321L, -42L}) {
            DustField field = new DustField(seed);
            Optional<PerfScenes.CloudSpot> spot = PerfScenes.cloudSpot(field, from, -2032, 2032, any -> true);
            assertTrue(spot.isPresent(), "no cloud near the cloud scene for seed " + seed);
            Vec3 at = spot.get().at();
            DustField.Sample sample = field.sample(at);
            assertTrue(sample.inCloud() && sample.density() >= 0.1, "seed " + seed + ": the spot is not well inside a cloud: " + sample);
            assertTrue(spot.get().cloud().contains(at), "seed " + seed + ": the spot is outside its own cloud");
            assertTrue(at.y > -2032 + 16 && at.y < 2032 - 16, "seed " + seed + ": the spot is past the level's height: " + at);
            assertTrue(spot.get().inReach() >= 1, "seed " + seed + ": its own cloud is not counted");
            assertEquals(spot, PerfScenes.cloudSpot(new DustField(seed), from, -2032, 2032, any -> true), "seed " + seed + ": the spot is not the same each time");
            // A spot it may not take (inside a black hole's pull, in the game) is never chosen: the next best is.
            Optional<PerfScenes.CloudSpot> elsewhere = PerfScenes.cloudSpot(field, from, -2032, 2032, any -> any.distanceTo(at) > 1.0);
            assertTrue(elsewhere.isEmpty() || elsewhere.get().at().distanceTo(at) > 1.0, "seed " + seed + ": a spot it was told not to take was taken");
        }
    }

    @Test
    void theCollideScenesShipsStartApartFromEachOtherAndTheWallAndSlideInLanesOfTheirOwn() {
        int half = PerfScenes.PUSHER_SIDE / 2;
        for (int lane = 0; lane + 1 < PerfScenes.PUSHERS; lane++) {
            int gap = PerfScenes.pusherLaneZ(lane + 1) - PerfScenes.pusherLaneZ(lane) - PerfScenes.PUSHER_SIDE;
            assertTrue(gap > 2 * PerfDrive.SLIDE, "two pushers sliding toward each other would touch: a gap of " + gap);
        }
        int lastLane = PerfScenes.pusherLaneZ(PerfScenes.PUSHERS - 1) + half + (int) Math.ceil(PerfDrive.SLIDE);
        assertTrue(lastLane < PerfScenes.PAIR_Z - half, "the last pusher slides into the pair's lane");
        assertTrue(PerfScenes.PAIR_Z + half < PerfScenes.CRATE_Z - PerfScenes.CRATE_SIDE / 2, "the pair's lane runs into the crates");
        BoundingBox wall = PerfScenes.wallBox(BlockPos.ZERO);
        assertEquals(PerfScenes.WALL_X, wall.minX());
        assertTrue(wall.minZ() <= PerfScenes.pusherLaneZ(0) - half - PerfDrive.SLIDE && wall.maxZ() >= PerfScenes.CRATE_Z + PerfScenes.CRATE_SIDE / 2,
                "a lane slides past the wall's end: " + wall);
        assertEquals(List.of(wall), PerfScenes.worldBlocks(Scene.PERF_COLLIDE, BlockPos.ZERO));
        int reach = PerfScenes.COLLIDE_RADIUS * 16;
        assertTrue(-wall.minZ() <= reach && wall.maxZ() < reach + 16, "the wall lies past the chunks the scene waits for: " + wall);
        assertEquals(PerfScenes.COLLIDE_RADIUS, SceneArrival.radiusFor("perf_collide"));
    }

    @Test
    void theFlybysHullIsAShipOfRealisticSizeAndItsRunLiesInTheChunksWaitedFor() {
        int count = 0;
        for (int x = 0; x < PerfScenes.HULL_X; x++) {
            for (int y = 0; y < PerfScenes.HULL_Y; y++) {
                for (int z = 0; z < PerfScenes.HULL_Z; z++) {
                    count += PerfScenes.hullCell(x, y, z) ? 1 : 0;
                }
            }
        }
        assertEquals(658, count);
        assertEquals(count, PerfScenes.hullBlocks());
        // Past each end it turns back at its push: its middle goes speed squared over twice the push further, its bow half a hull more.
        double far = PerfScenes.RUN + PerfDrive.FLYBY_SPEED * PerfDrive.FLYBY_SPEED / (2 * PerfDrive.FLYBY_PUSH) + PerfScenes.HULL_X / 2.0;
        assertTrue(far < PerfScenes.FLYBY_RADIUS * 16, "the cruiser turns back past the chunks the scene waits for: " + far);
        assertTrue(PerfScenes.PASS - PerfScenes.HULL_Z / 2.0 >= 10 && PerfScenes.PASS <= 20, "the cruiser passes you not 10 to 20 blocks off");
        assertTrue(30.0 / PerfScenes.flybyLegSeconds() >= 2.0, "a 30 s window sees fewer than two passes: a leg is " + PerfScenes.flybyLegSeconds() + " s");
        assertEquals(PerfScenes.FLYBY_RADIUS, SceneArrival.radiusFor("perf_flyby"));
    }

    @Test
    void theDriveTurnsBackPastEachEndAndKeepsOnBetween() {
        assertEquals(-1.0, PerfDrive.way(51, 50, 12));
        assertEquals(1.0, PerfDrive.way(-51, 50, -12));
        assertEquals(1.0, PerfDrive.way(40, 50, 12), "it turned back before the end");
        assertEquals(-1.0, PerfDrive.way(-40, 50, -12), "it turned back before the end");
        assertEquals(1.0, PerfDrive.way(-50, 50, 0), "from rest at the west end it does not head east");
        assertEquals(-1.0, PerfDrive.way(10, 50, 0.1));
        Vec3 change = PerfDrive.step(new Vec3(12, 0, 0), new Vec3(-12, 0, 0), new Vec3(0.4, 0.4, 0.4));
        assertTrue(Math.abs(change.x + 0.4) < 1e-9 && change.y == 0 && change.z == 0, "a turn is not capped at the push: " + change);
        // A lean is capped on its own axis, so a slide across it keeps its whole push.
        Vec3 lean = PerfDrive.step(Vec3.ZERO, new Vec3(1.5, 0, 1.0), new Vec3(0.05, 0.2, 0.2));
        assertTrue(Math.abs(lean.x - 0.05) < 1e-9 && Math.abs(lean.z - 0.2) < 1e-9, "the lean took the slide's push: " + lean);
        // A pusher against the wall, going nowhere, asks for its whole press each step: it leans with all of its push.
        Vec3 wanted = PerfDrive.wanted(PerfScenes.prefix(Scene.PERF_COLLIDE) + "pusher 1",
                Vec3.atBottomCenterOf(PerfScenes.origin(Scene.PERF_COLLIDE).offset(5, 2, PerfScenes.pusherLaneZ(1))).add(0, 0.5, 0), Vec3.ZERO);
        assertEquals(PerfDrive.PRESS, wanted.x, 1e-9);
        assertTrue(Math.abs(wanted.y) < 1e-9 && Math.abs(Math.abs(wanted.z) - PerfDrive.SLIDE_SPEED) < 1e-9, "a pusher in its lane does not slide along it: " + wanted);
        assertEquals(null, PerfDrive.wanted(PerfScenes.prefix(Scene.PERF_COLLIDE) + "crate 0", Vec3.ZERO, Vec3.ZERO), "a crate is driven");
        assertEquals(null, PerfDrive.wanted("Perf hatches: hangar", Vec3.ZERO, Vec3.ZERO), "another scene's ship is driven");
    }

    /**
     * The cameras scene (n1217j-idea-camfeeds-scene) as a player's game chooses its feeds from where it puts you: with the default cap,
     * every screen within 32 blocks is live but the one single meant to be past the cap, which with the far screen gets the SENSOR picture.
     */
    @Test
    void theCamerasSceneHasOneScreenPastTheLiveCapAndOneTooFarBothOnTheSensorPicture() {
        BlockPos at = PerfScenes.origin(Scene.PERF_CAMERAS);
        Vec3 eye = Vec3.atBottomCenterOf(at.offset(PerfScenes.CAMERAS_VIEW)).add(0, 1.62, 0);
        List<CameraFeedRules.Camera> cameras = new ArrayList<>();
        List<BlockPos> spots = PerfScenes.cameraSpots();
        for (int i = 0; i < spots.size(); i++) {
            Vec3 centre = Vec3.atCenterOf(at.offset(spots.get(i)));
            cameras.add(new CameraFeedRules.Camera(i, 100 + i, centre.x, centre.y, centre.z));
        }
        List<PerfScenes.ScreenSpot> screens = new ArrayList<>(PerfScenes.WORLD_SCREENS);
        screens.add(0, PerfScenes.SHIP_SCREEN);
        List<CameraFeedRules.Want> wants = new ArrayList<>();
        for (int i = 0; i < screens.size(); i++) {
            PerfScenes.ScreenSpot screen = screens.get(i);
            BlockPos corner = at.offset(screen.corner());
            AABB face = new AABB(corner.getX(), corner.getY(), corner.getZ(), corner.getX() + screen.wide(), corner.getY() + screen.high(), corner.getZ() + 1);
            double dx = Math.max(Math.max(face.minX - eye.x, 0), eye.x - face.maxX);
            double dy = Math.max(Math.max(face.minY - eye.y, 0), eye.y - face.maxY);
            double dz = Math.max(Math.max(face.minZ - eye.z, 0), eye.z - face.maxZ);
            Vec3 middle = face.getCenter();
            wants.add(new CameraFeedRules.Want(i, 100 + screen.camera(), middle.x, middle.y, middle.z, Math.sqrt(dx * dx + dy * dy + dz * dz)));
        }
        int cap = ClientConfig.CAMERA_LIVE_FEEDS.getDefault();
        CameraFeedRules.Choice choice = CameraFeedRules.choose(wants, cameras, cap, CameraFeedRules.SENSOR_MOST);
        assertEquals(cap, choice.live().cameras().size(), "the scene fills the live feeds' cap");
        long overCap = 1 + PerfScenes.OVER_CAP_SCREEN;
        long far = 1 + PerfScenes.FAR_SCREEN;
        assertTrue(wants.get((int) far).distance() > CameraFeedRules.WATCH_RANGE, "the far screen is within a live feed's reach");
        for (CameraFeedRules.Want want : wants) {
            boolean sensor = want.key() == overCap || want.key() == far;
            assertEquals(!sensor, choice.live().shows().containsKey(want.key()), "screen " + want.key() + " at " + want.distance() + " blocks: live is wrong");
            assertEquals(sensor, choice.sensors().shows().containsKey(want.key()), "screen " + want.key() + " at " + want.distance() + " blocks: SENSOR is wrong");
        }
    }

    /** Every block of the cameras scene lies in the box it clears and the chunks waited for, none on another, and only the ships' own blocks touch. */
    @Test
    void theCamerasScenesBlocksStandApartInTheirBox() {
        BlockPos at = PerfScenes.origin(Scene.PERF_CAMERAS);
        Map<BlockPos, String> parts = new HashMap<>();
        java.util.function.BiConsumer<BlockPos, String> put = (pos, part) -> {
            String before = parts.put(pos.immutable(), part);
            assertTrue(before == null, part + " and " + before + " share " + pos);
        };
        for (BlockPos pos : BlockPos.betweenClosed(PerfScenes.DECK_FROM, PerfScenes.DECK_TO)) {
            put.accept(pos, "camera ship");
        }
        put.accept(PerfScenes.SHIP_CAMERA, "camera ship");
        PerfScenes.SHIP_SCREEN.cells().forEach(cell -> put.accept(cell, "camera ship"));
        for (int i = -PerfScenes.TARGET_ARM; i <= PerfScenes.TARGET_ARM; i++) {
            put.accept(PerfScenes.TARGET.offset(i, 0, 0), "target");
            if (i != 0) {
                put.accept(PerfScenes.TARGET.offset(0, i, 0), "target");
            }
        }
        for (int i = 0; i < PerfScenes.WORLD_CAMERAS.size(); i++) {
            put.accept(PerfScenes.WORLD_CAMERAS.get(i), "camera " + i);
        }
        for (int i = 0; i < PerfScenes.WORLD_SCREENS.size(); i++) {
            String name = "screen " + i;
            PerfScenes.WORLD_SCREENS.get(i).cells().forEach(cell -> put.accept(cell, name));
        }
        int r = PerfScenes.ROCK_RADIUS;
        for (BlockPos offset : BlockPos.betweenClosed(-r, -r, -r, r, r, r)) {
            if (PerfScenes.rockCell(offset)) {
                put.accept(PerfScenes.ROCK.offset(offset), "rock");
            }
        }
        BoundingBox box = PerfScenes.camerasBox(at);
        int reach = SceneArrival.radiusFor("perf_cameras") * 16;
        for (Map.Entry<BlockPos, String> entry : parts.entrySet()) {
            BlockPos pos = at.offset(entry.getKey());
            assertTrue(box.isInside(pos), entry.getValue() + " lies outside the cleared box at " + entry.getKey());
            assertTrue(Math.abs(entry.getKey().getX()) < reach && Math.abs(entry.getKey().getZ()) < reach, entry.getValue() + " lies past the chunks waited for");
            for (Direction side : Direction.values()) {
                String beside = parts.get(entry.getKey().relative(side));
                boolean ship = entry.getValue().equals("camera ship") || entry.getValue().equals("target");
                assertTrue(beside == null || beside.equals(entry.getValue()) || !ship && !beside.equals("camera ship") && !beside.equals("target"),
                        entry.getValue() + " touches " + beside + " at " + entry.getKey() + ": a ship would take it in");
            }
        }
        assertTrue(Math.abs(PerfScenes.CAMERAS_VIEW.getZ()) < reach && box.isInside(at.offset(PerfScenes.CAMERAS_VIEW)), "you stand outside the scene");
    }
}
