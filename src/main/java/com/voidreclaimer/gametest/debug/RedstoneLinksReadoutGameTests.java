package com.voidreclaimer.gametest.debug;

import com.simibubi.create.infrastructure.config.AllConfigs;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.debug.RedstoneLinksReadout;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.hull.HullLinkBlock;
import com.voidreclaimer.hull.HullLinkBlockEntity;
import com.voidreclaimer.registry.ModBlocks;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** {@code debug redstonelinks} read from a real network: a sender in reach, one out of it, and one on other items, which is not listed. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class RedstoneLinksReadoutGameTests {
    private RedstoneLinksReadoutGameTests() {}

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void debugRedstoneLinksListsWhatIsOnALinksItems(GameTestHelper helper) {
        BlockPos at = new BlockPos(1_918_000, 80, 0);
        BlockPos far = at.east(AllConfigs.server().logistics.linkRange.get() + 16);
        TestAreas.inEntityTickingArea(helper, at, 2, () -> TestAreas.inEntityTickingArea(helper, far, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            List<BlockPos> used = List.of(at, at.east(3), at.east(6), far);
            for (BlockPos each : used) {
                level.setBlock(each, ModBlocks.HULL_LINK.get().defaultBlockState().setValue(HullLinkBlock.RECEIVER, each == at), 3);
                HullLinkBlockEntity link = (HullLinkBlockEntity) level.getBlockEntity(each);
                link.setFrequency(new ItemStack(Items.LAPIS_LAZULI), new ItemStack(each.equals(at.east(6)) ? Items.QUARTZ : Items.COAL));
                link.send(each == at ? 0 : 5);
            }
            helper.runAfterDelay(HullLinkBlockEntity.EVERY + 6, () -> {
                RedstoneLinksReadout.Facts facts = RedstoneLinksReadout.read(level, at);
                RedstoneLinksReadout.Facts none = RedstoneLinksReadout.read(level, at.above());
                used.forEach(each -> level.removeBlock(each, false));
                helper.assertTrue(none == null, "a place with no link has one");
                List<String> lines = RedstoneLinksReadout.lines(facts);
                helper.assertTrue(lines.size() == 5 && lines.get(0).endsWith("on minecraft:lapis_lazuli + minecraft:coal") && lines.get(1).startsWith("  receives 5;")
                        && lines.get(3).endsWith("sends 5, 3.0 blocks away, in reach") && lines.get(4).endsWith("blocks away, OUT OF REACH"), "it says " + lines);
                helper.succeed();
            });
        }));
    }
}
