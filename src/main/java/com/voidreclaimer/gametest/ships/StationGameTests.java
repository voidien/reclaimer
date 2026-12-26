package com.voidreclaimer.gametest.ships;

import static com.voidreclaimer.gametest.ships.AeronauticsGameTests.clearArea;
import static com.voidreclaimer.gametest.ships.AeronauticsGameTests.command;

import com.voidreclaimer.gametest.TestBodies;
import com.voidreclaimer.gametest.api.KeptItemsGameTests;
import com.voidreclaimer.gametest.PlotTicks;
import com.voidreclaimer.gametest.TestEventListeners;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.gametest.cc.CCPeripheralGameTests;
import com.voidreclaimer.gametest.cc.CCVesselSensorGameTests;
import com.voidreclaimer.gametest.control.HoloGameTests;
import com.voidreclaimer.gametest.earth.ClimateShieldGameTests;
import com.voidreclaimer.network.StationPreviewPayload;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.space.ModDimensions;
import com.voidreclaimer.station.AnchorRules;
import com.voidreclaimer.station.PreviewArming;
import com.voidreclaimer.station.StationAnchorBlockEntity;
import com.voidreclaimer.station.StationAssembly;
import com.voidreclaimer.station.StationCoreBlockEntity;
import com.voidreclaimer.station.StationList;
import com.voidreclaimer.station.Stations;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3d;

/**
 * Stations: a Station Core assembles its hull into a Sable ship and sets it down again. Part of the Aeronautics suite
 * ({@code ./gradlew runGameTestAeronautics}); tests sit far apart along x in deep space.
 */
@GameTestHolder(AeronauticsGameTests.NAMESPACE)
@PrefixGameTestTemplate(false)
public final class StationGameTests {
    private StationGameTests() {}

    /** Sneak-use at the core: the connected blocks become one named station that moves as one; the list sees it. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aStationCoreAssemblesItsHullAndNamesIt(GameTestHelper helper) {
        BlockPos pos = new BlockPos(100_000, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        space.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, true);
        helper.runAfterDelay(5, () -> {
            clearArea(server, space, pos);
            hull(server, space, pos);
            StationCoreBlockEntity core = (StationCoreBlockEntity) space.getBlockEntity(pos);
            core.setStationName("Outpost 7");
            StationAssembly.Result result = StationAssembly.assemble(core);
            helper.assertTrue(result == StationAssembly.Result.ASSEMBLED, "assembly: " + result);
            helper.assertTrue(space.getBlockState(pos).isAir(), "the core is still in the world");
            // The core now lives in the ship's plot; find it through the ship.
            helper.runAfterDelay(Stations.REFRESH_TICKS + 2, () -> {
                StationCoreBlockEntity moved = coreOf(space, "Outpost 7");
                helper.assertTrue(moved != null && moved.ship() != null, "no assembled core named Outpost 7");
                helper.assertTrue("Outpost 7".equals(moved.ship().getName()), "the ship is named " + moved.ship().getName());
                String says = ClimateShieldGameTests.goggles(moved::addMachineLines);
                helper.assertTrue(says.contains("Station: Outpost 7") && says.contains("Assembled: 4 of "), "the core's goggles: " + says);
                helper.assertTrue(moved.getUpdateTag(space.registryAccess()).getCompound("goggles").getBoolean("assembled"),
                        "the client is not told the core is a station");
                StationList list = space.getData(ModAttachments.STATIONS);
                StationList.Entry entry = list.stations().stream().filter(e -> e.name().equals("Outpost 7")).findFirst().orElse(null);
                helper.assertTrue(entry != null && entry.assembled(), "the station list does not show the station: " + list);
                helper.assertTrue(entry.position().distanceTo(Vec3.atCenterOf(pos)) < 2.0, "the station is listed at " + entry.position());
                command(server, space, pos, "sable remove @e[name=Outpost 7,limit=1]");
                helper.succeed();
            });
        });
    }

    /**
     * A worn block's wear is in its state, so it comes back out of a vessel as it went in: a damaged gondola hull built into a station
     * is damaged aboard, and still damaged in the world once the station is set down (world to vessel is
     * {@code BlockWearGameTests.aVesselBuiltFromAWornBlockKeepsItsWear}; this is the way back).
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aWornBlockSetDownWithItsStationKeepsItsWear(GameTestHelper helper) {
        BlockPos pos = new BlockPos(284_000, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        space.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, true);
        helper.runAfterDelay(5, () -> {
            clearArea(server, space, pos);
            hull(server, space, pos);
            var hullBlock = com.voidreclaimer.registry.ModBlocks.GONDOLA_HULL.get();
            var damaged = com.voidreclaimer.api.blockwear.BlockWearStage.DAMAGED;
            space.setBlock(pos.south(4), hullBlock.defaultBlockState().setValue(com.voidreclaimer.api.blockwear.BlockWearStage.STAGE, damaged), 3);
            StationCoreBlockEntity core = (StationCoreBlockEntity) space.getBlockEntity(pos);
            core.setStationName("Worn");
            helper.assertTrue(StationAssembly.assemble(core) == StationAssembly.Result.ASSEMBLED, "assembly failed");
            helper.runAfterDelay(5, () -> {
                StationCoreBlockEntity moved = coreOf(space, "Worn");
                helper.assertTrue(moved != null && moved.ship() != null, "no assembled core named Worn");
                java.util.List<String> aboard = new java.util.ArrayList<>();
                for (BlockPos p : StationAssembly.blocksOf(space, moved.ship())) {
                    if (space.getBlockState(p).is(hullBlock)) {
                        aboard.add(String.valueOf(com.voidreclaimer.api.blockwear.BlockWearStage.of(space.getBlockState(p))));
                    }
                }
                helper.assertTrue(aboard.equals(java.util.List.of(String.valueOf(damaged))), "aboard, the damaged hull is " + aboard);
                StationAssembly.Result result = StationAssembly.disassemble(moved);
                helper.runAfterDelay(5, () -> {
                    java.util.List<String> down = new java.util.ArrayList<>();
                    for (BlockPos p : BlockPos.betweenClosed(pos.offset(-6, -6, -6), pos.offset(6, 6, 10))) {
                        if (space.getBlockState(p).is(hullBlock)) {
                            down.add(String.valueOf(com.voidreclaimer.api.blockwear.BlockWearStage.of(space.getBlockState(p))));
                        }
                    }
                    if (result != StationAssembly.Result.DISASSEMBLED) {
                        command(server, space, pos, "sable remove @e[name=Worn,limit=1]");
                    }
                    clearArea(server, space, pos);
                    helper.assertTrue(result == StationAssembly.Result.DISASSEMBLED, "setting down: " + result);
                    helper.assertTrue(down.equals(java.util.List.of(String.valueOf(damaged))), "set down, the damaged hull is " + down);
                    helper.succeed();
                });
            });
        });
    }

    /**
     * A Station Anchor assembles its platform as a Station Core does, but no more blocks than its own limit
     * ({@code station.anchorMaxBlocks}, set to 3 here for a 4-block platform), and the station is listed with the anchor's speed.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "anchor_max_blocks")
    public static void aStationAnchorAssemblesItsPlatformUpToItsSize(GameTestHelper helper) {
        BlockPos pos = new BlockPos(115_000, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        space.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, true);
        helper.runAfterDelay(5, () -> {
            clearArea(server, space, pos);
            int x = pos.getX(), y = pos.getY(), z = pos.getZ();
            command(server, space, pos, "setblock " + x + " " + y + " " + z + " void_reclaimer:station_anchor[facing=north]");
            command(server, space, pos, "fill " + x + " " + y + " " + (z + 1) + " " + x + " " + y + " " + (z + 3) + " minecraft:stone");
            var anchor = (com.voidreclaimer.station.StationAnchorBlockEntity) space.getBlockEntity(pos);
            anchor.setStationName("Waystone 2");
            int limit = com.voidreclaimer.Config.ANCHOR_MAX_BLOCKS.get();
            StationAssembly.Result tooBig;
            try {
                com.voidreclaimer.Config.ANCHOR_MAX_BLOCKS.set(3);
                tooBig = StationAssembly.assemble(anchor);
            } finally {
                com.voidreclaimer.Config.ANCHOR_MAX_BLOCKS.set(limit);
            }
            helper.assertTrue(tooBig == StationAssembly.Result.TOO_BIG, "4 blocks past a limit of 3: " + tooBig);
            helper.assertTrue(!space.getBlockState(pos).isAir(), "a platform too big was assembled");
            StationAssembly.Result result = StationAssembly.assemble(anchor);
            helper.assertTrue(result == StationAssembly.Result.ASSEMBLED, "assembly: " + result);
            helper.assertTrue(space.getBlockState(pos).isAir(), "the anchor is still in the world");
            helper.runAfterDelay(Stations.REFRESH_TICKS + 2, () -> {
                StationList list = space.getData(ModAttachments.STATIONS);
                StationList.Entry entry = list.stations().stream().filter(e -> e.name().equals("Waystone 2")).findFirst().orElse(null);
                helper.assertTrue(entry != null && entry.assembled(), "the station list does not show the station: " + list);
                helper.assertTrue(entry.replicatorSpeed() == com.voidreclaimer.Config.ANCHOR_REPLICATOR_SPEED.get(), "listed with speed " + entry.replicatorSpeed());
                var moved = heartOf(space, "Waystone 2", com.voidreclaimer.station.StationAnchorBlockEntity.class);
                String says = moved == null ? "no anchor" : ClimateShieldGameTests.goggles(moved::addMachineLines);
                helper.assertTrue(says.contains("Station: Waystone 2") && says.contains("Assembled: 4 of 2000 blocks"), "the anchor's goggles: " + says);
                command(server, space, pos, "sable remove @e[name=Waystone 2,limit=1]");
                helper.succeed();
            });
        });
    }

    /**
     * UI 6.1: the check counts what a Station Core would gather and changes nothing; past the limit it says where the fill stopped,
     * and assembling still does what the check said.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "station_max_blocks")
    public static void aStationPreviewCountsWhatItWouldGather(GameTestHelper helper) {
        BlockPos pos = new BlockPos(117_000, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        space.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, true);
        helper.runAfterDelay(5, () -> {
            clearArea(server, space, pos);
            hull(server, space, pos);
            StationCoreBlockEntity core = (StationCoreBlockEntity) space.getBlockEntity(pos);
            core.setStationName("Preview");
            StationAssembly.Check check = StationAssembly.check(core);
            helper.assertTrue(check.ok() && !check.setDown() && check.blocks() == 4 && check.problems().isEmpty(), "the preview of a 4-block hull: " + check);
            helper.assertTrue(check.cells().containsAll(List.of(pos, pos.south(), pos.south(2), pos.south(3))), "the cells: " + check.cells());
            helper.assertTrue(core.ship() == null && space.getBlockState(pos).is(ModBlocks.STATION_CORE.get()), "the preview assembled the hull");
            int limit = com.voidreclaimer.Config.STATION_MAX_BLOCKS.get();
            StationAssembly.Check tooBig;
            try {
                com.voidreclaimer.Config.STATION_MAX_BLOCKS.set(3);
                tooBig = StationAssembly.check(core);
            } finally {
                com.voidreclaimer.Config.STATION_MAX_BLOCKS.set(limit);
            }
            helper.assertTrue(tooBig.outcome() == StationAssembly.Result.TOO_BIG && tooBig.limit() == 3, "4 blocks past a limit of 3: " + tooBig);
            helper.assertTrue(tooBig.blocks() == 3 && !tooBig.cells().contains(pos.south(3)), "the fill past the limit reached " + tooBig.cells());
            helper.assertTrue(tooBig.problems().equals(List.of(pos.south(2))), "the fill stopped at " + tooBig.problems());
            helper.assertTrue(StationAssembly.assemble(core) == StationAssembly.Result.ASSEMBLED, "the hull the preview passed did not assemble");
            command(server, space, pos, "sable remove @e[name=Preview,limit=1]");
            helper.succeed();
        });
    }

    /**
     * UI 6.1: the check before setting a station down gives where each block would land, which landing blocks are in the way, and how
     * far it leans when it is not level; none of it moves the station.
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aSetDownPreviewSaysWhatIsInTheWay(GameTestHelper helper) {
        BlockPos pos = new BlockPos(117_400, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        space.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, true);
        helper.runAfterDelay(5, () -> {
            clearArea(server, space, pos);
            hull(server, space, pos);
            StationCoreBlockEntity core = (StationCoreBlockEntity) space.getBlockEntity(pos);
            core.setStationName("Landing");
            helper.assertTrue(StationAssembly.assemble(core) == StationAssembly.Result.ASSEMBLED, "assembly failed");
            helper.runAfterDelay(5, () -> {
                StationCoreBlockEntity aboard = coreOf(space, "Landing");
                helper.assertTrue(aboard != null && aboard.ship() != null, "no station");
                StationAssembly.Check clear = StationAssembly.check(aboard);
                helper.assertTrue(clear.ok() && clear.setDown() && clear.blocks() == 4, "the set-down preview: " + clear);
                helper.assertTrue(clear.cells().containsAll(List.of(pos, pos.south(), pos.south(2), pos.south(3))), "it would land on " + clear.cells());
                space.setBlock(pos.south(2), Blocks.OBSIDIAN.defaultBlockState(), 3);
                StationAssembly.Check blocked = StationAssembly.check(aboard);
                space.setBlock(pos.south(2), Blocks.AIR.defaultBlockState(), 3);
                helper.assertTrue(blocked.outcome() == StationAssembly.Result.BLOCKED && blocked.problems().equals(List.of(pos.south(2))),
                        "obsidian in the landing: " + blocked);
                helper.assertTrue(aboard.ship() != null && !aboard.isRemoved(), "the preview set the station down");
                var ship = aboard.ship();
                var body = dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(ship);
                Quaterniond leaning = new Quaterniond().rotateX(Math.toRadians(20.0));
                body.teleport(new Vector3d(ship.logicalPose().position()), leaning);
                helper.runAfterDelay(5, () -> {
                    StationCoreBlockEntity tilted = coreOf(space, "Landing");
                    StationAssembly.Check leans = tilted == null ? null : StationAssembly.check(tilted);
                    command(server, space, pos, "sable remove @e[name=Landing,limit=1]");
                    helper.assertTrue(leans != null && leans.outcome() == StationAssembly.Result.NOT_LEVEL, "a station leaning 20 degrees: " + leans);
                    helper.assertTrue(Math.abs(leans.tilt() - 20.0) < 1.0, "it leans " + leans.tilt() + " degrees, not 20");
                    helper.succeed();
                });
            });
        });
    }

    /**
     * UI 6.1: a sneak-use on a heart previews, sending its outline and arming nothing else; a second on the same heart assembles. A use
     * on another heart, a run-out preview or a failed one does not go ahead, and going ahead clears the outline.
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aSneakUsePreviewsThenAssembles(GameTestHelper helper) {
        BlockPos pos = new BlockPos(117_800, 200, 3_000);
        BlockPos lone = pos.east(6);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        space.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, true);
        helper.runAfterDelay(5, () -> {
            clearArea(server, space, pos);
            hull(server, space, pos);
            command(server, space, pos, "setblock " + lone.getX() + " " + lone.getY() + " " + lone.getZ() + " void_reclaimer:station_core[facing=north]");
            StationCoreBlockEntity core = (StationCoreBlockEntity) space.getBlockEntity(pos);
            StationCoreBlockEntity other = (StationCoreBlockEntity) space.getBlockEntity(lone);
            core.setStationName("TwoStep");
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 3, pos.getZ() - 2.5);
            try {
                TestPlayers.Recorder sent = TestPlayers.record(player, StationPreviewPayload.TYPE);
                long now = space.getGameTime();
                helper.assertTrue(StationAssembly.use(core, player) == null && core.ship() == null, "the first use did more than preview");
                helper.assertTrue(sent.count(StationPreviewPayload.class) == 1 && sent.lastSent(StationPreviewPayload.class) instanceof StationPreviewPayload outline && outline.cells().size() == 4
                        && outline.problems().isEmpty() && !outline.setDown(), "the outline sent: " + sent);
                helper.assertTrue(PreviewArming.SERVER.armed(player.getUUID(), core.id(), false, now), "the preview did not arm");

                helper.assertTrue(StationAssembly.use(other, player) == null, "a lone core went ahead");
                helper.assertTrue(!PreviewArming.SERVER.armed(player.getUUID(), core.id(), false, now), "the first preview survived a use on another heart");
                helper.assertTrue(!PreviewArming.SERVER.armed(player.getUUID(), other.id(), false, now), "a failed preview armed");
                helper.assertTrue(StationAssembly.use(other, player) == null, "a failed preview went ahead on the second use");

                // A set-down preview armed on a core that sits in the world (it was set down in between) only previews again.
                PreviewArming.SERVER.arm(player.getUUID(), core.id(), true, now);
                helper.assertTrue(StationAssembly.use(core, player) == null && core.ship() == null, "a preview of the other job went ahead");
                PreviewArming.SERVER.forget(player.getUUID());

                PreviewArming.SERVER.arm(player.getUUID(), core.id(), false, now - PreviewArming.TICKS - 1);
                helper.assertTrue(StationAssembly.use(core, player) == null && core.ship() == null, "a run-out preview went ahead");
                helper.assertTrue(StationAssembly.use(core, player) == StationAssembly.Result.ASSEMBLED, "the second use did not assemble");
                helper.assertTrue(sent.lastSent(StationPreviewPayload.class) instanceof StationPreviewPayload last && last.clears(), "going ahead left the outline: " + sent);
                helper.assertTrue(!PreviewArming.SERVER.armed(player.getUUID(), core.id(), false, space.getGameTime()), "still armed after going ahead");

                // The words for a landing in the way name how many and where the nearest is, from where the player looks.
                StationAssembly.Check blocked = new StationAssembly.Check(true, StationAssembly.Result.BLOCKED, 4, 50, List.of(pos),
                        List.of(pos.below(4), pos.below(9)), 0.0);
                String words = StationAssembly.preview(core, blocked, Vec3.atCenterOf(pos), 0f, 320).getString();
                helper.assertTrue(words.contains("2 blocks are in the way") && words.contains("4 blocks below you"), "the words: " + words);
                command(server, space, pos, "sable remove @e[name=TwoStep,limit=1]");
                helper.succeed();
            } finally {
                TestPlayers.stopRecording(player);
                TestPlayers.remove(player);
                PreviewArming.SERVER.forget(player.getUUID());
            }
        });
    }

    /**
     * A busy Fabricator lifted into a station and set down again keeps its queue and output, and drops nothing. Sable copies a block, then
     * removes the old one: a block that drops its items when removed would make them twice ({@code FabricatorBlockEntity}, Clearable).
     * What it holds is counted as two per plank its jobs took and one per stick in its output, which a stick job finishing leaves the same.
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aFabricatorAboardAStationKeepsItsItemsOnce(GameTestHelper helper) {
        BlockPos pos = new BlockPos(272_000, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        space.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, true);
        helper.runAfterDelay(5, () -> {
            clearArea(server, space, pos);
            hull(server, space, pos);
            BlockPos at = pos.south(4);
            space.setBlock(at, com.voidreclaimer.registry.ModBlocks.FABRICATOR.get().defaultBlockState(), 3);
            var fabricator = (com.voidreclaimer.fabricator.FabricatorBlockEntity) space.getBlockEntity(at);
            var player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 6, pos.getZ() + 0.5);
            player.getInventory().add(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.OAK_PLANKS, 4));
            var stick = net.minecraft.resources.ResourceLocation.withDefaultNamespace("stick");
            for (int i = 0; i < 2; i++) {
                var queued = com.voidreclaimer.fabricator.Fabricator.queue(player, fabricator, stick);
                helper.assertTrue(queued == com.voidreclaimer.fabricator.FabricatorRules.Result.QUEUED, "stick job " + i + ": " + queued);
            }
            fabricator.output().setStackInSlot(0, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.STICK, 7));
            int worth = worth(fabricator);
            StationCoreBlockEntity core = (StationCoreBlockEntity) space.getBlockEntity(pos);
            core.setStationName("Workshop");
            helper.assertTrue(StationAssembly.assemble(core) == StationAssembly.Result.ASSEMBLED, "assembly failed");
            helper.runAfterDelay(5, () -> {
                helper.assertTrue(drops(space, pos) == 0, "lifting it dropped " + drops(space, pos) + " items");
                var aboard = fabricatorOf(space, "Workshop");
                helper.assertTrue(aboard != null && worth(aboard) == worth, "aboard it holds " + (aboard == null ? "nothing" : worth(aboard)) + ", want " + worth);
                BlockPos plot = aboard.getBlockPos();
                helper.assertTrue(StationAssembly.disassemble(coreOf(space, "Workshop")) == StationAssembly.Result.DISASSEMBLED, "setting down failed");
                helper.runAfterDelay(5, () -> {
                    helper.assertTrue(drops(space, pos) == 0 && drops(space, plot) == 0,
                            "setting it down dropped " + drops(space, pos) + " items here and " + drops(space, plot) + " in the plot");
                    com.voidreclaimer.fabricator.FabricatorBlockEntity down = null;
                    for (BlockPos p : BlockPos.betweenClosed(pos.offset(-6, -6, -6), pos.offset(6, 6, 10))) {
                        if (space.getBlockEntity(p) instanceof com.voidreclaimer.fabricator.FabricatorBlockEntity found) {
                            down = found;
                        }
                    }
                    helper.assertTrue(down != null && worth(down) == worth, "set down it holds " + (down == null ? "nothing" : worth(down)) + ", want " + worth);
                    TestPlayers.remove(player);
                    down.clearContent();
                    clearArea(server, space, pos);
                    helper.succeed();
                });
            });
        });
    }

    /** A block that holds items, where it sits on the test station (from the core), and its item slots. */
    private record Holder(String name, java.util.function.Supplier<net.minecraft.world.level.block.Block> block, BlockPos offset,
                          java.util.function.Function<net.minecraft.world.level.block.entity.BlockEntity, net.neoforged.neoforge.items.IItemHandlerModifiable> slots) {}

    private static final List<Holder> HOLDERS = List.of(
            new Holder("station core", com.voidreclaimer.registry.ModBlocks.STATION_CORE::get, BlockPos.ZERO,
                    be -> new net.neoforged.neoforge.items.wrapper.InvWrapper((net.minecraft.world.Container) be)),
            new Holder("station anchor", com.voidreclaimer.registry.ModBlocks.STATION_ANCHOR::get, new BlockPos(0, 1, 3),
                    be -> ((com.voidreclaimer.station.StationAnchorBlockEntity) be).chest()),
            new Holder("fabricator", com.voidreclaimer.registry.ModBlocks.FABRICATOR::get, new BlockPos(0, 0, 4),
                    be -> ((com.voidreclaimer.fabricator.FabricatorBlockEntity) be).output()),
            new Holder("payload chamber", com.voidreclaimer.registry.ModBlocks.PAYLOAD_CHAMBER::get, new BlockPos(1, 0, 1),
                    be -> ((com.voidreclaimer.machine.PayloadChamberBlockEntity) be).inventory()),
            new Holder("probe launcher", com.voidreclaimer.registry.ModBlocks.PROBE_LAUNCHER::get, new BlockPos(-1, 0, 1),
                    be -> ((com.voidreclaimer.probe.ProbeLauncherBlockEntity) be).coils()),
            new Holder("data monolith", com.voidreclaimer.registry.ModBlocks.DATA_MONOLITH::get, new BlockPos(1, 0, 2),
                    be -> ((com.voidreclaimer.monolith.MonolithBlockEntity) be).tributes()),
            new Holder("launch controller", com.voidreclaimer.registry.ModBlocks.LAUNCH_CONTROLLER::get, new BlockPos(-1, 0, 2),
                    be -> ((com.voidreclaimer.launch.LaunchControllerBlockEntity) be).inventory()),
            new Holder("terraforming spire", com.voidreclaimer.registry.ModBlocks.TERRAFORMING_SPIRE::get, new BlockPos(1, 0, 3),
                    be -> ((com.voidreclaimer.terraform.SpireBlockEntity) be).catalyst()),
            new Holder("relic locker", com.voidreclaimer.registry.ModBlocks.RELIC_LOCKER::get, new BlockPos(-1, 0, 3),
                    be -> new net.neoforged.neoforge.items.wrapper.InvWrapper((net.minecraft.world.Container) be)),
            new Holder("cargo railgun", com.voidreclaimer.registry.ModBlocks.CARGO_RAILGUN::get, new BlockPos(0, 1, 1),
                    be -> new net.neoforged.neoforge.items.wrapper.InvWrapper(((com.voidreclaimer.railgun.RailgunEnd) be).crate())),
            new Holder("railgun catcher", com.voidreclaimer.registry.ModBlocks.RAILGUN_CATCHER::get, new BlockPos(0, 1, 2),
                    be -> new net.neoforged.neoforge.items.wrapper.InvWrapper(((com.voidreclaimer.railgun.RailgunEnd) be).crate())),
            new Holder("spinner", com.voidreclaimer.registry.ModBlocks.SPINNER::get, new BlockPos(1, 0, 4),
                    be -> ((com.voidreclaimer.machine.HoldsItems) be).inventory()),
            new Holder("cloud siphon", com.voidreclaimer.registry.ModBlocks.CLOUD_SIPHON::get, new BlockPos(-1, 0, 4),
                    be -> ((com.voidreclaimer.machine.HoldsItems) be).inventory()),
            new Holder("steam turbine", com.voidreclaimer.registry.ModBlocks.STEAM_TURBINE::get, new BlockPos(0, 0, 5),
                    be -> ((com.voidreclaimer.machine.HoldsItems) be).inventory()),
            new Holder("blueprint printer", com.voidreclaimer.registry.ModBlocks.BLUEPRINT_PRINTER::get, new BlockPos(0, 1, 4),
                    be -> ((com.voidreclaimer.blueprint.BlueprintPrinterBlockEntity) be).slot()),
            new Holder("table", com.voidreclaimer.registry.ModBlocks.TABLE::get, new BlockPos(0, 1, 5), be -> ((com.voidreclaimer.hull.TableBlockEntity) be).slot()),
            new Holder("wall shelf", com.voidreclaimer.registry.ModBlocks.WALL_SHELF::get, new BlockPos(1, 1, 4), be -> ((com.voidreclaimer.hull.ShelfBlockEntity) be).slots()),
            new Holder("crew locker", com.voidreclaimer.registry.ModBlocks.CREW_LOCKER::get, new BlockPos(1, 1, 1), be -> new net.neoforged.neoforge.items.wrapper.InvWrapper((net.minecraft.world.Container) be)),
            new Holder("medicine cabinet", com.voidreclaimer.registry.ModBlocks.MEDICINE_CABINET::get, new BlockPos(1, 1, 2), be -> new net.neoforged.neoforge.items.wrapper.InvWrapper((net.minecraft.world.Container) be)),
            new Holder("parts shelf", com.voidreclaimer.registry.ModBlocks.PARTS_SHELF::get, new BlockPos(-1, 1, 1), be -> new net.neoforged.neoforge.items.wrapper.InvWrapper((net.minecraft.world.Container) be)),
            new Holder("cargo crate", com.voidreclaimer.registry.ModBlocks.CARGO_CRATE::get, new BlockPos(1, 1, 3), be -> new net.neoforged.neoforge.items.wrapper.InvWrapper((net.minecraft.world.Container) be)),
            new Holder("matter extractor", com.voidreclaimer.registry.ModBlocks.MATTER_EXTRACTOR::get, new BlockPos(1, 0, 5),
                    be -> ((com.voidreclaimer.machine.HoldsItems) be).inventory()),
            // Its first slots are its pads, which hold one thing each: the output after them holds a stack.
            new Holder("powered press", com.voidreclaimer.registry.ModBlocks.POWERED_PRESS::get, new BlockPos(-1, 1, 4),
                    be -> new net.neoforged.neoforge.items.wrapper.RangedWrapper(((com.voidreclaimer.machine.HoldsItems) be).inventory(), 4, 12)),
            new Holder("recycler", com.voidreclaimer.registry.ModBlocks.RECYCLER::get, new BlockPos(-1, 1, 5), be -> ((com.voidreclaimer.machine.HoldsItems) be).inventory()),
            new Holder("heater", com.voidreclaimer.registry.ModBlocks.HEATER::get, new BlockPos(-1, 0, 5),
                    be -> ((com.voidreclaimer.machine.HeaterBlockEntity) be).fuel()));

