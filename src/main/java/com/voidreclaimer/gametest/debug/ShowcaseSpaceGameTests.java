package com.voidreclaimer.gametest.debug;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.relic.BuiltinRelics;
import com.voidreclaimer.relic.RelicLockerBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Clearable;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * What the showcase's wrecks rely on beyond their generated tests ({@link ShowcaseExhibitGameTests}): a rebuild clears a wreck's room as
 * {@code /setblock} does, so a locker nobody opened must go without rolling its loot and spilling it.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ShowcaseSpaceGameTests {
    private ShowcaseSpaceGameTests() {}

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aClearedLockerSpillsNoLoot(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos at = new BlockPos(317_208, 300, 8);
        TestAreas.inLoadedArea(helper, at, 4, () -> {
            space.getEntitiesOfClass(ItemEntity.class, new AABB(at).inflate(8)).forEach(ItemEntity::discard);
            space.setBlock(at, ModBlocks.RELIC_LOCKER.get().defaultBlockState(), Block.UPDATE_ALL);
            helper.assertTrue(space.getBlockEntity(at) instanceof RelicLockerBlockEntity, "no locker at " + at);
            RelicLockerBlockEntity locker = (RelicLockerBlockEntity) space.getBlockEntity(at);
            locker.setLootTable(BuiltinRelics.HUGE_LOOT, 42L);
            Clearable.tryClear(locker);
            space.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS);
            int spilled = space.getEntitiesOfClass(ItemEntity.class, new AABB(at).inflate(8)).size();
            helper.assertTrue(spilled == 0, "a cleared locker spilled " + spilled + " stacks of its loot");
            helper.succeed();
        });
    }
}
