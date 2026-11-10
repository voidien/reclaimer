package com.voidreclaimer.gametest;

import com.voidreclaimer.VoidReclaimer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;

/** Spin gravity (held bodies plan, Phase 5, part one): a spinning ship throws the loose things aboard it outward. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class SpinGravityGameTests {
    private SpinGravityGameTests() {}

    private static ItemEntity item(ServerLevel level, Vec3 at) {
        ItemEntity item = new ItemEntity(level, at.x, at.y, at.z, new ItemStack(Items.COBBLESTONE));
        item.setDeltaMovement(Vec3.ZERO);
        item.setPickUpDelay(32_767);
        level.addFreshEntity(item);
        item.setDeltaMovement(Vec3.ZERO);
        return item;
    }

    private static double fromAxis(Vec3 at, Vec3 centre) {
        return Math.hypot(at.x - centre.x, at.z - centre.z);
    }

    /**
     * A deck with a mast, level in the world. At rest an item floating beside the mast stays where it is. Spun about its up at one
     * radian a second, the item is thrown outward from the mast, and an item above the ship's bounds is left alone.
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aSpinningShipThrowsWhatIsAboardOutward(GameTestHelper helper) {
        BlockPos pos = new BlockPos(335_400, 230, 3_000);
        ServerLevel space = TestPlayers.deepSpace(helper);
        NaniteGameTests.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 4, new Quaterniond(), (level, top) -> {
                for (int y = 0; y < 5; y++) {
                    level.setBlock(top.above(y), Blocks.IRON_BLOCK.defaultBlockState(), 3);
                }
            });
            helper.runAfterDelay(5, () -> {
                Vec3 centre = deck.world(deck.local(0.0, 2.5, 0.0));
                ItemEntity aboard = item(space, deck.world(deck.local(2.5, 2.5, 0.0)));
                ItemEntity over = item(space, deck.world(deck.local(2.5, 14.0, 0.0)));
                Vec3 aboardStart = aboard.position();
                Vec3 overStart = over.position();
                Runnable clean = () -> {
                    aboard.discard();
                    over.discard();
                    deck.remove(space);
                };
                helper.runAfterDelay(10, () -> {
                    double atRest = aboard.position().distanceTo(aboardStart);
                    HeldDecks.setMoving(deck, 1.0, Vec3.ZERO);
                    helper.runAfterDelay(30, () -> {
                        double thrown = fromAxis(aboard.position(), centre) - fromAxis(aboardStart, centre);
                        double rose = Math.abs(aboard.getY() - aboardStart.y);
                        double overMoved = over.position().distanceTo(overStart);
                        clean.run();
                        helper.assertTrue(atRest < 0.01, "an item aboard a ship at rest moved " + atRest);
                        helper.assertTrue(thrown > 1.0, "the spinning ship threw the item outward by " + thrown);
                        helper.assertTrue(rose < 0.05, "the item moved " + rose + " along the ship's axis");
                        helper.assertTrue(overMoved < 0.01, "an item above the ship's bounds moved " + overMoved);
                        helper.succeed();
                    });
                });
            });
        });
    }
}
