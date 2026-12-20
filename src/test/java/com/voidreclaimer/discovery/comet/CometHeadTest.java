package com.voidreclaimer.discovery.comet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;
import org.junit.jupiter.api.Test;

/** The comet's head: its settings' codec, its shape and ice, when it forms and when it stays ({@link CometHead}, {@link CometDiscovery}). */
class CometHeadTest {
    private static final Path ROOT = root();
    private static final Path BUILT_IN = ROOT.resolve("src/main/resources/data/void_reclaimer/void_reclaimer/discovery/comet.json");
    private static final Path TEST_PACK = ROOT.resolve("src/main/resources/gametest_pack/data/void_reclaimer/void_reclaimer/discovery/comet.json");

    /** The checkout's top folder: a filtered {@code test} run starts elsewhere than {@code fastTest}. */
    private static Path root() {
        Path path = Path.of("").toAbsolutePath();
        while (!Files.exists(path.resolve("CLAUDE.md"))) {
            path = path.getParent();
        }
        return path;
    }

    private static CometDiscovery decode(JsonObject json) {
        return CometDiscovery.CODEC.codec().parse(JsonOps.INSTANCE, json).getOrThrow();
    }

    @Test
    void anEmptyFileTakesTheDefaultsAndSettingsComeBackWhole() {
        CometDiscovery empty = decode(new JsonObject());
        assertEquals(new CometDiscovery(10.0, 200, 600, 4, 160, 128, CometTail.DEFAULT), empty);
        CometDiscovery own = new CometDiscovery(3.5, 50, 75, 6, 90, 40, new CometTail(80, 4, 12));
        var json = CometDiscovery.CODEC.codec().encodeStart(JsonOps.INSTANCE, own).getOrThrow();
        assertEquals(own, CometDiscovery.CODEC.codec().parse(JsonOps.INSTANCE, json).getOrThrow());
    }

    @Test
    void aFarthestNearerThanTheNearestIsRefused() {
        JsonObject json = new JsonObject();
        json.addProperty("nearest", 300);
        json.addProperty("farthest", 100);
        assertTrue(CometDiscovery.CODEC.codec().parse(JsonOps.INSTANCE, json).error().isPresent());
    }

    @Test
    void theGameTestPacksCometIsTheBuiltInOneComingOnlyByCommand() throws IOException {
        JsonObject builtIn = JsonParser.parseString(Files.readString(BUILT_IN)).getAsJsonObject();
        JsonObject test = JsonParser.parseString(Files.readString(TEST_PACK)).getAsJsonObject();
        assertEquals(3600, builtIn.get("every_seconds").getAsInt(), "one comet every 3 in-game days");
        assertEquals(0, test.get("every_seconds").getAsInt(), "the GameTest server's comet must come only by command");
        test.addProperty("every_seconds", 3600);
        assertEquals(builtIn, test, "the GameTest pack's comet strays from the built-in one");
        assertEquals(CometDiscovery.DEFAULTS, decode(builtIn), "the built-in comet's file and the code's defaults disagree");
    }

    @Test
    void aHeadIsTheSameForItsSeedRoughlyRoundAndWithinItsReach() {
        for (long seed = 0; seed < 100; seed++) {
            for (double radius : new double[] {1, 3, 4, 6}) {
                List<BlockPos> blob = CometHead.blob(radius, seed);
                assertEquals(blob, CometHead.blob(radius, seed), "seed " + seed + " made two heads");
                assertFalse(blob.isEmpty(), "seed " + seed + " radius " + radius + " made no head");
                assertTrue(blob.contains(BlockPos.ZERO), "seed " + seed + ": the middle block is not ice");
                assertEquals(blob.size(), new HashSet<>(blob).size(), "a block twice");
                int reach = CometHead.reach(radius);
                for (BlockPos pos : blob) {
                    assertTrue(Math.abs(pos.getX()) <= reach && Math.abs(pos.getY()) <= reach && Math.abs(pos.getZ()) <= reach,
                            "seed " + seed + ": " + pos + " is past the reach " + reach);
                }
                double ball = 4.0 / 3.0 * Math.PI * radius * radius * radius;
                if (radius >= 3) {
                    assertTrue(blob.size() > ball * 0.45 && blob.size() < ball * 1.8, "seed " + seed + " radius " + radius + ": " + blob.size() + " blocks");
                }
            }
        }
        assertNotEquals(CometHead.blob(4, 1), CometHead.blob(4, 2), "two seeds made one shape");
    }

    @Test
    void aboutAQuarterOfAHeadIsBlueIce() {
        List<BlockPos> blob = CometHead.blob(6, 42L);
        long blue = blob.stream().filter(pos -> CometHead.blue(pos, 42L)).count();
        double share = blue / (double) blob.size();
        assertTrue(share > 0.15 && share < 0.35, "blue share " + share);
        assertEquals(blob.stream().map(pos -> CometHead.blue(pos, 42L)).toList(), blob.stream().map(pos -> CometHead.blue(pos, 42L)).toList());
    }

    @Test
    void aHeadFormsWithAPlayerWhoMaySeeItWithinItsApproachAndNobodyInTheWay() {
        Vec3 point = new Vec3(100, 200, 300);
        Vec3 near = point.add(150, 0, 0);
        Vec3 far = point.add(170, 0, 0);
        assertTrue(CometHead.forms(point, List.of(near), List.of(near), 160, 4));
        assertFalse(CometHead.forms(point, List.of(far), List.of(far), 160, 4), "formed for a player past its approach");
        assertFalse(CometHead.forms(point, List.of(), List.of(near), 160, 4), "formed for a player who may not see it");
        Vec3 inside = point.add(CometHead.reach(4) + CometHead.CLEAR - 0.5, 0, 0);
        assertFalse(CometHead.forms(point, List.of(near), List.of(near, inside), 160, 4), "formed round a player");
        Vec3 justClear = point.add(CometHead.reach(4) + CometHead.CLEAR + 0.5, 0, 0);
        assertTrue(CometHead.forms(point, List.of(justClear), List.of(justClear), 160, 4));
    }

    @Test
    void aHeadStaysOnlyWithAPlayerNear() {
        Vec3 head = new Vec3(0, 100, 0);
        assertTrue(CometHead.stays(head, List.of(new Vec3(120, 100, 0)), 128));
        assertFalse(CometHead.stays(head, List.of(new Vec3(130, 100, 0)), 128));
        assertFalse(CometHead.stays(head, List.of(), 128));
    }

    @Test
    void theHeadMovesAtThePathsVelocityInBlocksASecond() {
        CometPath path = CometPath.plan(Vec3.ZERO, 7L, 6.0, 600, 200, 600, 0L);
        var motion = CometDiscovery.motion(path, 7L);
        Vec3 v = path.velocity().scale(20);
        assertEquals(0, motion.velocity().distance(new Vector3d(v.x, v.y, v.z)), 1e-9);
        assertEquals(6.0, motion.velocity().length(), 1e-9);
        assertTrue(motion.spin().length() <= CometDiscovery.MOST_TUMBLE + 1e-12);
    }
}
