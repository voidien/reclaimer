package com.voidreclaimer.gametest.control;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.control.Controls;
import com.voidreclaimer.gametest.GameTestPack;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestEventListeners;
import com.voidreclaimer.gametest.TestPlayers;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * A block setting an addon registers ({@code void_reclaimer:control_setting}; the test pack's toggle on any barrel,
 * {@code void_reclaimer_test:barrel_flag}) is listed for its block and written through {@link Controls#apply} alone, and
 * {@code ControlSettingEvent} lets an addon cancel or change a write and see what was set (control-setting-api).
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ControlSettingGameTests {
    private ControlSettingGameTests() {}

    private static final BlockPos LISTED = new BlockPos(846_000, 80, 0);
    private static final BlockPos LISTENED = new BlockPos(847_000, 80, 0);
    private static final ResourceLocation FLAG = GameTestPack.BARREL_FLAG.location();

    private static BlockEntity place(ServerLevel level, BlockPos pos, net.minecraft.world.level.block.Block block) {
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(pos, block.defaultBlockState(), 3);
        return level.getBlockEntity(pos);
    }

    private static void forget(BlockPos... spots) {
        for (BlockPos pos : spots) {
            GameTestPack.BARREL_FLAGS.remove(pos);
            GameTestPack.BARREL_FLAG_INACTIVE.remove(pos);
            TestEventListeners.SETTINGS_POSTED.remove(pos);
        }
    }

    private static List<Object> posted(BlockPos pos) {
        return List.copyOf(TestEventListeners.SETTINGS_POSTED.getOrDefault(pos, List.of()));
    }

    /**
     * The barrel lists the stand-in setting and a chest does not; a write of {@code true} goes through and Post sees it; a value of the
     * wrong kind, an unknown id, a greyed setting and a write of the barrel's setting to the chest are each refused, with nothing written.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void anAddonsSettingIsListedForItsBlockAndWrittenThroughApplyAlone(GameTestHelper helper) {
        TestAreas.inLoadedArea(helper, LISTED, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            BlockPos barrelPos = LISTED.offset(2, 0, 0);
            BlockPos chestPos = LISTED.offset(4, 0, 0);
            forget(barrelPos, chestPos);
            try {
                BlockEntity barrel = place(level, barrelPos, Blocks.BARREL);
                BlockEntity chest = place(level, chestPos, Blocks.CHEST);
                helper.assertTrue(Controls.settingsOf(barrel).stream().anyMatch(entry -> entry.id().equals(FLAG)),
                        "the barrel does not list " + FLAG + ": " + Controls.settingsOf(barrel));
                helper.assertTrue(Controls.settingsOf(chest).stream().noneMatch(entry -> entry.id().equals(FLAG)), "the chest lists " + FLAG);

                Controls.Result other = Controls.apply(chest, FLAG, true, null);
                helper.assertTrue(other.refusal() == Controls.Refusal.WRONG_BLOCK, "a write of the barrel's setting to a chest gave " + other);
                helper.assertTrue(!GameTestPack.BARREL_FLAGS.containsKey(chestPos) && posted(chestPos).isEmpty(), "the chest was written to");

                Controls.Result wrongKind = Controls.apply(barrel, FLAG, "true", null);
                helper.assertTrue(wrongKind.refusal() == Controls.Refusal.WRONG_KIND, "a word written to a toggle gave " + wrongKind);
                Controls.Result unknown = Controls.apply(barrel, ResourceLocation.fromNamespaceAndPath(GameTestPack.NAMESPACE, "no_such_setting"), true, null);
                helper.assertTrue(unknown.refusal() == Controls.Refusal.UNKNOWN, "an unknown setting gave " + unknown);
                GameTestPack.BARREL_FLAG_INACTIVE.add(barrelPos);
                Controls.Result greyed = Controls.apply(barrel, FLAG, true, null);
                helper.assertTrue(greyed.refusal() == Controls.Refusal.INACTIVE, "a greyed setting gave " + greyed);
                GameTestPack.BARREL_FLAG_INACTIVE.remove(barrelPos);
                helper.assertTrue(!GameTestPack.BARREL_FLAGS.containsKey(barrelPos) && posted(barrelPos).isEmpty(),
                        "a refused write reached the barrel: " + GameTestPack.BARREL_FLAGS.get(barrelPos) + ", posted " + posted(barrelPos));

                Controls.Result written = Controls.apply(barrel, FLAG, true, null);
                helper.assertTrue(written.applied() && Boolean.TRUE.equals(written.value()), "the write of true gave " + written);
                helper.assertTrue(Boolean.TRUE.equals(GameTestPack.BARREL_FLAGS.get(barrelPos)), "the barrel's flag is " + GameTestPack.BARREL_FLAGS.get(barrelPos));
                helper.assertTrue(posted(barrelPos).equals(List.of(true)), "Post saw " + posted(barrelPos));
                helper.succeed();
            } finally {
                level.setBlock(barrelPos, Blocks.AIR.defaultBlockState(), 3);
                level.setBlock(chestPos, Blocks.AIR.defaultBlockState(), 3);
                forget(barrelPos, chestPos);
            }
        });
    }

    /**
     * A Pre listener for a tagged player cancels a write (nothing set, no Post), turns a toggle's value the other way (Post sees the
     * turned one, and so does the barrel), or makes it a word, which is checked again and refused as the wrong kind; an untagged
     * player's write in the same tick is untouched.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aPreListenerCancelsOrChangesAWriteAndPostSeesWhatWasSet(GameTestHelper helper) {
        TestAreas.inLoadedArea(helper, LISTENED, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            BlockPos cancelled = LISTENED.offset(2, 0, 0);
            BlockPos flipped = LISTENED.offset(4, 0, 0);
            BlockPos spoiled = LISTENED.offset(6, 0, 0);
            BlockPos plain = LISTENED.offset(8, 0, 0);
            forget(cancelled, flipped, spoiled, plain);
            ServerPlayer canceller = TestPlayers.survivalInDeepSpace(helper, LISTENED.getX(), LISTENED.getY() + 3, LISTENED.getZ());
            ServerPlayer flipper = TestPlayers.survivalInDeepSpace(helper, LISTENED.getX(), LISTENED.getY() + 3, LISTENED.getZ());
            ServerPlayer spoiler = TestPlayers.survivalInDeepSpace(helper, LISTENED.getX(), LISTENED.getY() + 3, LISTENED.getZ());
            ServerPlayer untagged = TestPlayers.survivalInDeepSpace(helper, LISTENED.getX(), LISTENED.getY() + 3, LISTENED.getZ());
            canceller.addTag(TestEventListeners.CANCEL_SETTING);
            flipper.addTag(TestEventListeners.FLIP_SETTING);
            spoiler.addTag(TestEventListeners.SPOIL_SETTING);
            try {
                Controls.Result refused = Controls.apply(place(level, cancelled, Blocks.BARREL), FLAG, true, canceller);
                helper.assertTrue(refused.refusal() == Controls.Refusal.CANCELLED, "the cancelled write gave " + refused);
                helper.assertTrue(!GameTestPack.BARREL_FLAGS.containsKey(cancelled) && posted(cancelled).isEmpty(),
                        "a cancelled write reached the barrel: " + GameTestPack.BARREL_FLAGS.get(cancelled) + ", posted " + posted(cancelled));

                Controls.Result turned = Controls.apply(place(level, flipped, Blocks.BARREL), FLAG, true, flipper);
                helper.assertTrue(turned.applied() && Boolean.FALSE.equals(turned.value()), "the turned write gave " + turned);
                helper.assertTrue(Boolean.FALSE.equals(GameTestPack.BARREL_FLAGS.get(flipped)), "the turned barrel's flag is " + GameTestPack.BARREL_FLAGS.get(flipped));
                helper.assertTrue(posted(flipped).equals(List.of(false)), "Post saw " + posted(flipped) + " for the turned write");

                Controls.Result spoilt = Controls.apply(place(level, spoiled, Blocks.BARREL), FLAG, true, spoiler);
                helper.assertTrue(spoilt.refusal() == Controls.Refusal.WRONG_KIND, "a listener's word written to a toggle gave " + spoilt);
                helper.assertTrue(!GameTestPack.BARREL_FLAGS.containsKey(spoiled) && posted(spoiled).isEmpty(), "a listener's word reached the barrel");

                Controls.Result kept = Controls.apply(place(level, plain, Blocks.BARREL), FLAG, true, untagged);
                helper.assertTrue(kept.applied() && Boolean.TRUE.equals(kept.value()) && posted(plain).equals(List.of(true)),
                        "an untagged player's write gave " + kept + ", posted " + posted(plain));
                helper.succeed();
            } finally {
                for (BlockPos pos : List.of(cancelled, flipped, spoiled, plain)) {
                    level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                }
                forget(cancelled, flipped, spoiled, plain);
                for (ServerPlayer player : List.of(canceller, flipper, spoiler, untagged)) {
                    TestPlayers.remove(player);
                }
            }
        });
    }
}
