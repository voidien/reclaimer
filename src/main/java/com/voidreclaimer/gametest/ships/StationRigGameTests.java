package com.voidreclaimer.gametest.ships;

import com.voidreclaimer.control.BlockReadouts;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.space.ModDimensions;
import com.voidreclaimer.station.StationAnchorBlockEntity;
import com.voidreclaimer.station.StationAssembly;
import com.voidreclaimer.station.Stations;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** {@link StationRigs}, the station built for a test in one call (n1205d-idea-station-rig-helper). */
@GameTestHolder(AeronauticsGameTests.NAMESPACE)
@PrefixGameTestTemplate(false)
public final class StationRigGameTests {
    private StationRigGameTests() {}

    /**
     * One call builds an Anchor on a three-block deck with a Gravity Generator set on it, names it and assembles it: the world's blocks
     * are gone, and aboard the Anchor's readout counts all five blocks (so what {@code onDeck} set went along). A second station of the
     * same name is refused before anything is built.
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void anAnchorStationRiggedInOneCallTakesWhatItsDeckHolds(GameTestHelper helper) {
        BlockPos pos = new BlockPos(790_000, 200, 3_000);
        String name = "Rig 790";
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        space.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, true);
        helper.runAfterDelay(5, () -> {
            StationAssembly.Result result = StationRigs.anchorStation(server, space, pos, name, 3,
                    (level, deck) -> level.setBlock(deck.above(), ModBlocks.GRAVITY_GENERATOR.get().defaultBlockState(), 3));
            helper.assertTrue(result == StationAssembly.Result.ASSEMBLED, "assembly: " + result);
            helper.assertTrue(space.getBlockState(pos).isAir() && space.getBlockState(pos.south().above()).isAir()
                    && space.getBlockState(pos.south(3)).isAir(), "the anchor, the generator or the deck is still in the world");
            helper.runAfterDelay(Stations.REFRESH_TICKS + 2, () -> {
                StationAnchorBlockEntity anchor = StationRigs.anchorOf(space, name);
                List<String> lines = anchor == null ? List.of() : BlockReadouts.lines(space, anchor.getBlockPos());
                String expected = anchor == null ? "" : "Assembled: 5 of " + anchor.maxBlocks() + " blocks";
                String refused;
                try {
                    StationRigs.anchorStation(server, space, pos, name);
                    refused = "a second station of the same name was built";
                } catch (IllegalStateException e) {
                    refused = "";
                }
                StationRigs.remove(server, space, pos, name);
                helper.assertTrue(anchor != null, "no Anchor aboard a station named " + name);
                helper.assertTrue(lines.size() > 4 && lines.get(4).equals(expected), "the Anchor aboard reads " + lines + ", not " + expected);
                helper.assertTrue(refused.isEmpty(), refused);
                helper.succeed();
            });
        });
    }
}
