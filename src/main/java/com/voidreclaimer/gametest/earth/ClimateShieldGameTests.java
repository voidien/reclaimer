package com.voidreclaimer.gametest.earth;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.earth.ClimateShield;
import com.voidreclaimer.earth.EarthRestoration;
import com.voidreclaimer.earth.RuinedEarth;
import com.voidreclaimer.earth.SectorMap;
import com.voidreclaimer.earth.Sectors;
import com.voidreclaimer.gametest.TestEventListeners;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.gametest.cc.CCPeripheralGameTests;
import com.voidreclaimer.monolith.MonolithList;
import com.voidreclaimer.monolith.Monoliths;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModItems;
import com.voidreclaimer.shield.PylonBlockEntity;
import com.voidreclaimer.shield.Pylons;
import com.voidreclaimer.space.StormInSpace;
import com.voidreclaimer.replicator.Milestones;
import com.voidreclaimer.replicator.Replicator;
import com.voidreclaimer.weather.SpaceWeatherTicker;
import com.voidreclaimer.weather.WeatherState;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The Climate Shield, in a batch of its own: the sector map, the weather and the Shield are one value each for the whole test world. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ClimateShieldGameTests {
    private static final String BATCH = "climate_shield";
    private static final BlockPos NOWHERE = new BlockPos(100, 300, 100);

    private ClimateShieldGameTests() {}

    private static void place(ServerLevel level, ServerPlayer player, BlockPos pos) {
        ItemStack stack = new ItemStack(ModItems.SHIELD_PYLON.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        ((BlockItem) stack.getItem()).place(new BlockPlaceContext(level, player, InteractionHand.MAIN_HAND, stack, new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false)));
    }

    private static BlockPos spot(int sector) {
        return new BlockPos(Sectors.minX(sector) + 64, 220, Sectors.minZ(sector) + 64);
    }

    /**
     * A pylon needs 512 SU per RPM (the owner's answer of 2026-11-12, i009; it was 128, which four pylons met with a quarter of a shell): at the
     * Receiver's RPM that is 65,536 SU, so four of them need the whole stress of a complete shell and the Dyson Sphere matters to the end.
     */
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void fourPylonsNeedTheWholeStressOfACompleteShell(GameTestHelper helper) {
        double perPylon = com.voidreclaimer.Config.PYLON_STRESS.getDefault() * com.voidreclaimer.Config.RECEIVER_RPM.getDefault();
        helper.assertTrue(perPylon == 65_536.0, "a pylon needs 65,536 SU at the Receiver's RPM, not " + perPylon);
        double all = 4 * perPylon;
        helper.assertTrue(all == com.voidreclaimer.Config.RECEIVER_MAX_STRESS.getDefault(),
                "four pylons need the whole of a complete shell: " + all + " of " + com.voidreclaimer.Config.RECEIVER_MAX_STRESS.getDefault());
        helper.succeed();
    }

    /** A corner sector, one to each, and only once the planet is ready. */
    @GameTest(template = "empty", timeoutTicks = 200, batch = BATCH)
    public static void aPylonStandsInACornerOnceThePlanetIsReady(GameTestHelper helper) {
        ServerLevel earth = helper.getLevel().getServer().getLevel(RuinedEarth.DIMENSION);
        BlockPos corner = spot(0);
        BlockPos second = corner.east(8);
        BlockPos inner = spot(5);
        SpireGameTests.forceChunks(earth, corner, 16, true);
        SpireGameTests.forceChunks(earth, inner, 2, true);
        helper.runAfterDelay(5, () -> {
            SectorMap before = SectorMap.of(earth);
            MonolithList monoliths = Monoliths.of(earth);
            ServerPlayer player = TestPlayers.survivalOnRuinedEarth(helper, corner.getX() + 0.5, 222.0, corner.getZ() + 0.5);
            try {
                for (BlockPos pos : java.util.List.of(corner, second, inner)) {
                    earth.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                }
                EarthRestoration.set(earth, SectorMap.NONE);
                place(earth, player, corner);
                helper.assertTrue(earth.getBlockState(corner).isAir(), "it stood before the planet was ready");
                EarthRestoration.set(earth, new SectorMap((1 << Sectors.COUNT) - 1));
                earth.setData(ModAttachments.MONOLITHS, MonolithList.EMPTY.with(new MonolithList.Entry(NOWHERE, true, true)));
                place(earth, player, inner);
                helper.assertTrue(earth.getBlockState(inner).isAir(), "it stood away from a corner");
                place(earth, player, corner);
                helper.assertTrue(earth.getBlockState(corner).is(ModBlocks.SHIELD_PYLON.get()), "it would not stand in a corner");
                helper.assertTrue(Pylons.in(earth, 0).isPresent(), "the list did not hear of it");
                place(earth, player, second);
                helper.assertTrue(earth.getBlockState(second).isAir(), "a second stood in the corner");
                earth.setBlock(corner, Blocks.AIR.defaultBlockState(), 3);
                helper.assertTrue(Pylons.in(earth, 0).isEmpty(), "the list kept one that has gone");
                helper.succeed();
            } finally {
                earth.setBlock(corner, Blocks.AIR.defaultBlockState(), 3);
                earth.setData(ModAttachments.MONOLITHS, monoliths);
                EarthRestoration.set(earth, before);
                TestPlayers.remove(player);
                SpireGameTests.forceChunks(earth, corner, 16, false);
                SpireGameTests.forceChunks(earth, inner, 2, false);
            }
        });
    }

    /** It stays a ghost until its shape is full, the tunnels left open. The shape is the test pack's. */
    @GameTest(template = "empty", timeoutTicks = 200, batch = BATCH)
    public static void aPylonRisesOnceItsShapeIsFilled(GameTestHelper helper) {
        ServerLevel earth = helper.getLevel().getServer().getLevel(RuinedEarth.DIMENSION);
        BlockPos pos = spot(3);
        SpireGameTests.forceChunks(earth, pos, 3, true);
        helper.runAfterDelay(5, () -> {
            var shape = Monoliths.shape(earth, Pylons.SHAPE);
            var cells = shape.cells();
            helper.assertTrue(cells.size() == 7, "the test pack's shape did not load: " + cells.size() + " cells");
            helper.assertFalse(cells.contains(new BlockPos(1, 0, 0)), "a tunnel was filled in");
            cells.forEach(cell -> earth.setBlock(pos.offset(cell), Blocks.AIR.defaultBlockState(), 3));
            earth.setBlock(pos, ModBlocks.SHIELD_PYLON.get().defaultBlockState(), 3);
            PylonBlockEntity pylon = (PylonBlockEntity) earth.getBlockEntity(pos);
            cells.subList(1, cells.size()).forEach(cell -> earth.setBlock(pos.offset(cell), ModBlocks.PYLON_STONE.get().defaultBlockState(), 3));
            helper.runAfterDelay(25, () -> {
                helper.assertFalse(pylon.raised(), "it rose with a cell unfilled");
                earth.setBlock(pos.offset(cells.get(0)), ModBlocks.PYLON_STONE.get().defaultBlockState(), 3);
                helper.startSequence()
                        .thenWaitUntil(() -> helper.assertTrue(pylon.raised(), "it did not rise with its shape full"))
                        .thenExecute(() -> {
                            helper.assertTrue(Pylons.in(earth, 3).filter(MonolithList.Entry::raised).isPresent(), "the list did not hear it rose");
                            helper.assertTrue(Pylons.at(earth, pos.offset(cells.get(0))) == pylon, "a stone did not find its pylon");
                            helper.assertTrue(Pylons.at(earth, pos.offset(1, 0, 0)) == null, "a tunnel counted as part of it");
                            var saved = pylon.saveWithoutMetadata(earth.registryAccess());
                            PylonBlockEntity loaded = new PylonBlockEntity(pos, earth.getBlockState(pos));
                            loaded.loadWithComponents(saved, earth.registryAccess());
                            helper.assertTrue(loaded.raised(), "a save forgot it had risen");
                            earth.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                            cells.forEach(cell -> earth.setBlock(pos.offset(cell), Blocks.AIR.defaultBlockState(), 3));
                            SpireGameTests.forceChunks(earth, pos, 3, false);
                        })
                        .thenSucceed();
            });
        });
    }

    /**
     * A pylon raised at {@code pos} from the test pack's small shape. {@code test} gets the pylon and {@code done}, which clears it away and
     * passes the test. The helper never passes the test when the body returns, so a body that waits (a sequence, a delay) cannot pass before
     * its checks have run (i015); a body that never calls {@code done} times out.
     */
    private static void raised(GameTestHelper helper, ServerLevel earth, BlockPos pos, java.util.function.BiConsumer<PylonBlockEntity, Runnable> test) {
        SpireGameTests.forceChunks(earth, pos, 3, true);
        helper.runAfterDelay(5, () -> {
            earth.setBlock(pos, ModBlocks.SHIELD_PYLON.get().defaultBlockState(), 3);
            PylonBlockEntity pylon = (PylonBlockEntity) earth.getBlockEntity(pos);
            var cells = Monoliths.shape(earth, Pylons.SHAPE).cells();
            cells.forEach(cell -> earth.setBlock(pos.offset(cell), ModBlocks.PYLON_STONE.get().defaultBlockState(), 3));
            Runnable done = () -> {
                earth.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                cells.forEach(cell -> earth.setBlock(pos.offset(cell), Blocks.AIR.defaultBlockState(), 3));
                SpireGameTests.forceChunks(earth, pos, 3, false);
                helper.succeed();
            };
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(pylon.raised(), "it did not rise"))
                    .thenExecute(() -> test.accept(pylon, done));
        });
    }

    /**
     * CC events, PR 4: a computer listening to a pylon gets vr_pylon_charged once, when its charge is full, and nothing before. Here
     * with the pylon's rig; the other CC event tests are in {@link CCPeripheralGameTests}.
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = BATCH)
    public static void aListeningComputerHearsAPylonCharged(GameTestHelper helper) {
        ServerLevel earth = helper.getLevel().getServer().getLevel(RuinedEarth.DIMENSION);
        BlockPos pos = spot(8);
        raised(helper, earth, pos, (pylon, done) -> {
            MonolithList pylons = Pylons.of(earth);
            try {
                CCPeripheralGameTests.Lookup lookup = CCPeripheralGameTests.Lookup.whole(earth, pos);
                var beside = new CCPeripheralGameTests.TestComputer("left");
                var silent = new CCPeripheralGameTests.TestComputer("right");
                helper.assertTrue(Boolean.TRUE.equals(lookup.call(beside, "listen")[0]) && Boolean.FALSE.equals(lookup.call(beside, "listen")[0]), "listen() answered wrongly");
                ItemStack cell = new ItemStack(ModItems.SHIELD_CELL.get());
                for (int i = 0; i < pylon.cellsNeeded(); i++) {
                    pylon.takeCell(cell);
                }
                var bucket = new net.neoforged.neoforge.fluids.FluidStack(com.voidreclaimer.registry.ModFluids.BIO_NUTRIENT_SLURRY.source().get(), com.voidreclaimer.Config.PYLON_SLURRY.get());
                pylon.slurry().fill(bucket, net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
                pylon.chargeAt(earth, 128f);
                helper.assertTrue(pylon.charge() > 0f && !pylon.charged(), "one tick's charge reads " + pylon.charge());
                helper.assertTrue(beside.events.isEmpty(), "an event came before it was full: " + CCPeripheralGameTests.describe(beside));
                int ticks = com.voidreclaimer.Config.PYLON_CHARGE_TICKS.get();
                for (int i = 0; i < ticks + 5; i++) {
                    pylon.chargeAt(earth, 128f);
                }
                helper.assertTrue(pylon.charged(), "it never finished");
                helper.assertTrue(beside.events.size() == 1 && silent.events.isEmpty(), "the computers got " + CCPeripheralGameTests.describe(beside) + CCPeripheralGameTests.describe(silent));
                Object[] charged = beside.events.get(0);
                helper.assertTrue(charged.length == 2 && com.voidreclaimer.compat.cc.CCEventBridge.PYLON_CHARGED.equals(charged[0]) && "vr_pylon_charged".equals(charged[0])
                        && "left".equals(charged[1]), "the event reads " + CCPeripheralGameTests.describe(beside));
                helper.assertTrue(Boolean.TRUE.equals(lookup.call(beside, "stopListening")[0]), "stopListening() did not answer true");
                helper.assertTrue(com.voidreclaimer.compat.cc.ListeningComputers.count(earth, pos) == 0, "the list was not emptied");
            } catch (dan200.computercraft.api.lua.LuaException e) {
                helper.fail("Lua error: " + e.getMessage());
            } finally {
                earth.setData(ModAttachments.PYLONS, pylons);
            }
            done.run();
        });
    }

    /**
     * Only a Quantum Receiver's rotation charges a pylon (the owner's answer of 2026-11-02): a Creative Motor turns it at full speed and
     * charges nothing, and says so. Its own batch: it sets the Dyson Sphere, which every Receiver reads.
     */
    /** What a machine's goggles add, as plain text. */
    public static String goggles(java.util.function.Consumer<java.util.List<net.minecraft.network.chat.Component>> lines) {
        java.util.List<net.minecraft.network.chat.Component> tooltip = new java.util.ArrayList<>();
        lines.accept(tooltip);
        return tooltip.stream().map(net.minecraft.network.chat.Component::getString).toList().toString();
    }

    @GameTest(template = "empty", timeoutTicks = 300, batch = "pylon_receiver")
    public static void onlyAReceiverChargesAPylon(GameTestHelper helper) {
        ServerLevel earth = helper.getLevel().getServer().getLevel(RuinedEarth.DIMENSION);
        BlockPos pos = spot(6);
        // The GameTest pack's pylon shape has its tunnels east and west only, so the pylon faces east and the driver sits in the east one.
        BlockPos driver = pos.east();
        com.voidreclaimer.dyson.DysonSphereData saved = com.voidreclaimer.dyson.DysonSphereData.of(earth.getServer());
        SpireGameTests.forceChunks(earth, pos, 3, true);
        helper.runAfterDelay(5, () -> {
            earth.setBlock(pos, ModBlocks.SHIELD_PYLON.get().defaultBlockState()
                    .setValue(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING, Direction.EAST), 3);
            PylonBlockEntity pylon = (PylonBlockEntity) earth.getBlockEntity(pos);
            var cells = Monoliths.shape(earth, Pylons.SHAPE).cells();
            helper.assertTrue(!cells.contains(BlockPos.ZERO.east()), "the shape fills the east tunnel the test drives through");
            cells.forEach(cell -> earth.setBlock(pos.offset(cell), ModBlocks.PYLON_STONE.get().defaultBlockState(), 3));
            Runnable cleanUp = () -> {
                earth.setBlock(driver, Blocks.AIR.defaultBlockState(), 3);
                earth.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                cells.forEach(cell -> earth.setBlock(pos.offset(cell), Blocks.AIR.defaultBlockState(), 3));
                SpireGameTests.forceChunks(earth, pos, 3, false);
                com.voidreclaimer.dyson.Dyson.set(earth.getServer(), saved);
            };
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(pylon.raised(), "it did not rise"))
                    .thenExecute(() -> {
                        // The goggles: what it lacks, and the client is told what only the server knows.
                        helper.assertTrue(goggles(pylon::addMachineLines).contains("Shield Cells: 0 of " + pylon.cellsNeeded()), "a bare pylon's goggles: " + goggles(pylon::addMachineLines));
                        helper.assertTrue(pylon.getUpdateTag(earth.registryAccess()).getInt("blocks") == cells.size(), "the client is not told the pylon's shape: " + pylon.getUpdateTag(earth.registryAccess()));
                        ItemStack cell = new ItemStack(ModItems.SHIELD_CELL.get());
                        for (int i = 0; i < pylon.cellsNeeded(); i++) {
                            pylon.takeCell(cell);
                        }
                        pylon.slurry().fill(new net.neoforged.neoforge.fluids.FluidStack(com.voidreclaimer.registry.ModFluids.BIO_NUTRIENT_SLURRY.source().get(),
                                com.voidreclaimer.Config.PYLON_SLURRY.get()), net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
                        earth.setBlock(driver, com.simibubi.create.AllBlocks.CREATIVE_MOTOR.getDefaultState()
                                .setValue(com.simibubi.create.content.kinetics.motor.CreativeMotorBlock.FACING, Direction.WEST), 3);
                        // As fast as a Receiver: at the motor's own 16 RPM nothing would charge anyway, and the test would prove nothing.
                        if (earth.getBlockEntity(driver) instanceof com.simibubi.create.content.kinetics.motor.CreativeMotorBlockEntity motor) {
                            motor.generatedSpeed.setValue(128);
                        }
                    })
                    .thenWaitUntil(() -> helper.assertTrue(Math.abs(pylon.getSpeed()) >= com.voidreclaimer.Config.PYLON_MIN_RPM.get(),
                            "the motor turns it at only " + pylon.getSpeed() + " RPM"))
                    .thenExecuteAfter(20, () -> {
                        helper.assertFalse(pylon.drivenByReceiver(), "a Creative Motor counted as a Receiver");
                        helper.assertTrue(pylon.charge() == 0f, "a Creative Motor charged it to " + pylon.charge());
                        helper.assertTrue(pylon.readout().getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents t
                                && t.getKey().equals("message.void_reclaimer.pylon.no_receiver"), "the readout did not say why: " + pylon.readout().getString());
                        helper.assertTrue(goggles(pylon::addMachineLines).contains("No Quantum Receiver"), "the goggles did not say why: " + goggles(pylon::addMachineLines));
                        helper.assertFalse(pylon.getUpdateTag(earth.registryAccess()).getBoolean("driven"), "the client is told a Creative Motor drives it");
                        // A whole shell, so the Receiver gives its full stress capacity: with one truss a pylon overstresses it to 0 RPM.
                        long shell = Math.max(1, saved.shellTotal());
                        com.voidreclaimer.dyson.Dyson.set(earth.getServer(), new com.voidreclaimer.dyson.DysonSphereData(saved.satellites(), shell, saved.latticeStart(), shell));
                        earth.setBlock(driver, ModBlocks.QUANTUM_RECEIVER.get().defaultBlockState()
                                .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.AXIS, Direction.Axis.X), 3);
                    })
                    .thenWaitUntil(() -> helper.assertTrue(pylon.drivenByReceiver(), "the Receiver does not drive it, at " + pylon.getSpeed() + " RPM; the Receiver "
                            + (earth.getBlockEntity(driver) instanceof com.voidreclaimer.machine.QuantumReceiverBlockEntity r
                                    ? "makes " + r.getGeneratedSpeed() + " and turns at " + r.getSpeed() + ", trusses " + com.voidreclaimer.dyson.DysonSphereData.of(earth.getServer()).trusses()
                                    + ", enabled " + com.voidreclaimer.Config.isEnabled("quantumReceiver") : "is " + earth.getBlockState(driver))))
                    .thenWaitUntil(() -> helper.assertTrue(pylon.charge() > 0f, "a Receiver did not charge it"))
                    .thenExecute(() -> helper.assertTrue(new com.voidreclaimer.compat.cc.PylonPeripheral().isReceiverDriven(pylon), "the peripheral disagrees"))
                    .thenExecute(() -> {
                        helper.assertFalse(goggles(pylon::addMachineLines).contains("No Quantum Receiver"), "the goggles say no Receiver drives it: " + goggles(pylon::addMachineLines));
                        helper.assertTrue(pylon.getUpdateTag(earth.registryAccess()).getBoolean("driven"), "the client is not told the Receiver drives it");
                        // A Receiver geared down below the slowest speed that charges: both lines say so. The bar is raised instead of gearing down.
                        helper.assertFalse(goggles(pylon::addMachineLines).contains("too slow") || pylon.readout().getString().contains("too slow"),
                                "at " + pylon.getSpeed() + " RPM it is said to be too slow: " + goggles(pylon::addMachineLines) + ", " + pylon.readout().getString());
                        int least = com.voidreclaimer.Config.PYLON_MIN_RPM.get();
                        com.voidreclaimer.Config.PYLON_MIN_RPM.set(200);
                        String slow = goggles(pylon::addMachineLines);
                        String slowSaid = pylon.readout().getString();
                        com.voidreclaimer.Config.PYLON_MIN_RPM.set(least);
                        helper.assertTrue(slow.contains("too slow: it charges from 200 RPM up") && slowSaid.contains("too slow: it charges from 200 RPM up"),
                                "turned too slowly, its goggles say " + slow + " and a right-click " + slowSaid);
                        var receiver = (com.voidreclaimer.machine.QuantumReceiverBlockEntity) earth.getBlockEntity(driver);
                        long shell = com.voidreclaimer.dyson.DysonSphereData.of(earth.getServer()).shellTotal();
                        helper.assertTrue(goggles(receiver::addMachineLines).contains("Dyson shell: " + shell + " of " + shell), "the Receiver's goggles: " + goggles(receiver::addMachineLines));
                        helper.assertTrue(receiver.getUpdateTag(earth.registryAccess()).getLong("trusses") == shell, "the client is not told the sphere's trusses: " + receiver.getUpdateTag(earth.registryAccess()));
                    })
                    .thenExecute(cleanUp)
                    .thenSucceed();
        });
    }

    /** Cells go in through any stone, only cells, and no more than it needs. A ghost takes none. A click with one it can't take says how it stands. */
    @GameTest(template = "empty", timeoutTicks = 200, batch = BATCH)
    public static void aPylonTakesItsCellsThroughAnyStone(GameTestHelper helper) {
        ServerLevel earth = helper.getLevel().getServer().getLevel(RuinedEarth.DIMENSION);
        BlockPos pos = spot(12);
        raised(helper, earth, pos, (pylon, done) -> {
            BlockPos stone = pos.offset(Monoliths.shape(earth, Pylons.SHAPE).cells().get(0));
            var slots = earth.getCapability(net.neoforged.neoforge.capabilities.Capabilities.ItemHandler.BLOCK, stone, null);
            helper.assertTrue(slots != null, "a funnel can't reach it through a stone");
            ItemStack rock = new ItemStack(net.minecraft.world.item.Items.COBBLESTONE, 4);
            helper.assertTrue(slots.insertItem(0, rock, false).getCount() == 4, "it took cobblestone");
            ItemStack cell = new ItemStack(ModItems.SHIELD_CELL.get());
            helper.assertTrue(cell.getMaxStackSize() == 1, "cells stack, so no ship is needed");
            helper.assertTrue(slots.insertItem(0, cell, true).isEmpty() && pylon.cells() == 0, "a simulated insert counted");
            String fed = clicked(helper, earth, pos, stone);
            helper.assertTrue(fed.isEmpty() && pylon.cells() == 1, "a click with a cell gave it " + pylon.cells() + " and said: " + fed);
            for (int i = pylon.cells(); i < pylon.cellsNeeded(); i++) {
                helper.assertTrue(slots.insertItem(0, cell.copy(), false).isEmpty(), "it refused cell " + i);
            }
            helper.assertTrue(pylon.cells() == pylon.cellsNeeded(), "cells " + pylon.cells());
            for (BlockPos at : List.of(pos, stone)) {
                String full = clicked(helper, earth, pos, at);
                helper.assertTrue(full.equals("message.void_reclaimer.pylon.no_shaft") && pylon.cells() == pylon.cellsNeeded(),
                        "full, a click with a cell at " + at + " said: " + full);
            }
            helper.assertTrue(slots.insertItem(0, cell.copy(), false).getCount() == 1, "it took one too many");
            helper.assertFalse(pylon.takeCell(cell), "it took one too many by hand");
            var saved = pylon.saveWithoutMetadata(earth.registryAccess());
            PylonBlockEntity loaded = new PylonBlockEntity(pos, earth.getBlockState(pos));
            loaded.loadWithComponents(saved, earth.registryAccess());
            helper.assertTrue(loaded.cells() == pylon.cells(), "a save lost the cells");
            done.run();
        });
    }

    /** Right-clicks the block at {@code at} with a Shield Cell in hand, by a player beside {@code pos}: what the action bar then says, by lang key. */
    private static String clicked(GameTestHelper helper, ServerLevel earth, BlockPos pos, BlockPos at) {
        ServerPlayer player = TestPlayers.survivalOnRuinedEarth(helper, pos.getX() + 6.5, pos.getY(), pos.getZ() + 0.5);
        try {
            ItemStack cell = new ItemStack(ModItems.SHIELD_CELL.get());
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, cell);
            List<Packet<?>> said = TestPlayers.recordPackets(player, net.minecraft.network.protocol.game.ClientboundSystemChatPacket.class);
            player.gameMode.useItemOn(player, earth, cell, net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.phys.BlockHitResult(
                    net.minecraft.world.phys.Vec3.atCenterOf(at), net.minecraft.core.Direction.EAST, at, false));
            return said.stream().map(packet -> key(((net.minecraft.network.protocol.game.ClientboundSystemChatPacket) packet).content())).collect(Collectors.joining(", "));
        } finally {
            TestPlayers.remove(player);
        }
    }

    /** A real pump down a tunnel fills a pylon, and a stone offers no fluid handler, since Create's pump would not use one. */
    @GameTest(template = "empty", timeoutTicks = 600, batch = BATCH)
    public static void aRealPumpFillsAPylonDownATunnel(GameTestHelper helper) {
        ServerLevel earth = helper.getLevel().getServer().getLevel(RuinedEarth.DIMENSION);
        BlockPos pos = spot(14);
        BlockPos pipe = pos.east();
        BlockPos pump = pipe.east();
        BlockPos tank = pump.east();
        BlockPos cog = pump.above();
        BlockPos motor = cog.east();
        SpireGameTests.forceChunks(earth, pos, 3, true);
        helper.runAfterDelay(5, () -> {
            earth.setBlock(pos, ModBlocks.SHIELD_PYLON.get().defaultBlockState(), 3);
            PylonBlockEntity pylon = (PylonBlockEntity) earth.getBlockEntity(pos);
            var cells = Monoliths.shape(earth, Pylons.SHAPE).cells();
            cells.forEach(cell -> earth.setBlock(pos.offset(cell), ModBlocks.PYLON_STONE.get().defaultBlockState(), 3));
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(pylon.raised(), "it did not rise"))
                    .thenExecute(() -> {
                        earth.setBlock(pipe, com.simibubi.create.AllBlocks.FLUID_PIPE.getDefaultState(), 3);
                        earth.setBlock(tank, com.simibubi.create.AllBlocks.FLUID_TANK.getDefaultState(), 3);
                        earth.setBlock(pump, com.simibubi.create.AllBlocks.MECHANICAL_PUMP.getDefaultState().setValue(com.simibubi.create.content.fluids.pump.PumpBlock.FACING, Direction.WEST), 3);
                        earth.setBlock(cog, com.simibubi.create.AllBlocks.COGWHEEL.getDefaultState().setValue(com.simibubi.create.content.kinetics.simpleRelays.CogWheelBlock.AXIS, Direction.Axis.X), 3);
                        earth.setBlock(motor, com.simibubi.create.AllBlocks.CREATIVE_MOTOR.getDefaultState().setValue(com.simibubi.create.content.kinetics.motor.CreativeMotorBlock.FACING, Direction.WEST), 3);
                    })
                    .thenExecuteAfter(5, () -> {
                        var fluids = earth.getCapability(net.neoforged.neoforge.capabilities.Capabilities.FluidHandler.BLOCK, tank, null);
                        helper.assertTrue(fluids != null, "the tank has no handler");
                        fluids.fill(new net.neoforged.neoforge.fluids.FluidStack(com.voidreclaimer.registry.ModFluids.BIO_NUTRIENT_SLURRY.source().get(), 4_000),
                                net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
                        BlockPos stone = pos.offset(cells.get(0));
                        helper.assertTrue(earth.getBlockState(stone).is(ModBlocks.PYLON_STONE.get()), "no stone at " + stone);
                        helper.assertTrue(earth.getCapability(net.neoforged.neoforge.capabilities.Capabilities.FluidHandler.BLOCK, stone, null) == null, "a stone offers a fluid handler no pump will use");
                    })
                    .thenWaitUntil(() -> helper.assertTrue(pylon.slurry().getFluidAmount() > 0, "the pump delivered nothing; it turns at "
                            + (earth.getBlockEntity(pump) instanceof com.simibubi.create.content.kinetics.base.KineticBlockEntity kinetic ? kinetic.getSpeed() : -1f) + " RPM"))
                    .thenExecute(() -> {
                        for (BlockPos at : java.util.List.of(pipe, pump, tank, cog, motor, pos)) {
                            earth.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
                        }
                        cells.forEach(cell -> earth.setBlock(pos.offset(cell), Blocks.AIR.defaultBlockState(), 3));
                        SpireGameTests.forceChunks(earth, pos, 3, false);
                    })
                    .thenSucceed();
        });
    }

    /** Nothing happens without its cells and slurry or below the slowest shaft. A stopped shaft keeps what was charged, and the Shield waits for a hand. */
    @GameTest(template = "empty", timeoutTicks = 200, batch = BATCH)
    public static void theFourthPylonRaisesTheShield(GameTestHelper helper) {
        ServerLevel earth = helper.getLevel().getServer().getLevel(RuinedEarth.DIMENSION);
        BlockPos pos = spot(15);
        raised(helper, earth, pos, (pylon, done) -> {
            MonolithList pylons = Pylons.of(earth);
            try {
                ClimateShield.lower(earth);
                float fast = 128f;
                pylon.chargeAt(earth, fast);
                helper.assertTrue(pylon.charge() == 0f, "it charged with no cells");
                ItemStack cell = new ItemStack(ModItems.SHIELD_CELL.get());
                for (int i = 0; i < pylon.cellsNeeded(); i++) {
                    pylon.takeCell(cell);
                }
                pylon.chargeAt(earth, fast);
                helper.assertTrue(pylon.charge() == 0f, "it charged with no slurry");
                var bucket = new net.neoforged.neoforge.fluids.FluidStack(com.voidreclaimer.registry.ModFluids.BIO_NUTRIENT_SLURRY.source().get(), com.voidreclaimer.Config.PYLON_SLURRY.get());
                var slurry = pylon.slurry();
                helper.assertTrue(slurry.fill(new net.neoforged.neoforge.fluids.FluidStack(net.minecraft.world.level.material.Fluids.LAVA, 1000), net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.SIMULATE) == 0, "it took lava");
                helper.assertTrue(slurry.fill(bucket, net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE) == bucket.getAmount(), "it would not take its slurry");
                pylon.chargeAt(earth, com.voidreclaimer.Config.PYLON_MIN_RPM.get() - 1f);
                helper.assertTrue(pylon.charge() == 0f, "it charged on too slow a shaft");
                pylon.chargeAt(earth, fast);
                float after = pylon.charge();
                helper.assertTrue(after > 0f, "it did not charge");
                pylon.chargeAt(earth, 0f);
                helper.assertTrue(pylon.charge() == after, "a stopped shaft lost the charge");

                // Three corners full and this the fourth. With one of them short it would not count.
                BlockPos[] others = {new BlockPos(Sectors.minX(0) + 9, 90, Sectors.minZ(0) + 9), new BlockPos(Sectors.minX(3) + 9, 90, Sectors.minZ(3) + 9), new BlockPos(Sectors.minX(12) + 9, 90, Sectors.minZ(12) + 9)};
                MonolithList short_ = MonolithList.EMPTY.with(new MonolithList.Entry(others[0], true, true)).with(new MonolithList.Entry(others[1], true, true))
                        .with(new MonolithList.Entry(others[2], false, true)).with(new MonolithList.Entry(pos, true, true));
                earth.setData(ModAttachments.PYLONS, short_);
                helper.assertFalse(Pylons.allCharged(earth), "three full pylons counted as all");

                earth.setData(ModAttachments.PYLONS, short_.with(new MonolithList.Entry(others[2], true, true)).with(new MonolithList.Entry(pos, false, true)));
                helper.assertFalse(Pylons.allCharged(earth), "this one isn't full yet");
                int ticks = com.voidreclaimer.Config.PYLON_CHARGE_TICKS.get();
                for (int i = 0; i < ticks && !pylon.charged(); i++) {
                    helper.assertFalse(ClimateShield.isUp(earth), "the Shield rose before the last pylon was full");
                    pylon.chargeAt(earth, fast);
                }
                helper.assertTrue(pylon.charged(), "it never finished");
                helper.assertFalse(ClimateShield.isUp(earth), "it rose by itself: the owner raises it by hand");

                // By hand, from the last pylon. Twice does nothing: it is up.
                ServerPlayer player = TestPlayers.survivalOnRuinedEarth(helper, pos.getX() + 3.5, pos.getY(), pos.getZ() + 0.5);
                try {
                    helper.assertTrue(Pylons.raiseBy(earth, player), "a hand could not raise it");
                    helper.assertTrue(ClimateShield.isUp(earth), "it does not read as up");
                    helper.assertFalse(Pylons.raiseBy(earth, player), "it went up twice");

                    // The other way: the button on any Monolith's screen.
                    ClimateShield.lower(earth);
                    var inventory = player.getInventory();
                    // A menu with empty slots, as a client builds one: the button needs no Monolith's own slots.
                    var placed = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
                    placed.writeBlockPos(pos);
                    placed.writeBoolean(false);
                    var menu = new com.voidreclaimer.monolith.MonolithMenu(1, inventory, placed);
                    helper.assertTrue(menu.clickMenuButton(player, com.voidreclaimer.monolith.MonolithMenu.RAISE_SHIELD), "the Monolith's button did nothing");
                    helper.assertTrue(ClimateShield.isUp(earth), "the Monolith's button did not raise it");

                    Replicator.checkMilestones(player);
                    helper.assertTrue(Replicator.data(player).isUnlocked(Milestones.SHIELD_THANKS), "the villagers' log did not come");
                } finally {
                    TestPlayers.remove(player);
                }
            } finally {
                earth.setData(ModAttachments.PYLONS, pylons);
                ClimateShield.lower(earth);
            }
            done.run();
        });
    }

    private static void whenEntitiesTick(GameTestHelper helper, ServerLevel level, BlockPos pos, Runnable then) {
        if (level.isPositionEntityTicking(pos) && level.isPositionEntityTicking(pos.west(8))) {
            then.run();
        } else {
            helper.runAfterDelay(1, () -> whenEntitiesTick(helper, level, pos, then));
        }
    }

    /** They come out to their Monolith for a while, and then go back to their days. */
    @GameTest(template = "empty", timeoutTicks = 1_000, batch = BATCH)
    public static void villagersGatherWhenItGoesUp(GameTestHelper helper) {
        ServerLevel earth = helper.getLevel().getServer().getLevel(RuinedEarth.DIMENSION);
        BlockPos pos = spot(9);
        SpireGameTests.forceChunks(earth, pos, 3, true);
        // A villager in a chunk that isn't up yet can't be found, so what it does there would prove nothing.
        whenEntitiesTick(helper, earth, pos.east(8), () -> {
            earth.setBlock(pos, ModBlocks.DATA_MONOLITH.get().defaultBlockState(), 3);
            var monolith = (com.voidreclaimer.monolith.MonolithBlockEntity) earth.getBlockEntity(pos);
            var villager = net.minecraft.world.entity.EntityType.VILLAGER.create(earth);
            try {
                villager.addTag(com.voidreclaimer.monolith.Villagers.TAG);
                villager.setPos(pos.getX() + 8.5, pos.getY(), pos.getZ() + 0.5);
                earth.addFreshEntity(villager);
                ClimateShield.lower(earth);
                com.voidreclaimer.monolith.Villagers.tick(earth, monolith, earth.getGameTime(), false);
                helper.assertFalse(villager.getBrain().hasMemoryValue(MemoryModuleType.WALK_TARGET) && villager.getBrain().getMemory(MemoryModuleType.WALK_TARGET).get().getTarget().currentBlockPosition().equals(pos), "they gathered with the Shield down");
                ClimateShield.raise(earth);
                helper.assertTrue(ClimateShield.justRaised(earth), "it doesn't read as lately raised");
                com.voidreclaimer.monolith.Villagers.tick(earth, monolith, earth.getGameTime(), false);
                helper.assertTrue(villager.getBrain().getMemory(MemoryModuleType.WALK_TARGET).filter(target -> target.getTarget().currentBlockPosition().equals(pos)).isPresent(), "they did not set off for the Monolith");
                earth.setData(ModAttachments.CLIMATE_SHIELD_AT, earth.getGameTime() - com.voidreclaimer.Config.SHIELD_GATHER_TICKS.get());
                helper.assertFalse(ClimateShield.justRaised(earth), "they stayed gathered for good");
                helper.succeed();
            } finally {
                villager.discard();
                ClimateShield.lower(earth);
                earth.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                SpireGameTests.forceChunks(earth, pos, 3, false);
            }
        });
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void itStartsOnceThePlanetIsHealedAndAMonolithStands(GameTestHelper helper) {
        ServerLevel earth = helper.getLevel().getServer().getLevel(RuinedEarth.DIMENSION);
        SectorMap before = SectorMap.of(earth);
        MonolithList monoliths = Monoliths.of(earth);
        try {
            EarthRestoration.set(earth, new SectorMap((1 << Sectors.COUNT) - 2));
            earth.setData(ModAttachments.MONOLITHS, MonolithList.EMPTY.with(new MonolithList.Entry(NOWHERE, true, true)));
            helper.assertFalse(ClimateShield.canStart(earth), "it could start with a sector still ruined");
            EarthRestoration.set(earth, new SectorMap((1 << Sectors.COUNT) - 1));
            helper.assertTrue(ClimateShield.canStart(earth), "it could not start with the planet healed and a Monolith up");
            earth.setData(ModAttachments.MONOLITHS, MonolithList.EMPTY.with(new MonolithList.Entry(NOWHERE, false, false)));
            helper.assertFalse(ClimateShield.canStart(earth), "a ghost of a Monolith counted");
            helper.succeed();
        } finally {
            earth.setData(ModAttachments.MONOLITHS, monoliths);
            EarthRestoration.set(earth, before);
        }
    }

    /** Up, it ends the storm over Earth and keeps another from coming, and the milestone follows. */
    @GameTest(template = "empty", batch = BATCH)
    public static void raisingItEndsTheStormsAndOpensTheMilestone(GameTestHelper helper) {
        ServerLevel earth = helper.getLevel().getServer().getLevel(RuinedEarth.DIMENSION);
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 68_000.5, 80, 0.5);
        try {
            ClimateShield.lower(earth);
            earth.setData(ModAttachments.WEATHER, new WeatherState(Optional.of(VoidReclaimer.id("ion_storm")), 0, 100, 1f, -1));
            helper.assertTrue(SpaceWeatherTicker.signalLoss(earth) > 0.0, "the test's storm did nothing");
            Replicator.checkMilestones(player);
            helper.assertFalse(Replicator.data(player).isUnlocked(Milestones.CLIMATE_SHIELD), "reached with the Shield down");

            int events = TestEventListeners.SHIELDS_RAISED.get();
            helper.assertTrue(ClimateShield.raise(earth), "it did not go up");
            helper.assertTrue(ClimateShield.isUp(earth) && ClimateShield.isUp(earth.getServer()), "it does not read as up");
            helper.assertFalse(ClimateShield.raise(earth), "it went up twice");
            helper.assertTrue(TestEventListeners.SHIELDS_RAISED.get() == events + 1, "the event fired " + (TestEventListeners.SHIELDS_RAISED.get() - events) + " times");
            helper.assertTrue(SpaceWeatherTicker.of(earth).weather().isEmpty(), "the storm outlived the Shield");
            helper.assertFalse(ClimateShield.isUp(helper.getLevel()), "it went up over another level");

            // Past its gap, nothing can start: there is nothing left that may come.
            earth.setData(ModAttachments.WEATHER, new WeatherState(Optional.empty(), 0, 0, 0f, 0));
            SpaceWeatherTicker.second(earth);
            helper.assertTrue(SpaceWeatherTicker.of(earth).weather().isEmpty(), "weather came over the Shield");

            Replicator.checkMilestones(player);
            helper.assertTrue(Replicator.data(player).isUnlocked(Milestones.CLIMATE_SHIELD), "not reached with the Shield up");
            helper.succeed();
        } finally {
            ClimateShield.lower(earth);
            earth.setData(ModAttachments.WEATHER, WeatherState.NONE);
            TestPlayers.remove(player);
        }
    }

    /**
     * The electricity addon's storm blows on Earth until the Shield is up, and no longer (row n1221j-storm-on-earth); other levels are not
     * Earth's to calm. Its client asks the same question of its own level, which the synced flag answers.
     */
    @GameTest(template = "empty", batch = BATCH)
    public static void raisingItEndsTheAddonsStormOnEarth(GameTestHelper helper) {
        ServerLevel earth = helper.getLevel().getServer().getLevel(RuinedEarth.DIMENSION);
        try {
            ClimateShield.lower(earth);
            helper.assertTrue(StormInSpace.blows(earth, true), "no storm on Earth with the Shield down");
            helper.assertTrue(ClimateShield.raise(earth), "it did not go up");
            helper.assertFalse(StormInSpace.blows(earth, true), "the addon's storm blows on under the Shield");
            helper.assertTrue(StormInSpace.blows(helper.getLevel(), true), "Earth's Shield ended the storm of another level");
            helper.succeed();
        } finally {
            ClimateShield.lower(earth);
        }
    }

    /** As it goes up, everyone on Earth sees "Climate Shield" over "is up. The storms are over." and hears it go up; a player off Earth doesn't. */
    @GameTest(template = "empty", batch = BATCH)
    public static void everyoneOnEarthIsToldItIsUp(GameTestHelper helper) {
        ServerLevel earth = helper.getLevel().getServer().getLevel(RuinedEarth.DIMENSION);
        ServerPlayer there = TestPlayers.survivalOnRuinedEarth(helper, Sectors.minX(9) + 40.5, 120, Sectors.minZ(9) + 40.5);
        ServerPlayer away = TestPlayers.survivalInDeepSpace(helper, 68_000.5, 80, 1_200.5);
        try {
            ClimateShield.lower(earth);
            Class<?>[] kinds = {ClientboundSetTitleTextPacket.class, ClientboundSetSubtitleTextPacket.class, ClientboundSoundPacket.class};
            List<Packet<?>> onEarth = TestPlayers.recordPackets(there, kinds);
            List<Packet<?>> offEarth = TestPlayers.recordPackets(away, kinds);
            helper.assertTrue(ClimateShield.raise(earth), "it did not go up");
            String told = told(onEarth);
            helper.assertTrue(told.equals("subtitle title.void_reclaimer.shield_up.subtitle, title title.void_reclaimer.shield_up, sound void_reclaimer:shield_up"),
                    "on Earth: " + told);
            helper.assertTrue(offEarth.isEmpty(), "told off Earth: " + told(offEarth));
            helper.assertFalse(ClimateShield.raise(earth), "it went up twice");
            helper.assertTrue(told(onEarth).equals(told), "told again while it was up: " + told(onEarth));
            helper.succeed();
        } finally {
            ClimateShield.lower(earth);
            TestPlayers.remove(there);
            TestPlayers.remove(away);
        }
    }

    /** The titles, subtitles and sounds in {@code packets}, in order: a title by its lang key, a sound by its id. */
    private static String told(List<Packet<?>> packets) {
        return packets.stream().map(packet -> switch (packet) {
            case ClientboundSetTitleTextPacket title -> "title " + key(title.text());
            case ClientboundSetSubtitleTextPacket subtitle -> "subtitle " + key(subtitle.text());
            case ClientboundSoundPacket sound -> "sound " + sound.getSound().getRegisteredName();
            default -> packet.toString();
        }).collect(Collectors.joining(", "));
    }

    private static String key(Component text) {
        return text.getContents() instanceof TranslatableContents translatable ? translatable.getKey() : text.getString();
    }

    /**
     * swarm-shield-power (the owner's answer n1206f-swarm-shield-share, "up to a quarter"): Forge Energy fed into a pylon, through the
     * capability a Swarm Dish's cable finds, carries part of its stress: a full second's worth at {@code earth.pylonSwarmFe} takes 512 SU per
     * RPM down to 384 and no lower, more is not taken, and with the energy gone it asks the whole 512 again.
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = BATCH)
    public static void theSwarmsEnergyCarriesAQuarterOfAPylonsStress(GameTestHelper helper) {
        ServerLevel earth = helper.getLevel().getServer().getLevel(RuinedEarth.DIMENSION);
        BlockPos pos = spot(10);
        raised(helper, earth, pos, (pylon, done) -> {
            float base = Config.PYLON_STRESS.get().floatValue();
            helper.assertTrue(Math.abs(pylon.calculateStressApplied() - base) < 1e-3, "with no energy it asks " + pylon.calculateStressApplied() + ", not " + base);
            var energy = earth.getCapability(net.neoforged.neoforge.capabilities.Capabilities.EnergyStorage.BLOCK, pos, null);
            helper.assertTrue(energy != null, "a cable finds no energy input on the pylon");
            int second = Config.PYLON_SWARM_FE.get() * 20;
            // Fed well clear of a look (every 20 ticks of game time), so the look that reads it is sure to come after.
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(earth.getGameTime() % 20 == 5, "not yet clear of a look"))
                    .thenExecute(() -> {
                        int taken = energy.receiveEnergy(second * 10, false);
                        helper.assertTrue(taken == second, "it took " + taken + " FE, not a second's worth, " + second);
                        helper.assertTrue(energy.receiveEnergy(100, false) == 0, "it took more past a second's worth");
                    })
                    .thenWaitUntil(() -> helper.assertTrue(earth.getGameTime() % 20 == 3, "no look yet"))
                    .thenExecute(() -> {
                        float want = base * (1f - Config.PYLON_SWARM_SHARE.get().floatValue());
                        helper.assertTrue(Math.abs(pylon.calculateStressApplied() - want) < 1e-2, "fed in full it asks " + pylon.calculateStressApplied() + ", not " + want);
                        helper.assertTrue(pylon.swarmEnergy() == Config.PYLON_SWARM_FE.get(), "it says " + pylon.swarmEnergy() + " FE a tick");
                    })
                    .thenIdle(20)
                    .thenExecute(() -> {
                        helper.assertTrue(Math.abs(pylon.calculateStressApplied() - base) < 1e-3, "with the energy gone it still asks " + pylon.calculateStressApplied());
                        done.run();
                    });
        });
    }
}
