package com.voidreclaimer.gametest.world;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.dust.DustSource;
import com.voidreclaimer.api.dust.DustSources;
import com.voidreclaimer.dust.DustKinds;
import com.voidreclaimer.gametest.GameTestPack;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The dust source extension point: a stand-in addon's block offers dust through {@link DustSources#BLOCK}, all or nothing. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public class DustSourceGameTests {
    /** The capability finds an addon's source, which holds, gives and takes all or nothing, and a simulation changes nothing. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void anAddonsBlockOffersDustThroughTheCapability(GameTestHelper helper) {
        BlockPos pos = new BlockPos(286_000, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            level.setBlock(pos, Blocks.ENCHANTING_TABLE.defaultBlockState(), 3);
            level.setBlock(pos.east(), Blocks.STONE.defaultBlockState(), 3);
            GameTestPack.HELD_DUST.remove(pos);
            helper.assertTrue(level.getCapability(DustSources.BLOCK, pos.east(), null) == null, "a stone block offers dust");
            DustSource source = level.getCapability(DustSources.BLOCK, pos, null);
            helper.assertTrue(source != null, "the stand-in addon's block offers no dust source");
            helper.assertTrue(level.getCapability(DustSources.BLOCK, pos, Direction.UP) != null
                    && level.getCapability(DustSources.BLOCK, pos.east(), Direction.WEST) == null, "a face touching the Fabricator is asked a different question");
            Map<net.minecraft.resources.ResourceLocation, Float> ten = Map.of(DustKinds.METALLIC, 10f);
            helper.assertTrue(source.held().total() == 0f && !source.take(ten, false), "an empty source gave dust");
            helper.assertTrue(source.give(ten, false) && source.held().get(DustKinds.METALLIC) == 10f, "the source took no dust: " + source.held().amounts());
            helper.assertTrue(source.take(Map.of(DustKinds.METALLIC, 6f), true) && source.held().get(DustKinds.METALLIC) == 10f, "a simulated take changed it");
            helper.assertTrue(!source.take(Map.of(DustKinds.METALLIC, 6f, DustKinds.SILICATE, 1f), false) && source.held().get(DustKinds.METALLIC) == 10f,
                    "a take short of one kind took the other");
            helper.assertTrue(source.take(Map.of(DustKinds.METALLIC, 6f), false) && source.held().get(DustKinds.METALLIC) == 4f, "a take it could pay did not");
            helper.assertTrue(!source.give(Map.of(DustKinds.METALLIC, GameTestPack.DUST_ROOM), false) && source.held().get(DustKinds.METALLIC) == 4f,
                    "a give past its room went in");
            GameTestPack.HELD_DUST.remove(pos);
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(pos.east(), Blocks.AIR.defaultBlockState(), 3);
            helper.succeed();
        });
    }
}
