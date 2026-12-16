package com.voidreclaimer.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.debug.TestScenes.Scene;
import com.voidreclaimer.dust.DustField;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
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
        assertEquals(8, perf.size(), "hatches, holo, solar, items, parked, cloud, all and display");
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
        for (Scene scene : List.of(Scene.PERF_HATCHES, Scene.PERF_HOLO, Scene.PERF_ITEMS, Scene.PERF_PARKED, Scene.PERF_ALL)) {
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
    void theParkedDecksDoNotOverlapAndLieInTheChunksWaitedFor() {
        BlockPos at = PerfScenes.origin(Scene.PERF_PARKED);
        List<PerfScenes.Parking> parkings = PerfScenes.parkings(at);
        assertEquals(PerfScenes.PARKED, parkings.size());
        assertEquals(List.of("titan", "titan", "ship", "ship", "ship", "shuttle", "shuttle", "shuttle"),
                parkings.stream().map(parking -> parking.size().location().getPath()).toList());
        int reach = PerfScenes.PARKED_RADIUS * 16;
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
        assertEquals(PerfScenes.PARKED_RADIUS, SceneArrival.radiusFor("perf_parked"));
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
}
