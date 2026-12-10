package com.voidreclaimer.gametest.control;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.control.ControlSetting;
import com.voidreclaimer.control.ControlReach;
import com.voidreclaimer.control.ControlSettings;
import com.voidreclaimer.control.Controls;
import com.voidreclaimer.gametest.GameTestPack;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestEventListeners;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.link.FarMenus;
import com.voidreclaimer.link.FarScreens;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.space.GravityFields;
import com.voidreclaimer.space.GravityMode;
import com.voidreclaimer.space.ModDimensions;
import com.voidreclaimer.station.ArtificialMassBlockEntity;
import com.voidreclaimer.station.ArtificialMassMenu;
import com.voidreclaimer.station.GravityGeneratorBlockEntity;
import com.voidreclaimer.station.GravityGeneratorMenu;
import com.voidreclaimer.station.MassRules;
import com.voidreclaimer.station.StationAnchorBlockEntity;
import com.voidreclaimer.station.StationAnchorMenu;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;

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

    // The Artificial Mass's mass and the Station Anchor's hold (control-settings-mass-hold).

    private static final BlockPos MASS_SPOT = new BlockPos(861_008, 80, 0);
    private static final BlockPos HOLD_SPOT = new BlockPos(862_000, 80, 0);
    private static final BlockPos LINGERING_SPOT = new BlockPos(863_008, 80, 16_000);
    private static final String MASS_HOLD_SHIPS = "control_settings_mass_hold_ships";

    @AfterBatch(batch = MASS_HOLD_SHIPS)
    public static void afterMassHoldShips(ServerLevel level) {
        ServerLevel space = level.getServer().getLevel(ModDimensions.DEEP_SPACE);
        if (space != null) {
            HeldDecks.removeShipsNear(space, LINGERING_SPOT, 40);
        }
    }

    /** Our own settings of {@code blockEntity}, by id, as a row lists them. */
    private static List<ResourceLocation> ours(BlockEntity blockEntity) {
        return Controls.settingsOf(blockEntity).stream().map(Controls.Entry::id).filter(id -> id.getNamespace().equals(VoidReclaimer.MOD_ID)).toList();
    }

    private static String key(Component component) {
        return component.getContents() instanceof TranslatableContents translatable ? translatable.getKey() : component.getString();
    }

    /**
     * The Artificial Mass lists its mass alone, a slider from {@link MassRules#MIN} to {@link MassRules#MAX} stepped as the screen's - and +
     * step it (a click, a Shift-click); a write of what the screen's + would give sets the same mass as the button does on a twin block;
     * a number off the twentieths snaps to the nearest, and one past either end is kept to it; the row says the percent the screen shows.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void theMassSettingSetsWhatTheArtificialMassScreensButtonSets(GameTestHelper helper) {
        TestAreas.inLoadedArea(helper, MASS_SPOT, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            BlockPos writtenPos = MASS_SPOT.offset(1, 0, 0);
            BlockPos clickedPos = MASS_SPOT.offset(3, 0, 0);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, MASS_SPOT.getX() + 2.5, MASS_SPOT.getY() + 1, MASS_SPOT.getZ() + 0.5);
            try {
                ArtificialMassBlockEntity written = (ArtificialMassBlockEntity) place(level, writtenPos, ModBlocks.ARTIFICIAL_MASS.get());
                ArtificialMassBlockEntity clicked = (ArtificialMassBlockEntity) place(level, clickedPos, ModBlocks.ARTIFICIAL_MASS.get());
                ResourceLocation mass = ControlSettings.ARTIFICIAL_MASS_MASS.getId();
                helper.assertTrue(ours(written).equals(List.of(mass)), "the Artificial Mass lists " + ours(written));
                @SuppressWarnings("unchecked")
                ControlSetting.Slider<ArtificialMassBlockEntity> slider = (ControlSetting.Slider<ArtificialMassBlockEntity>) ControlSettings.ARTIFICIAL_MASS_MASS.get();
                double click = ArtificialMassMenu.step(ArtificialMassMenu.button(true, false)) / (double) ArtificialMassMenu.TWENTIETHS;
                double shiftClick = ArtificialMassMenu.step(ArtificialMassMenu.button(true, true)) / (double) ArtificialMassMenu.TWENTIETHS;
                helper.assertTrue(slider.min(written) == MassRules.MIN && slider.max(written) == MassRules.MAX,
                        "the mass runs from " + slider.min(written) + " to " + slider.max(written));
                helper.assertTrue(slider.step() == click && slider.bigStep() == shiftClick,
                        "the mass steps by " + slider.step() + " and " + slider.bigStep() + ", the screen by " + click + " and " + shiftClick);

                written.setMass(0.3);
                clicked.setMass(0.3);
                for (boolean up : new boolean[] {true, false}) {
                    for (boolean big : new boolean[] {false, true}) {
                        ControlSettingChecks.matchesButton(helper, (big ? "Shift-" : "") + (up ? "+" : "-"), player, mass, written, clicked,
                                block -> new ArtificialMassMenu(1, player.getInventory(), block), ArtificialMassMenu.button(up, big), ArtificialMassBlockEntity::mass);
                    }
                }

                Controls.Result between = Controls.apply(written, mass, 0.33, player);
                helper.assertTrue(between.applied() && written.mass() == 0.35, "0.33 gave " + between + ", the block " + written.mass());
                String shown = key(slider.display(written)) + " " + List.of(((TranslatableContents) slider.display(written).getContents()).getArgs());
                helper.assertTrue(shown.equals("screen.void_reclaimer.gravity_generator.percent [35]"), "the row shows " + shown);
                Controls.apply(written, mass, 1.7, player);
                helper.assertTrue(written.mass() == MassRules.MAX, "1.7 set the mass to " + written.mass());
                Controls.apply(written, mass, -0.4, player);
                helper.assertTrue(written.mass() == MassRules.MIN, "-0.4 set the mass to " + written.mass());
                helper.succeed();
            } finally {
                level.setBlock(writtenPos, Blocks.AIR.defaultBlockState(), 3);
                level.setBlock(clickedPos, Blocks.AIR.defaultBlockState(), 3);
                TestPlayers.remove(player);
            }
        });
    }

    /**
     * The Station Anchor lists its hold alone; a write sets the switch as the screen's Hold button does, and the button turns back what
     * the write set; a write sets it rather than turning it (on stays on); the row says On or Off.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void theHoldSettingSetsTheAnchorsSwitchAsItsButtonDoes(GameTestHelper helper) {
        TestAreas.inLoadedArea(helper, HOLD_SPOT, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            BlockPos anchorPos = HOLD_SPOT.offset(1, 0, 0);
            BlockPos twinPos = HOLD_SPOT.offset(3, 0, 0);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, HOLD_SPOT.getX() + 1.5, HOLD_SPOT.getY() + 1, HOLD_SPOT.getZ() + 1.5);
            try {
                StationAnchorBlockEntity anchor = (StationAnchorBlockEntity) place(level, anchorPos, ModBlocks.STATION_ANCHOR.get());
                ResourceLocation hold = ControlSettings.STATION_ANCHOR_HOLD.getId();
                helper.assertTrue(ours(anchor).equals(List.of(hold)), "the Anchor lists " + ours(anchor));
                @SuppressWarnings("unchecked")
                ControlSetting.Toggle<StationAnchorBlockEntity> toggle = (ControlSetting.Toggle<StationAnchorBlockEntity>) ControlSettings.STATION_ANCHOR_HOLD.get();
                helper.assertTrue(anchor.holdSwitch(), "a new Anchor's switch is not on");

                Controls.Result off = Controls.apply(anchor, hold, false, player);
                helper.assertTrue(off.applied() && Boolean.FALSE.equals(off.value()) && !anchor.holdSwitch(), "a write of off gave " + off + ", the switch " + anchor.holdSwitch());
                String shown = key(toggle.display(anchor));
                helper.assertTrue(shown.equals("screen.void_reclaimer.gravity_generator.switch_off"), "the row shows " + shown + " for off");
                helper.assertTrue(new StationAnchorMenu(1, player.getInventory(), anchor).clickMenuButton(player, StationAnchorMenu.HOLD) && anchor.holdSwitch(),
                        "the screen's Hold did not turn back on what the write set off");

                Controls.Result stillOn = Controls.apply(anchor, hold, true, player);
                helper.assertTrue(stillOn.applied() && Boolean.TRUE.equals(stillOn.value()) && anchor.holdSwitch(),
                        "a write of on to a switch already on gave " + stillOn + ", the switch " + anchor.holdSwitch());
                shown = key(toggle.display(anchor));
                helper.assertTrue(shown.equals("screen.void_reclaimer.gravity_generator.switch_on"), "the row shows " + shown + " for on");

                // A write of what the screen's Hold leaves on a twin Anchor sets this one the same, off and then on again.
                StationAnchorBlockEntity twin = (StationAnchorBlockEntity) place(level, twinPos, ModBlocks.STATION_ANCHOR.get());
                for (int click = 0; click < 2; click++) {
                    ControlSettingChecks.matchesButton(helper, "Hold, click " + (click + 1), player, hold, anchor, twin,
                            block -> new StationAnchorMenu(1, player.getInventory(), block), StationAnchorMenu.HOLD, StationAnchorBlockEntity::holdSwitch);
                }
                helper.succeed();
            } finally {
                level.setBlock(anchorPos, Blocks.AIR.defaultBlockState(), 3);
                level.setBlock(twinPos, Blocks.AIR.defaultBlockState(), 3);
                TestPlayers.remove(player);
            }
        });
    }

    /**
     * An Artificial Mass, an Anchor and a Gravity Generator aboard a ship take their settings; the moment the ship is removed their plot
     * lingers, and a write from afar to any of them is refused (so the generator's write sends no block update there) at the reach check's lingering gate ({@link ControlReach#LINGERING}, "not loaded"), as the Anchor's own
     * screen is refused there from afar ({@link FarMenus#attempt}, "not loaded"): the settings ask no gate of their own.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = MASS_HOLD_SHIPS)
    public static void theMassAndHoldSettingsAreRefusedInARemovedShipsLingeringPlot(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, LINGERING_SPOT, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, LINGERING_SPOT, 1, new Quaterniond(), (level, top) -> {
                level.setBlock(top, ModBlocks.ARTIFICIAL_MASS.get().defaultBlockState(), 3);
                level.setBlock(top.east(), ModBlocks.STATION_ANCHOR.get().defaultBlockState(), 3);
                level.setBlock(top.west(), ModBlocks.GRAVITY_GENERATOR.get().defaultBlockState(), 3);
            });
            boolean removed = false;
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, LINGERING_SPOT.getX() + 0.5, LINGERING_SPOT.getY() + 3, LINGERING_SPOT.getZ() + 20.5);
            try {
                ArtificialMassBlockEntity mass = null;
                StationAnchorBlockEntity anchor = null;
                GravityGeneratorBlockEntity generator = null;
                for (BlockEntity entity : Ships.entitiesOf(space, deck.ship())) {
                    if (entity instanceof ArtificialMassBlockEntity found) {
                        mass = found;
                    } else if (entity instanceof StationAnchorBlockEntity found) {
                        anchor = found;
                    } else if (entity instanceof GravityGeneratorBlockEntity found) {
                        generator = found;
                    }
                }
                helper.assertTrue(mass != null && anchor != null && generator != null, "the deck carries " + mass + ", " + anchor + " and " + generator);
                Controls.Result radiusAboard = Controls.apply(generator, ControlSettings.GRAVITY_GENERATOR_RADIUS.getId(), 9.0, null);
                helper.assertTrue(radiusAboard.applied() && generator.radius() == 9, "aboard a ship the radius write gave " + radiusAboard);
                GlobalPos generatorPlace = GlobalPos.of(space.dimension(), generator.getBlockPos());
                ResourceLocation massId = ControlSettings.ARTIFICIAL_MASS_MASS.getId();
                ResourceLocation holdId = ControlSettings.STATION_ANCHOR_HOLD.getId();
                Controls.Result massAboard = Controls.apply(mass, massId, 0.5, null);
                Controls.Result holdAboard = Controls.apply(anchor, holdId, false, null);
                helper.assertTrue(massAboard.applied() && holdAboard.applied() && mass.mass() == 0.5 && !anchor.holdSwitch(),
                        "aboard a ship the writes gave " + massAboard + " and " + holdAboard);
                GlobalPos massPlace = GlobalPos.of(space.dimension(), mass.getBlockPos());
                GlobalPos anchorPlace = GlobalPos.of(space.dimension(), anchor.getBlockPos());
                player.setData(ModAttachments.FAR_SCREENS, FarScreens.NONE.with(anchorPlace,
                        Optional.of(BuiltInRegistries.BLOCK.getKey(ModBlocks.STATION_ANCHOR.get())), Optional.of(deck.ship().getUniqueId())));
                deck.remove(space);
                removed = true;
                // In the same tick: another test's new ship could take the freed plot a few ticks later.
                helper.assertTrue(Ships.lingering(space, massPlace.pos()) && Ships.lingering(space, anchorPlace.pos()),
                        "the removed deck's plot is not lingering at " + massPlace.pos());
                ResourceLocation massBlock = BuiltInRegistries.BLOCK.getKey(ModBlocks.ARTIFICIAL_MASS.get());
                ResourceLocation anchorBlock = BuiltInRegistries.BLOCK.getKey(ModBlocks.STATION_ANCHOR.get());
                ResourceLocation generatorBlock = BuiltInRegistries.BLOCK.getKey(ModBlocks.GRAVITY_GENERATOR.get());
                for (var row : List.of(java.util.Map.entry(massPlace, massBlock), java.util.Map.entry(anchorPlace, anchorBlock),
                        java.util.Map.entry(generatorPlace, generatorBlock))) {
                    ResourceLocation block = row.getValue();
                    ControlReach.Reached reached = ControlReach.check(player, row.getKey(), block);
                    helper.assertTrue(reached.stoppedAt() == ControlReach.LINGERING && reached.block() == null
                                    && "message.void_reclaimer.control.not_loaded".equals(key(reached.refusal())),
                            "a write from afar to the " + block + " in a lingering plot stopped at \"" + reached.gate() + "\"");
                }
                FarMenus.Opened screen = FarMenus.attempt(player, anchorPlace);
                helper.assertTrue(screen.stoppedAt() == 2 && screen.refusal() != null && "message.void_reclaimer.far_screen.not_loaded".equals(key(screen.refusal())),
                        "the Anchor's own screen from afar in a lingering plot stopped at " + screen.stoppedAt() + ": " + screen);
                helper.succeed();
            } finally {
                if (!removed) {
                    deck.remove(space);
                }
                player.setData(ModAttachments.FAR_SCREENS, FarScreens.NONE);
                TestPlayers.remove(player);
            }
        });
    }

    // The Gravity Generator's settings (control-settings-gravity).

    private static final BlockPos GENERATOR_SPOT = new BlockPos(864_000, 80, 0);
    private static final BlockPos FIELD_SPOT = new BlockPos(865_008, 80, 0);
    private static final BlockPos SIGNAL_SPOT = new BlockPos(866_000, 80, 0);
    private static final BlockPos RANGE_SPOT = new BlockPos(867_008, 80, 0);
    private static final String CONFIG = "control_setting_config";

    @AfterBatch(batch = CONFIG)
    public static void afterConfig(ServerLevel level) {
        Config.GRAVITY_MAX_RADIUS.set(Config.GRAVITY_MAX_RADIUS.getDefault());
    }

    private static GravityGeneratorBlockEntity generatorAt(ServerLevel level, BlockPos pos) {
        level.setBlock(pos.east(), Blocks.AIR.defaultBlockState(), 3);
        return (GravityGeneratorBlockEntity) place(level, pos, ModBlocks.GRAVITY_GENERATOR.get());
    }

    /** The generator's field in {@code level} standing at {@code pos}, or null. */
    private static GravityFields.Field fieldAt(ServerLevel level, BlockPos pos) {
        Vec3 middle = Vec3.atCenterOf(pos);
        return GravityFields.fields(level).stream().filter(field -> field.centre().distanceTo(middle) < 1.0).findFirst().orElse(null);
    }

    /**
     * The generator lists its switch, mode, shape, radius, strength and box sides, in that order; each of its screen's buttons (the switch,
     * mode, shape, and every size's and the strength's - and +, Shift too) is matched by a write of what it set on a twin generator; the
     * steps are the screen's. The shape is greyed and refused in point mode; the box sides are hidden and refused unless the field is a box.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void theGeneratorsSettingsSetWhatItsScreensButtonsSet(GameTestHelper helper) {
        TestAreas.inLoadedArea(helper, GENERATOR_SPOT, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            BlockPos writtenPos = GENERATOR_SPOT.offset(2, 0, 2);
            BlockPos clickedPos = GENERATOR_SPOT.offset(6, 0, 2);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, GENERATOR_SPOT.getX() + 4.5, GENERATOR_SPOT.getY() + 1, GENERATOR_SPOT.getZ() + 2.5);
            try {
                GravityGeneratorBlockEntity written = generatorAt(level, writtenPos);
                GravityGeneratorBlockEntity clicked = generatorAt(level, clickedPos);
                ResourceLocation on = ControlSettings.GRAVITY_GENERATOR_ON.getId();
                ResourceLocation mode = ControlSettings.GRAVITY_GENERATOR_MODE.getId();
                ResourceLocation shape = ControlSettings.GRAVITY_GENERATOR_SHAPE.getId();
                ResourceLocation radius = ControlSettings.GRAVITY_GENERATOR_RADIUS.getId();
                ResourceLocation strength = ControlSettings.GRAVITY_GENERATOR_STRENGTH.getId();
                ResourceLocation width = ControlSettings.GRAVITY_GENERATOR_WIDTH.getId();
                ResourceLocation height = ControlSettings.GRAVITY_GENERATOR_HEIGHT.getId();
                ResourceLocation depth = ControlSettings.GRAVITY_GENERATOR_DEPTH.getId();
                helper.assertTrue(ours(written).equals(List.of(on, mode, shape, radius, strength, width, height, depth)), "the generator lists " + ours(written));
                java.util.function.Function<GravityGeneratorBlockEntity, AbstractContainerMenu> menu = block -> new GravityGeneratorMenu(1, player.getInventory(), block);

                for (int click = 0; click < 2; click++) {
                    ControlSettingChecks.matchesButton(helper, "the switch, click " + (click + 1), player, on, written, clicked, menu,
                            GravityGeneratorMenu.SWITCH, GravityGeneratorBlockEntity::isOn);
                    ControlSettingChecks.matchesButton(helper, "the mode, click " + (click + 1), player, mode, written, clicked, menu,
                            GravityGeneratorMenu.MODE, generator -> generator.mode().id());
                }
                // The shape after the mode is back to plane: in point mode it is greyed (below).
                for (int click = 0; click < 2; click++) {
                    ControlSettingChecks.matchesButton(helper, "the shape, click " + (click + 1), player, shape, written, clicked, menu,
                            GravityGeneratorMenu.SHAPE, generator -> generator.boxShape() ? "box" : "sphere");
                }
                helper.assertTrue(written.isOn() && written.mode() == GravityMode.PLANE && !written.boxShape(), "two clicks of each did not come back round");

                // A sphere: the box sides are hidden, and a write to one is refused.
                for (ResourceLocation side : List.of(width, height, depth)) {
                    Controls.Result hidden = Controls.apply(written, side, 5.0, player);
                    helper.assertTrue(hidden.refusal() == Controls.Refusal.HIDDEN, "a sphere's " + side + " gave " + hidden);
                }
                java.util.Map<ResourceLocation, Integer> steppers = java.util.Map.of(radius, GravityGeneratorMenu.RADIUS, width, GravityGeneratorMenu.WIDTH,
                        height, GravityGeneratorMenu.HEIGHT, depth, GravityGeneratorMenu.DEPTH, strength, GravityGeneratorMenu.STRENGTH);
                java.util.Map<ResourceLocation, java.util.function.Function<GravityGeneratorBlockEntity, Double>> reads = java.util.Map.of(
                        radius, generator -> (double) generator.radius(), width, generator -> (double) generator.width(),
                        height, generator -> (double) generator.height(), depth, generator -> (double) generator.depth(),
                        strength, GravityGeneratorBlockEntity::strength);
                written.setStrength(0.3);
                clicked.setStrength(0.3);
                ControlSettingChecks.matchesButton(helper, "the shape to a box", player, shape, written, clicked, menu, GravityGeneratorMenu.SHAPE,
                        generator -> generator.boxShape() ? "box" : "sphere");
                for (ResourceLocation id : List.of(radius, width, height, depth, strength)) {
                    @SuppressWarnings("unchecked")
                    ControlSetting.Slider<GravityGeneratorBlockEntity> slider = (ControlSetting.Slider<GravityGeneratorBlockEntity>) Controls.settingsOf(written).stream()
                            .filter(entry -> entry.id().equals(id)).findFirst().orElseThrow().setting();
                    int setting = steppers.get(id);
                    double unit = setting == GravityGeneratorMenu.STRENGTH ? 10.0 : 1.0;
                    double click = GravityGeneratorMenu.step(GravityGeneratorMenu.button(setting, true, false)) / unit;
                    double shiftClick = GravityGeneratorMenu.step(GravityGeneratorMenu.button(setting, true, true)) / unit;
                    helper.assertTrue(slider.step() == click && slider.bigStep() == shiftClick,
                            id + " steps by " + slider.step() + " and " + slider.bigStep() + ", the screen by " + click + " and " + shiftClick);
                    helper.assertTrue(slider.shown(written), id + " is hidden on a box");
                    for (boolean up : new boolean[] {true, false}) {
                        for (boolean big : new boolean[] {false, true}) {
                            ControlSettingChecks.matchesButton(helper, id + (big ? " Shift-" : " ") + (up ? "+" : "-"), player, id, written, clicked, menu,
                                    GravityGeneratorMenu.button(setting, up, big), reads.get(id));
                        }
                    }
                }

                // Point mode: always a sphere, so the shape is greyed and refused, and the box sides hidden again.
                Controls.apply(written, mode, "point", player);
                helper.assertTrue(written.mode() == GravityMode.POINT, "a write of point set " + written.mode());
                @SuppressWarnings("unchecked")
                ControlSetting<GravityGeneratorBlockEntity> shapeSetting = (ControlSetting<GravityGeneratorBlockEntity>) ControlSettings.GRAVITY_GENERATOR_SHAPE.get();
                helper.assertTrue(shapeSetting.shown(written) && !shapeSetting.active(written), "the shape in point mode is not shown greyed");
                Controls.Result greyed = Controls.apply(written, shape, "sphere", player);
                helper.assertTrue(greyed.refusal() == Controls.Refusal.INACTIVE && written.boxShape(), "a shape write in point mode gave " + greyed);
                String shown = key(shapeSetting.display(written));
                helper.assertTrue(shown.equals("screen.void_reclaimer.gravity_generator.shape.sphere"), "the point field's shape shows " + shown);
                Controls.Result sideInPoint = Controls.apply(written, width, 5.0, player);
                helper.assertTrue(sideInPoint.refusal() == Controls.Refusal.HIDDEN, "a point field's width gave " + sideInPoint);
                helper.assertTrue(Controls.apply(written, mode, "nowhere", player).refusal() == Controls.Refusal.NOT_OFFERED && written.mode() == GravityMode.POINT,
                        "a mode not offered was written");
                helper.succeed();
            } finally {
                level.setBlock(writtenPos, Blocks.AIR.defaultBlockState(), 3);
                level.setBlock(clickedPos, Blocks.AIR.defaultBlockState(), 3);
                TestPlayers.remove(player);
            }
        });
    }

    /**
     * A write works the fields out again at once, as the screen's button does ({@code GravityFields.changed}): in the same tick, a lit
     * generator's field has the radius just written, and a write of the switch off takes it dark and its field away.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aGeneratorWriteChangesItsFieldInTheSameTick(GameTestHelper helper) {
        TestAreas.inLoadedArea(helper, FIELD_SPOT, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            BlockPos pos = FIELD_SPOT.offset(2, 0, 2);
            GravityGeneratorBlockEntity generator = generatorAt(level, pos);
            generator.setRadius(6);
            generator.energy().receiveEnergy(generator.energyCapacity(), false);
            helper.runAfterDelay(5, () -> {
                try {
                    GravityFields.Field before = fieldAt(level, pos);
                    helper.assertTrue(generator.isLit() && before != null && before.radius() == 6, "the generator did not light with a field of 6: " + before);
                    Controls.Result written = Controls.apply(generator, ControlSettings.GRAVITY_GENERATOR_RADIUS.getId(), 9.0, null);
                    GravityFields.Field after = fieldAt(level, pos);
                    helper.assertTrue(written.applied() && after != null && after.radius() == 9, "in the same tick the field is " + after + " after " + written);
                    Controls.Result off = Controls.apply(generator, ControlSettings.GRAVITY_GENERATOR_ON.getId(), false, null);
                    helper.assertTrue(off.applied() && !generator.isLit() && fieldAt(level, pos) == null, "the switch written off left it lit or its field up: " + off);
                    helper.succeed();
                } finally {
                    level.removeBlock(pos, false);
                }
            });
        });
    }

    /**
     * A generator switched off and under a redstone signal, switched on by a write as the screen's switch would: it is on, yet stays dark,
     * uses nothing and has no field; once the signal goes it lights.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void theOnSettingNeverOverridesRedstone(GameTestHelper helper) {
        TestAreas.inLoadedArea(helper, SIGNAL_SPOT, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            BlockPos pos = SIGNAL_SPOT.offset(2, 0, 2);
            GravityGeneratorBlockEntity generator = generatorAt(level, pos);
            generator.setOn(false);
            generator.energy().receiveEnergy(generator.energyCapacity(), false);
            level.setBlock(pos.east(), Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
            helper.runAfterDelay(5, () -> {
                helper.assertTrue(generator.isPowered(), "the redstone block gives no signal");
                Controls.Result on = Controls.apply(generator, ControlSettings.GRAVITY_GENERATOR_ON.getId(), true, null);
                int held = generator.storedEnergy();
                helper.runAfterDelay(10, () -> {
                    boolean dark = !generator.isLit() && fieldAt(level, pos) == null;
                    int left = generator.storedEnergy();
                    level.setBlock(pos.east(), Blocks.AIR.defaultBlockState(), 3);
                    helper.runAfterDelay(5, () -> {
                        boolean litAfter = generator.isLit();
                        level.removeBlock(pos, false);
                        helper.assertTrue(on.applied() && Boolean.TRUE.equals(on.value()) && generator.isOn(), "the write of on gave " + on);
                        helper.assertTrue(dark, "switched on by a write under a redstone signal, it lit");
                        helper.assertTrue(left == held, "switched on under a signal, it used energy: " + held + " then " + left);
                        helper.assertTrue(litAfter, "with the signal gone it stayed dark");
                        helper.succeed();
                    });
                });
            });
        });
    }

    /**
     * The sizes' range follows {@code gravityMaxRadius}, read at each call: at 20 the radius and the box sides run to 20 and a write of 50
     * sets 20; raised to 40, the same setting runs to 40 and takes 35.
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = CONFIG)
    public static void theGeneratorsSizesFollowTheConfiguredLargestRadius(GameTestHelper helper) {
        TestAreas.inLoadedArea(helper, RANGE_SPOT, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            BlockPos pos = RANGE_SPOT.offset(2, 0, 2);
            GravityGeneratorBlockEntity generator = generatorAt(level, pos);
            try {
                generator.setMode(GravityMode.PLANE);
                generator.setBoxShape(true);
                Config.GRAVITY_MAX_RADIUS.set(20);
                for (var holder : List.of(ControlSettings.GRAVITY_GENERATOR_RADIUS, ControlSettings.GRAVITY_GENERATOR_WIDTH,
                        ControlSettings.GRAVITY_GENERATOR_HEIGHT, ControlSettings.GRAVITY_GENERATOR_DEPTH)) {
                    @SuppressWarnings("unchecked")
                    ControlSetting.Slider<GravityGeneratorBlockEntity> slider = (ControlSetting.Slider<GravityGeneratorBlockEntity>) holder.get();
                    helper.assertTrue(slider.min(generator) == 1 && slider.max(generator) == 20, holder.getId() + " runs " + slider.min(generator) + " to " + slider.max(generator) + " at 20");
                    Controls.Result past = Controls.apply(generator, holder.getId(), 50.0, null);
                    helper.assertTrue(past.applied() && Double.valueOf(20).equals(past.value()) && slider.read(generator) == 20, holder.getId() + ": 50 at 20 gave " + past);
                }
                Config.GRAVITY_MAX_RADIUS.set(40);
                @SuppressWarnings("unchecked")
                ControlSetting.Slider<GravityGeneratorBlockEntity> radius = (ControlSetting.Slider<GravityGeneratorBlockEntity>) ControlSettings.GRAVITY_GENERATOR_RADIUS.get();
                helper.assertTrue(radius.max(generator) == 40, "raised to 40, the radius runs to " + radius.max(generator));
                Controls.Result raised = Controls.apply(generator, ControlSettings.GRAVITY_GENERATOR_RADIUS.getId(), 35.0, null);
                helper.assertTrue(raised.applied() && generator.radius() == 35, "35 at 40 gave " + raised + ", the radius " + generator.radius());
                helper.succeed();
            } finally {
                Config.GRAVITY_MAX_RADIUS.set(Config.GRAVITY_MAX_RADIUS.getDefault());
                level.removeBlock(pos, false);
            }
        });
    }

    // debug control [pos] (debug-control, Control Panel plan PR 44).

    private static final BlockPos READOUT_SPOT = new BlockPos(872_000, 80, 0);
    /** Far from every test spot: no test holds its chunk, so it is not loaded. */
    private static final BlockPos UNLOADED_SPOT = new BlockPos(872_000, 80, 640_000);

    /**
     * {@code debug control} on a Gravity Generator says it has no name of its own, is read by its readout entry, lists its settings with
     * their values and ranges, gives the block no id, and names the gate a write from a player with no grid stops at; on a block in a chunk
     * that is not loaded it says so and loads nothing.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void theControlReadoutReadsAGeneratorsNameReadoutSettingsAndGate(GameTestHelper helper) {
        TestAreas.inLoadedArea(helper, READOUT_SPOT, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            BlockPos pos = READOUT_SPOT.offset(2, 0, 2);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, READOUT_SPOT.getX() + 4.5, READOUT_SPOT.getY() + 1, READOUT_SPOT.getZ() + 2.5);
            try {
                GravityGeneratorBlockEntity generator = generatorAt(level, pos);
                generator.removeData(ModAttachments.BLOCK_ID.get());
                List<String> lines = com.voidreclaimer.debug.ControlReadout.lines(level, pos, player);
                String all = String.join("\n", lines);
                helper.assertTrue(lines.get(0).startsWith("void_reclaimer:gravity_generator at ") && lines.get(0).contains("block id none yet"),
                        "the first line reads " + lines.get(0));
                helper.assertTrue(com.voidreclaimer.control.BlockIdentity.existing(generator).isEmpty(), "the readout gave the generator an id");
                helper.assertTrue(lines.contains("  name: none of its own (the row shows the block's name)"), "the name reads:\n" + all);
                helper.assertTrue(lines.stream().anyMatch(line -> line.startsWith("  readout: void_reclaimer:gravity_generator, by its void_reclaimer:readout entry")),
                        "the readout reads:\n" + all);
                helper.assertTrue(lines.contains("  settings: 8"), "the settings count reads:\n" + all);
                String radius = ControlSettings.GRAVITY_GENERATOR_RADIUS.getId().toString();
                helper.assertTrue(lines.stream().anyMatch(line -> line.contains(" " + radius + " (slider 1 to ")
                                && line.contains("): " + generator.radius() + ", shows ")),
                        "the radius reads:\n" + all);
                String on = ControlSettings.GRAVITY_GENERATOR_ON.getId().toString();
                helper.assertTrue(lines.stream().anyMatch(line -> line.contains(" " + on + " (toggle): " + (generator.isOn() ? "on" : "off") + ", shows ")),
                        "the switch reads:\n" + all);
                // A player with no grid and no far screens list passes every gate before the listed one.
                helper.assertTrue(lines.get(lines.size() - 1).startsWith("  write gate: stopped at gate " + (ControlReach.LISTED + 1) + " of "
                                + ControlReach.GATES.size() + ": " + ControlReach.GATES.get(ControlReach.LISTED) + " (says "),
                        "the gate reads " + lines.get(lines.size() - 1));

                helper.assertTrue(!level.hasChunk(UNLOADED_SPOT.getX() >> 4, UNLOADED_SPOT.getZ() >> 4), "the far spot's chunk is loaded before");
                List<String> far = com.voidreclaimer.debug.ControlReadout.lines(level, UNLOADED_SPOT, player);
                helper.assertTrue(far.size() == 1 && far.get(0).contains("its chunk is not loaded"), "the far spot reads " + far);
                helper.assertTrue(!level.hasChunk(UNLOADED_SPOT.getX() >> 4, UNLOADED_SPOT.getZ() >> 4), "the readout loaded the far spot's chunk");
                helper.succeed();
            } finally {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            }
        });
    }
}
