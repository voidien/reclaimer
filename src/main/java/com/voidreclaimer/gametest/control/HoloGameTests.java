package com.voidreclaimer.gametest.control;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.api.behaviour.display.DisplaySource;
import com.simibubi.create.api.behaviour.display.DisplayTarget;
import com.simibubi.create.content.redstone.displayLink.DisplayLinkBlock;
import com.simibubi.create.content.redstone.displayLink.DisplayLinkBlockEntity;
import com.simibubi.create.content.redstone.displayLink.DisplayLinkContext;
import com.simibubi.create.content.redstone.nixieTube.NixieTubeBlockEntity;
import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.compat.act.HoloScript;
import com.voidreclaimer.compat.create.HoloDisplaySetup;
import com.voidreclaimer.core.BackupCoreBlockEntity;
import com.voidreclaimer.display.HoloDisplay;
import com.voidreclaimer.display.HoloFeeds;
import com.voidreclaimer.display.HoloSceneTarget;
import com.voidreclaimer.display.HoloGlobes;
import com.voidreclaimer.display.HoloMapImage;
import com.voidreclaimer.display.HoloProjectorBlockEntity;
import com.voidreclaimer.dyson.Dyson;
import com.voidreclaimer.dyson.DysonSphereData;
import com.voidreclaimer.earth.EarthRestoration;
import com.voidreclaimer.earth.RuinedEarth;
import com.voidreclaimer.earth.SectorMap;
import com.voidreclaimer.gametest.GameTestPack;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.cc.CCRealComputerGameTests;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModRegistries;
import dan200.computercraft.api.ComputerCraftAPI;
import dan200.computercraft.api.filesystem.WritableMount;
import de.nightstudio.light_bulb_addon_create_crafts_and__addions.blockentity.ComputerBlockEntity;
import de.nightstudio.light_bulb_addon_create_crafts_and__addions.computer.ComputerOS;
import de.nightstudio.light_bulb_addon_create_crafts_and__addions.computer.Terminal;
import de.nightstudio.light_bulb_addon_create_crafts_and__addions.computer.script.Interpreter;
import de.nightstudio.light_bulb_addon_create_crafts_and__addions.computer.script.ScriptError;
import java.io.IOException;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The Holo Projector: its block, its saved content, its refresh and what writes to it. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class HoloGameTests {
    private HoloGameTests() {}

    public static HoloProjectorBlockEntity place(ServerLevel level, BlockPos pos) {
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(pos, ModBlocks.HOLO_PROJECTOR.get().defaultBlockState(), 3);
        return (HoloProjectorBlockEntity) level.getBlockEntity(pos);
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void projectorPlacesAndSavesItsLines(GameTestHelper helper) {
        BlockPos pos = new BlockPos(130_000, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            HoloProjectorBlockEntity projector = place(level, pos);
            helper.assertTrue(projector.display().equals(HoloDisplay.EMPTY), "a new projector is empty");
            projector.setLine(0, "hello", HoloDisplay.NO_COLOR);
            projector.setLine(2, "world", 0xFF0000);
            projector.setScale(2f);
            HolderLookup.Provider registries = level.registryAccess();
            CompoundTag saved = projector.saveWithFullMetadata(registries);
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            HoloProjectorBlockEntity restored = place(level, pos);
            helper.assertTrue(restored.display().equals(HoloDisplay.EMPTY), "the new block started with the old content");
            restored.loadWithComponents(saved, registries);
            helper.assertTrue(restored.display().texts().equals(List.of("hello", "", "world")), "lines " + restored.display().texts());
            helper.assertTrue(restored.display().lines().get(2).color() == 0xFF0000, "a line lost its colour");
            helper.assertTrue(restored.display().scale() == 2f, "scale " + restored.display().scale());
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aSneakUseCyclesTheReadoutSources(GameTestHelper helper) {
        BlockPos pos = new BlockPos(130_100, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5);
            HoloProjectorBlockEntity projector = place(level, pos);
            projector.setLine(0, "text", HoloDisplay.NO_COLOR);
            BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos), net.minecraft.core.Direction.UP, pos, false);
            // A plain use does nothing: the block is not a button.
            player.setShiftKeyDown(false);
            player.gameMode.useItemOn(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
            helper.assertTrue(projector.display().shows(HoloDisplay.Mode.TEXT), "a plain use changed the projector");
            player.setShiftKeyDown(true);
            player.gameMode.useItemOn(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
            helper.assertTrue(projector.display().shows(HoloDisplay.Mode.READOUT), "a sneak-use did not pick a readout");
            var first = projector.display().source();
            helper.assertTrue(ModRegistries.HOLO_READOUTS.containsKey(first), "picked " + first);
            int kinds = ModRegistries.HOLO_READOUTS.size();
            for (int i = 0; i < kinds; i++) {
                player.gameMode.useItemOn(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
            }
            helper.assertTrue(projector.display().source().equals(first), "cycling every kind did not come back round");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aReadoutOnlyResyncsWhenItsLinesChange(GameTestHelper helper) {
        BlockPos pos = new BlockPos(130_200, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            HoloProjectorBlockEntity projector = place(level, pos);
            GameTestPack.GAUGE_READINGS.put(pos, 1);
            projector.setSource(GameTestPack.GAUGE.location());
            int syncs = projector.syncs();
            // Several refreshes go by with the ticker running: the same lines are never sent again.
            helper.runAfterDelay(40, () -> {
                helper.assertTrue(projector.syncs() == syncs, "unchanged lines were sent " + (projector.syncs() - syncs) + " times");
                GameTestPack.GAUGE_READINGS.put(pos, 2);
                projector.refresh();
                helper.assertTrue(projector.display().texts().equals(List.of("gauge 2")), "lines " + projector.display().texts());
                helper.assertTrue(projector.syncs() == syncs + 1, "changed lines were sent " + (projector.syncs() - syncs) + " times");
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void theServerTickerRefreshesAReadout(GameTestHelper helper) {
        BlockPos pos = new BlockPos(130_300, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            HoloProjectorBlockEntity projector = place(level, pos);
            projector.setSource(HoloDisplay.DEFAULT_SOURCE);
            List<String> shown = projector.display().texts();
            helper.runAfterDelay(60, () -> {
                helper.assertTrue(!projector.display().texts().equals(shown), "the ticker did not refresh the clock");
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aProgramWriteReplacesAReadoutAndTheTickerLeavesItAlone(GameTestHelper helper) {
        BlockPos pos = new BlockPos(130_400, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            HoloProjectorBlockEntity projector = place(level, pos);
            projector.setSource(HoloDisplay.DEFAULT_SOURCE);
            projector.setLine(0, "mine", HoloDisplay.NO_COLOR);
            helper.runAfterDelay(30, () -> {
                helper.assertTrue(projector.display().texts().equals(List.of("mine")), "lines " + projector.display().texts());
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void anAddonsReadoutKindShowsOnAProjector(GameTestHelper helper) {
        BlockPos pos = new BlockPos(130_500, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            HoloProjectorBlockEntity projector = place(level, pos);
            projector.setSource(GameTestPack.GAUGE.location());
            helper.assertTrue(projector.display().texts().equals(List.of("gauge 0")), "lines " + projector.display().texts());
            projector.setSource(VoidReclaimer.id("no_such_kind"));
            helper.assertTrue(projector.display().lines().isEmpty(), "an unknown kind showed " + projector.display().texts());
            helper.assertTrue(projector.display().source().equals(VoidReclaimer.id("no_such_kind")), "an unknown kind was not kept");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aReadoutSourceComposesAndFollowsItsSource(GameTestHelper helper) {
        BlockPos pos = new BlockPos(130_600, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            HoloProjectorBlockEntity projector = place(level, pos);
            BlockPos near = pos.east(3);
            BlockPos nearer = pos.west(2);
            BlockPos far = pos.south(9);
            level.setBlock(far, ModBlocks.BACKUP_CORE.get().defaultBlockState(), 3);
            projector.setSource(VoidReclaimer.id("backup_core"));
            helper.assertTrue(projector.display().lines().isEmpty(), "a core out of range showed " + projector.display().texts());
            level.setBlock(near, ModBlocks.BACKUP_CORE.get().defaultBlockState(), 3);
            level.setBlock(nearer, ModBlocks.BACKUP_CORE.get().defaultBlockState(), 3);
            ((BackupCoreBlockEntity) level.getBlockEntity(near)).setName("near");
            ((BackupCoreBlockEntity) level.getBlockEntity(nearer)).setName("nearer");
            projector.refresh();
            helper.assertTrue(projector.display().text(1).equals("nearer"), "read " + projector.display().texts());
            level.setBlock(nearer, Blocks.AIR.defaultBlockState(), 3);
            projector.refresh();
            helper.assertTrue(projector.display().text(1).equals("near"), "did not move on: " + projector.display().texts());
            level.setBlock(near, Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(far, Blocks.AIR.defaultBlockState(), 3);
            projector.refresh();
            helper.assertTrue(projector.display().lines().isEmpty(), "still showing " + projector.display().texts());
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void playerReadoutReadsTheNearestBody(GameTestHelper helper) {
        BlockPos pos = new BlockPos(130_700, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            HoloProjectorBlockEntity projector = place(level, pos);
            projector.setSource(VoidReclaimer.id("player"));
            helper.assertTrue(projector.display().lines().isEmpty(), "no body in reach, but " + projector.display().texts());
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 3, pos.getZ() + 0.5);
            player.setHealth(5);
            projector.refresh();
            helper.assertTrue(projector.display().text(0).equals(player.getGameProfile().getName()), "lines " + projector.display().texts());
            helper.assertTrue(projector.display().text(1).startsWith("Health 5.0 /"), "lines " + projector.display().texts());
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void theDysonReadoutNeedsNoSource(GameTestHelper helper) {
        BlockPos pos = new BlockPos(130_800, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            HoloProjectorBlockEntity projector = place(level, pos);
            DysonSphereData saved = DysonSphereData.of(level);
            Dyson.set(level.getServer(), new DysonSphereData(123, 4, 0, 0));
            projector.setSource(VoidReclaimer.id("dyson"));
            List<String> lines = projector.display().texts();
            Dyson.set(level.getServer(), saved);
            helper.assertTrue(lines.get(2).equals("Satellites 123"), "lines " + lines);
            helper.assertTrue(lines.get(3).startsWith("Trusses 4 / "), "lines " + lines);
            helper.succeed();
        });
    }

    /** {@code holo <pos> look}'s set-up (the debug command): a projector showing the readout, pinned to the block two east of it. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void theHoloLookCommandSetsUpAPinnedReadout(GameTestHelper helper) {
        BlockPos pos = new BlockPos(132_600, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            HoloProjectorBlockEntity projector = com.voidreclaimer.command.HoloCommand.setUp(level, pos, ModBlocks.BACKUP_CORE.get(),
                    VoidReclaimer.id("backup_core"));
            helper.assertTrue(projector != null, "the set-up was refused");
            BlockPos block = pos.offset(com.voidreclaimer.command.HoloCommand.LOOK_BLOCK);
            helper.assertTrue(level.getBlockState(block).is(ModBlocks.BACKUP_CORE.get()), "the block is not two east: " + level.getBlockState(block));
            helper.assertTrue(com.voidreclaimer.command.HoloCommand.LOOK_BLOCK.equals(projector.pin()), "pinned to " + projector.pin());
            helper.assertTrue(VoidReclaimer.id("backup_core").equals(projector.source()), "shows " + projector.source());
            level.removeBlock(pos, false);
            level.removeBlock(block, false);
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aPinnedReadoutReadsOnlyItsBlockAndKeepsThePin(GameTestHelper helper) {
        BlockPos pos = new BlockPos(132_400, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            HoloProjectorBlockEntity projector = place(level, pos);
            BlockPos nearer = pos.west(2);
            BlockPos pinned = pos.east(3);
            level.setBlock(nearer, ModBlocks.BACKUP_CORE.get().defaultBlockState(), 3);
            level.setBlock(pinned, ModBlocks.BACKUP_CORE.get().defaultBlockState(), 3);
            ((BackupCoreBlockEntity) level.getBlockEntity(nearer)).setName("nearer");
            ((BackupCoreBlockEntity) level.getBlockEntity(pinned)).setName("pinned");
            projector.setSource(VoidReclaimer.id("backup_core"));
            helper.assertTrue(projector.display().text(1).equals("nearer"), "unpinned read " + projector.display().texts());
            helper.assertFalse(projector.pinTo(Vec3i.ZERO), "pinned to itself");
            helper.assertFalse(projector.pinTo(new Vec3i(0, 0, Config.HOLO_SOURCE_RANGE.get() + 1)), "pinned out of reach");
            helper.assertTrue(projector.pin() == null, "a refused pin was kept: " + projector.pin());
            helper.assertTrue(projector.pinTo(new Vec3i(3, 0, 0)), "a pin in reach was refused");
            helper.assertTrue(projector.display().text(1).equals("pinned"), "pinning did not read the pinned core at once: " + projector.display().texts());

            // Saved and loaded, the pin holds.
            HolderLookup.Provider registries = level.registryAccess();
            CompoundTag saved = projector.saveWithFullMetadata(registries);
            HoloProjectorBlockEntity restored = place(level, pos);
            helper.assertTrue(restored.pin() == null, "the new block started pinned");
            restored.loadWithComponents(saved, registries);
            helper.assertTrue(new Vec3i(3, 0, 0).equals(restored.pin()), "pin after loading " + restored.pin());
            restored.refresh();
            helper.assertTrue(restored.display().text(1).equals("pinned"), "after loading read " + restored.display().texts());

            // The pinned core gone, nothing shows: not the nearer one.
            level.setBlock(pinned, Blocks.AIR.defaultBlockState(), 3);
            restored.refresh();
            helper.assertTrue(restored.display().lines().isEmpty(), "with its block gone it read " + restored.display().texts());

            // The pin holds through a change of readout: the device kind reads the pinned block, not the projector's neighbours.
            level.setBlock(pinned, ModBlocks.ION_THRUSTER.get().defaultBlockState(), 3);
            restored.setSource(VoidReclaimer.id("device"));
            helper.assertTrue(new Vec3i(3, 0, 0).equals(restored.pin()), "a new readout dropped the pin");
            helper.assertTrue(restored.display().text(1).startsWith("Energy 0 / "), "pinned device read " + restored.display().texts());

            // Unpinned, the nearest again.
            restored.setSource(VoidReclaimer.id("backup_core"));
            restored.unpin();
            helper.assertTrue(restored.display().text(1).equals("nearer"), "unpinning did not go back to the nearest: " + restored.display().texts());
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aContraptionThatTurnsAPinnedProjectorTurnsItsPin(GameTestHelper helper) {
        BlockPos pos = new BlockPos(132_500, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            HoloProjectorBlockEntity projector = place(level, pos);
            Vec3i offset = new Vec3i(3, 1, -2);
            // A contraption turning about its up turns the pin as it turns the blocks: as vanilla turns a position.
            for (net.minecraft.world.level.block.Rotation rotation : net.minecraft.world.level.block.Rotation.values()) {
                projector.unpin();
                helper.assertTrue(projector.pinTo(offset), "a pin in reach was refused");
                projector.transform(projector, new com.simibubi.create.content.contraptions.StructureTransform(BlockPos.ZERO,
                        net.minecraft.core.Direction.Axis.Y, rotation, net.minecraft.world.level.block.Mirror.NONE));
                BlockPos expected = new BlockPos(offset).rotate(rotation);
                helper.assertTrue(projector.pin() != null && expected.equals(new BlockPos(projector.pin())),
                        rotation + " turned the pin to " + projector.pin() + ", not " + expected);
            }
            // Unpinned, a turn leaves it unpinned.
            projector.unpin();
            projector.transform(projector, new com.simibubi.create.content.contraptions.StructureTransform(BlockPos.ZERO,
                    net.minecraft.core.Direction.Axis.Y, net.minecraft.world.level.block.Rotation.CLOCKWISE_90, net.minecraft.world.level.block.Mirror.NONE));
            helper.assertTrue(projector.pin() == null, "a turn pinned an unpinned projector to " + projector.pin());
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aBearingThatStopsAQuarterTurnOnTurnsThePin(GameTestHelper helper) {
        BlockPos pos = new BlockPos(133_500, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            // Create's own path, not transform() alone: a bearing takes the projector up with its saved data, and puts it back turned.
            BlockPos bearing = pos.below();
            level.setBlock(bearing, Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(bearing, AllBlocks.MECHANICAL_BEARING.getDefaultState()
                    .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.FACING, net.minecraft.core.Direction.UP), 3);
            HoloProjectorBlockEntity projector = place(level, pos);
            Vec3i offset = new Vec3i(3, 1, -2);
            helper.assertTrue(projector.pinTo(offset), "a pin in reach was refused");
            var contraption = new com.simibubi.create.content.contraptions.bearing.BearingContraption(false, net.minecraft.core.Direction.UP);
            try {
                helper.assertTrue(contraption.assemble(level, bearing), "the bearing took nothing up");
            } catch (com.simibubi.create.content.contraptions.AssemblyException e) {
                helper.fail("the bearing could not take the projector up: " + e.getMessage());
            }
            contraption.removeBlocksFromWorld(level, BlockPos.ZERO);
            contraption.getStorage().initialize(); // what the bearing's contraption entity does as it is made (Contraption.onEntityCreated)
            helper.assertTrue(!(level.getBlockEntity(pos) instanceof HoloProjectorBlockEntity), "the projector stayed in the world");
            net.minecraft.world.level.block.Rotation turn = net.minecraft.world.level.block.Rotation.CLOCKWISE_90;
            contraption.addBlocksToWorld(level, new com.simibubi.create.content.contraptions.StructureTransform(contraption.anchor,
                    net.minecraft.core.Direction.Axis.Y, turn, net.minecraft.world.level.block.Mirror.NONE));
            helper.assertTrue(level.getBlockEntity(pos) instanceof HoloProjectorBlockEntity, "the projector did not come back");
            Vec3i pin = ((HoloProjectorBlockEntity) level.getBlockEntity(pos)).pin();
            BlockPos expected = new BlockPos(offset).rotate(turn);
            helper.assertTrue(pin != null && expected.equals(new BlockPos(pin)), "the bearing put the pin back at " + pin + ", not " + expected);
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(bearing, Blocks.AIR.defaultBlockState(), 3);
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void theDeviceReadoutReadsAnyTankBesideIt(GameTestHelper helper) {
        BlockPos pos = new BlockPos(130_900, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            HoloProjectorBlockEntity projector = place(level, pos);
            projector.setSource(VoidReclaimer.id("device"));
            helper.assertTrue(projector.display().lines().isEmpty(), "nothing beside it, but " + projector.display().texts());
            level.setBlock(pos.below(), ModBlocks.ION_THRUSTER.get().defaultBlockState(), 3);
            projector.refresh();
            helper.assertTrue(projector.display().text(1).startsWith("Energy 0 / "), "lines " + projector.display().texts());
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aCreateDisplayLinkDeliversText(GameTestHelper helper) {
        BlockPos pos = new BlockPos(131_000, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            HoloProjectorBlockEntity projector = place(level, pos);
            projector.setLine(1, "kept", HoloDisplay.NO_COLOR);
            // The link reads the block behind it: here the Nixie Tube below, which needs no player to set its text.
            BlockPos nixie = pos.east(2);
            BlockPos link = nixie.above();
            level.setBlock(nixie, AllBlocks.ORANGE_NIXIE_TUBE.getDefaultState(), 3);
            level.setBlock(link, AllBlocks.DISPLAY_LINK.getDefaultState().setValue(DisplayLinkBlock.FACING, Direction.UP), 3);
            ((NixieTubeBlockEntity) level.getBlockEntity(nixie)).displayCustomText("{\"text\":\"from create\"}", 1);
            DisplayLinkBlockEntity display = (DisplayLinkBlockEntity) level.getBlockEntity(link);
            display.target(pos);
            display.activeSource = DisplaySource.getAll(level, nixie).get(0);
            display.targetLine = 0;
            display.updateGatheredData();
            helper.assertTrue(projector.display().shows(HoloDisplay.Mode.TEXT), "mode " + projector.display().mode());
            helper.assertTrue(projector.display().text(0).startsWith("from create"), "lines " + projector.display().texts());
            helper.assertTrue(projector.display().text(1).equals("kept"), "a link wiped another line: " + projector.display().texts());
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aDirectAcceptTextKeepsOtherLines(GameTestHelper helper) {
        BlockPos pos = new BlockPos(131_100, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            HoloProjectorBlockEntity projector = place(level, pos);
            projector.setLines(List.of("one", "two", "three"));
            DisplayTarget target = DisplayTarget.get(level, pos);
            helper.assertTrue(target == HoloDisplaySetup.HOLO_PROJECTOR.get(), "the projector is not a display target: " + target);
            helper.assertTrue(target.provideStats(null).maxRows() == HoloDisplay.MAX_LINES, "rows");
            helper.assertTrue(target.provideStats(null).maxColumns() == HoloDisplay.MAX_CHARS, "columns");
            DisplayLinkContext context = new DisplayLinkContext(level, null) {
                @Override
                public BlockEntity getTargetBlockEntity() {
                    return projector;
                }
            };
            target.acceptText(1, List.of(Component.literal("TWO"), Component.literal("THREE")), context);
            helper.assertTrue(projector.display().texts().equals(List.of("one", "TWO", "THREE")), "lines " + projector.display().texts());
            // Past the last line is ignored, as the link's own offset can run off the end.
            target.acceptText(7, List.of(Component.literal("eight"), Component.literal("nine")), context);
            helper.assertTrue(projector.display().text(7).equals("eight"), "lines " + projector.display().texts());
            helper.succeed();
        });
    }

    /** A computer's own block entity, as the addon places it. */
    private static ComputerBlockEntity computer(ServerLevel level, BlockPos pos) {
        Block block = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("light_bulb_addon_create_crafts_and__addions", "computer"));
        level.setBlock(pos, block.defaultBlockState(), 3);
        return (ComputerBlockEntity) level.getBlockEntity(pos);
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void cogScriptWritesToTheProjector(GameTestHelper helper) {
        BlockPos pos = new BlockPos(131_200, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            HoloProjectorBlockEntity projector = place(level, pos);
            ComputerBlockEntity computer = computer(level, pos.east(3));
            Interpreter script = new Interpreter(() -> {});
            HoloScript.install(script, computer, Supplier::get);
            String address = pos.getX() + "," + pos.getY() + "," + pos.getZ();
            script.run("addr = holo.find()\nholo.set(addr, 2, \"from cogscript\", \"red\")\nholo.scale(addr, 2)");
            helper.assertTrue(projector.display().text(1).equals("from cogscript"), "lines " + projector.display().texts());
            helper.assertTrue(projector.display().lines().get(1).color() == DyeColor.RED.getTextColor(), "colour");
            helper.assertTrue(projector.display().scale() == 2f, "scale " + projector.display().scale());
            script.run("seen = holo.get(addr)");
            helper.assertTrue(script.globals().get("seen") instanceof Map<?, ?> seen && "text".equals(seen.get("mode")), "holo.get: " + script.globals().get("seen"));
            script.run("holo.globe(addr, \"earth\")");
            helper.assertTrue(projector.display().shows(HoloDisplay.Mode.GLOBE) && HoloGlobes.EARTH.equals(projector.display().subject()), "holo.globe did not take");
            script.run("holo.map(addr)");
            helper.assertTrue(projector.display().shows(HoloDisplay.Mode.MAP), "holo.map did not take");
            script.run("holo.ship(addr)");
            helper.assertTrue(projector.display().shows(HoloDisplay.Mode.SHIP), "holo.ship did not take");
            script.run("holo.source(\"" + address + "\", \"clock\")");
            helper.assertTrue(projector.display().shows(HoloDisplay.Mode.READOUT), "the source did not take");
            // Out of reach is a script error, not a write.
            HoloProjectorBlockEntity far = place(level, pos.east(30));
            String farAddress = (pos.getX() + 30) + "," + pos.getY() + "," + pos.getZ();
            try {
                script.run("holo.clear(\"" + farAddress + "\")");
                helper.fail("a projector out of reach took a write");
            } catch (ScriptError expected) {
                helper.assertTrue(expected.getMessage().contains("no Holo Projector"), expected.getMessage());
            }
            helper.assertTrue(far.display().equals(HoloDisplay.EMPTY), "the far projector changed");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void theCogScriptMixinInstallsTheModule(GameTestHelper helper) {
        BlockPos pos = new BlockPos(131_300, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            ComputerOS os = new ComputerOS(computer(level, pos), new Terminal(), new HashMap<>());
            Interpreter script = new Interpreter(os);
            install(helper, os, script);
            helper.assertTrue(script.globals().get("holo") instanceof Map<?, ?>, "holo is not defined");
            helper.succeed();
        });
    }

    /** A real program runs on its computer's thread and must hop to the server's: this is the path the other tests skip. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aProgramOnItsOwnThreadReachesTheProjector(GameTestHelper helper) {
        BlockPos pos = new BlockPos(131_400, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            HoloProjectorBlockEntity projector = place(level, pos);
            ComputerOS os = new ComputerOS(computer(level, pos.east(3)), new Terminal(), new HashMap<>());
            Interpreter script = new Interpreter(os);
            install(helper, os, script);
            Thread program = new Thread(() -> script.run("holo.set(holo.find(), 1, \"from its thread\")"), "holo-test-program");
            program.setDaemon(true);
            program.start();
            // The hop waits in a queue that the computer's own tick empties; here that tick is called by hand.
            try {
                for (int i = 0; i < 400 && program.isAlive(); i++) {
                    os.tick();
                    Thread.sleep(5);
                }
            } catch (InterruptedException e) {
                helper.fail("interrupted");
            }
            helper.assertTrue(projector.display().text(0).equals("from its thread"), "lines " + projector.display().texts());
            helper.succeed();
        });
    }

    private static void install(GameTestHelper helper, ComputerOS os, Interpreter script) {
        try {
            Method install = ComputerOS.class.getDeclaredMethod("installApi", Interpreter.class, List.class);
            install.setAccessible(true);
            install.invoke(os, script, List.of());
        } catch (ReflectiveOperationException e) {
            helper.fail("the addon's installApi moved: " + e);
        }
    }

    /** A sampler that assumes deep space would stop the server on Earth: the ticker calls it twice a second. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void everyReadoutKindReadsOnRuinedEarth(GameTestHelper helper) {
        ServerLevel earth = helper.getLevel().getServer().getLevel(RuinedEarth.DIMENSION);
        helper.assertTrue(earth != null, "no ruined Earth");
        for (var kind : ModRegistries.HOLO_READOUTS) {
            kind.lines(earth, BlockPos.ZERO);
        }
        List<String> cloud = ModRegistries.HOLO_READOUTS.get(VoidReclaimer.id("cloud")).lines(earth, BlockPos.ZERO);
        helper.assertTrue(cloud.equals(List.of("DUST CLOUD", "Clear space")), "lines " + cloud);
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aModelSavesAndTheTickerLeavesItAlone(GameTestHelper helper) {
        BlockPos pos = new BlockPos(131_500, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            HoloProjectorBlockEntity projector = place(level, pos);
            projector.setSource(HoloDisplay.DEFAULT_SOURCE);
            projector.setModel(VoidReclaimer.id("entity/mining_probe"));
            helper.runAfterDelay(30, () -> {
                helper.assertTrue(projector.display().shows(HoloDisplay.Mode.MODEL), "mode " + projector.display().mode());
                helper.assertTrue(projector.display().lines().isEmpty(), "readout lines came back: " + projector.display().texts());
                HolderLookup.Provider registries = level.registryAccess();
                CompoundTag saved = projector.saveWithFullMetadata(registries);
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                HoloProjectorBlockEntity restored = place(level, pos);
                restored.loadWithComponents(saved, registries);
                helper.assertTrue("void_reclaimer:entity/mining_probe".equals(restored.display().subject()), "subject " + restored.display().subject());
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aGlobeFollowsTheSphereAndOnlyResyncsOnAChange(GameTestHelper helper) {
        BlockPos pos = new BlockPos(131_600, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            MinecraftServer server = level.getServer();
            ServerLevel earth = server.getLevel(RuinedEarth.DIMENSION);
            HoloProjectorBlockEntity projector = place(level, pos);
            helper.assertTrue(!projector.setGlobe("mars"), "a globe that is not one was taken");
            DysonSphereData saved = DysonSphereData.of(level);
            SectorMap savedMap = SectorMap.of(earth);
            try {
                Dyson.set(server, new DysonSphereData(123, 4, 0, 0));
                EarthRestoration.set(earth, SectorMap.NONE.with(5).with(9));
                helper.assertTrue(projector.setGlobe(HoloGlobes.EARTH), "earth refused");
                HoloGlobes.Progress progress = projector.display().progress();
                helper.assertTrue(progress.satellites() == 123 && progress.trusses() == 4, "counters " + progress);
                helper.assertTrue(progress.isRestored(5) && progress.isRestored(9) && progress.restoredCount() == 2, "sectors " + progress);
                int syncs = projector.syncs();
                projector.refresh();
                helper.assertTrue(projector.syncs() == syncs, "unchanged progress was sent again");
                Dyson.set(server, new DysonSphereData(124, 4, 0, 0));
                EarthRestoration.set(earth, SectorMap.NONE.with(5).with(9).with(10));
                projector.refresh();
                helper.assertTrue(projector.display().progress().satellites() == 124, "a launch did not show");
                helper.assertTrue(projector.display().progress().restoredCount() == 3, "a restored sector did not show");
                helper.assertTrue(projector.syncs() == syncs + 1, "changed progress was sent " + (projector.syncs() - syncs) + " times");
                helper.succeed();
            } finally {
                Dyson.set(server, saved);
                EarthRestoration.set(earth, savedMap);
            }
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aShipMiniatureIsSavedAndTheLastWriterWins(GameTestHelper helper) {
        BlockPos pos = new BlockPos(131_700, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            HoloProjectorBlockEntity projector = place(level, pos);
            projector.setShip();
            helper.assertTrue(projector.display().shows(HoloDisplay.Mode.SHIP), "mode " + projector.display().mode());
            HolderLookup.Provider registries = level.registryAccess();
            CompoundTag saved = projector.saveWithFullMetadata(registries);
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            HoloProjectorBlockEntity restored = place(level, pos);
            restored.loadWithComponents(saved, registries);
            helper.assertTrue(restored.display().shows(HoloDisplay.Mode.SHIP), "mode after a load " + restored.display().mode());
            restored.setLine(0, "text", HoloDisplay.NO_COLOR);
            helper.assertTrue(restored.display().shows(HoloDisplay.Mode.TEXT), "text did not replace the ship");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aMapShowsTheBlocksAroundItAndOnlyResyncsOnAChange(GameTestHelper helper) {
        BlockPos pos = new BlockPos(131_800, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            HoloProjectorBlockEntity projector = place(level, pos);
            // In the projector's own chunk, which the test holds a ticket on, and west of the middle, where rounding bites. On top
            // of the column: a fresh world can put an asteroid anywhere, and a map shows what is highest.
            // At the default radius a pixel shows every second block, the odd offsets: these are -7 and +1.
            int x = (pos.getX() & ~15) + 1;
            int z = (pos.getZ() & ~15) + 1;
            BlockPos block = new BlockPos(x, level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z), z);
            level.setBlock(block, Blocks.RED_CONCRETE.defaultBlockState(), 3);
            projector.setMap();
            int radius = projector.mapRadius();
            int at = HoloMapImage.pixel(block.getZ() - pos.getZ(), radius) * HoloMapImage.SIZE + HoloMapImage.pixel(block.getX() - pos.getX(), radius);
            int red = MapColor.COLOR_RED.getPackedId(MapColor.Brightness.NORMAL) & 0xFF;
            helper.assertTrue((projector.mapImage()[at] & 0xFF) == red, "pixel " + (projector.mapImage()[at] & 0xFF) + ", red is " + red);
            int syncs = projector.syncs();
            projector.refreshMap();
            helper.assertTrue(projector.syncs() == syncs, "the same picture was sent again");
            level.setBlock(block, Blocks.AIR.defaultBlockState(), 3);
            projector.refreshMap();
            helper.assertTrue((projector.mapImage()[at] & 0xFF) != red, "the block is gone but its pixel stayed");
            helper.assertTrue(projector.syncs() == syncs + 1, "the new picture was not sent");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void theMapGoesWithTheBlocksUpdateNotItsSave(GameTestHelper helper) {
        BlockPos pos = new BlockPos(131_900, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            HoloProjectorBlockEntity projector = place(level, pos);
            projector.setMap();
            HolderLookup.Provider registries = level.registryAccess();
            helper.assertTrue(projector.getUpdateTag(registries).contains("map"), "a client would get no picture");
            helper.assertTrue(!projector.saveWithFullMetadata(registries).contains("map"), "the picture went into the save");
            projector.setLine(0, "text", HoloDisplay.NO_COLOR);
            helper.assertTrue(!projector.getUpdateTag(registries).contains("map"), "text still sends a picture");
            helper.succeed();
        });
    }

    /**
     * A map of the relays zooms out to them and shows which are lit, wherever they are, and a plain map comes back as blocks. Its own
     * batch and an empty list: the map fits every row in the level, and rows from other tests would zoom it out past what this reads.
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "network_map")
    public static void theNetworkMapShowsTheRelays(GameTestHelper helper) {
        BlockPos pos = new BlockPos(118_400, 80, 8);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            level.setBlock(pos, com.voidreclaimer.registry.ModBlocks.HOLO_PROJECTOR.get().defaultBlockState(), 3);
            var projector = (com.voidreclaimer.display.HoloProjectorBlockEntity) level.getBlockEntity(pos);
            level.setData(com.voidreclaimer.registry.ModAttachments.RELAYS, com.voidreclaimer.link.RelayList.EMPTY);
            var lit = new java.util.UUID(118_400L, 1L);
            var dark = new java.util.UUID(118_400L, 2L);
            var east = net.minecraft.world.phys.Vec3.atCenterOf(pos).add(4000.0, 0.0, 0.0);
            var south = net.minecraft.world.phys.Vec3.atCenterOf(pos).add(0.0, 0.0, 4000.0);
            BlockPos nowhere = new BlockPos(118_400, 80, 900_000);
            com.voidreclaimer.link.Relays.note(level, new com.voidreclaimer.link.RelayList.Entry(lit, nowhere, east, true, java.util.Optional.empty()));
            com.voidreclaimer.link.Relays.note(level, new com.voidreclaimer.link.RelayList.Entry(dark, nowhere, south, false, java.util.Optional.empty()));
            projector.setNetworkMap();
            int radius = projector.mapRadius();
            helper.assertTrue(radius >= 4000, "the map did not zoom out to its relays: " + radius);
            int x = com.voidreclaimer.display.HoloMapImage.pixel(4000.0, radius);
            int y = com.voidreclaimer.display.HoloMapImage.pixel(4000.0, radius);
            int middle = com.voidreclaimer.display.HoloMapImage.pixel(0.0, radius);
            byte[] image = projector.mapImage();
            helper.assertTrue((image[middle * com.voidreclaimer.display.HoloMapImage.SIZE + x] & 0xFF) == com.voidreclaimer.display.HoloProjectorBlockEntity.NETWORK_COLOURS.lit(), "no lit relay to the east");
            helper.assertTrue((image[y * com.voidreclaimer.display.HoloMapImage.SIZE + middle] & 0xFF) == com.voidreclaimer.display.HoloProjectorBlockEntity.NETWORK_COLOURS.dark(), "no dark relay to the south");
            projector.setMap();
            helper.assertTrue(projector.mapRadius() == com.voidreclaimer.Config.HOLO_MAP_RADIUS.get(), "a plain map stayed zoomed out");
            level.setData(com.voidreclaimer.registry.ModAttachments.RELAYS, com.voidreclaimer.link.Relays.of(level).without(lit).without(dark));
            level.removeBlock(pos, false);
            helper.succeed();
        });
    }

    /**
     * Aboard a deck turned a quarter, the relay map is drawn in the deck's own axes, as the contact map is: the picture turns with the deck,
     * so relays drawn in the world's axes would point the wrong way. Its own batch and an empty list, as the plain relay map's test: the two
     * would empty each other's relays.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "network_map_aboard")
    public static void theRelayMapAboardATurnedDeckIsInTheDecksAxes(GameTestHelper helper) {
        BlockPos pos = new BlockPos(118_800, 80, 6_000);
        TestAreas.inEntityTickingArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            HeldDecks.Deck deck = HeldDecks.build(level, pos, 1, new org.joml.Quaterniond().rotateY(Math.PI / 2),
                    (l, top) -> l.setBlock(top, ModBlocks.HOLO_PROJECTOR.get().defaultBlockState(), 3));
            helper.runAfterDelay(20, () -> {
                HoloProjectorBlockEntity aboard = null;
                for (BlockPos block : com.voidreclaimer.ship.Ships.blocksOf(level, deck.ship())) {
                    if (level.getBlockEntity(block) instanceof HoloProjectorBlockEntity found) {
                        aboard = found;
                    }
                }
                helper.assertTrue(aboard != null, "the test cannot find the projector aboard the deck");
                Vec3 plotMiddle = Vec3.atCenterOf(aboard.getBlockPos());
                Vec3 east = deck.ship().logicalPose().transformPosition(plotMiddle).add(4000.0, 0.0, 0.0);
                var lit = new java.util.UUID(118_800L, 6_000L);
                // Emptied in the same tick the map is drawn: a Relay another test left loaded notes itself again every second, and one far
                // away noted during the wait zoomed the map out until this relay fell in the middle pixel (red seed 1372425399 on 51cd8cb77).
                level.setData(com.voidreclaimer.registry.ModAttachments.RELAYS, com.voidreclaimer.link.RelayList.EMPTY);
                com.voidreclaimer.link.Relays.note(level,
                        new com.voidreclaimer.link.RelayList.Entry(lit, new BlockPos(118_800, 80, 900_000), east, true, java.util.Optional.empty()));
                aboard.setNetworkMap();
                Vec3 seen = deck.ship().logicalPose().transformPositionInverse(east).subtract(plotMiddle);
                helper.assertTrue(Math.abs(seen.z) > 3_000.0 && Math.abs(seen.x) < 200.0, "the deck did not turn the way the test expects: the relay is at " + seen + " in its axes");
                helper.assertTrue(pixel(aboard, seen.x, seen.z) == HoloProjectorBlockEntity.NETWORK_COLOURS.lit(),
                        "aboard, the relay is not marked in the deck's axes at " + seen.x + ", " + seen.z + ": " + pixel(aboard, seen.x, seen.z) + " at radius " + aboard.mapRadius());
                helper.assertTrue(pixel(aboard, 4000.0, 0.0) != HoloProjectorBlockEntity.NETWORK_COLOURS.lit(), "aboard, the relay is marked in the world's axes, 4,000 blocks east");
                level.setData(com.voidreclaimer.registry.ModAttachments.RELAYS, com.voidreclaimer.link.Relays.of(level).without(lit));
                deck.remove(level);
                helper.succeed();
            });
        });
    }

    /**
     * CC track item 10: a contact map shows what the Vessel Sensor beside the projector sees, one scan's energy a picture. With no sensor
     * only the projector is marked; unpowered, the reach is dark and no vessel is drawn; pinned to a block that is no sensor, nothing. Aboard
     * a turned deck the marks are in the deck's own axes, so the picture, which turns with the deck, points where the vessel really is. Its
     * own batch: other tests' vessels in the sensor's reach would be drawn too.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "contact_map")
    public static void theContactMapShowsTheVesselsTheSensorSees(GameTestHelper helper) {
        BlockPos pos = new BlockPos(118_800, 80, 3_000);
        TestAreas.inEntityTickingArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            // The two decks stand 64 blocks either side, past the chunks the area forces: a vessel in an unloaded chunk is not seen. The target
            // stands 30 blocks higher, more than the 18 blocks a pixel of this map spans, so its mark is the brighter shade.
            for (int dx : new int[] {-64, 64}) {
                level.setChunkForced((pos.getX() + dx) >> 4, pos.getZ() >> 4, true);
            }
            HoloProjectorBlockEntity projector = place(level, pos);
            projector.setContactMap();
            helper.assertTrue(projector.display().showsContacts(), "the projector does not show a contact map");
            int marked = 0;
            for (byte pixel : projector.mapImage()) {
                marked += pixel == 0 ? 0 : 1;
            }
            helper.assertTrue(marked == 5, "with no sensor the map should show the projector's mark alone, not " + marked + " pixels");

            BlockPos sensorPos = pos.south(2);
            level.setBlock(sensorPos, ModBlocks.VESSEL_SENSOR.get().defaultBlockState(), 3);
            HeldDecks.Deck target = HeldDecks.build(level, pos.east(64).above(30), 1, new org.joml.Quaterniond(), (l, top) -> {});
            HeldDecks.Deck own = HeldDecks.build(level, pos.west(64), 1, new org.joml.Quaterniond().rotateY(Math.PI / 2), (l, top) -> {
                l.setBlock(top, ModBlocks.HOLO_PROJECTOR.get().defaultBlockState(), 3);
                l.setBlock(top.north(), ModBlocks.VESSEL_SENSOR.get().defaultBlockState(), 3);
            });

            helper.runAfterDelay(20, () -> {
                var sensor = (com.voidreclaimer.station.VesselSensorBlockEntity) level.getBlockEntity(sensorPos);
                var at = target.ship().logicalPose().position();
                Vec3 middle = Vec3.atCenterOf(pos);
                // Unpowered: the reach is dark where the deck is, and nothing was taken.
                projector.refreshMap();
                helper.assertTrue(pixel(projector, at.x() - middle.x, at.z() - middle.z) == HoloProjectorBlockEntity.CONTACT_COLOURS.dark(),
                        "an unpowered sensor's map shows " + pixel(projector, at.x() - middle.x, at.z() - middle.z) + " at the deck, not its dark reach");
                helper.assertTrue(sensor.storedEnergy() == 0, "an unpowered picture took energy: " + sensor.storedEnergy());

                var energy = level.getCapability(net.neoforged.neoforge.capabilities.Capabilities.EnergyStorage.BLOCK, sensorPos, null);
                energy.receiveEnergy(Integer.MAX_VALUE, false);
                int full = sensor.storedEnergy();
                projector.refreshMap();
                helper.assertTrue(pixel(projector, at.x() - middle.x, at.z() - middle.z) == HoloProjectorBlockEntity.CONTACT_COLOURS.contact().above(),
                        "the deck 64 blocks east and 30 up is not marked as above: " + pixel(projector, at.x() - middle.x, at.z() - middle.z) + " at radius "
                                + projector.mapRadius());
                helper.assertTrue(pixel(projector, 0.0, 0.0) == HoloProjectorBlockEntity.CONTACT_COLOURS.here(), "the projector is not marked");
                helper.assertTrue(pixel(projector, 0.0, -200.0) == HoloProjectorBlockEntity.CONTACT_COLOURS.reach(), "no reach 200 blocks north");
                helper.assertTrue(projector.mapRadius() >= com.voidreclaimer.Config.VESSEL_SENSOR_RANGE.get(), "the map does not show all the reach: " + projector.mapRadius());
                helper.assertTrue(sensor.storedEnergy() == full - sensor.scanCost(), "a picture took " + (full - sensor.storedEnergy()) + " FE, not one scan's " + sensor.scanCost());

                // Pinned to a block that is no sensor: no sensor, as a pinned readout reads nothing rather than the nearest.
                helper.assertTrue(projector.pinTo(new Vec3i(1, 0, 0)), "the test could not pin the projector");
                projector.refreshMap();
                helper.assertTrue(pixel(projector, 0.0, -200.0) == 0 && sensor.storedEnergy() == full - sensor.scanCost(),
                        "pinned to air, the map still read the nearest sensor");
                projector.unpin();

                // Aboard the turned deck: the other deck is drawn in the deck's own axes, not the world's.
                HoloProjectorBlockEntity aboard = null;
                BlockPos aboardSensor = null;
                for (BlockPos block : com.voidreclaimer.ship.Ships.blocksOf(level, own.ship())) {
                    if (level.getBlockEntity(block) instanceof HoloProjectorBlockEntity found) {
                        aboard = found;
                    } else if (level.getBlockEntity(block) instanceof com.voidreclaimer.station.VesselSensorBlockEntity) {
                        aboardSensor = block.immutable();
                    }
                }
                helper.assertTrue(aboard != null && aboardSensor != null, "the test cannot find the projector and sensor aboard the deck");
                level.getCapability(net.neoforged.neoforge.capabilities.Capabilities.EnergyStorage.BLOCK, aboardSensor, null).receiveEnergy(Integer.MAX_VALUE, false);
                aboard.setContactMap();
                Vec3 plotMiddle = Vec3.atCenterOf(aboard.getBlockPos());
                Vec3 seen = own.ship().logicalPose().transformPositionInverse(new Vec3(at.x(), at.y(), at.z())).subtract(plotMiddle);
                Vec3 worldWay = new Vec3(at.x(), at.y(), at.z()).subtract(own.ship().logicalPose().transformPosition(plotMiddle));
                helper.assertTrue(Math.abs(seen.z) > 100.0 && Math.abs(seen.x) < 20.0, "the deck did not turn the way the test expects: the target is at " + seen + " in its axes");
                helper.assertTrue(pixel(aboard, seen.x, seen.z) == HoloProjectorBlockEntity.CONTACT_COLOURS.contact().above(),
                        "aboard, the other deck is not marked above in the deck's axes at " + seen.x + ", " + seen.z + ": " + pixel(aboard, seen.x, seen.z));
                helper.assertTrue(pixel(aboard, worldWay.x, worldWay.z) != HoloProjectorBlockEntity.CONTACT_COLOURS.contact().above(),
                        "aboard, the other deck is marked in the world's axes at " + worldWay.x + ", " + worldWay.z);

                target.remove(level);
                own.remove(level);
                level.removeBlock(sensorPos, false);
                level.removeBlock(pos, false);
                for (int dx : new int[] {-64, 64}) {
                    level.setChunkForced((pos.getX() + dx) >> 4, pos.getZ() >> 4, false);
                }
                helper.succeed();
            });
        });
    }

    /** The colour a map shows at a block offset from its middle. */
    private static int pixel(HoloProjectorBlockEntity projector, double east, double south) {
        int x = HoloMapImage.pixel(east, projector.mapRadius());
        int y = HoloMapImage.pixel(south, projector.mapRadius());
        return x < 0 || y < 0 ? -1 : projector.mapImage()[y * HoloMapImage.SIZE + x] & 0xFF;
    }

    /** UI 6.4d: an addon's mode runs its refresh when chosen and on its own beat, is saved by id, and gives way to text. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void anAddonsModeRefreshesOnItsOwnBeatAndIsSaved(GameTestHelper helper) {
        BlockPos pos = new BlockPos(132_000, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            HoloProjectorBlockEntity projector = place(level, pos);
            GameTestPack.TALLIES.remove(pos);
            projector.show(GameTestPack.TALLY.location(), "east");
            helper.assertTrue(projector.display().texts().equals(List.of("tally 1")), "choosing the mode did not refresh it: " + projector.display().texts());
            helper.assertTrue("east".equals(projector.subject()), "subject " + projector.subject());
            helper.runAfterDelay(40, () -> {
                int tally = GameTestPack.TALLIES.getOrDefault(pos, 0);
                // Every 5 ticks for 40: about 8 more, give or take where the beat fell.
                helper.assertTrue(tally >= 7 && tally <= 10, "the ticker refreshed it " + (tally - 1) + " times in 40 ticks");
                HolderLookup.Provider registries = level.registryAccess();
                CompoundTag saved = projector.saveWithFullMetadata(registries);
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                HoloProjectorBlockEntity restored = place(level, pos);
                restored.loadWithComponents(saved, registries);
                helper.assertTrue(restored.display().shows(GameTestPack.TALLY.location()), "mode after a load " + restored.display().mode());
                restored.setLine(1, "mine", HoloDisplay.NO_COLOR);
                helper.assertTrue(restored.display().shows(HoloDisplay.Mode.TEXT), "text did not replace the mode");
                helper.assertTrue(restored.display().texts().equals(List.of("", "mine")), "the mode's lines were kept: " + restored.display().texts());
                level.removeBlock(pos, false);
                helper.succeed();
            });
        });
    }

    /** UI 6.4d: a mode that is not registered (its addon removed) is kept through a save and does nothing. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aModeThatIsGoneIsKeptAndDoesNothing(GameTestHelper helper) {
        BlockPos pos = new BlockPos(132_100, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            HoloProjectorBlockEntity projector = place(level, pos);
            ResourceLocation gone = ResourceLocation.fromNamespaceAndPath("removed_addon", "radar");
            projector.show(gone, "");
            int syncs = projector.syncs();
            helper.runAfterDelay(30, () -> {
                helper.assertTrue(projector.syncs() == syncs, "a mode with no server half was sent " + (projector.syncs() - syncs) + " times");
                HolderLookup.Provider registries = level.registryAccess();
                CompoundTag saved = projector.saveWithFullMetadata(registries);
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                HoloProjectorBlockEntity restored = place(level, pos);
                restored.loadWithComponents(saved, registries);
                helper.assertTrue(restored.display().shows(gone), "the unknown mode was dropped: " + restored.display().mode());
                level.removeBlock(pos, false);
                helper.succeed();
            });
        });
    }

    /**
     * {@code /void_reclaimer holo <pos> mode <id> [setting]} shows any mode with no computer: an addon's, with its setting, refreshed
     * at once, and an id nothing registered, which is kept as a gone addon's would be.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void theHoloCommandShowsAnyMode(GameTestHelper helper) {
        BlockPos pos = new BlockPos(132_300, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            HoloProjectorBlockEntity projector = place(level, pos);
            GameTestPack.TALLIES.remove(pos);
            var source = level.getServer().createCommandSourceStack().withLevel(level).withSuppressedOutput();
            String at = "void_reclaimer holo " + pos.getX() + " " + pos.getY() + " " + pos.getZ() + " mode ";
            level.getServer().getCommands().performPrefixedCommand(source, at + GameTestPack.TALLY.location() + " east side");
            helper.assertTrue(projector.display().shows(GameTestPack.TALLY.location()), "the command left the mode " + projector.display().mode());
            helper.assertTrue("east side".equals(projector.subject()), "the setting reads " + projector.subject());
            helper.assertTrue(projector.display().texts().equals(List.of("tally 1")), "the mode was not refreshed: " + projector.display().texts());
            ResourceLocation gone = ResourceLocation.fromNamespaceAndPath("removed_addon", "radar");
            level.getServer().getCommands().performPrefixedCommand(source, at + gone);
            helper.assertTrue(projector.display().shows(gone), "an unregistered id was not shown: " + projector.display().mode());
            helper.assertTrue(projector.subject().isEmpty(), "a mode with no setting kept " + projector.subject());
            level.removeBlock(pos, false);
            helper.succeed();
        });
    }

    /** The real computer of {@link #aRealComputerDrawsAPublicSceneOnTheProjectorBesideItAndIsRefusedAPrivateLayer}. */
    private static final int REAL_HOLO_SCENE = 1_281_001;

    /**
     * A real computer with a Holo Projector on its top (display-holo): {@code display.list()} names it {@code "top"}, its handle says it is a
     * public 3D display in the {@code projector} frame, a layer made without {@code public = true} is refused {@code private}, a public
     * one takes a box and a text, a camera {@code feed} is {@code no_vessel} on a projector in the plain world (holo-feed-own-vessel), put
     * alone or in a {@code putAll}, and a frame or kind it lacks is {@code unsupported}. The layer is kept while the projector shows text and
     * drawn once the program sets {@code scene}; it rides the block's update tag. The computer goes, and the scene with it.
     */
    @GameTest(template = "empty", timeoutTicks = 900, batch = "cc_real_holo")
    public static void aRealComputerDrawsAPublicSceneOnTheProjectorBesideItAndIsRefusedAPrivateLayer(GameTestHelper helper) {
        BlockPos at = new BlockPos(1_281_000, 80, 0);
        TestAreas.inLoadedArea(helper, at, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            BlockPos above = at.above();
            level.setBlock(above, Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(above, ModBlocks.HOLO_PROJECTOR.get().defaultBlockState(), 3);
            WritableMount folder;
            try {
                WritableMount own = ComputerCraftAPI.createSaveDirMount(level.getServer(), "computer/" + REAL_HOLO_SCENE, 1_000_000L);
                CCRealComputerGameTests.forgetWhole(own, "drawn.txt");
                folder = CCRealComputerGameTests.startComputerWith(helper, level, at, REAL_HOLO_SCENE, CCRealComputerGameTests.WRITE_WHOLE + """
                        local said = {}
                        local function note(...)
                          local got = table.pack(...)
                          local out = {}
                          for i = 1, got.n do out[i] = tostring(got[i]) end
                          said[#said + 1] = table.concat(out, " ")
                        end
                        note(table.concat(display.list(), ","))
                        local holo = display.get("top")
                        note(holo.getType())
                        local caps = holo.getCapabilities()
                        note(caps.dimensions, table.concat(caps.kinds, ","), table.concat(caps.frames, ","), caps.public)
                        note(holo.setLayer("hidden", { y = 1 }))
                        note(holo.setLayer("shown", { public = true, frame = "projector", y = 1 }))
                        note(holo.put("shown", "box", { kind = "box", w = 0.5, h = 0.5, d = 0.5 }))
                        note(holo.put("shown", "label", { kind = "text", text = "HELLO", y = 1 }))
                        note(holo.put("shown", "cam", { kind = "feed", camera = 1 }))
                        note(holo.putAll("shown", { cam = { kind = "feed", camera = 1 } }))
                        note(holo.setLayer("shown", { frame = "world" }))
                        note(holo.put("shown", "mesh", { kind = "mesh" }))
                        note(holo.setLayer("shown", { public = false }))
                        local projector = peripheral.wrap("top")
                        note(projector.getMode())
                        note(projector.setMode("scene"))
                        note(projector.getMode())
                        writeWhole("drawn.txt", table.concat(said, "\\n"))
                        """);
            } catch (IOException e) {
                helper.fail("setting up the computer: " + e);
                return;
            }
            WritableMount written = folder;
            helper.startSequence()
                    .thenWaitUntil(() -> {
                        CCRealComputerGameTests.pace();
                        try {
                            helper.assertTrue(written.exists("drawn.txt"), "the program has not drawn yet");
                        } catch (IOException e) {
                            helper.fail("reading the computer's folder: " + e);
                        }
                    })
                    .thenExecute(() -> {
                        String said;
                        try {
                            said = CCRealComputerGameTests.read(written, "drawn.txt").strip();
                        } catch (IOException e) {
                            helper.fail("reading the computer's folder: " + e);
                            return;
                        }
                        helper.assertTrue(said.equals(String.join("\n", "top", "void_reclaimer:holo_projector",
                                        "3 box,sphere,cylinder,line,arrow,text,feed projector true", "false private", "true", "true", "true",
                                        "false no_vessel", "false no_vessel cam", "false unsupported", "false unsupported", "false private", "text", "true", "scene")),
                                "the program's calls said:\n" + said);
                        HoloProjectorBlockEntity projector = (HoloProjectorBlockEntity) level.getBlockEntity(above);
                        var layers = projector.scene().layers().get(REAL_HOLO_SCENE);
                        helper.assertTrue(layers != null && layers.keySet().equals(java.util.Set.of("shown")),
                                "the projector keeps only the public layer: " + projector.scene().layers());
                        helper.assertTrue(layers.get("shown").shapes().keySet().equals(java.util.Set.of("box", "label")),
                                "the public layer holds " + layers.get("shown").shapes().keySet());
                        helper.assertTrue(projector.display().shows(HoloDisplay.Mode.SCENE), "the projector shows " + projector.display().modeName());
                        byte[] sent = projector.getUpdateTag(level.registryAccess()).getByteArray("scene");
                        helper.assertTrue(com.voidreclaimer.display.HoloScene.decode(sent).equals(projector.scene().layers()),
                                "the update tag carries another scene: " + com.voidreclaimer.display.HoloScene.decode(sent));
                        helper.assertTrue(!projector.saveWithoutMetadata(level.registryAccess()).contains("scene"), "the scene was saved");
                        level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
                    })
                    .thenWaitUntil(() -> helper.assertTrue(((HoloProjectorBlockEntity) level.getBlockEntity(above)).scene().isEmpty(),
                            "the scene outlived its computer"))
                    .thenExecute(() -> level.setBlock(above, Blocks.AIR.defaultBlockState(), 3))
                    .thenSucceed();
        });
    }

    /**
     * A Holo Projector shows a camera feed only from a Hull Camera on its own vessel (holo-feed-own-vessel; the owner's answer to
     * {@code n1218d-cam-feed-projector}), asked as a program's {@code put} asks it ({@link HoloSceneTarget#feedRefusal}): a camera on the
     * projector's deck is shown; one on another deck, one in the plain world and an id no camera has are {@code not_aboard}; a projector in
     * the plain world refuses even the camera beside it, {@code no_vessel}; any other kind is never asked. Once the deck's camera is broken
     * it is {@code not_aboard} too, as the renderer asks each frame. Its own batch: two decks.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "holo_feed_aboard")
    public static void aProjectorShowsOnlyItsOwnVesselsCameraFeeds(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_282_000, 80, 0);
        BlockPos other = pos.south(12);
        BlockPos plain = pos.north(12);
        TestAreas.inEntityTickingArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            HeldDecks.Deck own = HeldDecks.build(level, pos, 1, new org.joml.Quaterniond(), (l, top) -> {
                l.setBlock(top, ModBlocks.HOLO_PROJECTOR.get().defaultBlockState(), 3);
                l.setBlock(top.east(), ModBlocks.HULL_CAMERA.get().defaultBlockState(), 3);
            });
            HeldDecks.Deck away = HeldDecks.build(level, other, 1, new org.joml.Quaterniond(),
                    (l, top) -> l.setBlock(top, ModBlocks.HULL_CAMERA.get().defaultBlockState(), 3));
            for (BlockPos at : BlockPos.betweenClosed(plain.offset(-2, -1, -2), plain.offset(2, 2, 2))) {
                level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
            }
            level.setBlock(plain, ModBlocks.HOLO_PROJECTOR.get().defaultBlockState(), 3);
            level.setBlock(plain.east(), ModBlocks.HULL_CAMERA.get().defaultBlockState(), 3);
            helper.runAfterDelay(20, () -> {
                HoloProjectorBlockEntity projector = null;
                com.voidreclaimer.shipcam.HullCameraBlockEntity aboard = null;
                for (BlockPos block : com.voidreclaimer.ship.Ships.blocksOf(level, own.ship())) {
                    if (level.getBlockEntity(block) instanceof HoloProjectorBlockEntity found) {
                        projector = found;
                    } else if (level.getBlockEntity(block) instanceof com.voidreclaimer.shipcam.HullCameraBlockEntity found) {
                        aboard = found;
                    }
                }
                com.voidreclaimer.shipcam.HullCameraBlockEntity elsewhere = null;
                for (BlockPos block : com.voidreclaimer.ship.Ships.blocksOf(level, away.ship())) {
                    if (level.getBlockEntity(block) instanceof com.voidreclaimer.shipcam.HullCameraBlockEntity found) {
                        elsewhere = found;
                    }
                }
                helper.assertTrue(projector != null && aboard != null && elsewhere != null, "the test cannot find the projector and cameras aboard");
                HoloProjectorBlockEntity ground = (HoloProjectorBlockEntity) level.getBlockEntity(plain);
                var beside = (com.voidreclaimer.shipcam.HullCameraBlockEntity) level.getBlockEntity(plain.east());
                int ownId = aboard.id(), otherId = elsewhere.id(), plainId = beside.id();
                helper.assertTrue(ownId != otherId && otherId != plainId && ownId != plainId, "the cameras share ids: " + ownId + ", " + otherId + ", " + plainId);
                List<String> said = new java.util.ArrayList<>();
                for (int id : new int[] {ownId, otherId, plainId, 99_999_999}) {
                    said.add(String.valueOf(HoloSceneTarget.feedRefusal(projector, feed(id))));
                }
                said.add(String.valueOf(HoloSceneTarget.feedRefusal(ground, feed(plainId))));
                said.add(String.valueOf(HoloSceneTarget.feedRefusal(projector, com.voidreclaimer.marks.ar.ArShape.of(
                        new com.voidreclaimer.marks.ar.ArShape.Box(0, 0, 0, 1, 1, 1)))));
                List<String> expected = List.of("null", HoloFeeds.NOT_ABOARD, HoloFeeds.NOT_ABOARD, HoloFeeds.NOT_ABOARD, HoloFeeds.NO_VESSEL, "null");
                helper.assertTrue(said.equals(expected), "own, another deck's, the plain world's and no camera, then the plain projector and a box, gave "
                        + said + ", not " + expected);
                level.removeBlock(aboard.getBlockPos(), false);
                String broken = HoloSceneTarget.feedRefusal(projector, feed(ownId));
                helper.assertTrue(HoloFeeds.NOT_ABOARD.equals(broken), "the deck's camera, broken, still gave " + broken);
                own.remove(level);
                away.remove(level);
                level.setBlock(plain.east(), Blocks.AIR.defaultBlockState(), 3);
                level.setBlock(plain, Blocks.AIR.defaultBlockState(), 3);
                helper.succeed();
            });
        });
    }

    private static com.voidreclaimer.marks.ar.ArShape feed(int camera) {
        return com.voidreclaimer.marks.ar.ArShape.of(new com.voidreclaimer.marks.ar.ArShape.Feed(0, 0, 0, camera, 1.6));
    }
}