    /**
     * Every block of ours that drops its items when broken keeps them once, aboard a station and set down again: Sable copies a block and
     * then removes the old one, so each must be Clearable, or its items come twice. A new block that holds items belongs in HOLDERS. Each
     * that keeps stacks it can't read ({@code KeepsUnread}) is given a gone mod's item to keep too, which goes there and back with it
     * (n1201a-x-machine-unread's review).
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void everyBlockThatHoldsItemsKeepsThemOnceAboardAStation(GameTestHelper helper) {
        BlockPos pos = new BlockPos(272_400, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        space.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, true);
        helper.runAfterDelay(5, () -> {
            clearArea(server, space, pos);
            // The world's railgun flights outlive a run: a spill an earlier, failed run sent off would count here. Only this test sends nuggets.
            for (var flight : com.voidreclaimer.railgun.RailgunFlights.of(space)) {
                if (nuggetsIn(space, flight) > 0) {
                    com.voidreclaimer.railgun.RailgunFlights.forget(space, flight.id());
                }
            }
            hull(server, space, pos);
            List<String> planted = new java.util.ArrayList<>();
            for (Holder holder : HOLDERS) {
                if (!holder.offset().equals(BlockPos.ZERO)) {
                    space.setBlock(pos.offset(holder.offset()), holder.block().get().defaultBlockState(), 3);
                }
                var slots = holder.slots().apply(space.getBlockEntity(pos.offset(holder.offset())));
                // The Core's go in its last slot, the 512th: past what a plain container's save holds, so it is saved in the Core's own list.
                slots.setStackInSlot(holder.offset().equals(BlockPos.ZERO) ? slots.getSlots() - 1 : 0,
                        new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_NUGGET, 5));
                if (keeps(space.getBlockEntity(pos.offset(holder.offset()))) instanceof com.voidreclaimer.registry.KeepsUnread keeps) {
                    net.minecraft.nbt.CompoundTag gone = KeptItemsGameTests.gone("gone_mod:part");
                    gone.putInt("Slot", 1);
                    keeps.keptLists().get(0).keep().accept(List.of(gone));
                    planted.add(holder.name() + "=1");
                }
            }
            StationCoreBlockEntity core = (StationCoreBlockEntity) space.getBlockEntity(pos);
            core.setStationName("Holders");
            helper.assertTrue(StationAssembly.assemble(core) == StationAssembly.Result.ASSEMBLED, "assembly failed");
            helper.runAfterDelay(5, () -> {
                List<BlockPos> aboard = new java.util.ArrayList<>();
                for (var ship : dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(space).getAllSubLevels()) {
                    if (!ship.isRemoved() && "Holders".equals(ship.getName())) {
                        com.voidreclaimer.ship.Ships.blocksOf(space, ship).forEach(p -> aboard.add(p.immutable()));
                    }
                }
                helper.assertTrue(!aboard.isEmpty(), "no station named Holders");
                String lifted = held(space, aboard);
                BlockPos plot = aboard.get(0);
                helper.assertTrue(nuggetsAround(space, pos) == 0, "lifting it dropped " + nuggetsAround(space, pos) + " nuggets; aboard: " + lifted);
                helper.assertTrue(lifted.equals(allFive()), "aboard, the blocks hold " + lifted);
                String keptAboard = kept(space, aboard);
                helper.assertTrue(keptAboard.equals(String.join(", ", planted)), "aboard, the blocks keep " + keptAboard);
                helper.assertTrue(StationAssembly.disassemble(coreOf(space, "Holders")) == StationAssembly.Result.DISASSEMBLED, "setting down failed");
                helper.runAfterDelay(5, () -> {
                    List<BlockPos> around = new java.util.ArrayList<>();
                    BlockPos.betweenClosed(pos.offset(-8, -8, -8), pos.offset(8, 8, 12)).forEach(p -> around.add(p.immutable()));
                    String down = held(space, around);
                    helper.assertTrue(nuggetsAround(space, pos) == 0 && nuggetsAround(space, plot) == 0,
                            "setting it down dropped " + nuggetsAround(space, pos) + " nuggets here and " + nuggetsAround(space, plot) + " in the plot");
                    helper.assertTrue(down.equals(allFive()), "set down, the blocks hold " + down);
                    String keptDown = kept(space, around);
                    helper.assertTrue(keptDown.equals(String.join(", ", planted)), "set down, the blocks keep " + keptDown);
                    for (BlockPos p : around) {
                        if (space.getBlockEntity(p) instanceof net.minecraft.world.Clearable clearable) {
                            clearable.clearContent();
                        }
                    }
                    clearArea(server, space, pos);
                    helper.succeed();
                });
            });
        });
    }

    /**
     * Sunlight reaches our sunlight blocks aboard a station: a block on a ship sits in its plot, so its sky light is read there, not
     * where the ship shows it. A Solar Panel and a Solar Tracker on an open deck must still see the sun once lifted, the panel must
     * fill and feed a Charging Pad beside it, and the tracker must turn. Then the ship is turned: the panel makes energy by how much
     * its top faces the sky (half at 60 degrees, none on its side or upside down) while the tracker, which tracks the sun, keeps
     * turning (the owner's answers of 2026-11-08). The light numbers go to the log.
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void sunlightReachesPanelsAndTrackersAboardAStation(GameTestHelper helper) {
        BlockPos pos = new BlockPos(273_600, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        space.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, true);
        helper.runAfterDelay(5, () -> {
            clearArea(server, space, pos);
            hull(server, space, pos);
            space.setBlock(pos.offset(1, 0, 1), com.voidreclaimer.registry.ModBlocks.SOLAR_PANEL.get().defaultBlockState(), 3);
            space.setBlock(pos.offset(1, 0, 2), com.voidreclaimer.registry.ModBlocks.CHARGING_PAD.get().defaultBlockState(), 3);
            space.setBlock(pos.offset(-1, 0, 1), com.voidreclaimer.registry.ModBlocks.SOLAR_TRACKER.get().defaultBlockState(), 3);
            int panelBefore = com.voidreclaimer.core.BackupCoreBlockEntity.skyLight(space, pos.offset(1, 0, 1));
            int trackerBefore = com.voidreclaimer.core.BackupCoreBlockEntity.skyLight(space, pos.offset(-1, 0, 1));
            StationCoreBlockEntity core = (StationCoreBlockEntity) space.getBlockEntity(pos);
            core.setStationName("Sunlit");
            helper.assertTrue(StationAssembly.assemble(core) == StationAssembly.Result.ASSEMBLED, "assembly failed");
            helper.runAfterDelay(45, () -> {
                com.voidreclaimer.machine.SolarPanelBlockEntity panel = null;
                com.voidreclaimer.machine.SolarTrackerBlockEntity tracker = null;
                com.voidreclaimer.helper.ChargingPadBlockEntity pad = null;
                for (var ship : dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(space).getAllSubLevels()) {
                    if (!ship.isRemoved() && "Sunlit".equals(ship.getName())) {
                        for (BlockPos p : com.voidreclaimer.ship.Ships.blocksOf(space, ship)) {
                            var be = space.getBlockEntity(p);
                            if (be instanceof com.voidreclaimer.machine.SolarPanelBlockEntity found) {
                                panel = found;
                            } else if (be instanceof com.voidreclaimer.machine.SolarTrackerBlockEntity found) {
                                tracker = found;
                            } else if (be instanceof com.voidreclaimer.helper.ChargingPadBlockEntity found) {
                                pad = found;
                            }
                        }
                    }
                }
                helper.assertTrue(panel != null && tracker != null && pad != null, "the panel, tracker or pad is not aboard Sunlit");
                tracker.refresh();
                com.voidreclaimer.VoidReclaimer.LOGGER.info("Sunlight aboard: panel {} -> {} at {}, tracker {} -> {} at {}, pad holds {}",
                        panelBefore, panel.light(), panel.getBlockPos(), trackerBefore, tracker.light(), tracker.getBlockPos(), pad.storedEnergy());
                helper.assertTrue(panelBefore > 0 && trackerBefore > 0, "no sun on the deck before lifting: " + panelBefore + ", " + trackerBefore);
                helper.assertTrue(panel.light() > 0 && panel.generation() > 0, "a panel aboard sees light " + panel.light());
                helper.assertTrue(pad.storedEnergy() > 0, "the panel aboard fed the pad nothing");
                helper.assertTrue(tracker.light() > 0 && tracker.getGeneratedSpeed() > 0, "a tracker aboard sees light " + tracker.light());
                helper.assertTrue(Math.abs(panel.facing() - 1f) < 1e-3, "a level ship's panel faces the sky by " + panel.facing());
                var ship = com.voidreclaimer.ship.Ships.shipAt(space, panel.getBlockPos());
                turnAndCheck(helper, server, space, pos, ship, panel, tracker, List.of(Math.PI / 3, Math.PI / 2, Math.PI), 0);
            });
        });
    }

    /**
     * A ship's hull shades the world below it: a ship's blocks sit in its plot, so the world's sky light under it stays open, and the
     * Solar Panel, the Solar Tracker and a Backup Core's sunlight charging ask for a hull overhead as well (the owner's answers of
     * 2026-11-08). Under a stone ship all three stop; once it has moved off they work again.
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aShipOverheadShadesPanelsAndTrackers(GameTestHelper helper) {
        BlockPos pos = new BlockPos(274_000, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        space.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, true);
        BlockPos roof = pos.offset(1, 6, 0);
        helper.runAfterDelay(5, () -> {
            AeronauticsGameTests.clearArea(server, space, pos);
            space.setBlock(pos, com.voidreclaimer.registry.ModBlocks.SOLAR_PANEL.get().defaultBlockState(), 3);
            space.setBlock(pos.east(2), com.voidreclaimer.registry.ModBlocks.SOLAR_TRACKER.get().defaultBlockState(), 3);
            var panel = (com.voidreclaimer.machine.SolarPanelBlockEntity) space.getBlockEntity(pos);
            var tracker = (com.voidreclaimer.machine.SolarTrackerBlockEntity) space.getBlockEntity(pos.east(2));
            space.setBlock(pos.south(2), com.voidreclaimer.registry.ModBlocks.BACKUP_CORE.get().defaultBlockState(), 3);
            var core = (com.voidreclaimer.core.BackupCoreBlockEntity) space.getBlockEntity(pos.south(2));
            core.setCharges(0);
            AeronauticsGameTests.command(server, space, pos, "fill " + (roof.getX() - 2) + " " + roof.getY() + " " + (roof.getZ() - 2) + " "
                    + (roof.getX() + 2) + " " + roof.getY() + " " + (roof.getZ() + 2) + " minecraft:stone");
            helper.runAfterDelay(2, () -> {
                AeronauticsGameTests.command(server, space, pos, "sable assemble connected " + roof.getX() + " " + roof.getY() + " " + roof.getZ());
                AeronauticsGameTests.nameShip(server, space, roof);
                // The core adds its sunlight once every 20 ticks, and stood open to the sky for the ticks before the roof was a ship:
                // what it gained then is not the ship's doing. Under the ship it gains nothing more, over two of its updates at least.
                float before = core.sunFraction();
                helper.runAfterDelay(45, () -> {
                    panel.refresh();
                    tracker.refresh();
                    int open = com.voidreclaimer.core.BackupCoreBlockEntity.skyLight(space, pos);
                    com.voidreclaimer.VoidReclaimer.LOGGER.info("Under a ship: world sky light {}, panel {}, tracker {}", open, panel.light(), tracker.light());
                    helper.assertTrue(open > 0, "the world's light under the ship is shut (" + open + "), so this test proves nothing");
                    helper.assertTrue(panel.light() == 0 && panel.generation() == 0, "a panel under a ship sees light " + panel.light());
                    helper.assertTrue(tracker.light() == 0 && tracker.getGeneratedSpeed() == 0f, "a tracker under a ship sees light " + tracker.light());
                    helper.assertTrue(core.sunFraction() == before, "a Backup Core under a ship charged from " + before + " to " + core.sunFraction());
                    dev.ryanhcode.sable.sublevel.ServerSubLevel ship = null;
                    for (var each : dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(space).getAllSubLevels()) {
                        if (!each.isRemoved() && ("vr_test_" + roof.getX()).equals(each.getName())) {
                            ship = each;
                        }
                    }
                    helper.assertTrue(ship != null, "the roof ship is gone");
                    var away = new org.joml.Vector3d(ship.logicalPose().position()).add(0, 0, 40);
                    dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(ship).teleport(away, new org.joml.Quaterniond());
                    helper.runAfterDelay(45, () -> {
                        panel.refresh();
                        tracker.refresh();
                        boolean lit = panel.light() > 0 && panel.generation() > 0 && tracker.light() > 0 && tracker.getGeneratedSpeed() > 0
                                && core.sunFraction() > before;
                        String seen = "panel " + panel.light() + ", tracker " + tracker.light() + ", core charged to " + core.sunFraction();
                        AeronauticsGameTests.removeShip(server, space, roof);
                        AeronauticsGameTests.clearArea(server, space, pos);
                        helper.assertTrue(lit, "with the ship moved off, the sun is still shut out: " + seen);
                        helper.succeed();
                    });
                });
            });
        });
    }

    /**
     * A block of the world's own between a panel and a hull does not hide the hull: under a glass roof the world's sky light stays
     * open, the look for a hull goes on past the glass ({@code Ships.hullOverhead}), and the stone ship above shades the panel as it
     * does over open space. Before, the ray stopped at the glass and the panel under a ship worked on.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aShipOverAGlassRoofStillShadesAPanel(GameTestHelper helper) {
        BlockPos pos = new BlockPos(282_000, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        space.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, true);
        BlockPos roof = pos.offset(0, 6, 0);
        helper.runAfterDelay(5, () -> {
            AeronauticsGameTests.clearArea(server, space, pos);
            space.setBlock(pos, com.voidreclaimer.registry.ModBlocks.SOLAR_PANEL.get().defaultBlockState(), 3);
            space.setBlock(pos.above(3), net.minecraft.world.level.block.Blocks.GLASS.defaultBlockState(), 3);
            var panel = (com.voidreclaimer.machine.SolarPanelBlockEntity) space.getBlockEntity(pos);
            helper.runAfterDelay(10, () -> {
                panel.refresh();
                int underGlass = panel.light();
                helper.assertTrue(underGlass > 0, "a panel under a lone pane of the world's glass sees no light, so this test proves nothing");
                AeronauticsGameTests.command(server, space, pos, "fill " + (roof.getX() - 2) + " " + roof.getY() + " " + (roof.getZ() - 2) + " "
                        + (roof.getX() + 2) + " " + roof.getY() + " " + (roof.getZ() + 2) + " minecraft:stone");
                helper.runAfterDelay(2, () -> {
                    AeronauticsGameTests.command(server, space, pos, "sable assemble connected " + roof.getX() + " " + roof.getY() + " " + roof.getZ());
                    AeronauticsGameTests.nameShip(server, space, roof);
                    helper.runAfterDelay(20, () -> {
                        panel.refresh();
                        int open = com.voidreclaimer.core.BackupCoreBlockEntity.skyLight(space, pos);
                        int seen = panel.light();
                        AeronauticsGameTests.removeShip(server, space, roof);
                        AeronauticsGameTests.clearArea(server, space, pos);
                        helper.assertTrue(open > 0, "the world's light under the glass and the ship is shut (" + open + "), so this test proves nothing");
                        helper.assertTrue(seen == 0, "a panel under the world's glass and a ship over it sees light " + seen + " (" + underGlass + " before the ship)");
                        helper.succeed();
                    });
                });
            });
        });
    }

    /**
     * A ship's own glass under its own deck does not read as open sky: the look for a hull goes on past the ship's glass, from where the
     * ray leaves it ({@code Ships.hullOverhead}), to the stone deck over it, level and turned (fixed 2026-11-28: the look ended at the
     * glass, so a panel under a ship glazed underneath worked on). A ship of glass alone still lets the sun through.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aShipsOwnGlassUnderItsDeckStillShadesAPanel(GameTestHelper helper) {
        BlockPos pos = new BlockPos(283_000, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        space.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, true);
        BlockPos glass = pos.offset(0, 6, 0);
        BlockPos lone = pos.offset(8, 6, 0);
        helper.runAfterDelay(5, () -> {
            AeronauticsGameTests.clearArea(server, space, pos);
            space.setBlock(pos, com.voidreclaimer.registry.ModBlocks.SOLAR_PANEL.get().defaultBlockState(), 3);
            AeronauticsGameTests.command(server, space, pos, "fill " + (glass.getX() - 2) + " " + glass.getY() + " " + (glass.getZ() - 2) + " "
                    + (glass.getX() + 2) + " " + glass.getY() + " " + (glass.getZ() + 2) + " minecraft:glass");
            AeronauticsGameTests.command(server, space, pos, "fill " + (glass.getX() - 2) + " " + (glass.getY() + 1) + " " + (glass.getZ() - 2) + " "
                    + (glass.getX() + 2) + " " + (glass.getY() + 1) + " " + (glass.getZ() + 2) + " minecraft:stone");
            AeronauticsGameTests.command(server, space, pos, "fill " + (lone.getX() - 1) + " " + lone.getY() + " " + (lone.getZ() - 1) + " "
                    + (lone.getX() + 1) + " " + lone.getY() + " " + (lone.getZ() + 1) + " minecraft:glass");
            helper.runAfterDelay(2, () -> {
                AeronauticsGameTests.command(server, space, pos, "sable assemble connected " + glass.getX() + " " + glass.getY() + " " + glass.getZ());
                AeronauticsGameTests.nameShip(server, space, glass);
                AeronauticsGameTests.command(server, space, pos, "sable assemble connected " + lone.getX() + " " + lone.getY() + " " + lone.getZ());
                AeronauticsGameTests.nameShip(server, space, lone);
                helper.runAfterDelay(20, () -> {
                    var panel = (com.voidreclaimer.machine.SolarPanelBlockEntity) space.getBlockEntity(pos);
                    panel.refresh();
                    int seen = panel.light();
                    Vec3 under = Vec3.atCenterOf(pos).add(0.0, 0.6, 0.0);
                    boolean shaded = com.voidreclaimer.ship.Ships.hullOverhead(space, under);
                    boolean glassOnly = com.voidreclaimer.ship.Ships.hullOverhead(space, Vec3.atCenterOf(lone.below(6)).add(0.0, 0.6, 0.0));
                    var ship = AeronauticsGameTests.shipNamed(space, glass);
                    dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(ship)
                            .teleport(new org.joml.Vector3d(ship.logicalPose().position()), new org.joml.Quaterniond().rotateX(Math.toRadians(20)));
                    helper.runAfterDelay(5, () -> {
                        boolean turned = com.voidreclaimer.ship.Ships.hullOverhead(space, under);
                        AeronauticsGameTests.removeShip(server, space, glass);
                        AeronauticsGameTests.removeShip(server, space, lone);
                        AeronauticsGameTests.clearArea(server, space, pos);
                        helper.assertTrue(!glassOnly, "a ship of glass alone read as a hull");
                        helper.assertTrue(shaded && seen == 0, "a panel under a ship's own glass and its stone deck reads open sky: hull " + shaded + ", light " + seen);
                        helper.assertTrue(turned, "the ship turned 20 degrees: its glass under its deck reads as open sky");
                        helper.succeed();
                    });
                });
            });
        });
    }

    /**
     * The look for a hull walks through up to sixteen of one ship's glass blocks in a row, and more count as its hull
     * ({@code Ships.SHIP_GLASS_STEPS}, L108, read from the code until 2026-11-30): under a ship of glass alone, a column sixteen panes
     * tall lets the sun through, and the column beside it, seventeen tall, shades the block under it.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aLookWalksThroughSixteenOfAShipsGlassAndNoMore(GameTestHelper helper) {
        BlockPos pos = new BlockPos(291_000, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        space.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, true);
        BlockPos base = pos.above(4);
        BlockPos top = base.above(16);
        Vec3 underSixteen = new Vec3(pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5);
        Vec3 underSeventeen = underSixteen.add(1.0, 0.0, 0.0);
        helper.runAfterDelay(5, () -> {
            AeronauticsGameTests.clearArea(server, space, pos);
            AeronauticsGameTests.clearArea(server, space, top);
            AeronauticsGameTests.command(server, space, pos, "fill " + base.getX() + " " + base.getY() + " " + base.getZ() + " "
                    + base.getX() + " " + (base.getY() + 15) + " " + base.getZ() + " minecraft:glass");
            AeronauticsGameTests.command(server, space, pos, "fill " + (base.getX() + 1) + " " + base.getY() + " " + base.getZ() + " "
                    + (base.getX() + 1) + " " + top.getY() + " " + base.getZ() + " minecraft:glass");
            helper.runAfterDelay(2, () -> {
                AeronauticsGameTests.command(server, space, pos, "sable assemble connected " + base.getX() + " " + base.getY() + " " + base.getZ());
                AeronauticsGameTests.nameShip(server, space, base);
                helper.runAfterDelay(20, () -> {
                    boolean sixteen = com.voidreclaimer.ship.Ships.hullOverhead(space, underSixteen);
                    boolean seventeen = com.voidreclaimer.ship.Ships.hullOverhead(space, underSeventeen);
                    boolean assembled = AeronauticsGameTests.shipNamed(space, base) != null;
                    AeronauticsGameTests.removeShip(server, space, base);
                    AeronauticsGameTests.clearArea(server, space, pos);
                    AeronauticsGameTests.clearArea(server, space, top);
                    helper.assertTrue(assembled, "the two columns of glass did not become a ship, so this test proves nothing");
                    helper.assertTrue(!sixteen, "a column of sixteen of a ship's glass blocks reads as its hull: the look walks through fewer than sixteen");
                    helper.assertTrue(seventeen, "a column of seventeen of a ship's glass blocks lets the sun through: the look walks through more than sixteen");
                    helper.succeed();
                });
            });
        });
    }

    /**
     * The look for a hull goes past up to eight of the world's own blocks, as {@code Ships.HULL_LOOK_PASSES} and the design doc say
     * (L108): a stone ship over eight panes of the world's glass shades the block under them, and over nine reads as open sky. Before
     * (fixed 2026-11-30) the look stopped after the eighth block, so a hull over exactly eight read as open sky. The panes stand one
     * block apart; {@link #stackedBlocksOfTheWorldEachCountTowardsTheEight} stacks them.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aShipOverEightOfTheWorldsBlocksStillShadesAPanel(GameTestHelper helper) {
        BlockPos pos = new BlockPos(288_000, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        space.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, true);
        BlockPos roof = pos.offset(0, 21, 0);
        Vec3 from = new Vec3(pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5);
        helper.runAfterDelay(5, () -> {
            AeronauticsGameTests.clearArea(server, space, pos);
            AeronauticsGameTests.clearArea(server, space, roof);
            AeronauticsGameTests.command(server, space, pos, "fill " + (roof.getX() - 2) + " " + roof.getY() + " " + (roof.getZ() - 2) + " "
                    + (roof.getX() + 2) + " " + roof.getY() + " " + (roof.getZ() + 2) + " minecraft:stone");
            helper.runAfterDelay(2, () -> {
                AeronauticsGameTests.command(server, space, pos, "sable assemble connected " + roof.getX() + " " + roof.getY() + " " + roof.getZ());
                AeronauticsGameTests.nameShip(server, space, roof);
                helper.runAfterDelay(20, () -> {
                    boolean bare = com.voidreclaimer.ship.Ships.hullOverhead(space, from);
                    for (int pane = 1; pane <= 8; pane++) {
                        space.setBlock(pos.above(2 * pane), net.minecraft.world.level.block.Blocks.GLASS.defaultBlockState(), 3);
                    }
                    boolean overEight = com.voidreclaimer.ship.Ships.hullOverhead(space, from);
                    space.setBlock(pos.above(18), net.minecraft.world.level.block.Blocks.GLASS.defaultBlockState(), 3);
                    boolean overNine = com.voidreclaimer.ship.Ships.hullOverhead(space, from);
                    AeronauticsGameTests.removeShip(server, space, roof);
                    AeronauticsGameTests.clearArea(server, space, pos);
                    AeronauticsGameTests.clearArea(server, space, roof);
                    helper.assertTrue(bare, "the stone ship with nothing under it does not shade, so this test proves nothing");
                    helper.assertTrue(overEight, "a stone ship over eight of the world's glass blocks reads as open sky");
                    helper.assertTrue(!overNine, "a stone ship over nine of the world's glass blocks still shades: the look goes past more than eight");
                    helper.succeed();
                });
            });
        });
    }

    /**
     * Each of the world's blocks stacked one on another counts towards the eight the look for a hull goes past (L108): a stone ship over
     * eight panes of glass stacked straight on the block under the look shades it, and over nine reads as open sky. Before (fixed
     * 2026-11-30) the long look's clip, which tests its start nudged nearly two blocks on in deep space, missed the block it started in,
     * so it met only every other pane, and a hull over nine stacked panes still shaded.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void stackedBlocksOfTheWorldEachCountTowardsTheEight(GameTestHelper helper) {
        BlockPos pos = new BlockPos(289_000, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        space.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, true);
        BlockPos roof = pos.offset(0, 21, 0);
        Vec3 from = new Vec3(pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5);
        helper.runAfterDelay(5, () -> {
            AeronauticsGameTests.clearArea(server, space, pos);
            AeronauticsGameTests.clearArea(server, space, roof);
            AeronauticsGameTests.command(server, space, pos, "fill " + (roof.getX() - 2) + " " + roof.getY() + " " + (roof.getZ() - 2) + " "
                    + (roof.getX() + 2) + " " + roof.getY() + " " + (roof.getZ() + 2) + " minecraft:stone");
            helper.runAfterDelay(2, () -> {
                AeronauticsGameTests.command(server, space, pos, "sable assemble connected " + roof.getX() + " " + roof.getY() + " " + roof.getZ());
                AeronauticsGameTests.nameShip(server, space, roof);
                helper.runAfterDelay(20, () -> {
                    boolean bare = com.voidreclaimer.ship.Ships.hullOverhead(space, from);
                    for (int pane = 1; pane <= 8; pane++) {
                        space.setBlock(pos.above(pane), net.minecraft.world.level.block.Blocks.GLASS.defaultBlockState(), 3);
                    }
                    boolean overEight = com.voidreclaimer.ship.Ships.hullOverhead(space, from);
                    space.setBlock(pos.above(9), net.minecraft.world.level.block.Blocks.GLASS.defaultBlockState(), 3);
                    boolean overNine = com.voidreclaimer.ship.Ships.hullOverhead(space, from);
                    AeronauticsGameTests.removeShip(server, space, roof);
                    AeronauticsGameTests.clearArea(server, space, pos);
                    AeronauticsGameTests.clearArea(server, space, roof);
                    helper.assertTrue(bare, "the stone ship with nothing under it does not shade, so this test proves nothing");
                    helper.assertTrue(overEight, "a stone ship over eight stacked blocks of the world's glass reads as open sky");
                    helper.assertTrue(!overNine, "a stone ship over nine stacked blocks of the world's glass still shades: the look skips stacked blocks");
                    helper.succeed();
                });
            });
        });
    }

    /**
     * {@code debug sunlight} says each step of the look for a hull (idea n1130v-debug-sunlight-look): under a stone ship with a pane of the
     * world's glass between, the pane is a step it goes past and the ship's stone is the hull that shades; beside the ship the look meets
     * the pane and ends in open sky (nothing up to the top, unless rock far overhead is gone past too).
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void debugSunlightSaysEachStepOfTheLook(GameTestHelper helper) {
        BlockPos pos = new BlockPos(290_000, 200, 3_000);
        BlockPos beside = pos.offset(6, 0, 0);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        space.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, true);
        BlockPos roof = pos.offset(0, 21, 0);
        helper.runAfterDelay(5, () -> {
            AeronauticsGameTests.clearArea(server, space, pos);
            AeronauticsGameTests.clearArea(server, space, roof);
            AeronauticsGameTests.command(server, space, pos, "fill " + (roof.getX() - 2) + " " + roof.getY() + " " + (roof.getZ() - 2) + " "
                    + (roof.getX() + 2) + " " + roof.getY() + " " + (roof.getZ() + 2) + " minecraft:stone");
            helper.runAfterDelay(2, () -> {
                AeronauticsGameTests.command(server, space, pos, "sable assemble connected " + roof.getX() + " " + roof.getY() + " " + roof.getZ());
                AeronauticsGameTests.nameShip(server, space, roof);
                helper.runAfterDelay(20, () -> {
                    space.setBlock(pos.above(2), net.minecraft.world.level.block.Blocks.GLASS.defaultBlockState(), 3);
                    space.setBlock(beside.above(2), net.minecraft.world.level.block.Blocks.GLASS.defaultBlockState(), 3);
                    List<String> under = com.voidreclaimer.debug.SunlightReadout.lines(space, pos);
                    List<String> open = com.voidreclaimer.debug.SunlightReadout.lines(space, beside);
                    AeronauticsGameTests.removeShip(server, space, roof);
                    AeronauticsGameTests.clearArea(server, space, pos);
                    AeronauticsGameTests.clearArea(server, space, roof);
                    String said = String.join(" | ", under) + " || " + String.join(" | ", open);
                    helper.assertTrue(under.size() == 5 && under.get(1).equals("A ship's hull overhead: yes, so the block gets no sun")
                            && under.get(2).contains("A ship's bounds cross the column"),
                            "the readout under the ship is not the light, the answer, the bounds check and two steps: " + said);
                    helper.assertTrue(under.get(3).contains("Look 1 met the world's minecraft:glass at y " + pos.above(2).getY() + ": not a hull"),
                            "the readout under the ship does not say the look went past the world's pane: " + said);
                    helper.assertTrue(under.get(4).contains("Look 2 met ") && under.get(4).contains("minecraft:stone: its hull"),
                            "the readout under the ship does not say the ship's stone is the hull: " + said);
                    helper.assertTrue(open.size() >= 5 && open.get(1).equals("A ship's hull overhead: no")
                            && open.get(3).contains("Look 1 met the world's minecraft:glass") && open.get(open.size() - 1).endsWith("open sky"),
                            "the readout beside the ship does not say the pane and then open sky: " + said);
                    helper.succeed();
                });
            });
        });
    }

    /** Turns {@code ship} about x by each angle in turn and checks the panel and tracker aboard, then sets it down level. */
    private static void turnAndCheck(GameTestHelper helper, MinecraftServer server, ServerLevel space, BlockPos pos,
                                     dev.ryanhcode.sable.sublevel.ServerSubLevel ship, com.voidreclaimer.machine.SolarPanelBlockEntity panel,
                                     com.voidreclaimer.machine.SolarTrackerBlockEntity tracker, List<Double> angles, int at) {
        if (at == angles.size()) {
            var body = dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(ship);
            body.teleport(new org.joml.Vector3d(ship.logicalPose().position()), new org.joml.Quaterniond());
            helper.runAfterDelay(5, () -> {
                helper.assertTrue(StationAssembly.disassemble(coreOf(space, "Sunlit")) == StationAssembly.Result.DISASSEMBLED, "setting down failed");
                helper.runAfterDelay(5, () -> {
                    clearArea(server, space, pos);
                    helper.succeed();
                });
            });
            return;
        }
        double angle = angles.get(at);
        dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(ship)
                .teleport(new org.joml.Vector3d(ship.logicalPose().position()), new org.joml.Quaterniond().rotateX(angle));
        helper.runAfterDelay(5, () -> {
            panel.refresh();
            tracker.refresh();
            float wanted = com.voidreclaimer.machine.SolarPanelRules.facing(Math.cos(angle));
            int gen = com.voidreclaimer.machine.SolarPanelRules.gain(panel.light(), com.voidreclaimer.Config.SOLAR_PANEL_FE_PER_TICK.get(), wanted);
            com.voidreclaimer.VoidReclaimer.LOGGER.info("Sunlight aboard, turned {} degrees: panel faces {}, makes {}, light {}; tracker light {}",
                    Math.round(Math.toDegrees(angle)), panel.facing(), panel.generation(), panel.light(), tracker.light());
            helper.assertTrue(Math.abs(panel.facing() - wanted) < 1e-3, "turned " + Math.round(Math.toDegrees(angle)) + " degrees, the panel faces the sky by "
                    + panel.facing() + ", wanted " + wanted);
            helper.assertTrue(panel.generation() == gen, "turned " + Math.round(Math.toDegrees(angle)) + " degrees, the panel makes " + panel.generation()
                    + ", wanted " + gen);
            helper.assertTrue(tracker.getGeneratedSpeed() > 0, "turned " + Math.round(Math.toDegrees(angle)) + " degrees, the tracker stopped");
            turnAndCheck(helper, server, space, pos, ship, panel, tracker, angles, at + 1);
        });
    }

