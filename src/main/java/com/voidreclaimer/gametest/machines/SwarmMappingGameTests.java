package com.voidreclaimer.gametest.machines;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.dyson.Dyson;
import com.voidreclaimer.dyson.DysonSphereData;
import com.voidreclaimer.dyson.SwarmMapping;
import com.voidreclaimer.gametest.TestPlayers;
import java.util.List;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The swarm's mapping satellites mark wrecks and black holes on the Signal Map (swarm-mapping-marks), within their reach and none beyond. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class SwarmMappingGameTests {
    private SwarmMappingGameTests() {}

    /** Far out, so the wrecks and black holes are the world's own, at a spot no other test reads. */
    private static final double X = 412_000.5;
    private static final double Z = -387_000.5;

    /**
     * A wreck and a black hole, each found with a wide reach, are marked with a reach just past them and not with one just short, a wreck
     * with its beacon's signal kind; nothing is marked at no reach.
     */
    @GameTest(template = "empty")
    public static void theSwarmMarksWhatLiesWithinItsReachAndNothingBeyond(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        helper.assertTrue(SwarmMapping.marks(space, X, Z, 0).isEmpty(), "marks with no reach");
        List<SwarmMapping.Mark> wide = SwarmMapping.marks(space, X, Z, 200_000);
        SwarmMapping.Mark wreck = wide.stream().filter(mark -> !mark.blackHole()).findFirst().orElse(null);
        SwarmMapping.Mark hole = wide.stream().filter(SwarmMapping.Mark::blackHole).findFirst().orElse(null);
        helper.assertTrue(wreck != null && wreck.signal().isPresent(), "no wreck with a signal within 200,000 blocks: " + wide);
        helper.assertTrue(hole != null, "no black hole within 200,000 blocks: " + wide);
        for (SwarmMapping.Mark mark : List.of(wreck, hole)) {
            double distance = Math.hypot(mark.x() - X, mark.z() - Z);
            helper.assertTrue(SwarmMapping.marks(space, X, Z, (int) Math.ceil(distance) + 1).contains(mark), mark + " is not marked within " + distance);
            helper.assertFalse(SwarmMapping.marks(space, X, Z, (int) Math.floor(distance) - 1).contains(mark), mark + " is marked short of " + distance);
        }
        helper.succeed();
    }

    /** The reach is 400 blocks for each satellite that maps: 20 live at a mapping share of a quarter is 5, so 2,000 blocks. */
    @GameTest(template = "empty", batch = "swarm_mapping_marks")
    public static void theMappingReachFollowsTheSwarm(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        Dyson.set(server, DysonSphereData.createDefault().withSatellites(20));
        Dyson.setMappingShare(server, 0.25);
        int reach = SwarmMapping.reach(server);
        helper.assertTrue(reach == (int) (5 * Config.DYSON_MAPPING_BLOCKS_PER_SATELLITE.get()), "20 satellites a quarter mapping reach " + reach);
        Dyson.setMappingShare(server, 0.0);
        helper.assertTrue(SwarmMapping.reach(server) == 0, "no mapping share still reaches " + SwarmMapping.reach(server));
        Dyson.set(server, DysonSphereData.createDefault());
        helper.succeed();
    }

    @AfterBatch(batch = "swarm_mapping_marks")
    public static void putTheSwarmBack(ServerLevel level) {
        Dyson.set(level.getServer(), DysonSphereData.createDefault());
    }
}
