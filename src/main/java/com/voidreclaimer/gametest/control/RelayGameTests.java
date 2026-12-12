package com.voidreclaimer.gametest.control;

import com.voidreclaimer.gametest.WaitSpots;
import static com.voidreclaimer.gametest.ships.AeronauticsGameTests.clearArea;
import static com.voidreclaimer.gametest.ships.AeronauticsGameTests.command;
import static com.voidreclaimer.gametest.ships.AeronauticsGameTests.nameShip;
import static com.voidreclaimer.gametest.ships.AeronauticsGameTests.removeShip;
import static com.voidreclaimer.gametest.ships.AeronauticsGameTests.shipSelector;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestEventListeners;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.gametest.cc.CCPeripheralGameTests;
import com.voidreclaimer.link.RelayBlock;
import com.voidreclaimer.link.RelayBlockEntity;
import com.voidreclaimer.link.RelayList;
import com.voidreclaimer.link.Relays;
import com.voidreclaimer.registry.ModBlockEntities;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.space.ModDimensions;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** A Relay's power, and the list of relays a level keeps. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class RelayGameTests {
    private RelayGameTests() {}

    private static RelayBlockEntity place(ServerLevel level, BlockPos pos) {
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(pos, ModBlocks.RELAY.get().defaultBlockState(), 3);
        return (RelayBlockEntity) level.getBlockEntity(pos);
    }

    private static Optional<RelayList.Entry> row(ServerLevel level, UUID id) {
        return Relays.of(level).find(id);
    }

    private static String readout(RelayBlockEntity relay) {
        return ((TranslatableContents) relay.readout().getContents()).getKey();
    }

    /** An upgrade goes on once, shows in the list and the readout, stays through a save of the block, and comes back when the block goes. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void anIonShieldUpgradeGoesOnOnceAndComesBack(GameTestHelper helper) {
        BlockPos pos = new BlockPos(176_400, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            RelayBlockEntity relay = place(level, pos);
            relay.energy().receiveEnergy(relay.energyCapacity(), false);
            net.minecraft.server.level.ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 2.5, pos.getY(), pos.getZ() + 0.5);
            var held = new net.minecraft.world.item.ItemStack(com.voidreclaimer.registry.ModItems.ION_SHIELD_UPGRADE.get(), 2);
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, held);
            var hit = new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(pos), net.minecraft.core.Direction.UP, pos, false);
            var state = level.getBlockState(pos);
            state.useItemOn(player.getMainHandItem(), level, player, net.minecraft.world.InteractionHand.MAIN_HAND, hit);
            helper.assertTrue(relay.shielded() && player.getMainHandItem().getCount() == 1, "fitted: " + relay.shielded() + ", held " + player.getMainHandItem());
            state.useItemOn(player.getMainHandItem(), level, player, net.minecraft.world.InteractionHand.MAIN_HAND, hit);
            helper.assertTrue(player.getMainHandItem().getCount() == 1, "a second one went on");

            var saved = relay.saveWithoutMetadata(level.registryAccess());
            RelayBlockEntity again = new RelayBlockEntity(pos, state);
            again.loadWithComponents(saved, level.registryAccess());
            helper.assertTrue(again.shielded(), "a save lost the upgrade");

            UUID id = relay.id();
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(row(level, id).filter(RelayList.Entry::shielded).isPresent(), "the list doesn't know: " + row(level, id)))
                    .thenExecute(() -> {
                        // It drops as the block goes, however it goes (shields-on-remove): here a removal that rolls no loot.
                        level.removeBlock(pos, false);
                        var drops = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(pos).inflate(2));
                        helper.assertTrue(drops.stream().anyMatch(item -> item.getItem().is(com.voidreclaimer.registry.ModTags.ION_SHIELD_UPGRADES)),
                                "it did not come back: " + drops.stream().map(item -> item.getItem().toString()).toList());
                        drops.forEach(net.minecraft.world.entity.Entity::discard);
                        level.setData(com.voidreclaimer.registry.ModAttachments.RELAYS, Relays.of(level).without(id));
                        TestPlayers.remove(player);
                        helper.succeed();
                    });
        });
    }

    /** A storm stays out of a chain only if the seat and every relay on it are shielded. */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "ion_shielding_chain")
    public static void aShieldedChainKeepsAStormOutAndOneGapLetsItIn(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        MinecraftServer server = space.getServer();
        UUID id = new UUID(176_800L, 1L);
        var seat = new com.voidreclaimer.link.LinkState.Place(space.dimension(), new Vec3(176_800.5, 80.5, 0.5), 0f, 0f);
        Vec3 relaySpot = seat.position().add(com.voidreclaimer.link.Signal.range(server, seat) * 0.5, 0.0, 0.0);
        var shell = new com.voidreclaimer.link.LinkState.Place(space.dimension(), relaySpot.add(com.voidreclaimer.link.Signal.relayRange(server) * 0.97, 0.0, 0.0), 0f, 0f);
        BlockPos unloaded = new BlockPos(176_800, 80, 900_000);
        var shieldedSeat = new com.voidreclaimer.link.Signal.Shielding(0.0, true);
        Relays.note(space, new RelayList.Entry(id, unloaded, relaySpot, true, Optional.empty()));
        double clear = com.voidreclaimer.link.Signal.read(server, seat, shell).strength();
        helper.assertTrue(clear > 0.0, "the shell is out of reach to begin with");
        space.setData(com.voidreclaimer.registry.ModAttachments.WEATHER, new com.voidreclaimer.weather.WeatherState(Optional.of(VoidReclaimer.id("ion_storm")), 0, 100, 1f, -1));
        try {
            helper.assertTrue(!com.voidreclaimer.link.Signal.read(server, seat, shell).reachable(), "the storm left a weak link alone");
            helper.assertTrue(!com.voidreclaimer.link.Signal.read(server, seat, shell, shieldedSeat).reachable(), "a shielded seat was enough with a bare relay on the chain");
            Relays.note(space, new RelayList.Entry(id, unloaded, relaySpot, true, Optional.empty(), true));
            helper.assertTrue(!com.voidreclaimer.link.Signal.read(server, seat, shell).reachable(), "a shielded relay was enough from a bare seat");
            var kept = com.voidreclaimer.link.Signal.read(server, seat, shell, shieldedSeat);
            helper.assertTrue(kept.reachable() && Math.abs(kept.strength() - clear) < 1.0E-9, "a shielded chain read " + kept + ", not " + clear);
        } finally {
            space.setData(com.voidreclaimer.registry.ModAttachments.WEATHER, com.voidreclaimer.weather.WeatherState.NONE);
            space.setData(com.voidreclaimer.registry.ModAttachments.RELAYS, Relays.of(space).without(id));
        }
        helper.succeed();
    }

    /** Through the same capability any energy mod uses: nothing runs on one tick's energy, and it goes dark when it runs out. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aRelayRunsOnForgeEnergyAndGoesDarkWithoutIt(GameTestHelper helper) {
        BlockPos pos = new BlockPos(176_000, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            RelayBlockEntity relay = place(level, pos);
            IEnergyStorage energy = level.getCapability(Capabilities.EnergyStorage.BLOCK, pos, null);
            helper.assertTrue(energy != null, "a Relay takes no Forge Energy");
            int perTick = Config.LINK_RELAY_FE_PER_TICK.get();
            int buffer = Config.LINK_RELAY_FE_BUFFER.get();
            int[] before = new int[1];
            helper.startSequence()
                    .thenExecuteAfter(3, () -> {
                        helper.assertTrue(!relay.isLit(), "a Relay with no energy is lit");
                        helper.assertTrue(readout(relay).endsWith(".dark"), "a dark Relay reads " + readout(relay));
                        helper.assertTrue(level.getBlockState(pos).getLightEmission() == 0, "a dark Relay gives light");
                        energy.receiveEnergy(perTick, false);
                    })
                    .thenExecuteAfter(3, () -> {
                        helper.assertTrue(!relay.isLit(), "one tick of energy lit a dark Relay");
                        helper.assertTrue(relay.storedEnergy() == perTick, "a dark Relay spent energy: " + relay.storedEnergy());
                        int taken = energy.receiveEnergy(Integer.MAX_VALUE, false);
                        helper.assertTrue(taken == buffer - perTick, "the buffer took " + taken);
                        helper.assertTrue(energy.extractEnergy(1, false) == 0, "energy came back out of a Relay");
                    })
                    .thenExecuteAfter(2, () -> {
                        helper.assertTrue(relay.isLit(), "a full Relay is dark");
                        helper.assertTrue(readout(relay).endsWith(".online"), "a lit Relay reads " + readout(relay));
                        helper.assertTrue(level.getBlockState(pos).getLightEmission() > 0, "a lit Relay gives no light");
                        helper.assertTrue(row(level, relay.id()).filter(RelayList.Entry::lit).isPresent(), "the list does not say the Relay lit up");
                        before[0] = relay.storedEnergy();
                    })
                    .thenExecuteAfter(5, () -> helper.assertTrue(before[0] - relay.storedEnergy() == 5 * perTick,
                            "five ticks took " + (before[0] - relay.storedEnergy()) + " FE"))
                    .thenWaitUntil(() -> helper.assertTrue(!level.getBlockState(pos).getValue(RelayBlock.LIT), "the Relay ran out and stayed lit"))
                    .thenExecute(() -> {
                        helper.assertTrue(relay.storedEnergy() < perTick, "it went dark with " + relay.storedEnergy() + " FE left");
                        helper.assertTrue(row(level, relay.id()).filter(entry -> !entry.lit()).isPresent(), "the list does not say the Relay went dark");
                        level.removeBlock(pos, false);
                    })
                    .thenSucceed();
        });
    }

    /**
     * A Relay tells the game bus when it comes online and when it goes dark ({@code RelayPowerEvent}): once each, with its block and its
     * id, after the block says so; a Relay that is only placed, or given too little to start, tells nothing.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aRelayTellsWhenItComesOnlineAndGoesDark(GameTestHelper helper) {
        BlockPos pos = new BlockPos(176_500, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            RelayBlockEntity relay = place(level, pos);
            UUID id = relay.id();
            TestEventListeners.WATCHED_RELAYS.add(id);
            java.util.function.Supplier<java.util.List<com.voidreclaimer.api.event.RelayPowerEvent>> told =
                    () -> TestEventListeners.RELAY_POWER.stream().filter(event -> id.equals(event.getRelay())).toList();
            int perTick = Config.LINK_RELAY_FE_PER_TICK.get();
            helper.startSequence()
                    .thenExecuteAfter(3, () -> relay.energy().receiveEnergy(perTick, false))
                    .thenExecuteAfter(3, () -> {
                        helper.assertTrue(told.get().isEmpty(), "a Relay that never ran told " + told.get().size() + " changes");
                        // Enough to start and to run a few ticks more.
                        relay.energy().receiveEnergy(perTick * (com.voidreclaimer.link.RelayPower.RESTART_TICKS + 4), false);
                    })
                    .thenExecuteAfter(2, () -> {
                        var events = told.get();
                        helper.assertTrue(relay.isLit() && events.size() == 1, "a Relay that came online (" + relay.isLit() + ") told " + events.size() + " changes");
                        var on = events.get(0);
                        helper.assertTrue(on.isOnline() && on.getLevel() == level && on.getPos().equals(pos) && id.equals(on.getRelay()),
                                "coming online read " + on.isOnline() + " at " + on.getPos());
                    })
                    .thenWaitUntil(() -> helper.assertTrue(!level.getBlockState(pos).getValue(RelayBlock.LIT), "the Relay ran out and stayed lit"))
                    .thenExecuteAfter(2, () -> {
                        var events = told.get();
                        TestEventListeners.WATCHED_RELAYS.remove(id);
                        TestEventListeners.RELAY_POWER.removeAll(events);
                        level.removeBlock(pos, false);
                        helper.assertTrue(events.size() == 2 && !events.get(1).isOnline() && events.get(1).getPos().equals(pos) && id.equals(events.get(1).getRelay()),
                                "a Relay that went dark told " + events.size() + " changes");
                    })
                    .thenSucceed();
        });
    }

    /**
     * A computer that asked a Relay to be told hears {@code vr_relay_online} when it starts and {@code vr_relay_offline}, with the
     * reason, when it runs out; one that did not ask hears nothing, and neither does one that stopped listening.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aListeningComputerHearsItsRelay(GameTestHelper helper) {
        BlockPos pos = new BlockPos(176_700, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            RelayBlockEntity relay = place(level, pos);
            var beside = new CCPeripheralGameTests.TestComputer("left");
            var early = new CCPeripheralGameTests.TestComputer("right");
            var silent = new CCPeripheralGameTests.TestComputer("top");
            CCPeripheralGameTests.Lookup lookup = CCPeripheralGameTests.Lookup.whole(level, pos);
            try {
                helper.assertTrue(Boolean.TRUE.equals(lookup.call(beside, "listen")[0]) && Boolean.FALSE.equals(lookup.call(beside, "listen")[0]), "listen() answered wrongly");
                helper.assertTrue(Boolean.TRUE.equals(lookup.call(early, "listen")[0]), "a second computer could not listen");
            } catch (dan200.computercraft.api.lua.LuaException e) {
                helper.fail("Lua error: " + e.getMessage());
            }
            int perTick = Config.LINK_RELAY_FE_PER_TICK.get();
            helper.startSequence()
                    .thenExecuteAfter(3, () -> {
                        helper.assertTrue(beside.events.isEmpty(), "a Relay that never ran told " + CCPeripheralGameTests.describe(beside));
                        relay.energy().receiveEnergy(perTick * (com.voidreclaimer.link.RelayPower.RESTART_TICKS + 4), false);
                    })
                    .thenExecuteAfter(2, () -> {
                        helper.assertTrue(relay.isLit() && beside.events.size() == 1 && early.events.size() == 1 && silent.events.isEmpty(),
                                "after it came online the computers got " + CCPeripheralGameTests.describe(beside) + CCPeripheralGameTests.describe(early) + CCPeripheralGameTests.describe(silent));
                        Object[] on = beside.events.get(0);
                        helper.assertTrue(on.length == 2 && com.voidreclaimer.compat.cc.CCEventBridge.RELAY_ONLINE.equals(on[0]) && "vr_relay_online".equals(on[0]) && "left".equals(on[1]),
                                "coming online read " + CCPeripheralGameTests.describe(beside));
                        helper.assertTrue(com.voidreclaimer.compat.cc.ListeningComputers.stop(level, pos, early), "the second computer was not listening");
                    })
                    .thenWaitUntil(() -> helper.assertTrue(!level.getBlockState(pos).getValue(RelayBlock.LIT), "the Relay ran out and stayed lit"))
                    .thenExecuteAfter(2, () -> {
                        String heard = CCPeripheralGameTests.describe(beside);
                        boolean two = beside.events.size() == 2;
                        Object[] off = two ? beside.events.get(1) : new Object[0];
                        boolean stopped = com.voidreclaimer.compat.cc.ListeningComputers.stop(level, pos, beside);
                        level.removeBlock(pos, false);
                        helper.assertTrue(two && off.length == 3 && com.voidreclaimer.compat.cc.CCEventBridge.RELAY_OFFLINE.equals(off[0]) && "vr_relay_offline".equals(off[0])
                                && "left".equals(off[1]) && "unpowered".equals(off[2]), "going dark read " + heard);
                        helper.assertTrue(early.events.size() == 1 && silent.events.isEmpty(), "a computer that stopped or never asked heard of it going dark");
                        helper.assertTrue(stopped && com.voidreclaimer.compat.cc.ListeningComputers.count(level, pos) == 0, "the list was not emptied");
                    })
                    .thenSucceed();
        });
    }

    /**
     * A shell past a seat's reach and inside a relay's: the lit relay carries the signal, a dark one and a relay in another dimension do
     * not, and a relay does nothing for a place past its own reach. The rows are written by hand: what makes a row lit has its own test.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aLitRelayCarriesTheSignal(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        MinecraftServer server = space.getServer();
        UUID id = new UUID(177_800L, 1L);
        UUID elsewhereId = new UUID(177_800L, 2L);
        var seat = new com.voidreclaimer.link.LinkState.Place(space.dimension(), new Vec3(177_800.5, 80.5, 0.5), 0f, 0f);
        double seatRange = com.voidreclaimer.link.Signal.range(server, seat);
        double relayRange = com.voidreclaimer.link.Signal.relayRange(server);
        Vec3 relaySpot = seat.position().add(seatRange * 0.9, 0.0, 0.0);
        var shell = new com.voidreclaimer.link.LinkState.Place(space.dimension(), relaySpot.add(relayRange * 0.5, 0.0, 0.0), 0f, 0f);
        var tooFar = new com.voidreclaimer.link.LinkState.Place(space.dimension(), relaySpot.add(relayRange * 1.1, 0.0, 0.0), 0f, 0f);
        BlockPos unloaded = new BlockPos(177_800, 80, 900_000);
        helper.assertTrue(!com.voidreclaimer.link.Signal.read(server, seat, shell).reachable(), "the seat reaches the shell by itself");

        Relays.note(space, new RelayList.Entry(id, unloaded, relaySpot, true, Optional.empty()));
        var carried = com.voidreclaimer.link.Signal.read(server, seat, shell);
        helper.assertTrue(carried.reachable() && carried.hops() == 1, "a lit relay did not carry the signal: " + carried);
        helper.assertTrue(!com.voidreclaimer.link.Signal.read(server, seat, tooFar).reachable(), "a relay reached past its own range");

        Relays.note(space, new RelayList.Entry(id, unloaded, relaySpot, false, Optional.empty()));
        helper.assertTrue(!com.voidreclaimer.link.Signal.read(server, seat, shell).reachable(), "a dark relay carried the signal");

        var earth = server.getLevel(com.voidreclaimer.earth.RuinedEarth.DIMENSION);
        Relays.note(earth, new RelayList.Entry(elsewhereId, unloaded, relaySpot, true, Optional.empty()));
        helper.assertTrue(!com.voidreclaimer.link.Signal.read(server, seat, shell).reachable(), "a relay in another dimension carried the signal");

        space.setData(com.voidreclaimer.registry.ModAttachments.RELAYS, Relays.of(space).without(id));
        earth.setData(com.voidreclaimer.registry.ModAttachments.RELAYS, Relays.of(earth).without(elsewhereId));
        helper.succeed();
    }

    /** A Relay is on the list as soon as it has ticked for a second, and off it a second after its block has gone. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void theListFollowsTheBlock(GameTestHelper helper) {
        BlockPos pos = new BlockPos(176_300, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            RelayBlockEntity relay = place(level, pos);
            UUID id = relay.id();
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(row(level, id).isPresent(), "a placed Relay is not on the list"))
                    .thenExecute(() -> {
                        RelayList.Entry entry = row(level, id).orElseThrow();
                        helper.assertTrue(entry.block().equals(pos), "the row's block is " + entry.block());
                        helper.assertTrue(entry.position().equals(Vec3.atCenterOf(pos)), "the row's place is " + entry.position());
                        helper.assertTrue(relay.relaysInLevel() >= 1, "the Relay counts " + relay.relaysInLevel() + " relays");
                        level.removeBlock(pos, false);
                    })
                    .thenWaitUntil(() -> helper.assertTrue(row(level, id).isEmpty(), "a broken Relay stayed on the list"))
                    .thenSucceed();
        });
    }

    /** A row is only dropped on the word of a loaded chunk, and only the relay with that id can answer for it. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void onlyALoadedChunkCanForgetARelay(GameTestHelper helper) {
        BlockPos pos = new BlockPos(176_600, 80, 0);
        BlockPos unloaded = new BlockPos(176_600, 80, 900_000);
        UUID far = new UUID(176_600L, 1L);
        UUID stranger = new UUID(176_600L, 2L);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            WaitSpots.waitsOn(helper, level, unloaded, "unloaded relay row");
            helper.assertTrue(!level.isLoaded(unloaded), "the far chunk is loaded, so this says nothing");
            RelayBlockEntity relay = place(level, pos);
            Relays.note(level, new RelayList.Entry(far, unloaded, Vec3.atCenterOf(unloaded), true, Optional.empty()));
            Relays.note(level, new RelayList.Entry(stranger, pos, Vec3.atCenterOf(pos), true, Optional.empty()));
            helper.startSequence()
                    .thenExecuteAfter(45, () -> {
                        helper.assertTrue(row(level, far).filter(RelayList.Entry::lit).isPresent(), "an unloaded Relay was forgotten");
                        helper.assertTrue(!level.isLoaded(unloaded), "checking a row loaded its chunk");
                        helper.assertTrue(row(level, stranger).isEmpty(), "a row with another Relay's block stayed");
                        helper.assertTrue(row(level, relay.id()).isPresent(), "the real Relay went with the stranger");
                        level.setData(com.voidreclaimer.registry.ModAttachments.RELAYS, Relays.of(level).without(far));
                        level.removeBlock(pos, false);
                    })
                    .thenSucceed();
        });
    }

    /**
     * A ship that is removed takes its relays with it: nothing breaks their blocks, and a row left behind would count for good. In a batch of its
     * own: Sable hands a removed ship's plot to the next ship, and this test goes on ticking the block it left there.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "relay_goes_with_its_ship")
    public static void aRelayGoesWithItsShip(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        BlockPos pos = new BlockPos(177_200, 230, 3_000);
        space.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, true);
        UUID[] id = new UUID[1];
        RelayBlockEntity[] aboard = new RelayBlockEntity[1];
        helper.runAfterDelay(5, () -> {
            clearArea(server, space, pos);
            command(server, space, pos, "fill " + (pos.getX() - 1) + " " + (pos.getY() - 1) + " " + (pos.getZ() - 1) + " " + (pos.getX() + 1) + " " + (pos.getY() - 1) + " " + (pos.getZ() + 1) + " minecraft:iron_block");
            id[0] = place(space, pos).id();
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(row(space, id[0]).isPresent(), "the Relay is not on the list"))
                    .thenExecute(() -> command(server, space, pos, "sable assemble connected " + pos.getX() + " " + (pos.getY() - 1) + " " + pos.getZ()))
                    .thenWaitUntil(() -> helper.assertTrue(row(space, id[0]).filter(entry -> !entry.block().equals(pos)).isPresent(), "the row did not go aboard: " + row(space, id[0])))
                    .thenExecute(() -> {
                        aboard[0] = (RelayBlockEntity) space.getBlockEntity(row(space, id[0]).orElseThrow().block());
                        nameShip(server, space, pos);
                        removeShip(server, space, pos);
                    })
                    .thenWaitUntil(() -> helper.assertTrue(row(space, id[0]).isEmpty(), "a Relay removed with its ship stayed on the list: " + row(space, id[0])))
                    // A removed ship's plot can linger, and a block still ticking in it must not write the row back. Here the plot's ticking
                    // has stopped, so the tick is given by hand, for long enough to cover a second's note.
                    .thenExecuteFor(25, () -> {
                        BlockState state = aboard[0].getBlockState();
                        ModBlocks.RELAY.get().getTicker(space, state, ModBlockEntities.RELAY.get()).tick(space, aboard[0].getBlockPos(), state, aboard[0]);
                    })
                    .thenExecute(() -> {
                        helper.assertTrue(row(space, id[0]).isEmpty(), "the ship's old plot put the Relay back on the list: " + row(space, id[0]));
                        space.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, false);
                    })
                    .thenSucceed();
        });
    }

    /** A lit relay holds its ship, a dark one does not, and a relay that has gone lets go: Sable saves tickets, so a leak would last for good. */
    @GameTest(template = "empty", timeoutTicks = 500, batch = "relay_on_a_ship")
    public static void aLitRelayHoldsItsShip(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        BlockPos pos = new BlockPos(177_900, 230, 3_000);
        space.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, true);
        RelayBlockEntity[] aboard = new RelayBlockEntity[1];
        dev.ryanhcode.sable.sublevel.ServerSubLevel[] ship = new dev.ryanhcode.sable.sublevel.ServerSubLevel[1];
        UUID[] id = new UUID[1];
        UUID moved = new UUID(177_900L, 1L);
        UUID[] gone = new UUID[1];
        helper.runAfterDelay(5, () -> {
            clearArea(server, space, pos);
            command(server, space, pos, "fill " + (pos.getX() - 1) + " " + (pos.getY() - 1) + " " + (pos.getZ() - 1) + " " + (pos.getX() + 1) + " " + (pos.getY() - 1) + " " + (pos.getZ() + 1) + " minecraft:iron_block");
            id[0] = place(space, pos).id();
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(row(space, id[0]).isPresent(), "the Relay is not on the list"))
                    .thenExecute(() -> command(server, space, pos, "sable assemble connected " + pos.getX() + " " + (pos.getY() - 1) + " " + pos.getZ()))
                    .thenWaitUntil(() -> helper.assertTrue(row(space, id[0]).filter(entry -> entry.ship().isPresent()).isPresent(), "the row did not go aboard: " + row(space, id[0])))
                    .thenExecute(() -> {
                        aboard[0] = (RelayBlockEntity) space.getBlockEntity(row(space, id[0]).orElseThrow().block());
                        helper.assertTrue(!com.voidreclaimer.ship.ShipTickets.release(space, shipOf(space, id[0]), id[0]), "a dark Relay held its ship");
                        helper.assertTrue(!com.voidreclaimer.ship.motion.ShipResume.pinned(space, shipOf(space, id[0]).getUniqueId()),
                                "a ship that never had a ticket has its speeds pinned");
                        aboard[0].energy().receiveEnergy(600, false);
                    })
                    .thenWaitUntil(() -> helper.assertTrue(row(space, id[0]).filter(RelayList.Entry::lit).isPresent(), "the Relay did not light up"))
                    .thenExecuteAfter(22, () -> {
                        var held = shipOf(space, id[0]);
                        helper.assertTrue(com.voidreclaimer.ship.ShipTickets.release(space, held, id[0]), "a lit Relay does not hold its ship");
                        helper.assertTrue(com.voidreclaimer.ship.motion.ShipResume.pinned(space, held.getUniqueId()),
                                "a ship its lit Relay holds does not have its speeds pinned (n1129h-pin-ticketed)");
                        com.voidreclaimer.ship.ShipTickets.hold(space, held, id[0]);
                    })
                    .thenWaitUntil(() -> helper.assertTrue(!aboard[0].isLit(), "the Relay never ran out"))
                    .thenExecuteAfter(22, () -> helper.assertTrue(com.voidreclaimer.ship.motion.ShipResume.pinned(space, shipOf(space, id[0]).getUniqueId()),
                            "a ship whose Relay went dark lost its pin, so it can be evicted and wake at 90% of its speed"))
                    .thenExecute(() -> helper.assertTrue(!com.voidreclaimer.ship.ShipTickets.release(space, shipOf(space, id[0]), id[0]), "a Relay that went dark still holds its ship"))
                    .thenExecute(() -> {
                        // Alight again, then broken: the ticket has to go with it.
                        aboard[0].energy().receiveEnergy(2000, false);
                    })
                    .thenWaitUntil(() -> helper.assertTrue(row(space, id[0]).filter(RelayList.Entry::lit).isPresent(), "the Relay did not light up again"))
                    .thenExecuteAfter(22, () -> {
                        ship[0] = shipOf(space, id[0]);
                        helper.assertTrue(sableHolds(space, pos), "Sable does not hold the chunk a held ship is in, so the check after its removal sees nothing");
                        space.setBlock(row(space, id[0]).orElseThrow().block(), Blocks.AIR.defaultBlockState(), 3);
                    })
                    .thenWaitUntil(() -> helper.assertTrue(row(space, id[0]).isEmpty(), "a Relay broken aboard stayed on the list"))
                    .thenExecute(() -> {
                        helper.assertTrue(!com.voidreclaimer.ship.ShipTickets.release(space, ship[0], id[0]), "a broken Relay left its ticket on the ship");
                        // A row that moves off a ship lets go of it too: a relay carried from one ship to another.
                        com.voidreclaimer.ship.ShipTickets.hold(space, ship[0], moved);
                        Relays.note(space, new RelayList.Entry(moved, new BlockPos(177_900, 80, 900_000), Vec3.atCenterOf(pos), true, Optional.of(ship[0].getUniqueId())));
                        Relays.note(space, new RelayList.Entry(moved, new BlockPos(177_900, 80, 900_000), Vec3.atCenterOf(pos), true, Optional.empty()));
                        helper.assertTrue(!com.voidreclaimer.ship.ShipTickets.release(space, ship[0], moved), "a relay that left a ship still holds it");
                        space.setData(com.voidreclaimer.registry.ModAttachments.RELAYS, Relays.of(space).without(moved));
                        nameShip(server, space, pos);
                        gone[0] = ship[0].getUniqueId();
                        removeShip(server, space, pos);
                    })
                    // A ship removed for good leaves its pin with its row, kept or not (n1129h-pin-ticketed).
                    .thenExecuteAfter(5, () -> {
                        helper.assertTrue(!com.voidreclaimer.ship.motion.ShipResume.pinned(space, gone[0])
                                && com.voidreclaimer.ship.motion.ShipResume.remembered(space, gone[0]).isEmpty(), "a ship removed for good kept its pinned row");
                    })
                    // Sable keeps the chunks a held ship is in loaded with a ticket of its own, and lets them go 20 ticks after it last
                    // saw a held ship there. The test waits for that, so the batch does not end with the chunk still held.
                    .thenExecuteAfter(25, () -> helper.assertTrue(!sableHolds(space, pos),
                            "the chunk the held ship was in is still held by Sable 30 ticks after the ship was removed"))
                    .thenExecute(() -> space.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, false))
                    .thenSucceed();
        });
    }

    /**
     * Whether Sable holds the chunk at {@code pos} for a ship in it: it does so for a ship that a ticket keeps loaded, and lets the chunk
     * go 20 ticks after it last saw such a ship there.
     */
    private static boolean sableHolds(ServerLevel level, BlockPos pos) {
        var tickets = ((com.voidreclaimer.mixin.DistanceManagerAccessor) level.getChunkSource().chunkMap.getDistanceManager()).void_reclaimer$tickets()
                .get(net.minecraft.world.level.ChunkPos.asLong(pos));
        if (tickets == null) {
            return false;
        }
        for (net.minecraft.server.level.Ticket<?> each : tickets) {
            if (each.getType() == dev.ryanhcode.sable.sublevel.system.ticket.PhysicsChunkTicketManager.SUB_LEVEL_LOADED_TICKET_TYPE) {
                return true;
            }
        }
        return false;
    }

    private static dev.ryanhcode.sable.sublevel.ServerSubLevel shipOf(ServerLevel level, UUID relay) {
        return com.voidreclaimer.ship.Ships.shipAt(level, row(level, relay).orElseThrow().block());
    }

    /** A ship that only unloads comes back, so its relays stay listed: nothing about them can have changed. */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "relay_on_a_ship")
    public static void aShipThatUnloadsKeepsItsRelays(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        BlockPos pos = new BlockPos(177_500, 230, 3_000);
        space.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, true);
        UUID[] id = new UUID[1];
        helper.runAfterDelay(5, () -> {
            clearArea(server, space, pos);
            command(server, space, pos, "fill " + (pos.getX() - 1) + " " + (pos.getY() - 1) + " " + (pos.getZ() - 1) + " " + (pos.getX() + 1) + " " + (pos.getY() - 1) + " " + (pos.getZ() + 1) + " minecraft:iron_block");
            id[0] = place(space, pos).id();
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(row(space, id[0]).isPresent(), "the Relay is not on the list"))
                    .thenExecute(() -> command(server, space, pos, "sable assemble connected " + pos.getX() + " " + (pos.getY() - 1) + " " + pos.getZ()))
                    .thenWaitUntil(() -> helper.assertTrue(row(space, id[0]).filter(entry -> entry.ship().isPresent()).isPresent(), "the row did not go aboard: " + row(space, id[0])))
                    .thenExecute(() -> {
                        var ship = com.voidreclaimer.ship.Ships.shipAt(space, row(space, id[0]).orElseThrow().block());
                        helper.assertTrue(ship != null, "no ship at the row's block");
                        dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(space).removeSubLevel(ship, dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason.UNLOADED);
                    })
                    .thenExecuteAfter(25, () -> {
                        helper.assertTrue(row(space, id[0]).isPresent(), "a Relay left the list when its ship unloaded");
                        space.setData(com.voidreclaimer.registry.ModAttachments.RELAYS, Relays.of(space).without(id[0]));
                        space.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, false);
                    })
                    .thenSucceed();
        });
    }

    /** Aboard a ship the row keeps the block in the ship's coordinates and the place in the world, and it follows the ship. */
    @GameTest(template = "empty", timeoutTicks = 900, batch = "relay_on_a_ship")
    public static void aRelayAboardAShipIsWhereTheShipIs(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        BlockPos pos = new BlockPos(176_900, 230, 3_000);
        space.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, true);
        UUID[] id = new UUID[1];
        String[] moved = new String[1];
        UUID otherShips = new UUID(176_900L, 1L);
        helper.runAfterDelay(5, () -> {
            clearArea(server, space, pos);
            command(server, space, pos, "fill " + (pos.getX() - 1) + " " + (pos.getY() - 1) + " " + (pos.getZ() - 1) + " " + (pos.getX() + 1) + " " + (pos.getY() - 1) + " " + (pos.getZ() + 1) + " minecraft:iron_block");
            id[0] = place(space, pos).id();
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(row(space, id[0]).isPresent(), "the Relay is not on the list"))
                    .thenExecute(() -> command(server, space, pos, "sable assemble connected " + pos.getX() + " " + (pos.getY() - 1) + " " + pos.getZ()))
                    .thenWaitUntil(() -> helper.assertTrue(row(space, id[0]).filter(entry -> !entry.block().equals(pos)).isPresent(), "the row did not go aboard: " + row(space, id[0])))
                    .thenExecute(() -> {
                        RelayList.Entry aboard = row(space, id[0]).orElseThrow();
                        helper.assertTrue(aboard.position().distanceTo(Vec3.atCenterOf(pos)) < 2.0, "the row's place is " + aboard.position() + ", not in the world by " + pos);
                        helper.assertTrue(aboard.ship().isPresent(), "the row does not know its ship");
                        // Another ship's row in this plot: this ship cannot answer for it.
                        Relays.note(space, new RelayList.Entry(otherShips, aboard.block(), aboard.position(), true, Optional.of(otherShips)));
                        nameShip(server, space, pos);
                        // Straight up, to stay in the one chunk this test holds: a ship outside it stops ticking its blocks.
                        moved[0] = command(server, space, pos, "sable teleport " + shipSelector(pos) + " " + pos.getX() + " " + (pos.getY() + 20) + " " + pos.getZ() + " 0 0").toString();
                    })
                    .thenWaitUntil(() -> helper.assertTrue(row(space, id[0]).orElseThrow().position().distanceTo(Vec3.atCenterOf(pos)) > 15.0, "the row did not follow the ship: " + row(space, id[0]) + ", the teleport said " + moved[0]))
                    .thenExecuteAfter(25, () -> {
                        helper.assertTrue(row(space, otherShips).isPresent(), "a ship answered for another ship's relay");
                        space.setData(com.voidreclaimer.registry.ModAttachments.RELAYS, Relays.of(space).without(otherShips));
                        space.setBlock(row(space, id[0]).orElseThrow().block(), Blocks.AIR.defaultBlockState(), 3);
                    })
                    .thenWaitUntil(() -> helper.assertTrue(row(space, id[0]).isEmpty(), "a Relay broken aboard stayed on the list"))
                    .thenExecute(() -> {
                        removeShip(server, space, pos);
                        space.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, false);
                    })
                    .thenSucceed();
        });
    }
}