    /**
     * Our screens stay open aboard a station: a block on a ship sits far off in its plot, so a screen that measured reach from there would
     * close at once. Each uses Sable's {@code canInteractWithBlock}, which knows where the ship shows the block. Seven screens: the
     * Fabricator, the Probe Launcher, the Data Monolith, the Gravity Generator, the Artificial Mass block, the Station Anchor and the
     * Repair Bay (which does not form aboard, but its screen says so).
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void ourScreensStayOpenAboardAStation(GameTestHelper helper) {
        BlockPos pos = new BlockPos(272_800, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        space.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, true);
        helper.runAfterDelay(5, () -> {
            clearArea(server, space, pos);
            hull(server, space, pos);
            space.setBlock(pos.south(4), com.voidreclaimer.registry.ModBlocks.FABRICATOR.get().defaultBlockState(), 3);
            space.setBlock(pos.offset(1, 0, 1), com.voidreclaimer.registry.ModBlocks.PROBE_LAUNCHER.get().defaultBlockState(), 3);
            space.setBlock(pos.offset(-1, 0, 1), com.voidreclaimer.registry.ModBlocks.DATA_MONOLITH.get().defaultBlockState(), 3);
            space.setBlock(pos.offset(1, 0, 2), com.voidreclaimer.registry.ModBlocks.GRAVITY_GENERATOR.get().defaultBlockState(), 3);
            space.setBlock(pos.offset(-1, 0, 2), com.voidreclaimer.registry.ModBlocks.ARTIFICIAL_MASS.get().defaultBlockState(), 3);
            space.setBlock(pos.offset(1, 0, 3), com.voidreclaimer.registry.ModBlocks.STATION_ANCHOR.get().defaultBlockState(), 3);
            space.setBlock(pos.offset(-1, 0, 3), com.voidreclaimer.registry.ModBlocks.REPAIR_BAY.get().defaultBlockState(), 3);
            StationCoreBlockEntity core = (StationCoreBlockEntity) space.getBlockEntity(pos);
            core.setStationName("Screens");
            helper.assertTrue(StationAssembly.assemble(core) == StationAssembly.Result.ASSEMBLED, "assembly failed");
            helper.runAfterDelay(5, () -> {
                var player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 2, pos.getZ() + 2.5);
                List<String> closed = new java.util.ArrayList<>();
                int found = 0;
                for (var ship : dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(space).getAllSubLevels()) {
                    if (ship.isRemoved() || !"Screens".equals(ship.getName())) {
                        continue;
                    }
                    for (BlockPos p : com.voidreclaimer.ship.Ships.blocksOf(space, ship)) {
                        if (space.getBlockEntity(p) instanceof net.minecraft.world.MenuProvider provider && !(provider instanceof StationCoreBlockEntity)) {
                            found++;
                            player.openMenu(provider);
                            if (player.containerMenu == player.inventoryMenu || !player.containerMenu.stillValid(player)) {
                                closed.add(provider.getDisplayName().getString() + " at plot " + p.toShortString());
                            }
                            player.closeContainer();
                        }
                    }
                }
                TestPlayers.remove(player);
                helper.assertTrue(found == 7, "found " + found + " of our screens aboard, want 7");
                helper.assertTrue(closed.isEmpty(), "these screens would close aboard: " + closed);
                command(server, space, pos, "sable remove @e[name=Screens,limit=1]");
                helper.succeed();
            });
        });
    }

    /**
     * The twin of the test above (the owner's yes to idea i106): every block of HOLDERS, broken where it sits in the world, drops what
     * it holds, once. A block that forgets to drop loses the items; one that drops and is also copied gives them twice.
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void everyBlockThatHoldsItemsDropsThemWhenBroken(GameTestHelper helper) {
        BlockPos pos = new BlockPos(273_400, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        space.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, true);
        helper.runAfterDelay(5, () -> {
            clearArea(server, space, pos);
            for (var flight : com.voidreclaimer.railgun.RailgunFlights.of(space)) {
                if (nuggetsIn(space, flight) > 0) {
                    com.voidreclaimer.railgun.RailgunFlights.forget(space, flight.id());
                }
            }
            for (Holder holder : HOLDERS) {
                BlockPos at = pos.offset(holder.offset());
                space.setBlock(at, holder.block().get().defaultBlockState(), 3);
                var slots = holder.slots().apply(space.getBlockEntity(at));
                slots.setStackInSlot(holder.offset().equals(BlockPos.ZERO) ? slots.getSlots() - 1 : 0,
                        new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_NUGGET, 5));
            }
            helper.assertTrue(nuggetsAround(space, pos) == 0, "nuggets lie about before anything broke: " + nuggetsAround(space, pos));
            List<String> wrong = new java.util.ArrayList<>();
            int before = 0;
            for (Holder holder : HOLDERS) {
                space.destroyBlock(pos.offset(holder.offset()), false);
                int now = nuggetsAround(space, pos);
                if (now - before != 5) {
                    wrong.add(holder.name() + "=" + (now - before));
                }
                before = now;
            }
            int dropped = before;
            helper.runAfterDelay(5, () -> {
                int later = nuggetsAround(space, pos);
                space.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(pos).inflate(12)).forEach(net.minecraft.world.entity.Entity::discard);
                for (var flight : com.voidreclaimer.railgun.RailgunFlights.of(space)) {
                    if (nuggetsIn(space, flight) > 0) {
                        com.voidreclaimer.railgun.RailgunFlights.forget(space, flight.id());
                    }
                }
                clearArea(server, space, pos);
                helper.assertTrue(wrong.isEmpty() && later == dropped, "broken, these did not drop their 5 nuggets once: " + wrong + "; " + dropped + " dropped, " + later + " a moment later");
                helper.succeed();
            });
        });
    }

    /** What each holder among {@code places} holds, as "name=nuggets" in HOLDERS' order. */
    private static String held(ServerLevel space, List<BlockPos> places) {
        List<String> out = new java.util.ArrayList<>();
        for (Holder holder : HOLDERS) {
            int count = -1;
            for (BlockPos p : places) {
                if (space.getBlockState(p).is(holder.block().get()) && space.getBlockEntity(p) != null) {
                    var slots = holder.slots().apply(space.getBlockEntity(p));
                    count = 0;
                    for (int slot = 0; slot < slots.getSlots(); slot++) {
                        count += slots.getStackInSlot(slot).is(net.minecraft.world.item.Items.IRON_NUGGET) ? slots.getStackInSlot(slot).getCount() : 0;
                    }
                }
            }
            out.add(holder.name() + "=" + count);
        }
        return String.join(", ", out);
    }

    /**
     * The block entity, when it keeps stacks it can't read in a first list of the stacks themselves: every such block but the Blueprint
     * Printer, which keeps one only while it holds none.
     */
    private static Object keeps(net.minecraft.world.level.block.entity.BlockEntity be) {
        return be instanceof com.voidreclaimer.registry.KeepsUnread && !(be instanceof com.voidreclaimer.blueprint.BlueprintPrinterBlockEntity) ? be : null;
    }

    /** How many gone mod's items each keeping holder among {@code places} keeps in its first list, as "name=count" in HOLDERS' order. */
    private static String kept(ServerLevel space, List<BlockPos> places) {
        List<String> out = new java.util.ArrayList<>();
        for (Holder holder : HOLDERS) {
            for (BlockPos p : places) {
                if (space.getBlockState(p).is(holder.block().get()) && keeps(space.getBlockEntity(p)) instanceof com.voidreclaimer.registry.KeepsUnread keeps) {
                    var list = keeps.keptLists().get(0);
                    long gone = list.kept().get().stream().filter(entry -> list.stackOf().apply(entry) instanceof net.minecraft.nbt.CompoundTag item
                            && item.getString("id").equals("gone_mod:part")).count();
                    out.add(holder.name() + "=" + gone);
                }
            }
        }
        return String.join(", ", out);
    }

    private static String allFive() {
        return String.join(", ", HOLDERS.stream().map(holder -> holder.name() + "=5").toList());
    }

