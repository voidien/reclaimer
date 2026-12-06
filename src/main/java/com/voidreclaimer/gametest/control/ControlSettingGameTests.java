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
    /** Each spot's barrels stand in its one forced chunk: the spots are on a chunk's corner and the barrels 15 or less east. */
    private static final BlockPos LISTENED = new BlockPos(847_008, 80, 0);
    private static final BlockPos TYPED = new BlockPos(848_000, 80, 0);
    private static final ResourceLocation FLAG = GameTestPack.BARREL_FLAG.location();
    private static final ResourceLocation MODE = GameTestPack.BARREL_MODE.location();
    private static final ResourceLocation LEVEL = GameTestPack.BARREL_LEVEL.location();

    private static BlockEntity place(ServerLevel level, BlockPos pos, net.minecraft.world.level.block.Block block) {
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(pos, block.defaultBlockState(), 3);
        return level.getBlockEntity(pos);
    }

    private static void forget(BlockPos... spots) {
        for (BlockPos pos : spots) {
            GameTestPack.BARREL_FLAGS.remove(pos);
            GameTestPack.BARREL_FLAG_INACTIVE.remove(pos);
            GameTestPack.BARREL_FLAG_HIDDEN.remove(pos);
            GameTestPack.BARREL_MODES.remove(pos);
            GameTestPack.BARREL_LEVELS.remove(pos);
            TestEventListeners.SETTINGS_POSTED.remove(pos);
        }
    }

    private static List<Object> posted(BlockPos pos) {
        return List.copyOf(TestEventListeners.SETTINGS_POSTED.getOrDefault(pos, List.of()));
    }

    /**
     * The barrel lists the stand-in settings in their order and a chest does not; a write of {@code true} goes through and Post sees it; a
     * value of the wrong kind, an unknown id, a hidden setting, a greyed one, a write of the barrel's setting to the chest and one to a
     * barrel since removed are each refused, with nothing written.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void anAddonsSettingIsListedForItsBlockAndWrittenThroughApplyAlone(GameTestHelper helper) {
        TestAreas.inLoadedArea(helper, LISTED, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            BlockPos barrelPos = LISTED.offset(2, 0, 0);
            BlockPos chestPos = LISTED.offset(4, 0, 0);
            BlockPos gonePos = LISTED.offset(6, 0, 0);
            forget(barrelPos, chestPos, gonePos);
            try {
                BlockEntity barrel = place(level, barrelPos, Blocks.BARREL);
                BlockEntity chest = place(level, chestPos, Blocks.CHEST);
                List<ResourceLocation> listed = Controls.settingsOf(barrel).stream().map(Controls.Entry::id)
                        .filter(id -> id.getNamespace().equals(GameTestPack.NAMESPACE)).toList();
                helper.assertTrue(listed.equals(List.of(FLAG, MODE, LEVEL)), "the barrel lists " + listed + " of the test pack's settings");
                helper.assertTrue(Controls.settingsOf(chest).stream().noneMatch(entry -> entry.id().equals(FLAG)), "the chest lists " + FLAG);

                Controls.Result other = Controls.apply(chest, FLAG, true, null);
                helper.assertTrue(other.refusal() == Controls.Refusal.WRONG_BLOCK, "a write of the barrel's setting to a chest gave " + other);
                helper.assertTrue(!GameTestPack.BARREL_FLAGS.containsKey(chestPos) && posted(chestPos).isEmpty(), "the chest was written to");

                Controls.Result wrongKind = Controls.apply(barrel, FLAG, "true", null);
                helper.assertTrue(wrongKind.refusal() == Controls.Refusal.WRONG_KIND, "a word written to a toggle gave " + wrongKind);
                Controls.Result unknown = Controls.apply(barrel, ResourceLocation.fromNamespaceAndPath(GameTestPack.NAMESPACE, "no_such_setting"), true, null);
                helper.assertTrue(unknown.refusal() == Controls.Refusal.UNKNOWN, "an unknown setting gave " + unknown);
                GameTestPack.BARREL_FLAG_HIDDEN.add(barrelPos);
                Controls.Result hidden = Controls.apply(barrel, FLAG, true, null);
                helper.assertTrue(hidden.refusal() == Controls.Refusal.HIDDEN, "a hidden setting gave " + hidden);
                // `debug settings` lists the test pack's three in their order and says which is hidden (SettingsReadout, read only).
                List<String> readout = com.voidreclaimer.debug.SettingsReadout.lines(level, barrelPos).stream()
                        .filter(line -> line.contains(GameTestPack.NAMESPACE + ":")).toList();
                helper.assertTrue(readout.size() == 3 && readout.get(0).contains(FLAG + " (toggle)") && readout.get(0).endsWith(", hidden")
                                && readout.get(1).contains(MODE + " (choice of ") && !readout.get(1).endsWith("hidden")
                                && readout.get(2).contains(LEVEL + " (slider, step 0.5)"),
                        "debug settings on the barrel reads " + com.voidreclaimer.debug.SettingsReadout.lines(level, barrelPos));
                GameTestPack.BARREL_FLAG_HIDDEN.remove(barrelPos);
                BlockEntity gone = place(level, gonePos, Blocks.BARREL);
                level.setBlock(gonePos, Blocks.AIR.defaultBlockState(), 3);
                Controls.Result removed = Controls.apply(gone, FLAG, true, null);
                helper.assertTrue(removed.refusal() == Controls.Refusal.GONE, "a removed barrel's write gave " + removed);
                helper.assertTrue(!GameTestPack.BARREL_FLAGS.containsKey(gonePos) && posted(gonePos).isEmpty(), "a removed barrel was written to");
                GameTestPack.BARREL_FLAG_INACTIVE.add(barrelPos);
                Controls.Result greyed = Controls.apply(barrel, FLAG, true, null);
                helper.assertTrue(greyed.refusal() == Controls.Refusal.INACTIVE, "a greyed setting gave " + greyed);
                helper.assertTrue(com.voidreclaimer.debug.SettingsReadout.lines(level, barrelPos).stream()
                                .anyMatch(line -> line.contains(FLAG + " (toggle)") && line.endsWith(", greyed")),
                        "debug settings does not say the greyed flag is greyed: " + com.voidreclaimer.debug.SettingsReadout.lines(level, barrelPos));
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
                forget(barrelPos, chestPos, gonePos);
            }
        });
    }

    /**
     * A toggle's Pre listener for a tagged player cancels a write (nothing set, no Post) or turns its value the other way (Post sees the
     * turned one, and so does the barrel); an untagged player's write in the same tick is untouched.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aTogglesPreCancelsOrChangesAWriteAndPostSeesWhatWasSet(GameTestHelper helper) {
        TestAreas.inLoadedArea(helper, LISTENED, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            BlockPos cancelled = LISTENED.offset(2, 0, 0);
            BlockPos flipped = LISTENED.offset(5, 0, 0);
            BlockPos plain = LISTENED.offset(8, 0, 0);
            forget(cancelled, flipped, plain);
            ServerPlayer canceller = TestPlayers.survivalInDeepSpace(helper, LISTENED.getX(), LISTENED.getY() + 3, LISTENED.getZ());
            ServerPlayer flipper = TestPlayers.survivalInDeepSpace(helper, LISTENED.getX(), LISTENED.getY() + 3, LISTENED.getZ());
            ServerPlayer untagged = TestPlayers.survivalInDeepSpace(helper, LISTENED.getX(), LISTENED.getY() + 3, LISTENED.getZ());
            canceller.addTag(TestEventListeners.CANCEL_SETTING);
            flipper.addTag(TestEventListeners.FLIP_SETTING);
            try {
                Controls.Result refused = Controls.apply(place(level, cancelled, Blocks.BARREL), FLAG, true, canceller);
                helper.assertTrue(refused.refusal() == Controls.Refusal.CANCELLED, "the cancelled write gave " + refused);
                helper.assertTrue(!GameTestPack.BARREL_FLAGS.containsKey(cancelled) && posted(cancelled).isEmpty(),
                        "a cancelled write reached the barrel: " + GameTestPack.BARREL_FLAGS.get(cancelled) + ", posted " + posted(cancelled));

                Controls.Result turned = Controls.apply(place(level, flipped, Blocks.BARREL), FLAG, true, flipper);
                helper.assertTrue(turned.applied() && Boolean.FALSE.equals(turned.value()), "the turned write gave " + turned);
                helper.assertTrue(Boolean.FALSE.equals(GameTestPack.BARREL_FLAGS.get(flipped)), "the turned barrel's flag is " + GameTestPack.BARREL_FLAGS.get(flipped));
                helper.assertTrue(posted(flipped).equals(List.of(false)), "Post saw " + posted(flipped) + " for the turned write");

                Controls.Result kept = Controls.apply(place(level, plain, Blocks.BARREL), FLAG, true, untagged);
                helper.assertTrue(kept.applied() && Boolean.TRUE.equals(kept.value()) && posted(plain).equals(List.of(true)),
                        "an untagged player's write gave " + kept + ", posted " + posted(plain));
                helper.succeed();
            } finally {
                for (BlockPos pos : List.of(cancelled, flipped, plain)) {
                    level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                }
                forget(cancelled, flipped, plain);
                for (ServerPlayer player : List.of(canceller, flipper, untagged)) {
                    TestPlayers.remove(player);
                }
            }
        });
    }

    /**
     * A choice and a slider have their own typed events: an untagged write sets an offered option, and a slider's number is snapped to
     * its halves and then kept whole by the stand-in's setter, which is what Post sees; a tagged player's Pre moves the choice to its next
     * option and asks the slider past its range, kept to its most; a spoilt value (an option not offered, NaN) is checked again and refused;
     * a cancelled write of either sets nothing; a choice refuses a value of the wrong kind or an option it does not offer.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aChoiceAndASliderHaveTheirOwnTypedEvents(GameTestHelper helper) {
        TestAreas.inLoadedArea(helper, TYPED, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            BlockPos plainChoice = TYPED.offset(1, 0, 0);
            BlockPos plainSlider = TYPED.offset(3, 0, 0);
            BlockPos flippedChoice = TYPED.offset(5, 0, 0);
            BlockPos flippedSlider = TYPED.offset(7, 0, 0);
            BlockPos spoiltChoice = TYPED.offset(9, 0, 0);
            BlockPos spoiltSlider = TYPED.offset(11, 0, 0);
            BlockPos cancelled = TYPED.offset(13, 0, 0);
            List<BlockPos> spots = List.of(plainChoice, plainSlider, flippedChoice, flippedSlider, spoiltChoice, spoiltSlider, cancelled);
            forget(spots.toArray(BlockPos[]::new));
            ServerPlayer canceller = TestPlayers.survivalInDeepSpace(helper, TYPED.getX(), TYPED.getY() + 3, TYPED.getZ());
            ServerPlayer flipper = TestPlayers.survivalInDeepSpace(helper, TYPED.getX(), TYPED.getY() + 3, TYPED.getZ());
            ServerPlayer spoiler = TestPlayers.survivalInDeepSpace(helper, TYPED.getX(), TYPED.getY() + 3, TYPED.getZ());
            ServerPlayer untagged = TestPlayers.survivalInDeepSpace(helper, TYPED.getX(), TYPED.getY() + 3, TYPED.getZ());
            canceller.addTag(TestEventListeners.CANCEL_SETTING);
            flipper.addTag(TestEventListeners.FLIP_SETTING);
            spoiler.addTag(TestEventListeners.SPOIL_SETTING);
            try {
                BlockEntity choice = place(level, plainChoice, Blocks.BARREL);
                Controls.Result wrongKind = Controls.apply(choice, MODE, true, untagged);
                helper.assertTrue(wrongKind.refusal() == Controls.Refusal.WRONG_KIND, "a toggle's value written to a choice gave " + wrongKind);
                Controls.Result notOffered = Controls.apply(choice, MODE, "box", untagged);
                helper.assertTrue(notOffered.refusal() == Controls.Refusal.NOT_OFFERED, "an option not offered gave " + notOffered);
                Controls.Result filled = Controls.apply(choice, MODE, "fill", untagged);
                helper.assertTrue(filled.applied() && "fill".equals(filled.value()) && "fill".equals(GameTestPack.BARREL_MODES.get(plainChoice))
                        && posted(plainChoice).equals(List.of("fill")), "the choice's write gave " + filled + ", posted " + posted(plainChoice));

                Controls.Result raised = Controls.apply(place(level, plainSlider, Blocks.BARREL), LEVEL, 3.3, untagged);
                helper.assertTrue(raised.applied() && Double.valueOf(3.0).equals(raised.value()) && posted(plainSlider).equals(List.of(3.0)),
                        "3.3 on a slider of halves whose setter keeps whole numbers gave " + raised + ", posted " + posted(plainSlider));

                Controls.Result moved = Controls.apply(place(level, flippedChoice, Blocks.BARREL), MODE, "fill", flipper);
                helper.assertTrue(moved.applied() && "drain".equals(moved.value()) && posted(flippedChoice).equals(List.of("drain")),
                        "the choice moved on by Pre gave " + moved + ", posted " + posted(flippedChoice));
                Controls.Result pushed = Controls.apply(place(level, flippedSlider, Blocks.BARREL), LEVEL, 2.0, flipper);
                helper.assertTrue(pushed.applied() && Double.valueOf(GameTestPack.BARREL_LEVEL_MAX).equals(pushed.value())
                        && posted(flippedSlider).equals(List.of(GameTestPack.BARREL_LEVEL_MAX)),
                        "the slider Pre asked for " + TestEventListeners.FLIPPED_SLIDER + " gave " + pushed + ", posted " + posted(flippedSlider));

                Controls.Result spoiltOption = Controls.apply(place(level, spoiltChoice, Blocks.BARREL), MODE, "fill", spoiler);
                helper.assertTrue(spoiltOption.refusal() == Controls.Refusal.NOT_OFFERED, "a listener's option not offered gave " + spoiltOption);
                Controls.Result spoiltNumber = Controls.apply(place(level, spoiltSlider, Blocks.BARREL), LEVEL, 2.0, spoiler);
                helper.assertTrue(spoiltNumber.refusal() == Controls.Refusal.NOT_FINITE, "a listener's NaN gave " + spoiltNumber);
                helper.assertTrue(!GameTestPack.BARREL_MODES.containsKey(spoiltChoice) && !GameTestPack.BARREL_LEVELS.containsKey(spoiltSlider)
                        && posted(spoiltChoice).isEmpty() && posted(spoiltSlider).isEmpty(), "a spoilt value reached a barrel");

                BlockEntity both = place(level, cancelled, Blocks.BARREL);
                Controls.Result noMode = Controls.apply(both, MODE, "drain", canceller);
                Controls.Result noLevel = Controls.apply(both, LEVEL, 4.0, canceller);
                helper.assertTrue(noMode.refusal() == Controls.Refusal.CANCELLED && noLevel.refusal() == Controls.Refusal.CANCELLED,
                        "the cancelled writes gave " + noMode + " and " + noLevel);
                helper.assertTrue(!GameTestPack.BARREL_MODES.containsKey(cancelled) && !GameTestPack.BARREL_LEVELS.containsKey(cancelled)
                        && posted(cancelled).isEmpty(), "a cancelled write reached the barrel");
                helper.succeed();
            } finally {
                for (BlockPos pos : spots) {
                    level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                }
                forget(spots.toArray(BlockPos[]::new));
                for (ServerPlayer player : List.of(canceller, flipper, spoiler, untagged)) {
                    TestPlayers.remove(player);
                }
            }
        });
    }
}