    /** Nuggets lying near {@code pos}, and in railgun flights: a railgun's spill sends its crate off as a flight that lands later. */
    private static int nuggetsAround(ServerLevel space, BlockPos pos) {
        int lying = space.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(pos).inflate(12),
                        e -> e.getItem().is(net.minecraft.world.item.Items.IRON_NUGGET))
                .stream().mapToInt(e -> e.getItem().getCount()).sum();
        int flying = 0;
        for (var flight : com.voidreclaimer.railgun.RailgunFlights.of(space)) {
            if (flight.link().catcher().pos().distManhattan(pos) <= 64) {
                flying += nuggetsIn(space, flight);
            }
        }
        return lying + flying;
    }

    private static int nuggetsIn(ServerLevel space, com.voidreclaimer.railgun.RailgunFlight flight) {
        int count = 0;
        for (var tag : flight.stacks()) {
            var stack = net.minecraft.world.item.ItemStack.parseOptional(space.registryAccess(), tag);
            count += stack.is(net.minecraft.world.item.Items.IRON_NUGGET) ? stack.getCount() : 0;
        }
        return count;
    }

    /** Planks its jobs took count two each (a stick job makes four sticks of two planks), sticks in its output one each. */
    private static int worth(com.voidreclaimer.fabricator.FabricatorBlockEntity fabricator) {
        int worth = 0;
        for (var job : fabricator.jobs()) {
            worth += 2 * job.paid().stream().filter(s -> s.is(net.minecraft.world.item.Items.OAK_PLANKS)).mapToInt(net.minecraft.world.item.ItemStack::getCount).sum();
        }
        for (int slot = 0; slot < com.voidreclaimer.fabricator.FabricatorBlockEntity.OUTPUT_SLOTS; slot++) {
            var stack = fabricator.output().getStackInSlot(slot);
            worth += stack.is(net.minecraft.world.item.Items.STICK) ? stack.getCount() : 0;
        }
        return worth;
    }

    /** Planks and sticks lying near {@code pos}. */
    private static int drops(ServerLevel space, BlockPos pos) {
        return space.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(pos).inflate(12),
                        e -> e.getItem().is(net.minecraft.world.item.Items.OAK_PLANKS) || e.getItem().is(net.minecraft.world.item.Items.STICK))
                .stream().mapToInt(e -> e.getItem().getCount()).sum();
    }

    /** The Fabricator aboard the station named {@code name}. */
    private static com.voidreclaimer.fabricator.FabricatorBlockEntity fabricatorOf(ServerLevel space, String name) {
        for (var ship : dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(space).getAllSubLevels()) {
            if (ship.isRemoved() || !name.equals(ship.getName())) {
                continue;
            }
            for (BlockPos p : com.voidreclaimer.ship.Ships.blocksOf(space, ship)) {
                if (space.getBlockEntity(p) instanceof com.voidreclaimer.fabricator.FabricatorBlockEntity found) {
                    return found;
                }
            }
        }
        return null;
    }

    /** A level station set down returns its blocks to the world where it floats; a turned one comes down turned. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aStationSetsDownWhereItIsTurned(GameTestHelper helper) {
        BlockPos pos = new BlockPos(101_000, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        space.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, true);
        helper.runAfterDelay(5, () -> {
            clearArea(server, space, pos);
            hull(server, space, pos);
            StationCoreBlockEntity core = (StationCoreBlockEntity) space.getBlockEntity(pos);
            core.setStationName("Turntable");
            helper.assertTrue(StationAssembly.assemble(core) == StationAssembly.Result.ASSEMBLED, "assembly failed");
            helper.runAfterDelay(5, () -> {
                StationCoreBlockEntity aboard = coreOf(space, "Turntable");
                helper.assertTrue(aboard != null && aboard.ship() != null, "no station");
                // Turn the station a quarter turn about Y (its +Z now points +X) and set it down.
                var body = dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(aboard.ship());
                Vector3d at = new Vector3d(aboard.ship().logicalPose().position());
                body.teleport(at, new Quaterniond().rotateY(Math.PI / 2));
                helper.runAfterDelay(5, () -> {
                    // A ship turns about its centre of mass, so the core comes back wherever it visibly is now, and the
                    // arm (two blocks +Z of the core in the ship) lands where the turned ship shows it: +X of the core.
                    var pose = aboard.ship().logicalPose();
                    BlockPos corePlot = aboard.getBlockPos();
                    BlockPos coreSpot = BlockPos.containing(pose.transformPosition(Vec3.atCenterOf(corePlot)));
                    BlockPos armSpot = BlockPos.containing(pose.transformPosition(Vec3.atCenterOf(corePlot.south(2))));
                    StationAssembly.Result result = StationAssembly.disassemble(aboard);
                    helper.assertTrue(result == StationAssembly.Result.DISASSEMBLED, "setting down: " + result);
                    helper.runAfterDelay(5, () -> {
                        boolean coreBack = space.getBlockEntity(coreSpot) instanceof StationCoreBlockEntity back && "Turntable".equals(back.stationName());
                        boolean armTurned = space.getBlockState(armSpot).is(Blocks.STONE) && armSpot.equals(coreSpot.east(2)) && space.getBlockState(coreSpot.south(2)).isAir();
                        helper.assertTrue(coreBack, "the core did not come back at " + coreSpot + ": " + space.getBlockState(coreSpot));
                        helper.assertTrue(armTurned, "the arm did not come down turned: arm at " + armSpot + " is " + space.getBlockState(armSpot) + ", core at " + coreSpot);
                        helper.assertTrue(coreOf(space, "Turntable") == null || coreOf(space, "Turntable").ship() == null, "the station still exists");
                        helper.succeed();
                    });
                });
            });
        });
    }

    /** A station cannot be set down into blocks that are in the way, nor past the top of the world, where every block reads as air. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aStationWillNotSetDownOntoBlocks(GameTestHelper helper) {
        BlockPos pos = new BlockPos(102_000, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        space.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, true);
        helper.runAfterDelay(5, () -> {
            clearArea(server, space, pos);
            hull(server, space, pos);
            StationCoreBlockEntity core = (StationCoreBlockEntity) space.getBlockEntity(pos);
            core.setStationName("Blocked");
            helper.assertTrue(StationAssembly.assemble(core) == StationAssembly.Result.ASSEMBLED, "assembly failed");
            helper.runAfterDelay(5, () -> {
                StationCoreBlockEntity aboard = coreOf(space, "Blocked");
                helper.assertTrue(aboard != null && aboard.ship() != null, "no station");
                // Something moved into the space the arm would land in.
                space.setBlock(pos.south(2), Blocks.OBSIDIAN.defaultBlockState(), 3);
                StationAssembly.Result result = StationAssembly.disassemble(aboard);
                boolean stillAStation = aboard.ship() != null && !aboard.isRemoved();
                space.setBlock(pos.south(2), Blocks.AIR.defaultBlockState(), 3);
                helper.assertTrue(result == StationAssembly.Result.BLOCKED, "setting down onto obsidian: " + result);
                helper.assertTrue(stillAStation, "the station was taken apart anyway");
                // Moved up past the top of the world.
                var ship = aboard.ship();
                var body = dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(ship);
                Vector3d high = new Vector3d(ship.logicalPose().position().x(), space.getMaxBuildHeight() + 8, ship.logicalPose().position().z());
                body.teleport(high, new Quaterniond(ship.logicalPose().orientation()));
                helper.runAfterDelay(5, () -> {
                    StationCoreBlockEntity up = coreOf(space, "Blocked");
                    StationAssembly.Result outside = up == null ? null : StationAssembly.disassemble(up);
                    boolean stillUp = up != null && up.ship() != null && !up.isRemoved();
                    command(server, space, pos, "sable remove @e[name=Blocked,limit=1]");
                    helper.assertTrue(outside == StationAssembly.Result.OUTSIDE_WORLD, "setting down past the top of the world: " + outside);
                    helper.assertTrue(stillUp, "the station was set down past the top of the world");
                    helper.succeed();
                });
            });
        });
    }

    /**
     * A ship whose end sits in the cell in front of a powered Docking Clamp is docked (its blocks join the station,
     * the visiting ship is gone); cutting the power releases it as its own ship again, by its own name.
     */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aPoweredClampDocksATouchingShipAndReleasesItWhenUnpowered(GameTestHelper helper) {
        BlockPos pos = new BlockPos(103_000, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        space.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, true);
        helper.runAfterDelay(5, () -> {
            clearArea(server, space, pos);
            int x = pos.getX(), y = pos.getY(), z = pos.getZ();
            // The visitor first: a bar of stone three blocks long, two cells clear of the clamp's face; it gets its
            // name while it is the only ship here.
            command(server, space, pos, "fill " + x + " " + y + " " + (z + 5) + " " + x + " " + y + " " + (z + 7) + " minecraft:stone");
            command(server, space, pos, "sable assemble connected " + x + " " + y + " " + (z + 5));
            helper.runAfterDelay(2, () -> {
                AeronauticsGameTests.nameShip(server, space, pos.south(6));
                // The station: core, one stone, the clamp facing south at the end.
                command(server, space, pos, "setblock " + x + " " + y + " " + z + " void_reclaimer:station_core[facing=north]");
                command(server, space, pos, "setblock " + x + " " + y + " " + (z + 1) + " minecraft:stone");
                command(server, space, pos, "setblock " + x + " " + y + " " + (z + 2) + " void_reclaimer:docking_clamp[facing=south]");
                StationCoreBlockEntity core = (StationCoreBlockEntity) space.getBlockEntity(pos);
                core.setStationName("Dock");
                helper.assertTrue(StationAssembly.assemble(core) == StationAssembly.Result.ASSEMBLED, "station assembly failed");
                helper.runAfterDelay(5, () -> {
                    var visitor = shipNamed(space, "vr_test_" + pos.getX());
                    helper.assertTrue(visitor != null, "no visitor ship");
                    // Slide the visitor north so its first block sits in the clamp's front cell (z + 3), just short of touching.
                    var body = dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(visitor);
                    Vector3d at = new Vector3d(visitor.logicalPose().position()).add(0, 0, -1.9);
                    body.teleport(at, new Quaterniond(visitor.logicalPose().orientation()));
                    helper.runAfterDelay(5, () -> {
                        var clamp = clampOf(space, "Dock");
                        helper.assertTrue(clamp != null, "no clamp aboard the station");
                        BlockPos clampPos = clamp.getBlockPos();
                        space.setBlock(clampPos.east(), Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
                        AeronauticsGameTests.whenAboardTicks(helper, () -> shipNamed(space, "Dock"), 15, () -> {
                            var afterDock = clampOf(space, "Dock");
                            boolean docked = afterDock != null && afterDock.isDocked();
                            boolean visitorGone = shipNamed(space, "vr_test_" + pos.getX()) == null;
                            boolean joined = afterDock != null && space.getBlockState(afterDock.front()).is(Blocks.STONE);
                            helper.assertTrue(docked, "the clamp did not dock: " + (afterDock == null ? "no clamp" : afterDock.status()));
                            helper.assertTrue(visitorGone, "the visiting ship still exists on its own");
                            helper.assertTrue(joined, "the visitor's block did not join the station in front of the clamp");
                            helper.assertTrue(("vr_test_" + pos.getX()).equals(afterDock.dockedName()), "docked name " + afterDock.dockedName());
                            String holding = ClimateShieldGameTests.goggles(afterDock::addMachineLines);
                            helper.assertTrue(holding.contains("Holding vr_test_" + pos.getX() + ", 3 blocks") && holding.contains("Lets go when its power is cut"),
                                    "a powered clamp holding a vessel: " + holding);
                            // Set down with a ship docked, the clamp's hold on the visitor's blocks would be lost: refused.
                            StationAssembly.Result setDown = StationAssembly.disassemble(coreOf(space, "Dock"));
                            helper.assertTrue(setDown == StationAssembly.Result.DOCKED, "setting down with a ship docked: " + setDown);
                            space.setBlock(afterDock.getBlockPos().east(), Blocks.AIR.defaultBlockState(), 3);
                            helper.runAfterDelay(15, () -> {
                                var afterRelease = clampOf(space, "Dock");
                                var released = shipNamed(space, "vr_test_" + pos.getX());
                                boolean freed = afterRelease != null && !afterRelease.isDocked() && space.getBlockState(afterRelease.front()).isAir();
                                int stones = released == null ? 0 : (int) StationAssembly.blocksOf(space, released).stream()
                                        .filter(p -> space.getBlockState(p).is(Blocks.STONE)).count();
                                String empty = afterRelease == null ? "no clamp" : ClimateShieldGameTests.goggles(afterRelease::addMachineLines);
                                remove(server, space, pos, "Dock");
                                remove(server, space, pos, "vr_test_" + pos.getX());
                                helper.assertTrue(freed, "the clamp did not let go: " + (afterRelease == null ? "no clamp" : afterRelease.status()));
                                helper.assertTrue(empty.contains("Empty: power it"), "a clamp that let go: " + empty);
                                helper.assertTrue(released != null && stones == 3, "the released ship is not the three-stone bar: " + stones);
                                helper.succeed();
                            });
                        });
                    });
                });
            });
        });
    }

    /**
     * A powered clamp let go by hand or by a computer stays let go (the owner's answer of 2026-12-13, "stays released"): the power does not
     * take the ship back at its next look, as it did a tick later before; once the ship is clear of the face the power docks again.
     */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aPoweredClampLetGoByHandDoesNotTakeTheShipBack(GameTestHelper helper) {
        BlockPos pos = new BlockPos(103_700, 200, 7_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        space.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, true);
        String visitorName = "vr_test_" + pos.getX();
        helper.runAfterDelay(5, () -> {
            clearArea(server, space, pos);
            int x = pos.getX(), y = pos.getY(), z = pos.getZ();
            command(server, space, pos, "fill " + x + " " + y + " " + (z + 5) + " " + x + " " + y + " " + (z + 7) + " minecraft:stone");
            command(server, space, pos, "sable assemble connected " + x + " " + y + " " + (z + 5));
            helper.runAfterDelay(2, () -> {
                AeronauticsGameTests.nameShip(server, space, pos.south(6));
                command(server, space, pos, "setblock " + x + " " + y + " " + z + " void_reclaimer:station_core[facing=north]");
                command(server, space, pos, "setblock " + x + " " + y + " " + (z + 1) + " minecraft:stone");
                command(server, space, pos, "setblock " + x + " " + y + " " + (z + 2) + " void_reclaimer:docking_clamp[facing=south]");
                StationCoreBlockEntity core = (StationCoreBlockEntity) space.getBlockEntity(pos);
                core.setStationName("HandDock");
                helper.assertTrue(StationAssembly.assemble(core) == StationAssembly.Result.ASSEMBLED, "station assembly failed");
                helper.runAfterDelay(5, () -> {
                    var visitor = shipNamed(space, visitorName);
                    helper.assertTrue(visitor != null, "no visitor ship");
                    var body = dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(visitor);
                    body.teleport(new Vector3d(visitor.logicalPose().position()).add(0, 0, -1.9), new Quaterniond(visitor.logicalPose().orientation()));
                    helper.runAfterDelay(5, () -> {
                        var clamp = clampOf(space, "HandDock");
                        helper.assertTrue(clamp != null, "no clamp aboard the station");
                        space.setBlock(clamp.getBlockPos().east(), Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
                        AeronauticsGameTests.whenAboardTicks(helper, () -> shipNamed(space, "HandDock"), 15, () -> {
                            var docked = clampOf(space, "HandDock");
                            helper.assertTrue(docked != null && docked.isDocked(), "the powered clamp did not dock: " + (docked == null ? "no clamp" : docked.status()));
                            // Let go as sneak-use and a computer's release() do, with the power still on.
                            var status = docked.release();
                            helper.assertTrue(status == com.voidreclaimer.station.DockingClampBlockEntity.Status.RELEASED, "release: " + status);
                            helper.runAfterDelay(20, () -> {
                                var after = clampOf(space, "HandDock");
                                var released = shipNamed(space, visitorName);
                                helper.assertTrue(after != null && !after.isDocked(), "the powered clamp took the ship back after a release by hand");
                                helper.assertTrue(released != null, "the released ship is not its own ship");
                                helper.assertTrue(after.heldOff(), "a release while powered did not hold the power off");
                                // The goggles say why a powered clamp takes nothing (clamp-hold-shown).
                                List<net.minecraft.network.chat.Component> lines = new java.util.ArrayList<>();
                                after.addMachineLines(lines);
                                helper.assertTrue(lines.stream().anyMatch(line -> line.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents said
                                        && said.getKey().equals("goggles.void_reclaimer.clamp.held_off")), "the goggles do not say the clamp is held off: " + lines);
                                // Saved with the clamp: a save and a load keep the hold.
                                net.minecraft.nbt.CompoundTag saved = after.saveWithoutMetadata(space.registryAccess());
                                var copy = new com.voidreclaimer.station.DockingClampBlockEntity(after.getBlockPos(), after.getBlockState());
                                copy.loadWithComponents(saved, space.registryAccess());
                                helper.assertTrue(copy.heldOff(), "the hold was not saved and loaded with the clamp: " + saved.getBoolean("held_off"));
                                // The power going off ends the hold; back on, it takes the ship still at the face (the owner's way back).
                                space.setBlock(after.getBlockPos().east(), Blocks.AIR.defaultBlockState(), 3);
                                helper.runAfterDelay(10, () -> {
                                    var off = clampOf(space, "HandDock");
                                    helper.assertTrue(off != null && !off.heldOff(), "the hold did not end when the power went off");
                                    space.setBlock(off.getBlockPos().east(), Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
                                    helper.runAfterDelay(15, () -> {
                                        var again = clampOf(space, "HandDock");
                                        helper.assertTrue(again != null && again.isDocked(), "with the power back the clamp did not take the ship still at its face: "
                                                + (again == null ? "no clamp" : again.status()));
                                        var second = again.release();
                                        helper.assertTrue(second == com.voidreclaimer.station.DockingClampBlockEntity.Status.RELEASED, "second release: " + second);
                                        helper.runAfterDelay(10, () -> {
                                            var heldAgain = clampOf(space, "HandDock");
                                            var loose = shipNamed(space, visitorName);
                                            helper.assertTrue(heldAgain != null && heldAgain.heldOff() && loose != null, "the second release did not hold the power off");
                                            // Clear of the face, the hold ends: the power would dock the next ship that touches it.
                                            var away = dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(loose);
                                            away.teleport(new Vector3d(loose.logicalPose().position()).add(0, 0, 12), new Quaterniond(loose.logicalPose().orientation()));
                                            helper.runAfterDelay(20, () -> {
                                                var clear = clampOf(space, "HandDock");
                                                boolean ended = clear != null && !clear.heldOff();
                                                remove(server, space, pos, "HandDock");
                                                remove(server, space, pos, visitorName);
                                                helper.assertTrue(ended, "the hold did not end once the ship was clear of the face");
                                                helper.succeed();
                                            });
                                        });
                                    });
                                });
                            });
                        });
                    });
                });
            });
        });
    }

    /**
     * The Fabricator's links through the clamp (the owner's answer of 2026-11-14, Fabricator Step 3): a docked vessel's blocks join the
     * station, so its chest and its Dust Tank are aboard the station and count for a Fabricator there, as every container aboard does
     * ({@code fabricator/StorageLinks}, {@code DustLinks}), in the tick it docks though the station was looked through just before; let go, the
     * vessel takes them with it and they count no more.
     */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aDockedVesselsStorageCountsForTheStationsFabricator(GameTestHelper helper) {
        BlockPos pos = new BlockPos(119_000, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        space.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, true);
        String visitorName = "vr_test_" + pos.getX();
        helper.runAfterDelay(5, () -> {
            clearArea(server, space, pos);
            int x = pos.getX(), y = pos.getY(), z = pos.getZ();
            // The visitor: a stone, a chest with a diamond and a Dust Tank in a row, two cells clear of the clamp's face.
            command(server, space, pos, "setblock " + x + " " + y + " " + (z + 5) + " minecraft:stone");
            command(server, space, pos, "setblock " + x + " " + y + " " + (z + 6) + " minecraft:chest");
            command(server, space, pos, "setblock " + x + " " + y + " " + (z + 7) + " void_reclaimer:dust_tank");
            BlockPos chestAt = pos.south(6);
            if (space.getBlockEntity(chestAt) instanceof net.minecraft.world.level.block.entity.ChestBlockEntity chest) {
                chest.setItem(0, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND));
            }
            com.voidreclaimer.api.dust.DustSource tank = space.getCapability(com.voidreclaimer.api.dust.DustSources.BLOCK, pos.south(7), null);
            helper.assertTrue(tank != null && tank.give(java.util.Map.of(com.voidreclaimer.dust.DustKinds.METALLIC, 10f), false),
                    "the visitor's tank took no dust");
            command(server, space, pos, "sable assemble connected " + x + " " + y + " " + (z + 5));
            helper.runAfterDelay(2, () -> {
                AeronauticsGameTests.nameShip(server, space, pos.south(6));
                command(server, space, pos, "setblock " + x + " " + y + " " + z + " void_reclaimer:station_core[facing=north]");
                command(server, space, pos, "setblock " + x + " " + y + " " + (z + 1) + " minecraft:stone");
                command(server, space, pos, "setblock " + x + " " + y + " " + (z + 2) + " void_reclaimer:docking_clamp[facing=south]");
                StationCoreBlockEntity core = (StationCoreBlockEntity) space.getBlockEntity(pos);
                core.setStationName("Docked storage");
                helper.assertTrue(StationAssembly.assemble(core) == StationAssembly.Result.ASSEMBLED, "station assembly failed");
                helper.runAfterDelay(5, () -> {
                    var visitor = shipNamed(space, visitorName);
                    helper.assertTrue(visitor != null, "no visitor ship");
                    String before = reach(space, "Docked storage");
                    helper.assertTrue("diamond false, dust false".equals(before), "before docking the station's Fabricator reached " + before);
                    var body = dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(visitor);
                    Vector3d at = new Vector3d(visitor.logicalPose().position()).add(0, 0, -1.9);
                    body.teleport(at, new Quaterniond(visitor.logicalPose().orientation()));
                    helper.runAfterDelay(5, () -> {
                        var clamp = clampOf(space, "Docked storage");
                        helper.assertTrue(clamp != null, "no clamp aboard the station");
                        String still = reach(space, "Docked storage");
                        helper.assertTrue("diamond false, dust false".equals(still), "just before docking the station's Fabricator reached " + still);
                        helper.assertTrue(clamp.dock() == com.voidreclaimer.station.DockingClampBlockEntity.Status.DOCKED, "the clamp did not dock: " + clamp.status());
                        String atOnce = reach(space, "Docked storage");
                        // Past the 20 ticks the storage aboard a ship is remembered for.
                        helper.runAfterDelay(25, () -> {
                            String docked = reach(space, "Docked storage");
                            var holding = clampOf(space, "Docked storage");
                            helper.assertTrue(holding != null && holding.release() == com.voidreclaimer.station.DockingClampBlockEntity.Status.RELEASED,
                                    "the clamp did not let go: " + (holding == null ? "no clamp" : holding.status()));
                            helper.runAfterDelay(25, () -> {
                                String released = reach(space, "Docked storage");
                                remove(server, space, pos, "Docked storage");
                                remove(server, space, pos, visitorName);
                                helper.assertTrue("diamond true, dust true".equals(atOnce), "in the tick the vessel docked the station's Fabricator reached " + atOnce);
                                helper.assertTrue("diamond true, dust true".equals(docked), "with the vessel docked the station's Fabricator reached " + docked);
                                helper.assertTrue("diamond false, dust false".equals(released), "with the vessel let go the station's Fabricator reached " + released);
                                helper.succeed();
                            });
                        });
                    });
                });
            });
        });
    }

    /**
     * With a vessel docked, what is put away at the station goes into the station's own chest though the vessel's already holds some of the
     * item, and what is put away aboard the vessel stays aboard it (the owner's answer of 2026-12-21: a visitor does not fly off with the
     * station's goods). The other side's chests take only what one's own have no room for.
     */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void whatIsPutAwayStaysOnItsOwnSideOfTheClamp(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_617_000, 200, 3_000);
        withADockedChest(helper, pos, "Put order dock", () -> {}, StationGameTests::putAcrossAClamp);
    }

    /**
     * A docked vessel's Storage Label steers what goes into its own hold and nothing at the station: a new item still goes into the station's
     * chest, which has no label, and aboard the vessel an item with no place is refused (the owner's answer of 2026-12-21).
     */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aDockedVesselsLabelDoesNotSteerTheStation(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_690_000, 200, 3_000);
        withADockedChest(helper, pos, "Label dock", () -> {
            labelFor(TestPlayers.deepSpace(helper), pos.south(7), net.minecraft.core.Direction.SOUTH, net.minecraft.world.item.Items.IRON_INGOT);
        }, StationGameTests::putBesideADockedLabel);
    }

    /**
     * With a label at the station, what an undo gives back there goes into the station's own chests, the ones with no label and other things in
     * them too, before a docked vessel's: not into the visitor's for holding the item already, and not for being empty.
     */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void whatAnUndoGivesBackStaysOnItsOwnSideOfTheClamp(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_703_000, 200, 3_000);
        withADockedChest(helper, pos, "Undo dock", () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            space.setBlock(pos.east(), Blocks.CHEST.defaultBlockState(), 3);
            labelFor(space, pos.east().above(), net.minecraft.core.Direction.UP, net.minecraft.world.item.Items.IRON_INGOT);
        }, StationGameTests::undoBesideADockedChest);
    }

    /** A Storage Label for {@code item} at {@code at}, facing {@code facing}, on the block behind it. */
    private static void labelFor(ServerLevel space, BlockPos at, net.minecraft.core.Direction facing, net.minecraft.world.item.Item item) {
        space.setBlock(at, com.voidreclaimer.registry.ModBlocks.STORAGE_LABEL.get().defaultBlockState()
                .setValue(com.voidreclaimer.fabricator.StorageLabelBlock.FACING, facing), 3);
        ((com.voidreclaimer.fabricator.StorageLabelBlockEntity) space.getBlockEntity(at)).setPlain(new net.minecraft.world.item.ItemStack(item));
    }

    /** What went wrong as diamonds and emeralds were given back at the named station, which has a label for iron, or an empty text. */
    private static String undoBesideADockedChest(ServerLevel space, String station) {
        BlockPos home = coreOf(space, station).getBlockPos();
        BlockPos hold = clampOf(space, station).dockedBlocks().stream().filter(at -> space.getBlockState(at).is(Blocks.CHEST)).findFirst().orElse(null);
        if (hold == null) {
            return "the docked vessel's chest is not aboard";
        }
        var chest = (net.minecraft.world.Container) space.getBlockEntity(hold);
        var diamond = net.minecraft.world.item.Items.DIAMOND;
        var emerald = net.minecraft.world.item.Items.EMERALD;
        java.util.function.Function<net.minecraft.world.item.Item, Integer> back = item -> {
            int[] left = {0};
            com.voidreclaimer.fabricator.StorageLinks.putBack(space, home, List.of(new net.minecraft.world.item.ItemStack(item, 5)), rest -> left[0] += rest.getCount());
            return left[0];
        };
        // The station's unlabelled chest is not empty, so only the last resort of an undo takes the item there.
        int stone = com.voidreclaimer.fabricator.StorageLinks.put(space, home, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.COBBLESTONE, 5)).getCount();
        int refused = com.voidreclaimer.fabricator.StorageLinks.put(space, home, new net.minecraft.world.item.ItemStack(emerald, 5)).getCount();
        if (stone != 0 || refused != 5) {
            return "the station's label does not steer it: left " + stone + " of 5 cobblestone (want 0) and " + refused + " of 5 emeralds (want 5)";
        }
        int diamonds = back.apply(diamond), held = chest.countItem(diamond);
        chest.clearContent();
        int emeralds = back.apply(emerald), taken = chest.countItem(emerald);
        return diamonds + emeralds + taken == 0 && held == 1 ? "" : "given back at the station: left " + diamonds + " diamonds and " + emeralds + " emeralds, the vessel's chest had "
                + held + " diamonds (want its own 1) and, once empty, took " + taken + " emeralds (want 0)";
    }

    /** One docked vessel's label does not make another docked vessel strict: with the station full, the one without a label takes what is left. */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aDockedVesselsLabelDoesNotSteerAnotherVessel(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_704_000, 200, 3_000);
        withADockedChest(helper, pos, "Two dock", true, () -> labelFor(TestPlayers.deepSpace(helper), pos.south(7), net.minecraft.core.Direction.SOUTH,
                net.minecraft.world.item.Items.IRON_INGOT), (space, station) -> {
            BlockPos home = coreOf(space, station).getBlockPos();
            List<net.minecraft.world.Container> chests = clampsOf(space, station).stream().flatMap(clamp -> clamp.dockedBlocks().stream())
                    .filter(at -> space.getBlockState(at).is(Blocks.CHEST)).distinct().map(at -> (net.minecraft.world.Container) space.getBlockEntity(at)).toList();
            var labelled = chests.stream().filter(chest -> chest.countItem(net.minecraft.world.item.Items.DIAMOND) == 1).findFirst().orElse(null);
            var plain = chests.stream().filter(chest -> chest.countItem(net.minecraft.world.item.Items.GOLD_INGOT) == 1).findFirst().orElse(null);
            if (chests.size() != 2 || labelled == null || plain == null) {
                return "want two docked vessels' chests, one with a diamond and one with gold: " + chests.size() + " there";
            }
            var stone = net.minecraft.world.item.Items.COBBLESTONE;
            int left = 0;
            for (int stacks = 0; stacks < StationAnchorBlockEntity.CHEST_LIMIT + 2; stacks++) {
                left += com.voidreclaimer.fabricator.StorageLinks.put(space, home, new net.minecraft.world.item.ItemStack(stone, 64)).getCount();
            }
            return labelled.countItem(stone) == 0 && plain.countItem(stone) > 0 ? "" : "with the station full, the labelled vessel holds " + labelled.countItem(stone)
                    + " cobblestone (want 0) and the other " + plain.countItem(stone) + " (want some), left " + left;
        });
    }

    /** Every Docking Clamp aboard the station named {@code name}. */
    private static List<com.voidreclaimer.station.DockingClampBlockEntity> clampsOf(ServerLevel space, String name) {
        List<com.voidreclaimer.station.DockingClampBlockEntity> clamps = new java.util.ArrayList<>();
        var ship = shipNamed(space, name);
        if (ship != null) {
            for (BlockPos p : com.voidreclaimer.ship.Ships.blocksOf(space, ship)) {
                if (space.getBlockEntity(p) instanceof com.voidreclaimer.station.DockingClampBlockEntity clamp) {
                    clamps.add(clamp);
                }
            }
        }
        return clamps;
    }

    /** What went wrong as items were put away at the named station and aboard the vessel docked to it, whose chest is labelled for iron, or an empty text. */
    private static String putBesideADockedLabel(ServerLevel space, String station) {
        BlockPos home = coreOf(space, station).getBlockPos();
        BlockPos hold = clampOf(space, station).dockedBlocks().stream().filter(at -> space.getBlockState(at).is(Blocks.CHEST)).findFirst().orElse(null);
        if (hold == null) {
            return "the docked vessel's chest is not aboard";
        }
        var chest = (net.minecraft.world.Container) space.getBlockEntity(hold);
        var iron = net.minecraft.world.item.Items.IRON_INGOT;
        var gold = net.minecraft.world.item.Items.GOLD_INGOT;
        java.util.function.BiFunction<BlockPos, net.minecraft.world.item.Item, Integer> left =
                (at, item) -> com.voidreclaimer.fabricator.StorageLinks.put(space, at, new net.minecraft.world.item.ItemStack(item, 5)).getCount();
        // The station's chest is not empty when the gold comes: an empty one would take it under a label too.
        int stone = left.apply(home, net.minecraft.world.item.Items.COBBLESTONE);
        int goldLeft = left.apply(home, gold), ironLeft = left.apply(home, iron);
        if (stone + goldLeft + ironLeft != 0 || chest.countItem(gold) + chest.countItem(iron) != 0) {
            return "put away at the station: left " + goldLeft + " gold and " + ironLeft + " iron, the vessel's chest holds " + chest.countItem(gold) + " and "
                    + chest.countItem(iron) + " (want all of it in the station's)";
        }
        int aboard = left.apply(hold, iron), emeralds = left.apply(hold, net.minecraft.world.item.Items.EMERALD);
        return aboard == 0 && chest.countItem(iron) == 5 && emeralds == 5 ? "" : "put away aboard the vessel: its chest holds " + chest.countItem(iron) + " of 5 iron, left "
                + emeralds + " of 5 emeralds (want all, as no label and no chest takes them)";
    }

    /**
     * A station at {@code pos} with a vessel docked to it that carries a chest with a diamond in it, and what {@code onVessel} set beside it;
     * then {@code wrong} says what is wrong there, an empty text for nothing.
     */
    private static void withADockedChest(GameTestHelper helper, BlockPos pos, String station, Runnable onVessel, java.util.function.BiFunction<ServerLevel, String, String> wrong) {
        withADockedChest(helper, pos, station, false, onVessel, wrong);
    }

    /** With {@code second}, another vessel is docked above, on a clamp of its own, with one gold ingot in its chest. */
    private static void withADockedChest(GameTestHelper helper, BlockPos pos, String station, boolean second, Runnable onVessel,
                                         java.util.function.BiFunction<ServerLevel, String, String> wrong) {
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        space.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, true);
        helper.runAfterDelay(5, () -> {
            clearArea(server, space, pos);
            int x = pos.getX(), y = pos.getY(), z = pos.getZ();
            command(server, space, pos, "setblock " + x + " " + y + " " + (z + 5) + " minecraft:stone");
            command(server, space, pos, "setblock " + x + " " + y + " " + (z + 6) + " minecraft:chest");
            ((net.minecraft.world.Container) space.getBlockEntity(pos.south(6))).setItem(0, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND));
            onVessel.run();
            command(server, space, pos, "sable assemble connected " + x + " " + y + " " + (z + 5));
            BlockPos above = pos.offset(1, 4, 1);
            if (second) {
                space.setBlock(above, Blocks.STONE.defaultBlockState(), 3);
                space.setBlock(above.above(), Blocks.CHEST.defaultBlockState(), 3);
                ((net.minecraft.world.Container) space.getBlockEntity(above.above())).setItem(0, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.GOLD_INGOT));
                command(server, space, pos, "sable assemble connected " + above.getX() + " " + above.getY() + " " + above.getZ());
            }
            helper.runAfterDelay(2, () -> {
                AeronauticsGameTests.nameShip(server, space, pos.south(6));
                if (second) {
                    AeronauticsGameTests.nameShip(server, space, above);
                    space.setBlock(above.below(4), Blocks.STONE.defaultBlockState(), 3);
                    space.setBlock(above.below(3), com.voidreclaimer.registry.ModBlocks.DOCKING_CLAMP.get().defaultBlockState()
                            .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.FACING, net.minecraft.core.Direction.UP), 3);
                }
                command(server, space, pos, "setblock " + x + " " + y + " " + z + " void_reclaimer:station_core[facing=north]");
                command(server, space, pos, "setblock " + x + " " + y + " " + (z + 1) + " minecraft:stone");
                command(server, space, pos, "setblock " + x + " " + y + " " + (z + 2) + " void_reclaimer:docking_clamp[facing=south]");
                StationCoreBlockEntity core = (StationCoreBlockEntity) space.getBlockEntity(pos);
                core.setStationName(station);
                helper.assertTrue(StationAssembly.assemble(core) == StationAssembly.Result.ASSEMBLED, "station assembly failed");
                helper.runAfterDelay(5, () -> {
                    var visitor = shipNamed(space, "vr_test_" + pos.getX());
                    helper.assertTrue(visitor != null, "no visitor ship");
                    dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(visitor).teleport(new Vector3d(visitor.logicalPose().position()).add(0, 0, -1.9),
                            new Quaterniond(visitor.logicalPose().orientation()));
                    if (second) {
                        var other = shipNamed(space, "vr_test_" + above.getX());
                        helper.assertTrue(other != null, "no second visitor ship");
                        dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(other).teleport(new Vector3d(other.logicalPose().position()).add(0, -1.9, 0),
                                new Quaterniond(other.logicalPose().orientation()));
                    }
                    helper.runAfterDelay(5, () -> {
                        for (int clamp = 0; clamp < (second ? 2 : 1); clamp++) {
                            var docking = clampsOf(space, station).stream().filter(at -> !at.isDocked()).findFirst().orElse(null);
                            helper.assertTrue(docking != null && docking.dock() == com.voidreclaimer.station.DockingClampBlockEntity.Status.DOCKED,
                                    "clamp " + clamp + " did not dock: " + (docking == null ? "no clamp" : docking.status()));
                        }
                        // Past the 20 ticks the storage aboard a ship is remembered for.
                        helper.runAfterDelay(25, () -> {
                            String said = wrong.apply(space, station);
                            remove(server, space, pos, station);
                            helper.assertTrue(said.isEmpty(), said);
                            helper.succeed();
                        });
                    });
                });
            });
        });
    }

    /** What went wrong as items were put away at the named station and aboard the vessel docked to it, or an empty text. */
    private static String putAcrossAClamp(ServerLevel space, String station) {
        var clamp = clampOf(space, station);
        BlockPos home = coreOf(space, station).getBlockPos();
        BlockPos hold = clamp.dockedBlocks().stream().filter(at -> space.getBlockState(at).is(Blocks.CHEST)).findFirst().orElse(null);
        if (hold == null) {
            return "the docked vessel's chest is not aboard";
        }
        var chest = (net.minecraft.world.Container) space.getBlockEntity(hold);
        var diamond = net.minecraft.world.item.Items.DIAMOND;
        var gold = net.minecraft.world.item.Items.GOLD_INGOT;
        var stone = net.minecraft.world.item.Items.COBBLESTONE;
        var left = com.voidreclaimer.fabricator.StorageLinks.put(space, home, new net.minecraft.world.item.ItemStack(diamond, 5));
        if (!left.isEmpty() || chest.countItem(diamond) != 1) {
            return "five diamonds put away at the station: left " + left + ", the vessel's chest holds " + chest.countItem(diamond) + " (want the 1 it had)";
        }
        com.voidreclaimer.fabricator.StorageLinks.put(space, home, new net.minecraft.world.item.ItemStack(gold, 5));
        com.voidreclaimer.fabricator.StorageLinks.put(space, hold, new net.minecraft.world.item.ItemStack(gold, 3));
        if (chest.countItem(gold) != 3) {
            return "gold put away aboard the vessel should stay aboard though the station holds some: the vessel's chest holds " + chest.countItem(gold) + " (want 3)";
        }
        // More than the station's own chest has slots for: the rest goes aboard the vessel.
        for (int stacks = 0; stacks < StationAnchorBlockEntity.CHEST_LIMIT; stacks++) {
            com.voidreclaimer.fabricator.StorageLinks.put(space, home, new net.minecraft.world.item.ItemStack(stone, 64));
        }
        return chest.countItem(stone) > 0 ? "" : "with the station's own chest full, nothing went into the vessel's";
    }

    /**
     * A vessel docked with a bearing turning a block, and let go with the bearing turning it again, leaves with the block: neither the docking nor
     * the letting go gives it to the station.
     */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void whatADockedVesselsBearingTurnsLeavesWithIt(GameTestHelper helper) {
        letGoWithItsGold(helper, new BlockPos(145_000, 200, 3_000), "Turning dock", BEARING, StationGameTests::turn, StationGameTests::turn, null);
    }

    /** Docked with its bearing turning a block and let go with the bearing at rest, it leaves with the block: the docking counted it as the vessel's. */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void whatABearingTurnedAsItDockedLeavesWithTheVessel(GameTestHelper helper) {
        letGoWithItsGold(helper, new BlockPos(145_400, 200, 3_000), "Resting dock", BEARING, StationGameTests::turn, null, null);
    }

    /** Let go in the tick its bearing starts turning, a vessel leaves with the block: the clamp stops the bearing first. */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void whatABearingTurnsAsItIsLetGoLeavesWithTheVessel(GameTestHelper helper) {
        letGoWithItsGold(helper, new BlockPos(145_600, 200, 3_000), "Starting dock", BEARING, null, null, StationGameTests::turn);
    }

    /** Let go with its piston a block out, a vessel leaves with the block the piston pushes, which is set down a cell on from where it docked. */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void whatADockedVesselsPistonPushedLeavesWithIt(GameTestHelper helper) {
        letGoWithItsGold(helper, new BlockPos(145_800, 200, 3_000), "Pushing dock", PISTON, null, null, StationGameTests::pushOut);
    }

    /** Commands (their coordinates from the rig's place) that build a visitor whose bearing, on the far one of two stones, has a gold block on it. */
    private static final List<String> BEARING = List.of("fill ~ ~ ~5 ~ ~ ~6 minecraft:stone", "setblock ~ ~1 ~6 create:mechanical_bearing[facing=up]",
            "setblock ~ ~2 ~6 minecraft:gold_block");
    /** The same with a piston and its pole; the second stone holds the piston to the vessel once the pole has gone up into it. */
    private static final List<String> PISTON = List.of("fill ~ ~ ~5 ~ ~1 ~5 minecraft:stone", "setblock ~ ~ ~6 create:piston_extension_pole[facing=up]",
            "setblock ~ ~1 ~6 create:mechanical_piston[facing=up]", "setblock ~ ~2 ~6 minecraft:gold_block");

    /** Starts the machines aboard a vessel or a station. */
    private interface Mover {
        void start(ServerLevel level, dev.ryanhcode.sable.sublevel.ServerSubLevel ship);
    }

    /**
     * Docks a visitor built by {@code build} at a station's clamp and lets it go; it must have its one gold block and the super glue over its
     * two stones then, and the station neither.
     * Its machines are started by {@code before} the docking, by {@code docked} five ticks before it is let go and by {@code atRelease} in the
     * tick it is; a null starts nothing.
     */
    private static void letGoWithItsGold(GameTestHelper helper, BlockPos pos, String stationName, List<String> build, @Nullable Mover before,
            @Nullable Mover docked, @Nullable Mover atRelease) {
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        space.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, true);
        String visitorName = "vr_test_" + pos.getX();
        helper.runAfterDelay(5, () -> {
            clearArea(server, space, pos);
            int x = pos.getX(), y = pos.getY(), z = pos.getZ();
            build.forEach(line -> command(server, space, pos, "execute positioned " + x + " " + y + " " + z + " run " + line));
            command(server, space, pos, "sable assemble connected " + x + " " + y + " " + (z + 5));
            helper.runAfterDelay(2, () -> {
                AeronauticsGameTests.nameShip(server, space, pos.south(6));
                command(server, space, pos, "setblock " + x + " " + y + " " + z + " void_reclaimer:station_core[facing=north]");
                command(server, space, pos, "setblock " + x + " " + y + " " + (z + 1) + " minecraft:stone");
                command(server, space, pos, "setblock " + x + " " + y + " " + (z + 2) + " void_reclaimer:docking_clamp[facing=south]");
                StationCoreBlockEntity core = (StationCoreBlockEntity) space.getBlockEntity(pos);
                core.setStationName(stationName);
                helper.assertTrue(StationAssembly.assemble(core) == StationAssembly.Result.ASSEMBLED, "station assembly failed");
                helper.runAfterDelay(5, () -> {
                    var visitor = shipNamed(space, visitorName);
                    helper.assertTrue(visitor != null, "no visitor ship");
                    var plot = StationAssembly.blocksOf(space, visitor).stream().filter(p -> space.getBlockState(p).is(net.minecraft.world.level.block.Blocks.STONE)).toList();
                    glue(space, plot.get(0), plot.get(1));
                    int moving = goldHeldBy(space, visitor, before);
                    helper.assertTrue(moving == 0, "the test needs its machine moving the gold block: " + moving + " still there");
                    var body = dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(visitor);
                    Vector3d at = new Vector3d(visitor.logicalPose().position()).add(0, 0, -1.9);
                    body.teleport(at, new Quaterniond(visitor.logicalPose().orientation()));
                    helper.runAfterDelay(5, () -> {
                        var clamp = clampOf(space, stationName);
                        helper.assertTrue(clamp != null, "no clamp aboard the station");
                        helper.assertFalse(clamp.isDocked(), "it docked by itself");
                        // Started again in the tick it docks: a bearing with no shaft may have come to rest on the way.
                        int docking = goldHeldBy(space, shipNamed(space, visitorName), before);
                        helper.assertTrue(docking == 0, "the test needs its machine moving the gold block as it docks: " + docking + " still there");
                        helper.assertTrue(clamp.dock() == com.voidreclaimer.station.DockingClampBlockEntity.Status.DOCKED, "the clamp did not dock: " + clamp.status());
                        int landed = goldAboard(space, shipNamed(space, stationName));
                        long known = clamp.dockedBlocks().stream().filter(p -> space.getBlockState(p).is(net.minecraft.world.level.block.Blocks.GOLD_BLOCK)).count();
                        helper.assertTrue(known == 1, "docked, the clamp knows " + known + " gold blocks as the vessel's");
                        int again = goldHeldBy(space, shipNamed(space, stationName), docked);
                        helper.runAfterDelay(5, () -> {
                            var holding = clampOf(space, stationName);
                            int last = goldHeldBy(space, shipNamed(space, stationName), atRelease);
                            helper.assertTrue(holding != null && holding.release() == com.voidreclaimer.station.DockingClampBlockEntity.Status.RELEASED,
                                    "the clamp did not let go: " + (holding == null ? "no clamp" : holding.status()));
                            helper.runAfterDelay(5, () -> {
                                int left = goldAboard(space, shipNamed(space, stationName));
                                int gone = goldAboard(space, shipNamed(space, visitorName));
                                int glueLeft = glueAboard(space, shipNamed(space, stationName));
                                int glueGone = glueAboard(space, shipNamed(space, visitorName));
                                remove(server, space, pos, stationName);
                                remove(server, space, pos, visitorName);
                                helper.assertTrue(landed == 1 && again == 0 && last == 0, "docked, the gold block should be set down, and be moving once its machine"
                                        + " is started: " + landed + ", " + again + ", " + last);
                                helper.assertTrue(gone == 1 && left == 0, "let go, the vessel has " + gone + " gold blocks and the station " + left);
                                helper.assertTrue(glueGone == 1 && glueLeft == 0, "let go, the vessel has " + glueGone + " pieces of glue and the station " + glueLeft);
                                helper.succeed();
                            });
                        });
                    });
                });
            });
        });
    }

    /**
     * A Station Core assembles its station whole: the super glue over its blocks and an armor stand on them come aboard, and a block its bearing is
     * turning is set down and gathered with the rest. None is left in the world where the station was built.
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aStationTakesItsGlueStandsAndMovingPartsAboard(GameTestHelper helper) {
        BlockPos pos = new BlockPos(146_000, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        space.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, true);
        String stationName = "Glued station";
        helper.runAfterDelay(5, () -> {
            clearArea(server, space, pos);
            int x = pos.getX(), y = pos.getY(), z = pos.getZ();
            command(server, space, pos, "setblock " + x + " " + y + " " + z + " void_reclaimer:station_core[facing=north]");
            command(server, space, pos, "fill " + x + " " + y + " " + (z + 1) + " " + x + " " + y + " " + (z + 3) + " minecraft:stone");
            command(server, space, pos, "setblock " + x + " " + (y + 1) + " " + (z + 3) + " create:mechanical_bearing[facing=up]");
            command(server, space, pos, "setblock " + x + " " + (y + 2) + " " + (z + 3) + " minecraft:gold_block");
            glue(space, pos.south(1), pos.south(2));
            space.addFreshEntity(new dev.simulated_team.simulated.content.entities.honey_glue.HoneyGlueEntity(space,
                    net.minecraft.world.phys.AABB.encapsulatingFullBlocks(pos.south(1), pos.south(2))));
            var stand = new net.minecraft.world.entity.decoration.ArmorStand(space, x + 0.5, y + 1.0, z + 1.5);
            stand.setNoGravity(true);
            space.addFreshEntity(stand);
            helper.runAfterDelay(2, () -> {
                ((com.simibubi.create.content.contraptions.bearing.MechanicalBearingBlockEntity) space.getBlockEntity(pos.offset(0, 1, 3))).assemble();
                helper.assertTrue(space.getBlockState(pos.offset(0, 2, 3)).isAir(), "the test needs the bearing turning its gold block");
                StationCoreBlockEntity core = (StationCoreBlockEntity) space.getBlockEntity(pos);
                core.setStationName(stationName);
                var result = StationAssembly.assemble(core);
                helper.runAfterDelay(5, () -> {
                    var station = shipNamed(space, stationName);
                    int gold = goldAboard(space, station), glue = glueAboard(space, station);
                    int honey = station == null ? -1 : aboard(space, station, dev.simulated_team.simulated.content.entities.honey_glue.HoneyGlueEntity.class);
                    int stands = station == null ? -1 : aboard(space, station, net.minecraft.world.entity.decoration.ArmorStand.class);
                    var there = new net.minecraft.world.phys.AABB(pos).inflate(6);
                    int left = space.getEntitiesOfClass(net.minecraft.world.entity.Entity.class, there, e -> (e instanceof net.minecraft.world.entity.decoration.ArmorStand
                            || e instanceof com.simibubi.create.content.contraptions.glue.SuperGlueEntity
                            || e instanceof dev.simulated_team.simulated.content.entities.honey_glue.HoneyGlueEntity
                            || e instanceof com.simibubi.create.content.contraptions.AbstractContraptionEntity)
                            && dev.ryanhcode.sable.Sable.HELPER.getContaining(e) == null).size();
                    remove(server, space, pos, stationName);
                    clearArea(server, space, pos);
                    helper.assertTrue(result == StationAssembly.Result.ASSEMBLED && station != null, "station assembly failed: " + result);
                    helper.assertTrue(gold == 1, "the station has " + gold + " of the gold block its bearing turned");
                    helper.assertTrue(glue == 1 && honey == 1 && stands == 1 && left == 0,
                            "aboard: " + glue + " pieces of glue, " + honey + " of honey glue and " + stands + " armor stands; left in the world: " + left);
                    helper.succeed();
                });
            });
        });
    }

    /** Super glue over the blocks from {@code from} to {@code to}. */
    private static void glue(ServerLevel level, BlockPos from, BlockPos to) {
        level.addFreshEntity(new com.simibubi.create.content.contraptions.glue.SuperGlueEntity(level,
                com.simibubi.create.content.contraptions.glue.SuperGlueEntity.span(from, to)));
    }

    /** How many pieces of super glue are aboard {@code ship}, -1 for no ship. */
    private static int glueAboard(ServerLevel level, dev.ryanhcode.sable.sublevel.ServerSubLevel ship) {
        return ship == null ? -1 : aboard(level, ship, com.simibubi.create.content.contraptions.glue.SuperGlueEntity.class);
    }

    private static int aboard(ServerLevel level, dev.ryanhcode.sable.sublevel.ServerSubLevel ship, Class<? extends net.minecraft.world.entity.Entity> kind) {
        var box = new net.minecraft.world.phys.AABB(ship.getPlot().getCenterBlock()).inflate(16);
        return level.getEntitiesOfClass(kind, box, e -> dev.ryanhcode.sable.Sable.HELPER.getContaining(e) == ship).size();
    }

    /** Starts {@code mover} aboard {@code ship} and answers how many gold blocks are still blocks: 0 as they should be, or with nothing to start. */
    private static int goldHeldBy(ServerLevel level, dev.ryanhcode.sable.sublevel.ServerSubLevel ship, @Nullable Mover mover) {
        if (mover == null) {
            return 0;
        }
        mover.start(level, ship);
        return goldAboard(level, ship);
    }

    /** Starts every Mechanical Piston aboard {@code ship} pushing, as a turning shaft would, and has it a block out already. */
    static void pushOut(ServerLevel level, dev.ryanhcode.sable.sublevel.ServerSubLevel ship) {
        for (var entity : com.voidreclaimer.ship.Ships.entitiesOf(level, ship)) {
            if (entity instanceof com.simibubi.create.content.contraptions.piston.MechanicalPistonBlockEntity piston) {
                piston.setSpeed(-32);
                try {
                    piston.assemble();
                } catch (com.simibubi.create.content.contraptions.AssemblyException e) {
                    throw new IllegalStateException("the piston can't start: " + e.component.getString());
                }
                piston.offset = 1;
                piston.setSpeed(0);
            }
        }
    }

    /** Sets every Mechanical Bearing aboard {@code ship} turning what is on it. */
    private static void turn(ServerLevel level, dev.ryanhcode.sable.sublevel.ServerSubLevel ship) {
        for (var entity : com.voidreclaimer.ship.Ships.entitiesOf(level, ship)) {
            if (entity instanceof com.simibubi.create.content.contraptions.bearing.MechanicalBearingBlockEntity bearing) {
                bearing.assemble();
            }
        }
    }

    /** How many gold blocks are among {@code ship}'s blocks, -1 for no ship. */
    private static int goldAboard(ServerLevel level, dev.ryanhcode.sable.sublevel.ServerSubLevel ship) {
        return ship == null ? -1 : (int) StationAssembly.blocksOf(level, ship).stream().filter(p -> level.getBlockState(p).is(net.minecraft.world.level.block.Blocks.GOLD_BLOCK)).count();
    }

    /**
     * The Vessel Sensor's docked flag (the owner's answer of 2026-11-14, "a docked flag from the clamp"): a docked vessel's blocks join the
     * station, so the sensor lists the station alone, flagged {@code docked} with the vessel's name as its clamp knows it; let go, the flag goes.
     */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aVesselSensorFlagsAStationWithAVesselDocked(GameTestHelper helper) {
        BlockPos pos = new BlockPos(121_800, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        space.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, true);
        String visitorName = "vr_test_" + pos.getX();
        String stationName = "Sensor dock";
        BlockPos sensorAt = pos.west(8);
        helper.runAfterDelay(5, () -> {
            clearArea(server, space, pos);
            int x = pos.getX(), y = pos.getY(), z = pos.getZ();
            // The visitor: two stones in a row, two cells clear of the clamp's face.
            command(server, space, pos, "setblock " + x + " " + y + " " + (z + 5) + " minecraft:stone");
            command(server, space, pos, "setblock " + x + " " + y + " " + (z + 6) + " minecraft:stone");
            command(server, space, pos, "sable assemble connected " + x + " " + y + " " + (z + 5));
            helper.runAfterDelay(2, () -> {
                AeronauticsGameTests.nameShip(server, space, pos.south(6));
                command(server, space, pos, "setblock " + x + " " + y + " " + z + " void_reclaimer:station_core[facing=north]");
                command(server, space, pos, "setblock " + x + " " + y + " " + (z + 1) + " minecraft:stone");
                command(server, space, pos, "setblock " + x + " " + y + " " + (z + 2) + " void_reclaimer:docking_clamp[facing=south]");
                StationCoreBlockEntity core = (StationCoreBlockEntity) space.getBlockEntity(pos);
                core.setStationName(stationName);
                helper.assertTrue(StationAssembly.assemble(core) == StationAssembly.Result.ASSEMBLED, "station assembly failed");
                space.setBlock(sensorAt, ModBlocks.VESSEL_SENSOR.get().defaultBlockState(), 3);
                helper.assertTrue(CCVesselSensorGameTests.charge(space, sensorAt), "the Vessel Sensor takes no Forge Energy");
                com.voidreclaimer.compat.cc.VesselSensorPeripheral sensor = new com.voidreclaimer.compat.cc.VesselSensorPeripheral(space, sensorAt);
                helper.runAfterDelay(5, () -> {
                    var visitor = shipNamed(space, visitorName);
                    var station = shipNamed(space, stationName);
                    helper.assertTrue(visitor != null && station != null, "no visitor or no station: " + visitor + ", " + station);
                    String stationId = station.getUniqueId().toString();
                    String visitorId = visitor.getUniqueId().toString();
                    String before = docked(sensor, stationId) + "; visitor " + docked(sensor, visitorId);
                    var body = dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(visitor);
                    Vector3d at = new Vector3d(visitor.logicalPose().position()).add(0, 0, -1.9);
                    body.teleport(at, new Quaterniond(visitor.logicalPose().orientation()));
                    helper.runAfterDelay(5, () -> {
                        var clamp = clampOf(space, stationName);
                        helper.assertTrue(clamp != null, "no clamp aboard the station");
                        helper.assertTrue(clamp.dock() == com.voidreclaimer.station.DockingClampBlockEntity.Status.DOCKED, "the clamp did not dock: " + clamp.status());
                        // A tick or more on, once Sable has taken the visitor's own body away.
                        helper.runAfterDelay(5, () -> {
                            String docked = docked(sensor, stationId) + "; visitor " + docked(sensor, visitorId);
                            var holding = clampOf(space, stationName);
                            helper.assertTrue(holding != null && holding.release() == com.voidreclaimer.station.DockingClampBlockEntity.Status.RELEASED,
                                    "the clamp did not let go: " + (holding == null ? "no clamp" : holding.status()));
                            helper.runAfterDelay(5, () -> {
                                String released = docked(sensor, stationId);
                                space.removeBlock(sensorAt, false);
                                remove(server, space, pos, stationName);
                                remove(server, space, pos, visitorName);
                                helper.assertTrue("false []; visitor false []".equals(before), "before docking the sensor read " + before);
                                helper.assertTrue(("true [" + visitorName + "]; visitor gone").equals(docked), "with the vessel docked the sensor read " + docked);
                                helper.assertTrue("false []".equals(released), "with the vessel let go the sensor read " + released);
                                helper.succeed();
                            });
                        });
                    });
                });
            });
        });
    }

    /**
     * A contact map marks a vessel holding another in its own shade, on a real map (the known issue of "The Holo Projector shows a Vessel
     * Sensor's contacts", 2026-11-14: "the line that reads {@code docked} in {@code HoloProjectorBlockEntity.contactPicture} is not covered"): the station is
     * a plain contact before the visitor docks, the holding shade while the visitor is docked (the visitor's own body is gone), and plain again
     * once the clamp lets go. The projector and its sensor stand 64 blocks west, four pixels from the station, so the projector's own mark,
     * drawn last, does not cover it.
     */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aContactMapMarksAStationHoldingAVesselInItsOwnShade(GameTestHelper helper) {
        BlockPos pos = new BlockPos(122_800, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        BlockPos projectorAt = pos.west(64);
        space.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, true);
        space.setChunkForced(projectorAt.getX() >> 4, projectorAt.getZ() >> 4, true);
        String visitorName = "vr_test_" + pos.getX();
        String stationName = "Map dock";
        helper.runAfterDelay(5, () -> {
            clearArea(server, space, pos);
            int x = pos.getX(), y = pos.getY(), z = pos.getZ();
            // The visitor: two stones in a row, two cells clear of the clamp's face, as in aVesselSensorFlagsAStationWithAVesselDocked.
            command(server, space, pos, "setblock " + x + " " + y + " " + (z + 5) + " minecraft:stone");
            command(server, space, pos, "setblock " + x + " " + y + " " + (z + 6) + " minecraft:stone");
            command(server, space, pos, "sable assemble connected " + x + " " + y + " " + (z + 5));
            helper.runAfterDelay(2, () -> {
                AeronauticsGameTests.nameShip(server, space, pos.south(6));
                command(server, space, pos, "setblock " + x + " " + y + " " + z + " void_reclaimer:station_core[facing=north]");
                command(server, space, pos, "setblock " + x + " " + y + " " + (z + 1) + " minecraft:stone");
                command(server, space, pos, "setblock " + x + " " + y + " " + (z + 2) + " void_reclaimer:docking_clamp[facing=south]");
                StationCoreBlockEntity core = (StationCoreBlockEntity) space.getBlockEntity(pos);
                core.setStationName(stationName);
                helper.assertTrue(StationAssembly.assemble(core) == StationAssembly.Result.ASSEMBLED, "station assembly failed");
                com.voidreclaimer.display.HoloProjectorBlockEntity projector = HoloGameTests.place(space, projectorAt);
                BlockPos sensorAt = projectorAt.south(2);
                space.setBlock(sensorAt, Blocks.AIR.defaultBlockState(), 3);
                space.setBlock(sensorAt, ModBlocks.VESSEL_SENSOR.get().defaultBlockState(), 3);
                helper.assertTrue(CCVesselSensorGameTests.charge(space, sensorAt), "the Vessel Sensor takes no Forge Energy");
                projector.setContactMap();
                helper.runAfterDelay(5, () -> {
                    var visitor = shipNamed(space, visitorName);
                    var station = shipNamed(space, stationName);
                    helper.assertTrue(visitor != null && station != null, "no visitor or no station: " + visitor + ", " + station);
                    String before = shade(projector, station) + "; visitor " + shade(projector, visitor);
                    var body = dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(visitor);
                    Vector3d at = new Vector3d(visitor.logicalPose().position()).add(0, 0, -1.9);
                    body.teleport(at, new Quaterniond(visitor.logicalPose().orientation()));
                    helper.runAfterDelay(5, () -> {
                        var clamp = clampOf(space, stationName);
                        helper.assertTrue(clamp != null, "no clamp aboard the station");
                        helper.assertTrue(clamp.dock() == com.voidreclaimer.station.DockingClampBlockEntity.Status.DOCKED, "the clamp did not dock: " + clamp.status());
                        // A tick or more on, once Sable has taken the visitor's own body away.
                        helper.runAfterDelay(5, () -> {
                            var holder = shipNamed(space, stationName);
                            String docked = holder == null ? "no station" : shade(projector, holder);
                            var holding = clampOf(space, stationName);
                            helper.assertTrue(holding != null && holding.release() == com.voidreclaimer.station.DockingClampBlockEntity.Status.RELEASED,
                                    "the clamp did not let go: " + (holding == null ? "no clamp" : holding.status()));
                            helper.runAfterDelay(5, () -> {
                                var left = shipNamed(space, stationName);
                                String released = left == null ? "no station" : shade(projector, left);
                                space.removeBlock(sensorAt, false);
                                space.removeBlock(projectorAt, false);
                                remove(server, space, pos, stationName);
                                remove(server, space, pos, visitorName);
                                var colours = com.voidreclaimer.display.HoloProjectorBlockEntity.CONTACT_COLOURS;
                                helper.assertTrue(colours.holding().level() != colours.contact().level(), "the test needs the holding shade to differ from a plain contact's");
                                helper.assertTrue("plain; visitor plain".equals(before), "before docking the map showed " + before);
                                helper.assertTrue("holding".equals(docked), "with the vessel docked the map showed the station as " + docked);
                                helper.assertTrue("plain".equals(released), "with the vessel let go the map showed the station as " + released);
                                helper.succeed();
                            });
                        });
                    });
                });
            });
        });
    }

    /**
     * What a fresh picture of the contact map shows where this vessel is: "plain" or "holding" for a contact's shade at its height, else the
     * pixel's colour (or "off the map").
     */
    private static String shade(com.voidreclaimer.display.HoloProjectorBlockEntity projector, dev.ryanhcode.sable.sublevel.ServerSubLevel ship) {
        projector.refreshMap();
        var at = ship.logicalPose().position();
        Vec3 middle = Vec3.atCenterOf(projector.getBlockPos());
        int radius = projector.mapRadius();
        int px = com.voidreclaimer.display.HoloMapImage.pixel(at.x() - middle.x, radius);
        int py = com.voidreclaimer.display.HoloMapImage.pixel(at.z() - middle.z, radius);
        if (px < 0 || py < 0) {
            return "off the map";
        }
        int pixel = projector.mapImage()[py * com.voidreclaimer.display.HoloMapImage.SIZE + px] & 0xFF;
        var colours = com.voidreclaimer.display.HoloProjectorBlockEntity.CONTACT_COLOURS;
        double up = at.y() - middle.y;
        return pixel == colours.holding().at(up, radius) ? "holding" : pixel == colours.contact().at(up, radius) ? "plain" : "colour " + pixel;
    }

    /** The {@code docked} and {@code dockedNames} a Vessel Sensor's scan gives the vessel with this id, "gone" with none, or why it refused. */
    private static String docked(com.voidreclaimer.compat.cc.VesselSensorPeripheral sensor, String id) {
        List<java.util.Map<String, Object>> scan;
        try {
            scan = sensor.scan();
        } catch (dan200.computercraft.api.lua.LuaException refused) {
            return "refused: " + refused.getMessage();
        }
        for (java.util.Map<String, Object> contact : scan) {
            if (id.equals(contact.get("id"))) {
                return contact.get("docked") + " " + contact.get("dockedNames");
            }
        }
        return "gone";
    }

    /** What a Fabricator at the named station's core would reach: whether any linked storage holds a diamond, and whether any dust source holds dust. */
    private static String reach(ServerLevel space, String name) {
        StationCoreBlockEntity core = coreOf(space, name);
        if (core == null) {
            return "no station";
        }
        BlockPos at = core.getBlockPos();
        boolean diamond = false;
        for (net.neoforged.neoforge.items.IItemHandler handler : com.voidreclaimer.fabricator.StorageLinks.around(space, at)) {
            for (int slot = 0; slot < handler.getSlots(); slot++) {
                diamond |= handler.getStackInSlot(slot).is(net.minecraft.world.item.Items.DIAMOND);
            }
        }
        boolean dust = false;
        for (com.voidreclaimer.api.dust.DustSource source : com.voidreclaimer.fabricator.DustLinks.around(space, at)) {
            dust |= source.held().total() > 0f;
        }
        return "diamond " + diamond + ", dust " + dust;
    }

    /** A clamp broken while it holds a ship lets the ship go, by its name, instead of leaving it part of the station. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void breakingAClampLetsItsShipGo(GameTestHelper helper) {
        BlockPos pos = new BlockPos(116_000, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        space.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, true);
        helper.runAfterDelay(5, () -> {
            clearArea(server, space, pos);
            int x = pos.getX(), y = pos.getY(), z = pos.getZ();
            command(server, space, pos, "fill " + x + " " + y + " " + (z + 5) + " " + x + " " + y + " " + (z + 7) + " minecraft:stone");
            command(server, space, pos, "sable assemble connected " + x + " " + y + " " + (z + 5));
            helper.runAfterDelay(2, () -> {
                AeronauticsGameTests.nameShip(server, space, pos.south(6));
                command(server, space, pos, "setblock " + x + " " + y + " " + z + " void_reclaimer:station_core[facing=north]");
                command(server, space, pos, "setblock " + x + " " + y + " " + (z + 1) + " minecraft:stone");
                command(server, space, pos, "setblock " + x + " " + y + " " + (z + 2) + " void_reclaimer:docking_clamp[facing=south]");
                StationCoreBlockEntity core = (StationCoreBlockEntity) space.getBlockEntity(pos);
                core.setStationName("ClampBreak");
                helper.assertTrue(StationAssembly.assemble(core) == StationAssembly.Result.ASSEMBLED, "station assembly failed");
                helper.runAfterDelay(5, () -> {
                    String name = "vr_test_" + pos.getX();
                    var visitor = shipNamed(space, name);
                    helper.assertTrue(visitor != null, "no visitor ship");
                    var body = dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(visitor);
                    body.teleport(new Vector3d(visitor.logicalPose().position()).add(0, 0, -1.9), new Quaterniond(visitor.logicalPose().orientation()));
                    helper.runAfterDelay(5, () -> {
                        var clamp = clampOf(space, "ClampBreak");
                        helper.assertTrue(clamp != null, "no clamp aboard the station");
                        var docked = clamp.dock();
                        helper.assertTrue(docked == com.voidreclaimer.station.DockingClampBlockEntity.Status.DOCKED, "the clamp did not dock: " + docked);
                        helper.runAfterDelay(5, () -> {
                            helper.assertTrue(shipNamed(space, name) == null, "the visitor is still its own ship after docking");
                            space.destroyBlock(clamp.getBlockPos(), true);
                            helper.runAfterDelay(5, () -> {
                                var freed = shipNamed(space, name);
                                remove(server, space, pos, "ClampBreak");
                                if (freed != null) {
                                    remove(server, space, pos, name);
                                }
                                helper.assertTrue(freed != null, "breaking the clamp left its ship part of the station");
                                helper.succeed();
                            });
                        });
                    });
                });
            });
        });
    }

    /**
     * {@code debug clamp} and {@code debug dock on} / {@code off} (i111, i169) on a real station: the clamp reads empty, then holds the visitor it was told
     * to take with every block in its ship's plot, then reads empty again once told to let go.
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void theClampReadoutFollowsADocking(GameTestHelper helper) {
        BlockPos pos = new BlockPos(121_000, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        space.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, true);
        helper.runAfterDelay(5, () -> {
            clearArea(server, space, pos);
            int x = pos.getX(), y = pos.getY(), z = pos.getZ();
            command(server, space, pos, "fill " + x + " " + y + " " + (z + 5) + " " + x + " " + y + " " + (z + 7) + " minecraft:stone");
            command(server, space, pos, "sable assemble connected " + x + " " + y + " " + (z + 5));
            helper.runAfterDelay(2, () -> {
                AeronauticsGameTests.nameShip(server, space, pos.south(6));
                command(server, space, pos, "setblock " + x + " " + y + " " + z + " void_reclaimer:station_core[facing=north]");
                command(server, space, pos, "setblock " + x + " " + y + " " + (z + 1) + " minecraft:stone");
                command(server, space, pos, "setblock " + x + " " + y + " " + (z + 2) + " void_reclaimer:docking_clamp[facing=south]");
                StationCoreBlockEntity core = (StationCoreBlockEntity) space.getBlockEntity(pos);
                core.setStationName("ClampRead");
                helper.assertTrue(StationAssembly.assemble(core) == StationAssembly.Result.ASSEMBLED, "station assembly failed");
                helper.runAfterDelay(5, () -> {
                    String name = "vr_test_" + pos.getX();
                    var visitor = shipNamed(space, name);
                    helper.assertTrue(visitor != null, "no visitor ship");
                    var body = dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(visitor);
                    body.teleport(new Vector3d(visitor.logicalPose().position()).add(0, 0, -1.9), new Quaterniond(visitor.logicalPose().orientation()));
                    helper.runAfterDelay(5, () -> {
                        var clamp = clampOf(space, "ClampRead");
                        helper.assertTrue(clamp != null, "no clamp aboard the station");
                        String empty = clampLine(command(server, space, pos, "void_reclaimer debug clamp"), "ClampRead");
                        String took = String.join(" ", command(server, space, pos, "void_reclaimer debug dock on"));
                        String holding = clampLine(command(server, space, pos, "void_reclaimer debug clamp"), "ClampRead");
                        String let = String.join(" ", command(server, space, pos, "void_reclaimer debug dock off"));
                        String after = clampLine(command(server, space, pos, "void_reclaimer debug clamp"), "ClampRead");
                        remove(server, space, pos, "ClampRead");
                        if (shipNamed(space, name) != null) {
                            remove(server, space, pos, name);
                        }
                        helper.assertTrue(empty.endsWith("empty (idle)"), "before: " + empty);
                        helper.assertTrue(took.endsWith("was told to dock: docked"), "told to dock: " + took);
                        helper.assertTrue(holding.contains("holds \"" + name + "\", 3 blocks, all in its ship's plot, lets go on use"), "holding: " + holding);
                        helper.assertTrue(let.endsWith("was told to let go: let its ship go"), "told to let go: " + let);
                        helper.assertTrue(after.endsWith("empty (let its ship go)"), "after: " + after);
                        helper.succeed();
                    });
                });
            });
        });
    }

    /** {@code debug clamp} and {@code debug dock on} for a clamp that sits on no ship: the readout says so, and docking answers that it cannot. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aClampOnNoShipSaysSoInTheReadout(GameTestHelper helper) {
        BlockPos pos = new BlockPos(121_400, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        space.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, true);
        helper.runAfterDelay(5, () -> {
            clearArea(server, space, pos);
            BlockPos farther = pos.south(6);
            command(server, space, pos, "setblock " + pos.getX() + " " + pos.getY() + " " + pos.getZ() + " void_reclaimer:docking_clamp[facing=south]");
            command(server, space, pos, "setblock " + farther.getX() + " " + farther.getY() + " " + farther.getZ() + " void_reclaimer:docking_clamp[facing=north]");
            List<String> readout = command(server, space, pos, "void_reclaimer debug clamp");
            String took = String.join(" ", command(server, space, pos, "void_reclaimer debug dock on"));
            space.removeBlock(pos, false);
            space.removeBlock(farther, false);
            helper.assertTrue(readout.size() >= 3 && readout.get(0).endsWith(" Docking Clamps loaded in this level, nearest first"), "the readout: " + readout);
            helper.assertTrue(readout.get(1).startsWith("  on no ship: clamp at " + pos.toShortString() + " facing south, 0 blocks away, unpowered, face clear: ")
                    && readout.get(1).endsWith("empty (idle)"), "its first line: " + readout.get(1));
            helper.assertTrue(readout.get(2).contains("clamp at " + farther.toShortString() + " facing north, 6 blocks away"), "its second line: " + readout.get(2));
            helper.assertTrue(took.startsWith("The clamp at " + pos.toShortString() + ", 0 blocks away, was told to dock: on no ship, so it cannot dock"),
                    "told to dock: " + took);
            helper.succeed();
        });
    }

    /** The line of a {@code debug clamp} readout for the clamp aboard {@code ship}, or "" when it has none. */
    private static String clampLine(List<String> readout, String ship) {
        return readout.stream().filter(line -> line.contains(ship + ": clamp at")).findFirst().map(String::strip).orElse("");
    }

    /**
     * A clamp tells the game bus of a ship docked and of a ship let go ({@code ShipDockedEvent}, {@code ShipUndockedEvent}): once each,
     * with the clamp, the station, the ship and its name; a clamp that finds no ship tells nothing; and a clamp broken while it holds a
     * ship tells of the ship it let go a tick later.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aClampTellsOfAShipDockedAndLetGo(GameTestHelper helper) {
        BlockPos pos = new BlockPos(116_400, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        space.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, true);
        helper.runAfterDelay(5, () -> {
            clearArea(server, space, pos);
            // A warm server ran this before: what it heard then is not this run's.
            TestEventListeners.SHIP_DOCKINGS.removeAll(dockings("vr_test_" + pos.getX()));
            int x = pos.getX(), y = pos.getY(), z = pos.getZ();
            command(server, space, pos, "fill " + x + " " + y + " " + (z + 5) + " " + x + " " + y + " " + (z + 7) + " minecraft:stone");
            command(server, space, pos, "sable assemble connected " + x + " " + y + " " + (z + 5));
            helper.runAfterDelay(2, () -> {
                AeronauticsGameTests.nameShip(server, space, pos.south(6));
                command(server, space, pos, "setblock " + x + " " + y + " " + z + " void_reclaimer:station_core[facing=north]");
                command(server, space, pos, "setblock " + x + " " + y + " " + (z + 1) + " minecraft:stone");
                command(server, space, pos, "setblock " + x + " " + y + " " + (z + 2) + " void_reclaimer:docking_clamp[facing=south]");
                StationCoreBlockEntity core = (StationCoreBlockEntity) space.getBlockEntity(pos);
                core.setStationName("DockTold");
                helper.assertTrue(StationAssembly.assemble(core) == StationAssembly.Result.ASSEMBLED, "station assembly failed");
                helper.runAfterDelay(5, () -> {
                    String name = "vr_test_" + pos.getX();
                    var visitor = shipNamed(space, name);
                    var station = shipNamed(space, "DockTold");
                    var clamp = clampOf(space, "DockTold");
                    helper.assertTrue(visitor != null && station != null && clamp != null, "no visitor, station or clamp");
                    java.util.UUID was = visitor.getUniqueId();
                    BlockPos clampPos = clamp.getBlockPos();
                    // Two cells clear of the clamp's face, it finds no ship: nothing is told.
                    var none = clamp.dock();
                    helper.assertTrue(none == com.voidreclaimer.station.DockingClampBlockEntity.Status.NO_VISITOR && dockings(name).isEmpty(),
                            "a clamp with no ship at its face: " + none + ", told " + dockings(name).size());
                    var body = dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(visitor);
                    body.teleport(new Vector3d(visitor.logicalPose().position()).add(0, 0, -1.9), new Quaterniond(visitor.logicalPose().orientation()));
                    helper.runAfterDelay(5, () -> {
                        List<BlockPos> aboard = StationAssembly.blocksOf(space, visitor);
                        var docked = clamp.dock();
                        helper.assertTrue(docked == com.voidreclaimer.station.DockingClampBlockEntity.Status.DOCKED, "the clamp did not dock: " + docked);
                        var told = dockings(name);
                        helper.assertTrue(told.size() == 1 && told.get(0) instanceof com.voidreclaimer.api.event.ShipDockedEvent, "after docking, told " + told);
                        var in = (com.voidreclaimer.api.event.ShipDockedEvent) told.get(0);
                        helper.assertTrue(in.getLevel() == space && in.getClamp().equals(clampPos) && station.getUniqueId().equals(in.getStation())
                                && was.equals(in.getVessel()) && name.equals(in.getName()),
                                "the docking read clamp " + in.getClamp() + ", station " + in.getStation() + ", vessel " + in.getVessel() + ", name " + in.getName());
                        helper.assertTrue(in.getBlocks().size() == 3 && in.getBlocks().contains(clamp.front())
                                && in.getBlocks().stream().allMatch(at -> space.getBlockState(at).is(Blocks.STONE) && clamp.holds(at)),
                                "the docking's blocks are not the three-stone bar in the station: " + in.getBlocks());
                        // Each block's old place in the ship's plot leads to its new one; a place that was no block of the ship leads nowhere.
                        helper.assertTrue(aboard.size() == 3 && aboard.stream().map(in::getLanding).collect(java.util.stream.Collectors.toSet()).equals(java.util.Set.copyOf(in.getBlocks()))
                                && in.getLanding(clampPos) == null,
                                "the docking's landings for " + aboard + " read " + aboard.stream().map(in::getLanding).toList() + ", its blocks " + in.getBlocks());
                        // No Helm flew this ship in under a script: the dock is no autopilot command's end.
                        helper.assertTrue(TestEventListeners.AUTOPILOTS_ENDED.stream().noneMatch(event -> was.equals(event.getShip())),
                                "a ship docked by hand was told as an autopilot command's end");
                        // Docking again while it holds a ship is no new docking.
                        clamp.dock();
                        helper.assertTrue(dockings(name).size() == 1, "a clamp that already held its ship told of another docking");
                        helper.runAfterDelay(5, () -> {
                            var released = clamp.release();
                            helper.assertTrue(released == com.voidreclaimer.station.DockingClampBlockEntity.Status.RELEASED, "the clamp did not let go: " + released);
                            var after = dockings(name);
                            var free = shipNamed(space, name);
                            helper.assertTrue(after.size() == 2 && after.get(1) instanceof com.voidreclaimer.api.event.ShipUndockedEvent && free != null,
                                    "after letting go, told " + after + ", ship " + free);
                            var out = (com.voidreclaimer.api.event.ShipUndockedEvent) after.get(1);
                            helper.assertTrue(out.getLevel() == space && out.getClamp().equals(clampPos) && station.getUniqueId().equals(out.getStation())
                                    && free.getUniqueId().equals(out.getVessel()) && !was.equals(out.getVessel()) && name.equals(out.getName()),
                                    "the letting go read clamp " + out.getClamp() + ", station " + out.getStation() + ", vessel " + out.getVessel() + ", name " + out.getName());
                            // Letting go of nothing tells nothing.
                            clamp.release();
                            helper.assertTrue(dockings(name).size() == 2, "a clamp holding nothing told of a ship let go");
                            helper.runAfterDelay(5, () -> {
                                // Docked again and the clamp broken: the ship goes free a tick later, and that is told too.
                                var again = clamp.dock();
                                boolean third = dockings(name).size() == 3 && dockings(name).get(2) instanceof com.voidreclaimer.api.event.ShipDockedEvent;
                                if (again == com.voidreclaimer.station.DockingClampBlockEntity.Status.DOCKED) {
                                    space.destroyBlock(clampPos, false);
                                }
                                helper.runAfterDelay(5, () -> {
                                    var last = dockings(name);
                                    boolean fourth = last.size() == 4 && last.get(3) instanceof com.voidreclaimer.api.event.ShipUndockedEvent gone
                                            && gone.getClamp().equals(clampPos) && name.equals(gone.getName());
                                    remove(server, space, pos, "DockTold");
                                    if (shipNamed(space, name) != null) {
                                        remove(server, space, pos, name);
                                    }
                                    helper.assertTrue(again == com.voidreclaimer.station.DockingClampBlockEntity.Status.DOCKED && third, "the second docking: " + again + ", told " + last);
                                    helper.assertTrue(fourth, "a broken clamp's ship let go: told " + last);
                                    helper.succeed();
                                });
                            });
                        });
                    });
                });
            });
        });
    }

    /**
     * A ship that crossed the Atmospheric Portal keeps what it was before ({@code FormerShips}), and a link to that old ship is found on it.
     * Docked and let go, it is a new ship laid elsewhere: that link is found on it again, and one to a place the old ship had no block at is not.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aShipDockedSinceItCrossedIsFoundByWhatItWas(GameTestHelper helper) {
        BlockPos pos = new BlockPos(116_600, 200, 3_000);
        String name = "vr_test_" + pos.getX(), stationName = "DockCrossed";
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        space.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, true);
        helper.runAfterDelay(5, () -> {
            clearArea(server, space, pos);
            int x = pos.getX(), y = pos.getY(), z = pos.getZ();
            command(server, space, pos, "fill " + x + " " + y + " " + (z + 5) + " " + x + " " + y + " " + (z + 7) + " minecraft:stone");
            command(server, space, pos, "sable assemble connected " + x + " " + y + " " + (z + 5));
            helper.runAfterDelay(2, () -> {
                AeronauticsGameTests.nameShip(server, space, pos.south(6));
                command(server, space, pos, "setblock " + x + " " + y + " " + z + " void_reclaimer:station_core[facing=north]");
                command(server, space, pos, "setblock " + x + " " + y + " " + (z + 1) + " minecraft:stone");
                command(server, space, pos, "setblock " + x + " " + y + " " + (z + 2) + " void_reclaimer:docking_clamp[facing=south]");
                StationCoreBlockEntity core = (StationCoreBlockEntity) space.getBlockEntity(pos);
                core.setStationName(stationName);
                helper.assertTrue(StationAssembly.assemble(core) == StationAssembly.Result.ASSEMBLED, "station assembly failed");
                helper.runAfterDelay(5, () -> {
                    var visitor = shipNamed(space, name);
                    var clamp = clampOf(space, stationName);
                    helper.assertTrue(visitor != null && clamp != null, "no visitor or clamp");
                    var body = dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(visitor);
                    body.teleport(new Vector3d(visitor.logicalPose().position()).add(0, 0, -1.9), new Quaterniond(visitor.logicalPose().orientation()));
                    // The ship it was before the crossing, and where that one's blocks lay: 80,000 west of where they lie in it now.
                    java.util.UUID old = new java.util.UUID(0x7E57L, 0xD0C6L);
                    BlockPos lay = StationAssembly.blocksOf(space, visitor).get(0);
                    var laid = new com.voidreclaimer.earth.Relaid(lay.west(80_000), lay, 0);
                    net.minecraft.nbt.CompoundTag data = visitor.getUserDataTag() == null ? new net.minecraft.nbt.CompoundTag() : visitor.getUserDataTag();
                    com.voidreclaimer.earth.FormerShips.crossed(data, old, visitor.getUniqueId(), laid);
                    visitor.setUserDataTag(data);
                    // A link made on the old ship at the place that would be {@code at} by the list, as if the plot had been used again.
                    java.util.function.Function<BlockPos, java.util.Optional<com.voidreclaimer.helper.HelperLinks>> found = at -> com.voidreclaimer.earth.FormerShips.follow(space,
                            com.voidreclaimer.helper.HelperLinks.EMPTY.withDestination(at.west(80_000)).madeIn(space.dimension()).withShips(java.util.Map.of(at.west(80_000), old)));
                    var before = found.apply(lay).flatMap(com.voidreclaimer.helper.HelperLinks::destination);
                    helper.runAfterDelay(5, () -> {
                        var docked = clamp.dock();
                        helper.runAfterDelay(5, () -> {
                            var released = clamp.release();
                            var free = shipNamed(space, name);
                            var kept = free == null ? null : free.getUserDataTag();
                            var after = free == null ? null : found.apply(lay).flatMap(com.voidreclaimer.helper.HelperLinks::destination);
                            boolean itsBlock = after != null && after.isPresent() && StationAssembly.blocksOf(space, free).contains(after.get());
                            var beside = free == null ? null : found.apply(lay.east(5_000));
                            remove(server, space, pos, stationName);
                            if (free != null) {
                                remove(server, space, pos, name);
                            }
                            helper.assertTrue(before.equals(java.util.Optional.of(lay)), "before the dock the link is not found on the ship: " + before + ", not " + lay);
                            helper.assertTrue(docked == com.voidreclaimer.station.DockingClampBlockEntity.Status.DOCKED
                                    && released == com.voidreclaimer.station.DockingClampBlockEntity.Status.RELEASED, "docked " + docked + ", let go " + released);
                            helper.assertTrue(kept != null && kept.contains("void_reclaimer_was"), "the ship let go has not its own data back: " + kept);
                            helper.assertTrue(itsBlock, "docked and let go, the link of before the crossing is not at a block of the ship: " + after);
                            helper.assertTrue(beside.isEmpty(), "a place the ship never had a block at is taken for one of its: " + beside);
                            helper.succeed();
                        });
                    });
                });
            });
        });
    }

    /**
     * {@code debug clamp} on a clamp that answers "no visitor" says how far off the nearest vessel is (idea t1122b-clamp-no-visitor-why): a
     * three-stone bar two cells clear of the clamp's face lies about 2 south of the cell in front of it, and lifted a block and a third it lies
     * about that far above it, the largest offset first.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aClampWithNoVisitorSaysHowFarOffTheNearestVesselIs(GameTestHelper helper) {
        BlockPos pos = new BlockPos(116_200, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        space.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, true);
        helper.runAfterDelay(5, () -> {
            clearArea(server, space, pos);
            int x = pos.getX(), y = pos.getY(), z = pos.getZ();
            command(server, space, pos, "fill " + x + " " + y + " " + (z + 5) + " " + x + " " + y + " " + (z + 7) + " minecraft:stone");
            command(server, space, pos, "sable assemble connected " + x + " " + y + " " + (z + 5));
            helper.runAfterDelay(2, () -> {
                AeronauticsGameTests.nameShip(server, space, pos.south(6));
                command(server, space, pos, "setblock " + x + " " + y + " " + z + " void_reclaimer:station_core[facing=north]");
                command(server, space, pos, "setblock " + x + " " + y + " " + (z + 1) + " minecraft:stone");
                command(server, space, pos, "setblock " + x + " " + y + " " + (z + 2) + " void_reclaimer:docking_clamp[facing=south]");
                StationCoreBlockEntity core = (StationCoreBlockEntity) space.getBlockEntity(pos);
                core.setStationName("WhyNone");
                helper.assertTrue(StationAssembly.assemble(core) == StationAssembly.Result.ASSEMBLED, "station assembly failed");
                helper.runAfterDelay(5, () -> {
                    String name = "vr_test_" + pos.getX();
                    var visitor = shipNamed(space, name);
                    var clamp = clampOf(space, "WhyNone");
                    helper.assertTrue(visitor != null && clamp != null, "no visitor or clamp");
                    helper.assertTrue(clamp.dock() == com.voidreclaimer.station.DockingClampBlockEntity.Status.NO_VISITOR, "the clamp found a visitor two cells off");
                    String far = clampLine(space, "WhyNone");
                    java.util.regex.Pattern ahead = java.util.regex.Pattern.compile("no visitor in front of it: the nearest vessel, \"" + name
                            + "\", has a block 2(\\.\\d)? south of the cell in front of the clamp, \\d(\\.\\d)? blocks off\\)");
                    helper.assertTrue(ahead.matcher(far).find(), "two cells off, the clamp's line reads: " + far);
                    var body = dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(visitor);
                    body.teleport(new Vector3d(visitor.logicalPose().position()).add(0, 1.3, -1.0), new Quaterniond(visitor.logicalPose().orientation()));
                    helper.runAfterDelay(5, () -> {
                        var status = clamp.dock();
                        String high = clampLine(space, "WhyNone");
                        remove(server, space, pos, "WhyNone");
                        remove(server, space, pos, name);
                        helper.assertTrue(status == com.voidreclaimer.station.DockingClampBlockEntity.Status.NO_VISITOR, "a bar a block and a third too high docked: " + status);
                        java.util.regex.Pattern above = java.util.regex.Pattern.compile("has a block 1\\.[23] above and 1(\\.\\d)? south of the cell in front of the clamp");
                        helper.assertTrue(above.matcher(high).find(), "lifted, the clamp's line reads: " + high);
                        helper.succeed();
                    });
                });
            });
        });
    }

    /** The line {@code debug clamp} gives the clamp on the station named {@code station}. */
    private static String clampLine(ServerLevel space, String station) {
        return com.voidreclaimer.debug.ClampsReadout.lines(space, Vec3.ZERO).stream().filter(line -> line.contains(station + ": clamp at")).findFirst().orElse("(no line for " + station + ")");
    }

    /**
     * A computer that asked a Docking Clamp to be told hears {@code vr_docked} and {@code vr_undocked}, each with the ship's name; one
     * that did not ask hears nothing, and neither does one that stopped listening.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aListeningComputerHearsItsClamp(GameTestHelper helper) {
        BlockPos pos = new BlockPos(116_800, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        space.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, true);
        helper.runAfterDelay(5, () -> {
            clearArea(server, space, pos);
            int x = pos.getX(), y = pos.getY(), z = pos.getZ();
            command(server, space, pos, "fill " + x + " " + y + " " + (z + 5) + " " + x + " " + y + " " + (z + 7) + " minecraft:stone");
            command(server, space, pos, "sable assemble connected " + x + " " + y + " " + (z + 5));
            helper.runAfterDelay(2, () -> {
                AeronauticsGameTests.nameShip(server, space, pos.south(6));
                command(server, space, pos, "setblock " + x + " " + y + " " + z + " void_reclaimer:station_core[facing=north]");
                command(server, space, pos, "setblock " + x + " " + y + " " + (z + 1) + " minecraft:stone");
                command(server, space, pos, "setblock " + x + " " + y + " " + (z + 2) + " void_reclaimer:docking_clamp[facing=south]");
                StationCoreBlockEntity core = (StationCoreBlockEntity) space.getBlockEntity(pos);
                core.setStationName("DockHeard");
                helper.assertTrue(StationAssembly.assemble(core) == StationAssembly.Result.ASSEMBLED, "station assembly failed");
                helper.runAfterDelay(5, () -> {
                    String name = "vr_test_" + pos.getX();
                    var visitor = shipNamed(space, name);
                    var clamp = clampOf(space, "DockHeard");
                    helper.assertTrue(visitor != null && clamp != null, "no visitor or no clamp");
                    var body = dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(visitor);
                    body.teleport(new Vector3d(visitor.logicalPose().position()).add(0, 0, -1.9), new Quaterniond(visitor.logicalPose().orientation()));
                    helper.runAfterDelay(5, () -> {
                        var beside = new CCPeripheralGameTests.TestComputer("top");
                        var silent = new CCPeripheralGameTests.TestComputer("bottom");
                        String problem;
                        try {
                            problem = heardAtTheClamp(space, clamp, name, beside, silent);
                        } catch (dan200.computercraft.api.lua.LuaException | RuntimeException e) {
                            problem = "it threw " + e;
                        }
                        com.voidreclaimer.compat.cc.ListeningComputers.stop(space, clamp.getBlockPos(), beside);
                        remove(server, space, pos, "DockHeard");
                        if (shipNamed(space, name) != null) {
                            remove(server, space, pos, name);
                        }
                        helper.assertTrue(problem == null, problem);
                        helper.succeed();
                    });
                });
            });
        });
    }

    /** Docks and lets go at {@code clamp} with {@code beside} listening and {@code silent} not; what went wrong, or null. */
    private static String heardAtTheClamp(ServerLevel space, com.voidreclaimer.station.DockingClampBlockEntity clamp, String name,
            CCPeripheralGameTests.TestComputer beside, CCPeripheralGameTests.TestComputer silent) throws dan200.computercraft.api.lua.LuaException {
        CCPeripheralGameTests.Lookup lookup = CCPeripheralGameTests.Lookup.whole(space, clamp.getBlockPos());
        if (!Boolean.TRUE.equals(lookup.call(beside, "listen")[0]) || !Boolean.FALSE.equals(lookup.call(beside, "listen")[0])) {
            return "listen() answered wrongly";
        }
        if (clamp.release() != com.voidreclaimer.station.DockingClampBlockEntity.Status.EMPTY || !beside.events.isEmpty()) {
            return "letting go of nothing was told: " + CCPeripheralGameTests.describe(beside);
        }
        // dock() and release() need the main thread, which the test lookup has no Lua machine for: the clamp is asked itself.
        Object docked = clamp.dock();
        if (docked != com.voidreclaimer.station.DockingClampBlockEntity.Status.DOCKED || beside.events.size() != 1) {
            return "dock() answered " + docked + " and the computer got " + CCPeripheralGameTests.describe(beside);
        }
        Object[] in = beside.events.get(0);
        if (in.length != 3 || !com.voidreclaimer.compat.cc.CCEventBridge.DOCKED.equals(in[0]) || !"vr_docked".equals(in[0]) || !"top".equals(in[1]) || !name.equals(in[2])) {
            return "the docking read " + CCPeripheralGameTests.describe(beside);
        }
        Object released = clamp.release();
        if (released != com.voidreclaimer.station.DockingClampBlockEntity.Status.RELEASED || beside.events.size() != 2) {
            return "release() answered " + released + " and the computer got " + CCPeripheralGameTests.describe(beside);
        }
        Object[] out = beside.events.get(1);
        if (out.length != 3 || !com.voidreclaimer.compat.cc.CCEventBridge.UNDOCKED.equals(out[0]) || !"vr_undocked".equals(out[0]) || !"top".equals(out[1]) || !name.equals(out[2])) {
            return "the letting go read " + CCPeripheralGameTests.describe(beside);
        }
        if (!silent.events.isEmpty()) {
            return "a computer that never asked got " + CCPeripheralGameTests.describe(silent);
        }
        if (!Boolean.TRUE.equals(lookup.call(beside, "stopListening")[0]) || com.voidreclaimer.compat.cc.ListeningComputers.count(space, clamp.getBlockPos()) != 0) {
            return "stopListening() did not end it";
        }
        return null;
    }

    /** What the test listeners heard of the docking and letting go of ships named {@code name}, in order. */
    private static List<net.neoforged.bus.api.Event> dockings(String name) {
        return TestEventListeners.SHIP_DOCKINGS.stream().filter(event -> name.equals(
                event instanceof com.voidreclaimer.api.event.ShipDockedEvent in ? in.getName() : ((com.voidreclaimer.api.event.ShipUndockedEvent) event).getName())).toList();
    }

    /**
     * A pilot stays in the chair when their ship docks and when it is let go: the Helm moves between plots, and the seat goes with it.
     * The Helm's readout says it is docked, and where, while the clamp holds it, and names the vessel again once it is let go.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aPilotStaysInTheChairThroughDockingAndRelease(GameTestHelper helper) {
        BlockPos pos = new BlockPos(103_400, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        space.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, true);
        helper.runAfterDelay(5, () -> {
            clearArea(server, space, pos);
            int x = pos.getX(), y = pos.getY(), z = pos.getZ();
            command(server, space, pos, "fill " + x + " " + y + " " + (z + 5) + " " + x + " " + y + " " + (z + 7) + " minecraft:stone");
            command(server, space, pos, "setblock " + x + " " + (y + 1) + " " + (z + 6) + " void_reclaimer:helm[facing=north]");
            command(server, space, pos, "sable assemble connected " + x + " " + y + " " + (z + 5));
            helper.runAfterDelay(2, () -> {
                AeronauticsGameTests.nameShip(server, space, pos.south(6));
                command(server, space, pos, "setblock " + x + " " + y + " " + z + " void_reclaimer:station_core[facing=north]");
                command(server, space, pos, "setblock " + x + " " + y + " " + (z + 1) + " minecraft:stone");
                command(server, space, pos, "setblock " + x + " " + y + " " + (z + 2) + " void_reclaimer:docking_clamp[facing=south]");
                // A second ship with a free clamp, close by: once docked, the Helm must not show the way to it.
                command(server, space, pos, "setblock " + (x + 6) + " " + y + " " + z + " minecraft:stone");
                command(server, space, pos, "setblock " + (x + 6) + " " + y + " " + (z + 1) + " void_reclaimer:docking_clamp[facing=south]");
                command(server, space, pos, "sable assemble connected " + (x + 6) + " " + y + " " + z);
                StationCoreBlockEntity core = (StationCoreBlockEntity) space.getBlockEntity(pos);
                core.setStationName("DockSeat");
                helper.assertTrue(StationAssembly.assemble(core) == StationAssembly.Result.ASSEMBLED, "station assembly failed");
                helper.runAfterDelay(5, () -> {
                    var visitor = shipNamed(space, "vr_test_" + pos.getX());
                    helper.assertTrue(visitor != null, "no visitor ship");
                    var body = dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(visitor);
                    body.teleport(new Vector3d(visitor.logicalPose().position()).add(0, 0, -1.9), new Quaterniond(visitor.logicalPose().orientation()));
                    helper.runAfterDelay(5, () -> {
                        var helm = com.voidreclaimer.ship.Ships.helmNearest(space, visitor,
                                new net.minecraft.world.phys.Vec3(visitor.logicalPose().position().x(), visitor.logicalPose().position().y(), visitor.logicalPose().position().z()));
                        helper.assertTrue(helm != null, "no Helm on the visitor");
                        var where = visitor.logicalPose().transformPosition(net.minecraft.world.phys.Vec3.atBottomCenterOf(helm.getBlockPos()));
                        var player = TestPlayers.survivalInDeepSpace(helper, where.x, where.y + 1, where.z);
                        var pilot = server.getPlayerList().getPlayer(player.getUUID());
                        helper.assertTrue(pilot != null && helm.seat(pilot), "the pilot could not sit");
                        var clamp = clampOf(space, "DockSeat");
                        helper.assertTrue(clamp != null, "no clamp aboard the station");
                        var station = com.voidreclaimer.ship.Ships.shipAt(space, clamp.getBlockPos());
                        int recorded = space.capturedBlockSnapshots.size();
                        var docked = clamp.dock();
                        int leftRecorded = space.capturedBlockSnapshots.size() - recorded;
                        helper.assertTrue(docked == com.voidreclaimer.station.DockingClampBlockEntity.Status.DOCKED, "the clamp did not dock: " + docked);
                        // Docking a vessel with a Helm once left the Helm's top recorded as an item use's change, told with the next placing.
                        helper.assertTrue(leftRecorded == 0, "docking left " + leftRecorded + " block changes recorded as an item use's: " + space.capturedBlockSnapshots);
                        String vessel = "vr_test_" + pos.getX();
                        // The Helm looks for its clamp once a second.
                        helper.runAfterDelay(25, () -> {
                            helper.assertTrue(pilot.getVehicle() instanceof com.voidreclaimer.ship.HelmSeat, "docking threw the pilot out of the chair");
                            var seat = (com.voidreclaimer.ship.HelmSeat) pilot.getVehicle();
                            helper.assertTrue(com.voidreclaimer.ship.Ships.shipAt(space, seat.helmPos()) == station, "the seat is not on the station");
                            helper.assertTrue(space.getBlockEntity(seat.helmPos()) instanceof com.voidreclaimer.ship.HelmBlockEntity at && at.pilot() == pilot, "the Helm does not know its pilot");
                            var held = ((com.voidreclaimer.ship.HelmBlockEntity) space.getBlockEntity(seat.helmPos())).readout();
                            helper.assertTrue(held.docked() && "DockSeat".equals(held.dockedTo()) && vessel.equals(held.vessel()),
                                    "a docked Helm reads docked " + held.docked() + " to '" + held.dockedTo() + "' as '" + held.vessel() + "'");
                            helper.assertTrue(held.approach() == null, "a docked Helm still shows an approach, to '"
                                    + (held.approach() == null ? "" : held.approach().station()) + "'");
                            var dockedHelm = (com.voidreclaimer.ship.HelmBlockEntity) space.getBlockEntity(seat.helmPos());
                            String helmSays = ClimateShieldGameTests.goggles(dockedHelm::addMachineLines);
                            helper.assertTrue(helmSays.contains("Pilot: " + pilot.getName().getString()) && helmSays.contains("Vessel: " + vessel)
                                    && helmSays.contains("Docked: DockSeat") && helmSays.contains("No thrusters"), "a docked Helm's goggles: " + helmSays);
                            String clampSays = ClimateShieldGameTests.goggles(clamp::addMachineLines);
                            helper.assertTrue(clampSays.contains("Holding " + vessel) && clampSays.contains("Sneak-use it to let go"), "a clamp docked by hand: " + clampSays);
                            var released = clamp.release();
                            helper.assertTrue(released == com.voidreclaimer.station.DockingClampBlockEntity.Status.RELEASED, "the clamp did not let go: " + released);
                            var ship = shipNamed(space, "vr_test_" + pos.getX());
                            helper.assertTrue(ship != null, "no ship after the release");
                            helper.runAfterDelay(25, () -> {
                                boolean seated = pilot.getVehicle() instanceof com.voidreclaimer.ship.HelmSeat;
                                boolean aboard = seated && com.voidreclaimer.ship.Ships.shipAt(space, ((com.voidreclaimer.ship.HelmSeat) pilot.getVehicle()).helmPos()) == ship;
                                var free = seated && space.getBlockEntity(((com.voidreclaimer.ship.HelmSeat) pilot.getVehicle()).helmPos())
                                        instanceof com.voidreclaimer.ship.HelmBlockEntity at ? at.readout() : null;
                                TestPlayers.remove(player);
                                remove(server, space, pos, "DockSeat");
                                remove(server, space, pos, "vr_test_" + pos.getX());
                                helper.assertTrue(seated, "the release threw the pilot out of the chair");
                                helper.assertTrue(aboard, "the seat is not on the released ship");
                                helper.assertTrue(free != null && !free.docked() && free.dockedTo().isEmpty() && vessel.equals(free.vessel()),
                                        "a released Helm reads " + (free == null ? "nothing" : "docked " + free.docked() + " to '" + free.dockedTo() + "' as '" + free.vessel() + "'"));
                                helper.succeed();
                            });
                        });
                    });
                });
            });
        });
    }

    /**
     * The computer of a ship that docks hears it (n1116z-ap-docked-ship-events): the Helm moves into the station's plot and CC starts its
     * computer again, so {@code vr_docked} and the station's name wait at the Helm's new place for the first computer that listens to it,
     * once. When the clamp lets the ship go the same goes for {@code vr_undocked} at the Helm of the new ship, with the station it left.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aDockedShipsOwnComputerHearsItDockAndLetGo(GameTestHelper helper) {
        BlockPos pos = new BlockPos(426_000, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        space.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, true);
        helper.runAfterDelay(5, () -> {
            clearArea(server, space, pos);
            int x = pos.getX(), y = pos.getY(), z = pos.getZ();
            command(server, space, pos, "fill " + x + " " + y + " " + (z + 5) + " " + x + " " + y + " " + (z + 7) + " minecraft:stone");
            command(server, space, pos, "setblock " + x + " " + (y + 1) + " " + (z + 6) + " void_reclaimer:helm[facing=north]");
            command(server, space, pos, "sable assemble connected " + x + " " + y + " " + (z + 5));
            helper.runAfterDelay(2, () -> {
                AeronauticsGameTests.nameShip(server, space, pos.south(6));
                command(server, space, pos, "setblock " + x + " " + y + " " + z + " void_reclaimer:station_core[facing=north]");
                command(server, space, pos, "setblock " + x + " " + y + " " + (z + 1) + " minecraft:stone");
                command(server, space, pos, "setblock " + x + " " + y + " " + (z + 2) + " void_reclaimer:docking_clamp[facing=south]");
                StationCoreBlockEntity core = (StationCoreBlockEntity) space.getBlockEntity(pos);
                core.setStationName("DockHelmHears");
                helper.assertTrue(StationAssembly.assemble(core) == StationAssembly.Result.ASSEMBLED, "station assembly failed");
                helper.runAfterDelay(5, () -> {
                    String vessel = "vr_test_" + pos.getX();
                    var visitor = shipNamed(space, vessel);
                    var clamp = clampOf(space, "DockHelmHears");
                    helper.assertTrue(visitor != null && clamp != null, "no visitor or no clamp");
                    var body = dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(visitor);
                    body.teleport(new Vector3d(visitor.logicalPose().position()).add(0, 0, -1.9), new Quaterniond(visitor.logicalPose().orientation()));
                    helper.runAfterDelay(5, () -> {
                        var docking = new CCPeripheralGameTests.TestComputer("top");
                        var leaving = new CCPeripheralGameTests.TestComputer("left");
                        var late = new CCPeripheralGameTests.TestComputer("right");
                        String problem;
                        try {
                            problem = heardAtTheHelm(space, clamp, vessel, docking, leaving, late);
                        } catch (RuntimeException e) {
                            problem = "it threw " + e;
                        }
                        remove(server, space, pos, "DockHelmHears");
                        if (shipNamed(space, vessel) != null) {
                            remove(server, space, pos, vessel);
                        }
                        helper.assertTrue(problem == null, problem);
                        helper.succeed();
                    });
                });
            });
        });
    }

    /** Docks and lets go at {@code clamp}; what went wrong with the Helm's events, or null. {@code docking} listens at the dock, {@code leaving} at the letting go. */
    private static String heardAtTheHelm(ServerLevel space, com.voidreclaimer.station.DockingClampBlockEntity clamp, String vessel,
            CCPeripheralGameTests.TestComputer docking, CCPeripheralGameTests.TestComputer leaving, CCPeripheralGameTests.TestComputer late) {
        var status = clamp.dock();
        if (status != com.voidreclaimer.station.DockingClampBlockEntity.Status.DOCKED) {
            return "the clamp did not dock: " + status;
        }
        var station = com.voidreclaimer.ship.Ships.shipAt(space, clamp.getBlockPos());
        com.voidreclaimer.ship.HelmBlockEntity docked = helmHeldBy(space, station, clamp);
        if (docked == null) {
            return "no Helm of the visitor aboard the station";
        }
        if (com.voidreclaimer.compat.cc.ListeningComputers.held(space, docked.getBlockPos()) != 1) {
            return "the docking is not kept for the Helm's computer: " + com.voidreclaimer.compat.cc.ListeningComputers.held(space, docked.getBlockPos());
        }
        com.voidreclaimer.compat.cc.ListeningComputers.listen(docked, docking);
        String heard = CCPeripheralGameTests.describe(docking);
        if (!"[[vr_docked, top, DockHelmHears]]".equals(heard)) {
            return "the docked Helm's computer heard " + heard;
        }
        com.voidreclaimer.compat.cc.ListeningComputers.listen(docked, late);
        if (!late.events.isEmpty() || com.voidreclaimer.compat.cc.ListeningComputers.held(space, docked.getBlockPos()) != 0) {
            return "the docking is handed over once; a second computer heard " + CCPeripheralGameTests.describe(late);
        }
        com.voidreclaimer.compat.cc.ListeningComputers.stop(docked, docking);
        com.voidreclaimer.compat.cc.ListeningComputers.stop(docked, late);
        var released = clamp.release();
        if (released != com.voidreclaimer.station.DockingClampBlockEntity.Status.RELEASED) {
            return "the clamp did not let go: " + released;
        }
        var ship = shipNamed(space, vessel);
        if (ship == null) {
            return "no ship after the release";
        }
        com.voidreclaimer.ship.HelmBlockEntity free = null;
        for (BlockPos at : com.voidreclaimer.ship.Ships.blocksOf(space, ship)) {
            if (space.getBlockEntity(at) instanceof com.voidreclaimer.ship.HelmBlockEntity helm) {
                free = helm;
            }
        }
        if (free == null) {
            return "no Helm on the ship let go";
        }
        if (com.voidreclaimer.compat.cc.ListeningComputers.held(space, free.getBlockPos()) != 1) {
            return "the letting go is not kept for the Helm's computer: " + com.voidreclaimer.compat.cc.ListeningComputers.held(space, free.getBlockPos());
        }
        com.voidreclaimer.compat.cc.ListeningComputers.listen(free, leaving);
        String left = CCPeripheralGameTests.describe(leaving);
        com.voidreclaimer.compat.cc.ListeningComputers.stop(free, leaving);
        return "[[vr_undocked, left, DockHelmHears]]".equals(left) ? null : "the freed Helm's computer heard " + left;
    }

    /** The Helm on {@code station} that {@code clamp} holds, or null. */
    private static com.voidreclaimer.ship.HelmBlockEntity helmHeldBy(ServerLevel space, dev.ryanhcode.sable.sublevel.ServerSubLevel station,
            com.voidreclaimer.station.DockingClampBlockEntity clamp) {
        for (BlockPos at : com.voidreclaimer.ship.Ships.blocksOf(space, station)) {
            if (space.getBlockEntity(at) instanceof com.voidreclaimer.ship.HelmBlockEntity helm && clamp.holds(at)) {
                return helm;
            }
        }
        return null;
    }

    /**
     * A script that starts on a docked ship learns where it is (n1116z-ap-docked-here): a computer that listens to the Helm of a ship a
     * clamp holds, and was not handed the dock's own {@code vr_docked}, hears {@code vr_docked_here} with the station's name and the clamp's
     * middle in the world, once. One that listens to a Helm no clamp holds, or that is handed the dock's event, hears no such thing.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aScriptStartingOnADockedShipLearnsWhereItIs(GameTestHelper helper) {
        BlockPos pos = new BlockPos(427_000, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        space.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, true);
        helper.runAfterDelay(5, () -> {
            clearArea(server, space, pos);
            int x = pos.getX(), y = pos.getY(), z = pos.getZ();
            command(server, space, pos, "fill " + x + " " + y + " " + (z + 5) + " " + x + " " + y + " " + (z + 7) + " minecraft:stone");
            command(server, space, pos, "setblock " + x + " " + (y + 1) + " " + (z + 6) + " void_reclaimer:helm[facing=north]");
            command(server, space, pos, "sable assemble connected " + x + " " + y + " " + (z + 5));
            helper.runAfterDelay(2, () -> {
                AeronauticsGameTests.nameShip(server, space, pos.south(6));
                command(server, space, pos, "setblock " + x + " " + y + " " + z + " void_reclaimer:station_core[facing=north]");
                command(server, space, pos, "setblock " + x + " " + y + " " + (z + 1) + " minecraft:stone");
                command(server, space, pos, "setblock " + x + " " + y + " " + (z + 2) + " void_reclaimer:docking_clamp[facing=south]");
                StationCoreBlockEntity core = (StationCoreBlockEntity) space.getBlockEntity(pos);
                core.setStationName("DockHereLearns");
                helper.assertTrue(StationAssembly.assemble(core) == StationAssembly.Result.ASSEMBLED, "station assembly failed");
                helper.runAfterDelay(5, () -> {
                    String vessel = "vr_test_" + pos.getX();
                    var visitor = shipNamed(space, vessel);
                    var clamp = clampOf(space, "DockHereLearns");
                    helper.assertTrue(visitor != null && clamp != null, "no visitor or no clamp");
                    var body = dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(visitor);
                    body.teleport(new Vector3d(visitor.logicalPose().position()).add(0, 0, -1.9), new Quaterniond(visitor.logicalPose().orientation()));
                    helper.runAfterDelay(5, () -> {
                        String problem;
                        try {
                            problem = learnedWhereItIs(space, clamp, visitor);
                        } catch (RuntimeException e) {
                            problem = "it threw " + e;
                        }
                        remove(server, space, pos, "DockHereLearns");
                        if (shipNamed(space, vessel) != null) {
                            remove(server, space, pos, vessel);
                        }
                        helper.assertTrue(problem == null, problem);
                        helper.succeed();
                    });
                });
            });
        });
    }

    /**
     * Lets the server's queued tasks run until {@code done} or a few hundred tries: a computer is told {@code vr_docked_here} a tick after it
     * listens, from the server's thread ({@code HelmPeripheral.listen}), and this test is on that thread.
     */
    private static void settle(ServerLevel space, java.util.function.BooleanSupplier done) {
        int[] tries = {0};
        space.getServer().managedBlock(() -> done.getAsBoolean() || ++tries[0] > 200);
    }

    /** What went wrong with {@code vr_docked_here} on {@code visitor}'s Helm as {@code clamp} docks it, or null. */
    private static String learnedWhereItIs(ServerLevel space, com.voidreclaimer.station.DockingClampBlockEntity clamp, dev.ryanhcode.sable.sublevel.ServerSubLevel visitor) {
        var lua = new com.voidreclaimer.compat.cc.HelmPeripheral();
        com.voidreclaimer.ship.HelmBlockEntity free = null;
        for (BlockPos at : com.voidreclaimer.ship.Ships.blocksOf(space, visitor)) {
            if (space.getBlockEntity(at) instanceof com.voidreclaimer.ship.HelmBlockEntity helm) {
                free = helm;
            }
        }
        if (free == null) {
            return "no Helm on the visitor";
        }
        var before = new CCPeripheralGameTests.TestComputer("front");
        lua.listen(free, before);
        settle(space, () -> false);
        com.voidreclaimer.compat.cc.ListeningComputers.stop(free, before);
        if (!before.events.isEmpty()) {
            return "a computer listening to the Helm of a ship no clamp holds heard " + CCPeripheralGameTests.describe(before);
        }
        var status = clamp.dock();
        if (status != com.voidreclaimer.station.DockingClampBlockEntity.Status.DOCKED) {
            return "the clamp did not dock: " + status;
        }
        var station = com.voidreclaimer.ship.Ships.shipAt(space, clamp.getBlockPos());
        com.voidreclaimer.ship.HelmBlockEntity docked = helmHeldBy(space, station, clamp);
        if (docked == null) {
            return "no Helm of the visitor aboard the station";
        }
        var told = new CCPeripheralGameTests.TestComputer("top");
        var starting = new CCPeripheralGameTests.TestComputer("left");
        lua.listen(docked, told);
        if (!"[[vr_docked, top, DockHereLearns]]".equals(CCPeripheralGameTests.describe(told))) {
            return "the computer handed the dock heard " + CCPeripheralGameTests.describe(told) + ", not the dock alone";
        }
        boolean added = lua.listen(docked, starting);
        settle(space, () -> !starting.events.isEmpty());
        if (!added || starting.events.size() != 1) {
            return "a computer starting on the docked ship heard " + CCPeripheralGameTests.describe(starting);
        }
        Object[] here = starting.events.get(0);
        var middle = com.voidreclaimer.ship.Ships.worldCentre(space, clamp.getBlockPos());
        if (here.length != 6 || !"vr_docked_here".equals(here[0]) || !com.voidreclaimer.compat.cc.CCEventBridge.DOCKED_HERE.equals(here[0]) || !"left".equals(here[1])
                || !"DockHereLearns".equals(here[2]) || !(here[3] instanceof Double hx) || !(here[4] instanceof Double hy) || !(here[5] instanceof Double hz)
                || Math.abs(hx - middle.x) > 1.0E-6 || Math.abs(hy - middle.y) > 1.0E-6 || Math.abs(hz - middle.z) > 1.0E-6) {
            return "the docked script was told " + CCPeripheralGameTests.describe(starting) + ", not the station and the clamp's middle " + middle;
        }
        boolean again = lua.listen(docked, starting);
        settle(space, () -> false);
        if (again || starting.events.size() != 1) {
            return "listening again told it once more: " + CCPeripheralGameTests.describe(starting);
        }
        if (told.events.size() != 1) {
            return "a computer already listening was told too: " + CCPeripheralGameTests.describe(told);
        }
        com.voidreclaimer.compat.cc.ListeningComputers.stop(docked, told);
        com.voidreclaimer.compat.cc.ListeningComputers.stop(docked, starting);
        return null;
    }

    /**
     * A Helm shows the way in to the nearest free clamp (docking mode, UI 5.3): the station's name, how far the hull is from the
     * clamp's face, and how far off it is turned, against the tolerance. When the clamp then turns the ship away for being turned
     * too far, the readout says why.
     * In a batch of its own: for 12 ticks it sets the config {@code ship.dockingRange} to 1, which every Helm on the server reads, and a
     * script's {@code approachDock} flying beside it in another test then ended {@code out_of_range} (seen 2026-11-12).
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "docking_range")
    public static void aHelmShowsTheWayInToAClamp(GameTestHelper helper) {
        BlockPos pos = new BlockPos(117_800, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        space.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, true);
        helper.runAfterDelay(5, () -> {
            clearArea(server, space, pos);
            int x = pos.getX(), y = pos.getY(), z = pos.getZ();
            command(server, space, pos, "fill " + x + " " + y + " " + (z + 5) + " " + x + " " + y + " " + (z + 7) + " minecraft:stone");
            command(server, space, pos, "setblock " + x + " " + (y + 1) + " " + (z + 6) + " void_reclaimer:helm[facing=north]");
            command(server, space, pos, "sable assemble connected " + x + " " + y + " " + (z + 5));
            helper.runAfterDelay(2, () -> {
                AeronauticsGameTests.nameShip(server, space, pos.south(6));
                command(server, space, pos, "setblock " + x + " " + y + " " + z + " void_reclaimer:station_core[facing=north]");
                command(server, space, pos, "setblock " + x + " " + y + " " + (z + 1) + " minecraft:stone");
                command(server, space, pos, "setblock " + x + " " + y + " " + (z + 2) + " void_reclaimer:docking_clamp[facing=south]");
                StationCoreBlockEntity core = (StationCoreBlockEntity) space.getBlockEntity(pos);
                core.setStationName("DockAhead");
                helper.assertTrue(StationAssembly.assemble(core) == StationAssembly.Result.ASSEMBLED, "station assembly failed");
                // The Helm picks its clamp again every ten ticks, once the visitor's new plot ticks (PlotTicks).
                PlotTicks.whenAboardTicks(helper, () -> shipNamed(space, "vr_test_" + pos.getX()), 15, () -> {
                    var visitor = shipNamed(space, "vr_test_" + pos.getX());
                    helper.assertTrue(visitor != null, "no visitor ship");
                    var helm = com.voidreclaimer.ship.Ships.helmNearest(space, visitor,
                            new Vec3(visitor.logicalPose().position().x(), visitor.logicalPose().position().y(), visitor.logicalPose().position().z()));
                    helper.assertTrue(helm != null, "no Helm on the visitor");
                    var ahead = helm.readout().approach();
                    helper.assertTrue(ahead != null, "the Helm sees no clamp two blocks ahead");
                    // The hull starts at z + 5 and the cell in front of the clamp is z + 3, so its middle is a block and a half away.
                    helper.assertTrue("DockAhead".equals(ahead.station()) && ahead.distance() > 1.0 && ahead.distance() < 2.0,
                            "the approach names '" + ahead.station() + "' " + ahead.distance() + " blocks away");
                    helper.assertTrue(ahead.yaw() < 1.0 && ahead.level() < 1.0 && ahead.tolerance() == 10.0,
                            "a ship built square reads yaw " + ahead.yaw() + ", level " + ahead.level() + " against " + ahead.tolerance());
                    helper.assertTrue(!ahead.powered() && ahead.faceClear() && !ahead.ready()
                            && ahead.refused() == com.voidreclaimer.station.DockingClampBlockEntity.Status.IDLE,
                            "an unpowered clamp reads powered " + ahead.powered() + ", clear " + ahead.faceClear() + ", refused " + ahead.refused());
                    // The range is config ship.dockingRange (the owner's answer of 2026-11-07): a block and a half away is out of a range of 1.
                    double range = com.voidreclaimer.Config.DOCKING_RANGE.get();
                    com.voidreclaimer.Config.DOCKING_RANGE.set(1.0);
                    helper.runAfterDelay(12, () -> {
                        var outOfRange = helm.readout().approach();
                        com.voidreclaimer.Config.DOCKING_RANGE.set(range);
                        helper.assertTrue(outOfRange == null, "with a docking range of 1 the Helm still sees a clamp "
                                + (outOfRange == null ? "" : outOfRange.distance() + " blocks away"));
                        // Twenty degrees off is past the tolerance, and the hull still covers the clamp's front cell, so it is turned away as misaligned.
                        var body = dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(visitor);
                        body.teleport(new Vector3d(visitor.logicalPose().position()).add(0, 0, -1.9),
                                new Quaterniond(visitor.logicalPose().orientation()).rotateY(Math.toRadians(20)));
                        helper.runAfterDelay(15, () -> {
                            var clamp = clampOf(space, "DockAhead");
                            helper.assertTrue(clamp != null, "no clamp aboard the station");
                            var tried = clamp.dock();
                            helper.runAfterDelay(3, () -> {
                                var turned = helm.readout().approach();
                                remove(server, space, pos, "DockAhead");
                                remove(server, space, pos, "vr_test_" + pos.getX());
                                helper.assertTrue(tried == com.voidreclaimer.station.DockingClampBlockEntity.Status.MISALIGNED, "the clamp answered " + tried);
                                helper.assertTrue(turned != null && turned.refused() == com.voidreclaimer.station.DockingClampBlockEntity.Status.MISALIGNED
                                        && turned.yaw() > 15.0 && !turned.ready(),
                                        "after the refusal the approach reads " + (turned == null ? "nothing" : "refused " + turned.refused() + ", yaw " + turned.yaw()));
                                helper.succeed();
                            });
                        });
                    });
                });
            });
        });
    }

    /**
     * A clamp asks every ship what sits in its front cell, in that ship's own coordinates. From far away those coordinates run
     * on into another ship's plot, and the block found there is not the far ship's: the far ship must not count as a visitor.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aClampIgnoresAFarShipWhoseCoordinatesLandInAnotherShip(GameTestHelper helper) {
        BlockPos farPos = new BlockPos(104_000, 200, 3_000);
        BlockPos otherPos = new BlockPos(104_300, 200, 3_000);
        String farName = "vr_test_" + farPos.getX();
        String otherName = "vr_test_" + otherPos.getX();
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        space.setChunkForced(farPos.getX() >> 4, farPos.getZ() >> 4, true);
        space.setChunkForced(otherPos.getX() >> 4, otherPos.getZ() >> 4, true);
        helper.runAfterDelay(5, () -> {
            for (BlockPos pos : List.of(farPos, otherPos)) {
                clearArea(server, space, pos);
                command(server, space, pos, "fill " + pos.getX() + " " + pos.getY() + " " + pos.getZ() + " " + pos.getX() + " " + pos.getY() + " " + (pos.getZ() + 2) + " minecraft:stone");
                command(server, space, pos, "sable assemble connected " + pos.getX() + " " + pos.getY() + " " + pos.getZ());
            }
            helper.runAfterDelay(2, () -> {
                AeronauticsGameTests.nameShip(server, space, farPos.south());
                AeronauticsGameTests.nameShip(server, space, otherPos.south());
                var far = shipNamed(space, farName);
                var other = shipNamed(space, otherName);
                helper.assertTrue(far != null && other != null, "the two ships were not built");
                BlockPos inOther = StationAssembly.blocksOf(space, other).get(0);
                BlockPos front = BlockPos.containing(far.logicalPose().transformPosition(net.minecraft.world.phys.Vec3.atCenterOf(inOther)));
                BlockPos corePos = front.north(3);
                space.setChunkForced(front.getX() >> 4, front.getZ() >> 4, true);
                space.setChunkForced(corePos.getX() >> 4, corePos.getZ() >> 4, true);
                helper.runAfterDelay(5, () -> {
                    int x = corePos.getX(), y = corePos.getY(), z = corePos.getZ();
                    command(server, space, corePos, "setblock " + x + " " + y + " " + z + " void_reclaimer:station_core[facing=north]");
                    command(server, space, corePos, "setblock " + x + " " + y + " " + (z + 1) + " minecraft:stone");
                    command(server, space, corePos, "setblock " + x + " " + y + " " + (z + 2) + " void_reclaimer:docking_clamp[facing=south]");
                    StationCoreBlockEntity core = (StationCoreBlockEntity) space.getBlockEntity(corePos);
                    core.setStationName("FarDock");
                    helper.assertTrue(StationAssembly.assemble(core) == StationAssembly.Result.ASSEMBLED, "station assembly failed");
                    helper.runAfterDelay(5, () -> {
                        var clamp = clampOf(space, "FarDock");
                        helper.assertTrue(clamp != null, "no clamp aboard the station");
                        var station = com.voidreclaimer.ship.Ships.shipAt(space, clamp.getBlockPos());
                        var point = station.logicalPose().transformPosition(net.minecraft.world.phys.Vec3.atCenterOf(clamp.front()));
                        BlockPos seen = BlockPos.containing(far.logicalPose().transformPositionInverse(point));
                        boolean landsOnOther = com.voidreclaimer.ship.Ships.shipAt(space, seen) == other && space.getBlockState(seen).is(Blocks.STONE);
                        var status = clamp.dock();
                        boolean stayed = shipNamed(space, farName) != null;
                        remove(server, space, farPos, "FarDock");
                        remove(server, space, farPos, farName);
                        remove(server, space, otherPos, otherName);
                        helper.assertTrue(landsOnOther, "the far ship's coordinates do not land on the other ship, so this checks nothing: " + seen);
                        helper.assertTrue(stayed, "the clamp pulled in a ship from far away");
                        helper.assertTrue(status == com.voidreclaimer.station.DockingClampBlockEntity.Status.NO_VISITOR, "status " + status);
                        helper.succeed();
                    });
                });
            });
        });
    }

    private static String shipsOver(ServerLevel level, BlockPos pos, ServerPlayer player) {
        StringBuilder text = new StringBuilder("player at " + player.blockPosition() + " in " + player.level().dimension().location() + ", block there " + level.getBlockState(pos) + ", ships:");
        for (var ship : dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(level).getAllSubLevels()) {
            text.append(' ').append(ship.isRemoved() ? "removed" : "at").append(' ').append(ship.logicalPose().position());
        }
        return text.toString();
    }

    /**
     * A ship's blocks are in its plot, where no heightmap sees them: the drizzle has to look up to find the hull. Its own batch: the
     * other tests on Earth clear its ships, and this one's would go with them.
     */
    @GameTest(template = "empty", timeoutTicks = 900, batch = "hull_on_earth")
    public static void aShipsHullKeepsTheDrizzleOff(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel earth = server.getLevel(com.voidreclaimer.earth.RuinedEarth.DIMENSION);
        BlockPos pos = new BlockPos(330, 260, 330);
        earth.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, true);
        helper.runAfterDelay(5, () -> {
            clearArea(server, earth, pos);
            var player = TestPlayers.survivalInDeepSpace(helper, 0.5, 80, 0.5);
            // Far below: the ship has gravity here, and must not fall past the player while the test watches.
            player.teleportTo(earth, pos.getX() + 0.5, pos.getY() - 60, pos.getZ() + 0.5, 0f, 0f);
            helper.assertTrue(com.voidreclaimer.earth.AcidDrizzle.underOpenSky(player), "nothing is over the player yet");
            command(server, earth, pos, "fill " + (pos.getX() - 1) + " " + pos.getY() + " " + (pos.getZ() - 1) + " " + (pos.getX() + 1) + " " + pos.getY() + " " + (pos.getZ() + 1) + " minecraft:iron_block");
            command(server, earth, pos, "sable assemble connected " + pos.getX() + " " + pos.getY() + " " + pos.getZ());
            helper.startSequence()
                    // Assembly takes a moment under load, so this waits for the hull rather than a number of ticks.
                    .thenWaitUntil(() -> helper.assertFalse(com.voidreclaimer.earth.AcidDrizzle.underOpenSky(player), "a ship's hull reads as open sky, " + shipsOver(earth, pos, player)))
                    .thenExecute(() -> {
                        int ground = earth.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, pos.getX(), pos.getZ());
                        earth.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, false);
                        TestPlayers.remove(player);
                        helper.assertFalse(ground > player.getEyeY(), "the blocks are still in the world, so this proves nothing about a ship");
                        helper.succeed();
                    });
        });
    }

    /**
     * A ship's blocks are far away in its plot, so nothing near the body says it is there: a big body has to find it, level or turned.
     * Its own batch: {@code sable teleport @e} and {@code sable remove @e} reach every ship in the level, and would take the other tests'.
     */
    @GameTest(template = "empty", timeoutTicks = 900, batch = "body_at_a_ship")
    public static void aBigBodyStopsAtAShip(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        BlockPos pos = new BlockPos(156_000, 230, 3_000);
        space.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, true);
        helper.runAfterDelay(5, () -> {
            clearArea(server, space, pos);
            var player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() - 1.5, pos.getZ() - 8.0);
            com.voidreclaimer.body.Bodies.store(player, TestBodies.of(helper, TestBodies.SKIFF));
            player.setYRot(0f);
            player.setXRot(0f);
            var ahead = new net.minecraft.world.phys.Vec3(0.0, 0.0, 2.0);
            helper.assertTrue(com.voidreclaimer.body.BoxCollision.resolve(player, ahead) == ahead, "something is in the way before the ship is there");
            command(server, space, pos, "fill " + (pos.getX() - 3) + " " + (pos.getY() - 3) + " " + pos.getZ() + " " + (pos.getX() + 3) + " " + (pos.getY() + 3) + " " + pos.getZ() + " minecraft:iron_block");
            command(server, space, pos, "sable assemble connected " + pos.getX() + " " + pos.getY() + " " + pos.getZ());
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(com.voidreclaimer.body.BoxCollision.resolve(player, ahead).z < 2.0, "the skiff went through a ship ahead of it, " + shipsOver(space, pos, player)))
                    .thenExecute(() -> command(server, space, pos, "sable teleport @e " + pos.getX() + " " + pos.getY() + " " + pos.getZ() + " 45 0"))
                    .thenIdle(5)
                    .thenExecute(() -> {
                        double allowed = com.voidreclaimer.body.BoxCollision.resolve(player, new net.minecraft.world.phys.Vec3(0.0, 0.0, 8.0)).z;
                        command(server, space, pos, "sable remove @e");
                        space.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, false);
                        TestPlayers.remove(player);
                        helper.assertTrue(allowed < 8.0, "the skiff went through a ship turned 45 degrees");
                        helper.succeed();
                    });
        });
    }

    /** Sky light cannot see a ship's hull either: a body in a ship's shade gets no more sun than one in a cave. */
    @GameTest(template = "empty", timeoutTicks = 900)
    public static void aShipsHullShadesABodyFromTheSun(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        BlockPos pos = new BlockPos(154_000, 230, 3_000);
        space.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, true);
        helper.runAfterDelay(5, () -> {
            clearArea(server, space, pos);
            var player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() - 20, pos.getZ() + 0.5);
            long[] shadedAt = {0L};
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(com.voidreclaimer.energy.EnergyTicker.bodySun(player) > 0f, "no sun in the open for the body's charging"))
                    .thenExecute(() -> {
                        float open = com.voidreclaimer.energy.EnergyTicker.sunExposure(player);
                        helper.assertTrue(space.getBrightness(net.minecraft.world.level.LightLayer.SKY, player.blockPosition()) > 0, "no sky light, open " + open);
                        command(server, space, pos, "fill " + (pos.getX() - 1) + " " + pos.getY() + " " + (pos.getZ() - 1) + " " + (pos.getX() + 1) + " " + pos.getY() + " " + (pos.getZ() + 1) + " minecraft:iron_block");
                        command(server, space, pos, "sable assemble connected " + pos.getX() + " " + pos.getY() + " " + pos.getZ());
                    })
                    .thenWaitUntil(() -> helper.assertTrue(com.voidreclaimer.energy.EnergyTicker.sunExposure(player) == 0f,
                            "sun " + com.voidreclaimer.energy.EnergyTicker.sunExposure(player) + " under a hull, " + shipsOver(space, pos, player)))
                    .thenExecute(() -> shadedAt[0] = space.getGameTime())
                    // The body's charging looks at the sun once a second (energy/SunLook), so it may charge on the open sky's answer for
                    // up to a second under the hull, and no longer.
                    .thenWaitUntil(() -> helper.assertTrue(com.voidreclaimer.energy.EnergyTicker.bodySun(player) == 0f, "the body still charges under a hull"))
                    .thenExecute(() -> {
                        long late = space.getGameTime() - shadedAt[0];
                        helper.assertTrue(late <= 20, "the body charged on the open sky for " + late + " ticks under a hull, more than a second");
                    })
                    .thenExecute(() -> {
                        // A Helper Drone's battery reads the same sun, from where the drone is.
                        var drone = com.voidreclaimer.helper.HelperDrone.spawn(space, player.getEyePosition(), com.voidreclaimer.helper.HelperLinks.EMPTY, null);
                        drone.setBattery(0.5f);
                        helper.runAfterDelay(50, () -> {
                            float battery = drone.battery();
                            drone.discard();
                            helper.assertTrue(battery == 0.5f, "a drone charged under a hull: " + battery);
                        });
                    })
                    .thenIdle(55)
                    .thenExecute(() -> {
                        int ground = space.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, pos.getX(), pos.getZ());
                        int sky = space.getBrightness(net.minecraft.world.level.LightLayer.SKY, player.blockPosition());
                        // The hull goes before its chunk does: a ship that unloads is kept by Sable and comes back with the chunk, and
                        // on a warm server (tools/gametest-warm.sh) it then shades the next run's player from the start.
                        var ships = dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(space);
                        for (var ship : List.copyOf(ships.getAllSubLevels())) {
                            if (!ship.isRemoved() && ship.logicalPose().position().distance(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) < 32.0) {
                                ships.removeSubLevel(ship, dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason.REMOVED);
                            }
                        }
                        space.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, false);
                        TestPlayers.remove(player);
                        helper.assertFalse(ground > player.getEyeY(), "the blocks are still in the world, so this proves nothing about a ship");
                        helper.assertTrue(sky > 0, "the sky light is what this test says cannot see the hull, and it reads " + sky);
                        helper.succeed();
                    });
        });
    }

    /**
     * A seat aboard a ship keeps the ship loaded while it is in use, so a shell run from a station does not cost the station, and a
     * wake lands by the ship in the world, not at the seat's position in the ship's own coordinates. The ship lets go after a wake.
     */
    @GameTest(template = "empty", timeoutTicks = 1500)
    public static void aSeatAboardAShipHoldsItAndWakesYouByIt(GameTestHelper helper) {
        BlockPos pos = new BlockPos(105_400, 200, 3_000);
        String name = "vr_test_" + pos.getX();
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        int chunkX = pos.getX() >> 4, chunkZ = pos.getZ() >> 4;
        space.setChunkForced(chunkX, chunkZ, true);
        helper.runAfterDelay(5, () -> {
            clearArea(server, space, pos);
            command(server, space, pos, "fill " + pos.getX() + " " + pos.getY() + " " + pos.getZ() + " " + pos.getX() + " " + pos.getY() + " " + (pos.getZ() + 2) + " minecraft:iron_block");
            command(server, space, pos, "sable assemble connected " + pos.getX() + " " + pos.getY() + " " + pos.getZ());
            helper.runAfterDelay(2, () -> {
                AeronauticsGameTests.nameShip(server, space, pos.south());
                var ship = shipNamed(space, name);
                helper.assertTrue(ship != null, "the ship was not built");
                BlockPos seatPos = StationAssembly.blocksOf(space, ship).get(0).above();
                var player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 3, pos.getZ() + 0.5);
                // The shell is far off, so that the player's own presence cannot be what keeps the ship loaded, and within the seat's range.
                var far = new Vec3(pos.getX() + 500.5, pos.getY(), pos.getZ() + 500.5);
                int farX = (int) far.x >> 4, farZ = (int) far.z >> 4;
                space.setChunkForced(farX, farZ, true);
                space.setBlock(seatPos, ModBlocks.UPLINK_SEAT.get().defaultBlockState(), 3);
                var seat = (com.voidreclaimer.link.UplinkSeatBlockEntity) space.getBlockEntity(seatPos);
                var shell = com.voidreclaimer.link.BodyHost.spawn(space, far, com.voidreclaimer.link.HostRole.SHELL,
                        com.voidreclaimer.body.Bodies.preset(com.voidreclaimer.body.BuiltinBodies.DRONE), player.getUUID());
                var id = shell.getUUID();
                helper.runAfterDelay(5, () -> {
                    // The way a real client gets here: the seat's position is in the ship's plot, far from where the player stands.
                    com.voidreclaimer.network.PickShellPayload.apply(player, seatPos, id);
                    helper.runAfterDelay(10, () -> {
                        var state = com.voidreclaimer.link.Links.state(player);
                        helper.assertTrue(state.linked(), "the seat made no link");
                        // A real client's reply tells the chunk map a player has moved. A test player's does not, so it still holds the ship.
                        space.getChunkSource().move(player);
                        // The ship has not moved, so this stands in for it having moved, through the Atmospheric Portal as well: the seat
                        // must put the place right, its level too.
                        var link = state.link().orElseThrow();
                        var wrong = new com.voidreclaimer.link.LinkState.Place(com.voidreclaimer.earth.RuinedEarth.DIMENSION, far, 0f, 0f);
                        player.setData(com.voidreclaimer.registry.ModAttachments.LINK, state.withLink(
                                new com.voidreclaimer.link.LinkState.Link(link.shell(), link.epoch(), link.home(), wrong, link.seat())));
                        space.setChunkForced(chunkX, chunkZ, false);
                        helper.runAfterDelay(100, () -> {
                            helper.assertTrue(shipNamed(space, name) != null, "the seat did not hold its ship");
                            var left = com.voidreclaimer.link.Links.state(player).link().orElseThrow().from().dimension();
                            helper.assertTrue(left == space.dimension(), "the seat left the body in the wrong level: " + left.location());
                            helper.assertTrue(com.voidreclaimer.link.Links.wake(player) == com.voidreclaimer.link.Links.Result.WOKEN, "no wake");
                            helper.assertTrue(player.level() == space, "woke in another level: " + player.level().dimension().location());
                            Vec3 woke = player.position();
                            space.getEntity(id).discard();
                            space.setChunkForced(farX, farZ, false);
                            helper.assertTrue(woke.distanceTo(Vec3.atCenterOf(pos)) < 16.0, "woke away from the ship: " + woke);
                            // A player beside a ship keeps it loaded, so only with them gone does this show the seat let go.
                            player.teleportTo(far.x, far.y, far.z);
                            space.getChunkSource().move(player);
                            whenShip(helper, space, name, false, 100, () -> {
                                TestPlayers.remove(player);
                                space.setChunkForced(chunkX, chunkZ, true);
                                whenShip(helper, space, name, true, 80, () -> {
                                    remove(server, space, pos, name);
                                    helper.succeed();
                                });
                            });
                        });
                    });
                });
            });
        });
    }

    /**
     * A Backup Core aboard a station is listed by the ship's own coordinates. While the ship is unloaded nothing can be read
     * there, which says nothing about the core: it stays on the list, and works again when the ship comes back.
     */
    @GameTest(template = "empty", timeoutTicks = 900)
    public static void aBackupCoreStaysListedWhileItsShipIsUnloaded(GameTestHelper helper) {
        BlockPos pos = new BlockPos(105_000, 200, 3_000);
        String name = "vr_test_" + pos.getX();
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        int chunkX = pos.getX() >> 4, chunkZ = pos.getZ() >> 4;
        space.setChunkForced(chunkX, chunkZ, true);
        helper.runAfterDelay(5, () -> {
            clearArea(server, space, pos);
            command(server, space, pos, "fill " + pos.getX() + " " + pos.getY() + " " + pos.getZ() + " " + pos.getX() + " " + pos.getY() + " " + (pos.getZ() + 2) + " minecraft:stone");
            command(server, space, pos, "sable assemble connected " + pos.getX() + " " + pos.getY() + " " + pos.getZ());
            helper.runAfterDelay(2, () -> {
                AeronauticsGameTests.nameShip(server, space, pos.south());
                var ship = shipNamed(space, name);
                helper.assertTrue(ship != null, "the ship was not built");
                BlockPos corePos = StationAssembly.blocksOf(space, ship).get(0).above();
                var player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY(), pos.getZ() + 2_000.5);
                var state = ModBlocks.BACKUP_CORE.get().defaultBlockState();
                space.setBlock(corePos, state, 3);
                state.getBlock().setPlacedBy(space, corePos, state, player, new net.minecraft.world.item.ItemStack(com.voidreclaimer.registry.ModItems.BACKUP_CORE.get()));
                ((com.voidreclaimer.core.BackupCoreBlockEntity) space.getBlockEntity(corePos)).setCharges(2);
                var where = net.minecraft.core.GlobalPos.of(space.dimension(), corePos);
                space.setChunkForced(chunkX, chunkZ, false);
                whenShip(helper, space, name, false, 80, () -> {
                    com.voidreclaimer.core.BackupCores.refresh(player);
                    boolean listed = com.voidreclaimer.core.BackupCores.list(player).get(where).filter(entry -> entry.charges() == 2).isPresent();
                    space.setChunkForced(chunkX, chunkZ, true);
                    whenShip(helper, space, name, true, 80, () -> {
                        com.voidreclaimer.core.BackupCores.refresh(player);
                        com.voidreclaimer.core.BackupCores.select(player, java.util.Optional.of(where));
                        var respawn = com.voidreclaimer.core.BackupCores.respawnAtSelectedCore(player);
                        var core = space.getBlockEntity(corePos) instanceof com.voidreclaimer.core.BackupCoreBlockEntity back ? back : null;
                        TestPlayers.remove(player);
                        remove(server, space, pos, name);
                        helper.assertTrue(listed, "the core was forgotten while its ship was unloaded");
                        helper.assertTrue(core != null, "the core did not come back with its ship");
                        helper.assertTrue(respawn != null, "no respawn at the core once its ship was back");
                        helper.assertTrue(core.charges() == 1, "the respawn did not spend a charge: " + core.charges());
                        helper.assertTrue(respawn.pos().distanceTo(Vec3.atCenterOf(pos)) < 16.0, "respawned away from the ship: " + respawn.pos());
                        helper.succeed();
                    });
                });
            });
        });
    }

    /**
     * A Backup Core built into a station stays on its owner's list: its block moves into the ship, where nothing listed it before, so a
     * full core (one the sun no longer charges) dropped off the death screen for good. And its owner can still rename and charge it from
     * beside it, measured where it is in the world rather than in the ship's plot.
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aBackupCoreBuiltIntoAStationStaysListed(GameTestHelper helper) {
        BlockPos pos = new BlockPos(111_000, 200, 3_000);
        String name = "vr_test_" + pos.getX();
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        int chunkX = pos.getX() >> 4, chunkZ = pos.getZ() >> 4;
        space.setChunkForced(chunkX, chunkZ, true);
        helper.runAfterDelay(5, () -> {
            clearArea(server, space, pos);
            command(server, space, pos, "fill " + pos.getX() + " " + pos.getY() + " " + pos.getZ() + " " + pos.getX() + " " + pos.getY() + " " + (pos.getZ() + 2) + " minecraft:stone");
            var player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 2.5, pos.getY() + 1, pos.getZ() + 1.5);
            BlockPos corePos = pos.above();
            var state = ModBlocks.BACKUP_CORE.get().defaultBlockState();
            space.setBlock(corePos, state, 3);
            state.getBlock().setPlacedBy(space, corePos, state, player, new net.minecraft.world.item.ItemStack(com.voidreclaimer.registry.ModItems.BACKUP_CORE.get()));
            var placed = (com.voidreclaimer.core.BackupCoreBlockEntity) space.getBlockEntity(corePos);
            placed.setCharges(com.voidreclaimer.core.CoreCharging.MAX_CHARGES);
            java.util.UUID id = placed.id();
            command(server, space, pos, "sable assemble connected " + pos.getX() + " " + pos.getY() + " " + pos.getZ());
            helper.runAfterDelay(2, () -> {
                AeronauticsGameTests.nameShip(server, space, pos.south());
                var ship = shipNamed(space, name);
                helper.assertTrue(ship != null, "the ship was not built");
                BlockPos aboard = null;
                for (BlockPos block : StationAssembly.blocksOf(space, ship)) {
                    if (space.getBlockEntity(block) instanceof com.voidreclaimer.core.BackupCoreBlockEntity) {
                        aboard = block.immutable();
                    }
                }
                helper.assertTrue(aboard != null, "the core is not aboard the ship");
                BlockPos onShip = aboard;
                // Past a whole second, so a core that lists itself again once a second has had its turn.
                helper.runAfterDelay(30, () -> {
                    var list = com.voidreclaimer.core.BackupCores.list(player);
                    var where = net.minecraft.core.GlobalPos.of(space.dimension(), onShip);
                    var core = (com.voidreclaimer.core.BackupCoreBlockEntity) space.getBlockEntity(onShip);
                    boolean renamed = com.voidreclaimer.core.BackupCores.rename(player, onShip, "Aboard");
                    String facts = list + ", the core aboard at " + onShip;
                    TestPlayers.remove(player);
                    remove(server, space, pos, name);
                    helper.assertTrue(core != null && core.id().equals(id), "the core aboard is not the one placed: " + facts);
                    helper.assertTrue(list.cores().size() == 1, "the core is not listed once: " + facts);
                    helper.assertTrue(list.get(where).filter(entry -> entry.charges() == com.voidreclaimer.core.CoreCharging.MAX_CHARGES).isPresent(),
                            "the core is not listed where it is now, aboard the ship: " + facts);
                    helper.assertTrue(renamed && core.name().equals("Aboard"), "its owner beside it could not rename it: " + facts);
                    helper.succeed();
                });
            });
        });
    }

    /**
     * A waiting Backup Core aboard a ship that is unloaded keeps its place in line when a slot is offered: nothing can be read there,
     * which says nothing about the core. It joins once its ship is back.
     */
    @GameTest(template = "empty", timeoutTicks = 900)
    public static void aWaitingBackupCoreKeepsItsPlaceWhileItsShipIsUnloaded(GameTestHelper helper) {
        BlockPos pos = new BlockPos(361_000, 200, 3_000);
        String name = "vr_test_" + pos.getX();
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        int chunkX = pos.getX() >> 4, chunkZ = pos.getZ() >> 4;
        space.setChunkForced(chunkX, chunkZ, true);
        helper.runAfterDelay(5, () -> {
            clearArea(server, space, pos);
            command(server, space, pos, "fill " + pos.getX() + " " + pos.getY() + " " + pos.getZ() + " " + pos.getX() + " " + pos.getY() + " " + (pos.getZ() + 2) + " minecraft:stone");
            command(server, space, pos, "sable assemble connected " + pos.getX() + " " + pos.getY() + " " + pos.getZ());
            helper.runAfterDelay(2, () -> {
                AeronauticsGameTests.nameShip(server, space, pos.south());
                var ship = shipNamed(space, name);
                helper.assertTrue(ship != null, "the ship was not built");
                BlockPos corePos = StationAssembly.blocksOf(space, ship).get(0).above();
                var player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY(), pos.getZ() + 2_000.5);
                var state = ModBlocks.BACKUP_CORE.get().defaultBlockState();
                space.setBlock(corePos, state, 3);
                state.getBlock().setPlacedBy(space, corePos, state, player, new net.minecraft.world.item.ItemStack(com.voidreclaimer.registry.ModItems.BACKUP_CORE.get()));
                var where = net.minecraft.core.GlobalPos.of(space.dimension(), corePos);
                var entry = com.voidreclaimer.core.BackupCores.list(player).get(where).orElse(null);
                helper.assertTrue(entry != null, "the core aboard was not listed when placed");
                space.setChunkForced(chunkX, chunkZ, false);
                whenShip(helper, space, name, false, 80, () -> {
                    // The line as an old save can leave it: the core aboard waits, and the list has room. Set while the ship is unloaded,
                    // so the core's own tick cannot list it first.
                    player.setData(com.voidreclaimer.registry.ModAttachments.BACKUP_CORES,
                            com.voidreclaimer.core.BackupCores.list(player).without(where).waiting(entry));
                    com.voidreclaimer.core.BackupCores.refresh(player);
                    var unloaded = com.voidreclaimer.core.BackupCores.list(player);
                    space.setChunkForced(chunkX, chunkZ, true);
                    whenShip(helper, space, name, true, 80, () -> {
                        com.voidreclaimer.core.BackupCores.refresh(player);
                        var back = com.voidreclaimer.core.BackupCores.list(player);
                        TestPlayers.remove(player);
                        remove(server, space, pos, name);
                        helper.assertTrue(unloaded.isWaiting(entry) && unloaded.waiting().size() == 1, "the waiting core left the line while its ship was unloaded: " + unloaded);
                        helper.assertTrue(unloaded.cores().isEmpty(), "a core that could not be read was listed: " + unloaded);
                        helper.assertTrue(back.get(where).isPresent() && back.waiting().isEmpty(), "the waiting core did not join once its ship was back: " + back);
                        helper.succeed();
                    });
                });
            });
        });
    }

    /**
     * A listed Backup Core built into a station and set down again keeps its slot each time while a fourth core waits: the wait before a
     * waiting core is offered a freed slot ({@code BackupCores.ADMIT_DELAY_TICKS}) covers a real Sable assembly and a real set-down, in
     * which the core's old block goes before the new one lists itself. The line still moves when a listed core is really broken.
     */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aWaitingCoreDoesNotTakeTheSlotOfACoreBuiltIntoAStation(GameTestHelper helper) {
        BlockPos pos = new BlockPos(360_000, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        space.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, true);
        int wait = com.voidreclaimer.core.BackupCores.ADMIT_DELAY_TICKS + 10;
        helper.runAfterDelay(5, () -> {
            clearArea(server, space, pos);
            hull(server, space, pos);
            var player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 2.5, pos.getY() + 1, pos.getZ() + 1.5);
            var state = ModBlocks.BACKUP_CORE.get().defaultBlockState();
            var item = new net.minecraft.world.item.ItemStack(com.voidreclaimer.registry.ModItems.BACKUP_CORE.get());
            // One core on the hull's end, two beside the hull and not touching it: a full list.
            BlockPos built = pos.south(4);
            BlockPos beside = pos.offset(6, 0, 0);
            for (BlockPos at : List.of(built, beside, pos.offset(6, 0, 3))) {
                space.setBlock(at, state, 3);
                state.getBlock().setPlacedBy(space, at, state, player, item);
            }
            java.util.UUID id = ((com.voidreclaimer.core.BackupCoreBlockEntity) space.getBlockEntity(built)).id();
            // A fourth of the player's, as an old save can hold: it finds the list full and waits.
            BlockPos fourth = pos.offset(6, 0, 6);
            space.setBlock(fourth, state, 3);
            var extra = (com.voidreclaimer.core.BackupCoreBlockEntity) space.getBlockEntity(fourth);
            var tag = extra.saveWithoutMetadata(space.registryAccess());
            tag.putUUID("owner", player.getUUID());
            tag.putString("name", "Spare");
            extra.loadWithComponents(tag, space.registryAccess());
            var spare = net.minecraft.core.GlobalPos.of(space.dimension(), fourth);
            // The slot of the core with that id: listed, aboard a ship or not as asked, with the fourth still in line.
            java.util.function.BiFunction<Boolean, String, String> wrong = (aboard, when) -> {
                var list = com.voidreclaimer.core.BackupCores.list(player);
                boolean kept = list.cores().stream().anyMatch(entry -> entry.core().filter(id::equals).isPresent()
                        && com.voidreclaimer.ship.Ships.inPlots(space, entry.pos().pos()) == aboard);
                boolean waits = list.get(spare).isEmpty() && list.waiting().stream().anyMatch(entry -> entry.pos().equals(spare));
                return kept && waits && list.cores().size() == com.voidreclaimer.core.BackupCoreList.MAX_CORES ? null
                        : when + ": " + (kept ? "" : "the core lost its slot; ") + (waits ? "" : "the fourth core is not waiting; ") + list;
            };
            helper.runAfterDelay(30, () -> {
                String before = wrong.apply(false, "before the station is built");
                helper.assertTrue(before == null, before);
                StationCoreBlockEntity core = (StationCoreBlockEntity) space.getBlockEntity(pos);
                core.setStationName("CoreLine");
                helper.assertTrue(StationAssembly.assemble(core) == StationAssembly.Result.ASSEMBLED, "assembly failed");
                helper.runAfterDelay(wait, () -> {
                    String lifted = wrong.apply(true, "built into the station");
                    helper.assertTrue(lifted == null, lifted);
                    helper.assertTrue(StationAssembly.disassemble(coreOf(space, "CoreLine")) == StationAssembly.Result.DISASSEMBLED, "setting down failed");
                    helper.runAfterDelay(wait, () -> {
                        String setDown = wrong.apply(false, "set down again");
                        helper.assertTrue(setDown == null, setDown);
                        space.destroyBlock(beside, false);
                        helper.runAfterDelay(wait, () -> {
                            var list = com.voidreclaimer.core.BackupCores.list(player);
                            TestPlayers.remove(player);
                            helper.assertTrue(list.get(spare).isPresent() && list.waiting().isEmpty(), "the fourth core did not join once a core was broken: " + list);
                            helper.succeed();
                        });
                    });
                });
            });
        });
    }

    /** Runs {@code then} once the named ship is loaded or not, as asked, looking every 5 ticks. */
    public static void whenShip(GameTestHelper helper, ServerLevel space, String name, boolean loaded, int looks, Runnable then) {
        if ((shipNamed(space, name) != null) == loaded) {
            then.run();
        } else if (looks <= 0) {
            helper.fail("the ship never " + (loaded ? "came back" : "unloaded"));
        } else {
            helper.runAfterDelay(5, () -> whenShip(helper, space, name, loaded, looks - 1, then));
        }
    }

    /** The Docking Clamp aboard the station named {@code name}, or null. */
    public static com.voidreclaimer.station.DockingClampBlockEntity clampOf(ServerLevel space, String name) {
        for (var ship : dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(space).getAllSubLevels()) {
            if (ship.isRemoved() || !name.equals(ship.getName())) {
                continue;
            }
            for (BlockPos p : com.voidreclaimer.ship.Ships.blocksOf(space, ship)) {
                if (space.getBlockEntity(p) instanceof com.voidreclaimer.station.DockingClampBlockEntity clamp) {
                    return clamp;
                }
            }
        }
        return null;
    }

    public static dev.ryanhcode.sable.sublevel.ServerSubLevel shipNamed(ServerLevel space, String name) {
        for (var ship : dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(space).getAllSubLevels()) {
            if (!ship.isRemoved() && name.equals(ship.getName())) {
                return ship;
            }
        }
        return null;
    }

    /** A Station Core with a stone arm reaching three blocks south. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void theStationSceneAssemblesOnceEvenBuiltTwice(GameTestHelper helper) {
        var scene = com.voidreclaimer.debug.TestScenes.Scene.STATION;
        BlockPos pos = com.voidreclaimer.debug.TestScenes.origin(scene);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        space.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, true);
        helper.runAfterDelay(5, () -> {
            // The world persists between local runs, so count against the first build, not against zero.
            com.voidreclaimer.debug.TestScenes.build(space, scene, null);
            long first = testStations(space);
            helper.assertTrue(first >= 1, "no station was built");
            com.voidreclaimer.debug.TestScenes.build(space, scene, null);
            helper.assertTrue(testStations(space) == first, "building again made another station: " + testStations(space));
            helper.assertTrue(coreOf(space, "Test Station") != null, "the core is not aboard");
            helper.succeed();
        });
    }

    /** A Sensor Card reads where a Catcher on a ship really is, not its block in the ship's own coordinates, and a railgun beside the ship takes it. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aSensorCardReadsACatcherOnAShip(GameTestHelper helper) {
        BlockPos pos = new BlockPos(106_400, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        space.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, true);
        helper.runAfterDelay(5, () -> {
            clearArea(server, space, pos);
            int x = pos.getX(), y = pos.getY(), z = pos.getZ();
            command(server, space, pos, "setblock " + x + " " + y + " " + z + " void_reclaimer:railgun_catcher");
            command(server, space, pos, "setblock " + (x + 1) + " " + y + " " + z + " minecraft:stone");
            command(server, space, pos, "sable assemble connected " + x + " " + y + " " + z);
            helper.runAfterDelay(2, () -> {
                AeronauticsGameTests.nameShip(server, space, pos);
                var ship = shipNamed(space, "vr_test_" + pos.getX());
                helper.assertTrue(ship != null, "no ship");
                com.voidreclaimer.railgun.RailgunEnd catcher = null;
                for (BlockPos block : com.voidreclaimer.ship.Ships.blocksOf(space, ship)) {
                    if (space.getBlockEntity(block) instanceof com.voidreclaimer.railgun.RailgunCatcherBlockEntity found) {
                        catcher = found;
                    }
                }
                helper.assertTrue(catcher != null, "no Catcher aboard");
                var card = new net.minecraft.world.item.ItemStack(com.voidreclaimer.registry.ModItems.SENSOR_CARD.get());
                com.voidreclaimer.railgun.SensorCardItem.use(space, card, catcher);
                var link = card.get(com.voidreclaimer.registry.ModDataComponents.SENSOR_LINK.get());
                helper.assertTrue(link != null && catcher.getBlockPos().equals(link.catcher().pos()), "it read " + link);
                helper.assertTrue(link.place().distanceTo(net.minecraft.world.phys.Vec3.atCenterOf(pos)) < 4.0, "it read the Catcher at " + link.place() + ", near " + pos);
                BlockPos beside = pos.south(3);
                space.setBlock(beside, ModBlocks.CARGO_RAILGUN.get().defaultBlockState(), 3);
                var gun = (com.voidreclaimer.railgun.CargoRailgunBlockEntity) space.getBlockEntity(beside);
                com.voidreclaimer.railgun.SensorCardItem.use(space, card, gun);
                helper.assertTrue(gun.target() != null && gun.distanceTo(gun.target()) < 8.0, "the railgun has " + gun.target());
                space.removeBlock(beside, false);
                helper.succeed();
            });
        });
    }

    /** Scenes exist to be used at once: this ship has its engine turning, fuel in it and a Helm aboard, and building again makes no second one. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void theShipSceneIsReadyToFly(GameTestHelper helper) {
        var scene = com.voidreclaimer.debug.TestScenes.Scene.SHIP;
        BlockPos pos = com.voidreclaimer.debug.TestScenes.origin(scene);
        ServerLevel space = helper.getLevel().getServer().getLevel(ModDimensions.DEEP_SPACE);
        for (int chunks = -2; chunks <= 2; chunks++) {
            space.setChunkForced(pos.getX() >> 4, (pos.getZ() >> 4) + chunks, true);
        }
        helper.runAfterDelay(5, () -> {
            com.voidreclaimer.debug.TestScenes.build(space, scene, null);
            long ships = shipsNamed(space, "Test Ship");
            helper.assertTrue(ships >= 1, "no ship was built");
            com.voidreclaimer.debug.TestScenes.build(space, scene, null);
            helper.assertTrue(shipsNamed(space, "Test Ship") == ships, "building again made another ship: " + shipsNamed(space, "Test Ship"));
            AeronauticsGameTests.whenAboardTicks(helper, () -> shipNamed(space, "Test Ship"), 20, () -> {
                var ship = dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(space).getAllSubLevels().stream()
                        .filter(found -> !found.isRemoved() && "Test Ship".equals(found.getName())).findFirst().orElseThrow();
                var aboard = new java.util.ArrayList<net.minecraft.world.level.block.entity.BlockEntity>();
                for (BlockPos block : com.voidreclaimer.ship.Ships.blocksOf(space, ship)) {
                    if (space.getBlockEntity(block) != null) {
                        aboard.add(space.getBlockEntity(block));
                    }
                }
                helper.assertTrue(aboard.stream().anyMatch(com.voidreclaimer.ship.HelmBlockEntity.class::isInstance), "no Helm aboard");
                var engine = aboard.stream().filter(com.voidreclaimer.ship.ChemicalThrusterBlockEntity.class::isInstance)
                        .map(com.voidreclaimer.ship.ChemicalThrusterBlockEntity.class::cast).findFirst().orElse(null);
                helper.assertTrue(engine != null, "no engine aboard");
                helper.assertTrue(engine.getSpeed() != 0f, "the engine's shaft is still");
                helper.assertTrue(engine.tank().getFluidAmount() > 0, "the engine has no fuel");
                helper.assertTrue(engine.works(), "the engine won't run here, at " + engine.getSpeed() + " RPM");
                var where = ship.logicalPose().position();
                ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, where.x(), where.y() + 3.0, where.z());
                helper.assertTrue(com.voidreclaimer.ship.HelmSeats.sitNearest(player, 16.0), "debug sit found no Helm");
                helper.assertTrue(player.getVehicle() instanceof com.voidreclaimer.ship.HelmSeat, "debug sit left the player on " + player.getVehicle());
                var helm = aboard.stream().filter(com.voidreclaimer.ship.HelmBlockEntity.class::isInstance)
                        .map(com.voidreclaimer.ship.HelmBlockEntity.class::cast).findFirst().orElseThrow();
                // A ship to fly turns every way: its jets must give the Helm some pitch, yaw and roll (the scene once had no roll at all).
                helper.runAfterDelay(10, () -> {
                    double[] authority = helm.trace().authority();
                    TestPlayers.remove(player);
                    helper.assertTrue(authority[0] > 1.0 && authority[1] > 1.0 && authority[2] > 1.0,
                            "the scene's ship can't turn every way: pitch, yaw and roll authority " + java.util.Arrays.toString(authority));
                    // A Test Ship with no Helm left is a wreck, not a ship to go back to: building again makes a new one, clear of it.
                    space.setBlock(helm.getBlockPos(), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
                    com.voidreclaimer.debug.TestScenes.build(space, scene, null);
                    String wreckName = com.voidreclaimer.debug.TestScenes.SHIP_WRECK_NAME;
                    helper.assertTrue(wreckName.equals(ship.getName()), "the ship with no Helm is still named " + ship.getName());
                    var built = shipNamed(space, "Test Ship");
                    helper.assertTrue(built != null && built != ship, "building beside a wreck made no new ship");
                    helper.assertTrue(shipsNamed(space, "Test Ship") == 1, "Test Ships after a rebuild: " + shipsNamed(space, "Test Ship"));
                    double apart = built.logicalPose().position().distance(ship.logicalPose().position());
                    helper.assertTrue(apart > com.voidreclaimer.debug.TestScenes.SHIP_CLEARANCE - 8,
                            "the new ship was built " + apart + " blocks from the wreck");
                    helper.succeed();
                });
            });
        });
    }

    private static long shipsNamed(ServerLevel space, String name) {
        return dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(space).getAllSubLevels().stream()
                .filter(ship -> !ship.isRemoved() && name.equals(ship.getName())).count();
    }

    /** The launch scene's motor must turn fast enough to fire: at a creative motor's default the complex never would. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void theLaunchSceneTurnsFastEnoughToFire(GameTestHelper helper) {
        var scene = com.voidreclaimer.debug.TestScenes.Scene.LAUNCH;
        BlockPos pos = com.voidreclaimer.debug.TestScenes.origin(scene);
        ServerLevel space = helper.getLevel().getServer().getLevel(ModDimensions.DEEP_SPACE);
        for (int chunks = -2; chunks <= 2; chunks++) {
            space.setChunkForced(pos.getX() >> 4, (pos.getZ() >> 4) + chunks, true);
        }
        helper.runAfterDelay(5, () -> {
            com.voidreclaimer.debug.TestScenes.build(space, scene, null);
            helper.runAfterDelay(20, () -> {
                var controller = (com.voidreclaimer.launch.LaunchControllerBlockEntity) space.getBlockEntity(pos);
                helper.assertTrue(Math.abs(controller.getSpeed()) >= com.voidreclaimer.Config.MASS_DRIVER_MIN_RPM.get(),
                        "the controller turns at " + controller.getSpeed() + " RPM, under the " + com.voidreclaimer.Config.MASS_DRIVER_MIN_RPM.get() + " it fires at");
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void theShipOverlayReadsAShipsBoxAndMassFromSable(GameTestHelper helper) {
        var scene = com.voidreclaimer.debug.TestScenes.Scene.STATION;
        BlockPos pos = com.voidreclaimer.debug.TestScenes.origin(scene);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        space.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, true);
        // The scene builds its station once, so one built by an earlier test, in an earlier batch, would stand here: it may have
        // unloaded and come back since, and its block count is not this test's to count. A fresh station each time.
        helper.runAfterDelay(5, () -> {
            var container = dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(space);
            for (Object any : new java.util.ArrayList<>(container.getAllSubLevels())) {
                if (any instanceof dev.ryanhcode.sable.sublevel.ServerSubLevel ship && !ship.isRemoved() && "Test Station".equals(ship.getName())) {
                    container.removeSubLevel(ship, dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason.REMOVED);
                }
            }
        });
        helper.runAfterDelay(8, () -> {
            com.voidreclaimer.debug.TestScenes.build(space, scene, null);
            var shapes = new com.voidreclaimer.debug.DebugShapes();
            var facts = new java.util.ArrayList<String>();
            com.voidreclaimer.debug.ShipOverlay.add(space, net.minecraft.world.phys.Vec3.atCenterOf(pos), 64.0, shapes, facts);
            // A 9 x 5 hull, the core, and a Helm with its top, which comes with the chair as it is placed.
            helper.assertTrue(facts.stream().anyMatch(fact -> fact.startsWith("Ship Test Station: 48 blocks") && !fact.contains("mass 0,")),
                    "no ship, the wrong size (a 9 x 5 hull, the core and a Helm with its top), or no mass: " + facts);
            helper.assertTrue(shapes.lines().size() >= 12 + 3, "a box and a centre of mass: " + shapes.lines().size());
            var box = shapes.lines().stream().filter(line -> line.colour() == com.voidreclaimer.debug.ShipOverlay.BOX).toList();
            helper.assertTrue(box.stream().allMatch(line -> line.from().distanceTo(net.minecraft.world.phys.Vec3.atCenterOf(pos)) < 32.0),
                    "the box is not where the ship is in the world: " + box.get(0));
            helper.succeed();
        });
    }

    private static long testStations(ServerLevel space) {
        return dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(space).getAllSubLevels().stream()
                .filter(ship -> !ship.isRemoved() && "Test Station".equals(ship.getName())).count();
    }

    private static void hull(MinecraftServer server, ServerLevel space, BlockPos pos) {
        int x = pos.getX(), y = pos.getY(), z = pos.getZ();
        command(server, space, pos, "setblock " + x + " " + y + " " + z + " void_reclaimer:station_core[facing=north]");
        command(server, space, pos, "fill " + x + " " + y + " " + (z + 1) + " " + x + " " + y + " " + (z + 3) + " minecraft:stone");
    }

    /** The assembled Station Core named {@code name}, found through its ship. */
    public static StationCoreBlockEntity coreOf(ServerLevel space, String name) {
        return heartOf(space, name, StationCoreBlockEntity.class);
    }

    /** The block entity of {@code type} aboard the ship named {@code name}, as a station's moved heart. */
    static <T> T heartOf(ServerLevel space, String name, Class<T> type) {
        for (var ship : dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(space).getAllSubLevels()) {
            if (ship.isRemoved() || !name.equals(ship.getName())) {
                continue;
            }
            for (BlockPos p : com.voidreclaimer.ship.Ships.blocksOf(space, ship)) {
                if (type.isInstance(space.getBlockEntity(p))) {
                    return type.cast(space.getBlockEntity(p));
                }
            }
        }
        return null;
    }

    public static List<String> remove(MinecraftServer server, ServerLevel space, BlockPos pos, String name) {
        return command(server, space, pos, "sable remove @e[name=" + name + ",limit=1]");
    }

    /**
     * The dock scene (n1116z-ap): built twice, it has one station named "Test Dock" with a Docking Clamp that is free and powered (a
     * redstone block on the station) and one ship named "Test Dock Ship" with a Helm that has that clamp as its approach, in range and
     * ahead of it; with CC loaded the ship carries a switched-on Computer. Both are removed at the end, so no other test finds them.
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void theDockSceneStandsAShipOffAFreePoweredClampAndBuildingItAgainMakesNoSecond(GameTestHelper helper) {
        BlockPos origin = com.voidreclaimer.debug.TestScenes.origin(com.voidreclaimer.debug.TestScenes.Scene.DOCK);
        ServerLevel space = TestPlayers.deepSpace(helper);
        for (int chunk = -2; chunk <= 1; chunk++) {
            space.setChunkForced(origin.getX() >> 4, (origin.getZ() >> 4) + chunk, true);
        }
        helper.runAfterDelay(10, () -> {
            com.voidreclaimer.debug.TestScenes.build(space, com.voidreclaimer.debug.TestScenes.Scene.DOCK, null);
            com.voidreclaimer.debug.TestScenes.build(space, com.voidreclaimer.debug.TestScenes.Scene.DOCK, null);
            helper.runAfterDelay(40, () -> {
                String problem;
                try {
                    problem = dockSceneProblem(space);
                } finally {
                    remove(space.getServer(), space, origin, "\"Test Dock\"");
                    remove(space.getServer(), space, origin, "\"Test Dock Ship\"");
                }
                if (problem != null) {
                    helper.fail(problem);
                } else {
                    helper.succeed();
                }
            });
        });
    }

    /** What is wrong with the dock scene as built, or null. */
    private static String dockSceneProblem(ServerLevel space) {
        var all = dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(space).getAllSubLevels();
        long stations = all.stream().filter(sub -> !sub.isRemoved() && "Test Dock".equals(sub.getName())).count();
        long ships = all.stream().filter(sub -> !sub.isRemoved() && "Test Dock Ship".equals(sub.getName())).count();
        if (stations != 1 || ships != 1) {
            return "the scene built twice has " + stations + " stations and " + ships + " ships";
        }
        var clamp = clampOf(space, "Test Dock");
        if (clamp == null || clamp.isDocked()) {
            return "the station's clamp is " + (clamp == null ? "missing" : "taken: " + clamp.status());
        }
        // A ship's block entities are all Ships.blocksOf knows, so the redstone block is asked of the clamp's own look: is it powered.
        if (!space.hasNeighborSignal(clamp.getBlockPos())) {
            return "the station's clamp is not powered";
        }
        com.voidreclaimer.ship.HelmBlockEntity helm = null;
        boolean computer = false;
        for (var sub : all) {
            if (!sub.isRemoved() && "Test Dock Ship".equals(sub.getName())) {
                for (BlockPos block : com.voidreclaimer.ship.Ships.blocksOf(space, sub)) {
                    if (space.getBlockEntity(block) instanceof com.voidreclaimer.ship.HelmBlockEntity found) {
                        helm = found;
                    }
                    computer |= "computer_normal".equals(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(space.getBlockState(block).getBlock()).getPath());
                }
            }
        }
        if (helm == null) {
            return "the ship has no Helm";
        }
        var approach = helm.readout().approach();
        if (approach == null) {
            return "the Helm sees no clamp to approach: " + helm.readout();
        }
        // The cell the approach leads to lies in front of the clamp's face: south of it, toward the ship.
        net.minecraft.world.phys.Vec3 clampAt = com.voidreclaimer.ship.Ships.worldCentre(space, clamp.getBlockPos());
        if (approach.point().z <= clampAt.z || !approach.powered() || !approach.faceClear()) {
            return "the clamp does not face the ship, or is not powered, or its face is not clear: its cell is at " + approach.point() + " from the clamp at "
                    + clampAt + ", powered " + approach.powered() + ", clear " + approach.faceClear();
        }
        if (com.voidreclaimer.compat.cc.CCCompat.isLoaded() && !computer) {
            return "CC is loaded and the ship has no Computer";
        }
        return null;
    }

    /**
     * A break that cuts a station in two: Sable splits a vessel by itself, within a tick, and only the vessel that stays the original keeps
     * its user data (measured on Sable 2.0.6, 2026-11-19), so it is still a station; the piece that breaks off is a new vessel with none.
     * Which part stays the original is Sable's choice (not the larger part), so the bar has an Anchor at each end, the west one the heart that
     * assembled it. Whichever way it goes, the part with the west Anchor is the station within the next refresh of the station lists (the
     * owner's answer of 2026-11-19, {@code t1119d-station-split-heart}: the heart's part stays the station): if it is the piece it is marked as
     * one, and its Anchor holds; the other part's Anchor reads as it did, holding if its vessel kept the data and "not its station" if not.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "station_split")
    public static void aHeartOnAPieceSableSplitsOffStillHasItsStation(GameTestHelper helper) {
        BlockPos pos = new BlockPos(100_900, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        space.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, true);
        helper.runAfterDelay(5, () -> {
            clearArea(server, space, pos);
            command(server, space, pos, "fill " + pos.getX() + " " + pos.getY() + " " + pos.getZ() + " " + (pos.getX() + 8) + " " + pos.getY() + " " + pos.getZ() + " minecraft:stone");
            space.setBlock(pos, ModBlocks.STATION_ANCHOR.get().defaultBlockState(), 3);
            space.setBlock(pos.east(8), ModBlocks.STATION_ANCHOR.get().defaultBlockState(), 3);
            java.util.Set<Object> was = new java.util.HashSet<>(dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(space).getAllSubLevels());
            command(server, space, pos, "sable assemble connected " + pos.getX() + " " + pos.getY() + " " + pos.getZ());
            helper.runAfterDelay(10, () -> {
                List<dev.ryanhcode.sable.sublevel.ServerSubLevel> made = AeronauticsGameTests.madeSince(space, was);
                if (made.size() != 1) {
                    AeronauticsGameTests.removeAll(space, made);
                    helper.fail("assembling the bar made " + made.size() + " vessels");
                    return;
                }
                dev.ryanhcode.sable.sublevel.ServerSubLevel ship = made.get(0);
                List<BlockPos> blocks = new java.util.ArrayList<>(StationAssembly.blocksOf(space, ship));
                blocks.sort(java.util.Comparator.comparingInt(BlockPos::getX));
                StationAnchorBlockEntity west = space.getBlockEntity(blocks.get(0)) instanceof StationAnchorBlockEntity a ? a : null;
                if (west == null || blocks.size() != 9) {
                    AeronauticsGameTests.removeAll(space, made);
                    helper.fail("the bar's vessel has " + blocks.size() + " blocks and " + (west == null ? "no" : "an") + " Anchor at its west end");
                    return;
                }
                StationAssembly.mark(ship, west);
                space.setBlock(blocks.get(4), Blocks.AIR.defaultBlockState(), 3);
                java.util.UUID heart = west.id();
                waitForSplit(helper, space, was, 0, () -> {
                    List<dev.ryanhcode.sable.sublevel.ServerSubLevel> pieces = AeronauticsGameTests.madeSince(space, was);
                    if (pieces.size() != 2 || ship.isRemoved()) {
                        AeronauticsGameTests.removeAll(space, pieces);
                        helper.fail("the cut made " + pieces.size() + " vessels, the first " + (ship.isRemoved() ? "removed" : "kept"));
                        return;
                    }
                    dev.ryanhcode.sable.sublevel.ServerSubLevel piece = pieces.get(0) == ship ? pieces.get(1) : pieces.get(0);
                    StationAnchorBlockEntity onShip = anchorOn(space, ship);
                    boolean heartOnOriginal = onShip != null && heart.equals(onShip.id());
                    com.voidreclaimer.VoidReclaimer.LOGGER.info("Station split: the heart is on the {}", heartOnOriginal ? "original vessel" : "piece");
                    waitForHeartsPart(helper, space, heartOnOriginal ? ship : piece, heartOnOriginal ? piece : ship, heart, pieces, 0);
                });
            });
        });
    }

    /**
     * Waits up to 80 ticks (the station lists refresh every 20) for the part with the heart to be a station of its id, then checks it and the
     * other part, takes the pieces away and passes the test.
     */
    private static void waitForHeartsPart(GameTestHelper helper, ServerLevel space, dev.ryanhcode.sable.sublevel.ServerSubLevel heartsPart,
            dev.ryanhcode.sable.sublevel.ServerSubLevel other, java.util.UUID heart, List<dev.ryanhcode.sable.sublevel.ServerSubLevel> pieces, int waited) {
        boolean ready = StationAssembly.isStation(heartsPart) && heart.equals(StationAssembly.heartOf(heartsPart));
        if (!ready && waited < 80) {
            helper.runAfterDelay(1, () -> waitForHeartsPart(helper, space, heartsPart, other, heart, pieces, waited + 1));
            return;
        }
        try {
            helper.assertTrue(ready, "the part with the heart is no station of the heart's id " + waited + " ticks after the split: " + heartsPart.getUserDataTag());
            StationAnchorBlockEntity onHearts = anchorOn(space, heartsPart);
            StationAnchorBlockEntity onOther = anchorOn(space, other);
            helper.assertTrue(onHearts != null && onOther != null, "each part has an Anchor: " + (onHearts != null) + " " + (onOther != null));
            helper.assertTrue(onHearts.state() != AnchorRules.NOT_ITS_STATION && onHearts.state() != AnchorRules.NOT_A_STATION, "the heart's Anchor reads state " + onHearts.state());
            boolean otherStation = StationAssembly.isStation(other);
            helper.assertTrue(otherStation ? onOther.state() != AnchorRules.NOT_ITS_STATION : onOther.state() == AnchorRules.NOT_ITS_STATION,
                    "the other part is " + (otherStation ? "" : "no ") + "station and its Anchor reads state " + onOther.state());
        } finally {
            AeronauticsGameTests.removeAll(space, pieces);
        }
        helper.succeed();
    }

    /** Waits up to 60 ticks for the cut to make a second vessel, then five more for it to settle, and runs {@code then}. */
    private static void waitForSplit(GameTestHelper helper, ServerLevel space, java.util.Set<Object> was, int waited, Runnable then) {
        if (AeronauticsGameTests.madeSince(space, was).size() >= 2) {
            helper.runAfterDelay(5, then);
        } else if (waited >= 60) {
            AeronauticsGameTests.removeAll(space, AeronauticsGameTests.madeSince(space, was));
            helper.fail("Sable did not split the vessel in 60 ticks");
        } else {
            helper.runAfterDelay(1, () -> waitForSplit(helper, space, was, waited + 1, then));
        }
    }

    /** The Station Anchor among {@code ship}'s block entities, or null. */
    private static StationAnchorBlockEntity anchorOn(ServerLevel space, dev.ryanhcode.sable.sublevel.ServerSubLevel ship) {
        for (BlockPos at : com.voidreclaimer.ship.Ships.blocksOf(space, ship)) {
            if (space.getBlockEntity(at) instanceof StationAnchorBlockEntity found) {
                return found;
            }
        }
        return null;
    }
}
