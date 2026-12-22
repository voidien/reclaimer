package com.voidreclaimer.gametest.control;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.body.ModuleKind;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.energy.EnergyData;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.helper.ChargingPadBlockEntity;
import com.voidreclaimer.link.BodyHost;
import com.voidreclaimer.link.LinkState;
import com.voidreclaimer.link.HostRole;
import com.voidreclaimer.link.Links;
import com.voidreclaimer.link.RangeModule;
import com.voidreclaimer.link.RelayGraph;
import com.voidreclaimer.link.ShellOrder;
import com.voidreclaimer.link.Signal;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModItems;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The Range Module ({@link RangeModule}): the body wearing it is a moving node of the signal network. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class RangeModuleGameTests {
    private RangeModuleGameTests() {}

    /**
     * A body past a seat's reach and inside its own module's: fitted and powered, it carries the signal on to a shell beyond, in one hop,
     * and pays its drain each second; not past its own range; not in low power; not unfitted; and never to itself. All in one tick,
     * so no other test reads the network while this body is on it.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aBodyWearingARangeModuleCarriesTheSignalOn(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        MinecraftServer server = space.getServer();
        LinkState.Place seat = new LinkState.Place(space.dimension(), new Vec3(211_700.5, 80.5, 610_000.5), 0f, 0f);
        double seatRange = Signal.range(server, seat);
        double range = RangeModule.range();
        Vec3 body = seat.position().add(seatRange * 0.9, 0.0, 0.0);
        LinkState.Place shell = new LinkState.Place(space.dimension(), body.add(range * 0.5, 0.0, 0.0), 0f, 0f);
        LinkState.Place tooFar = new LinkState.Place(space.dimension(), body.add(range * 1.1, 0.0, 0.0), 0f, 0f);
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, body.x, body.y, body.z);
        try {
            helper.assertTrue(seatRange * 0.9 + range * 0.5 > seatRange, "the shell is in the seat's own reach");
            helper.assertTrue(!Signal.read(server, seat, shell).reachable(), "the seat reaches the shell with no module: " + Signal.read(server, seat, shell));

            TestPlayers.installModule(player, ModuleKind.SENSOR, 0, new ItemStack(ModItems.RANGE_MODULE.get()));
            helper.assertTrue(RangeModule.has(player) && RangeModule.carries(player), "the fitted module does not count");
            RelayGraph.Reading carried = Signal.read(server, seat, shell);
            helper.assertTrue(carried.reachable() && carried.hops() == 1, "the body did not carry the signal on: " + carried);
            helper.assertTrue(!Signal.read(server, seat, tooFar).reachable(), "the body carried the signal past its own range");

            float before = player.getData(ModAttachments.ENERGY).energy();
            RangeModule.second(player);
            float drained = before - player.getData(ModAttachments.ENERGY).energy();
            helper.assertTrue(Math.abs(drained - Config.RANGE_MODULE_ENERGY.get().floatValue()) < 0.01f, "a second drained " + drained);

            EnergyData energy = player.getData(ModAttachments.ENERGY);
            player.setData(ModAttachments.ENERGY, new EnergyData(0f, energy.capacity(), true));
            boolean dark = Signal.read(server, seat, shell).reachable();
            player.setData(ModAttachments.ENERGY, energy);
            helper.assertTrue(!dark, "a body in low power carried the signal on");

            Vec3 alone = seat.position().add(seatRange * 1.2, 0.0, 0.0);
            player.teleportTo(alone.x, alone.y, alone.z);
            helper.assertTrue(!Signal.read(server, seat, new LinkState.Place(space.dimension(), player.position(), 0f, 0f)).reachable(), "a body past the seat's reach was reached through itself");

            TestPlayers.installModule(player, ModuleKind.SENSOR, 0, ItemStack.EMPTY);
            player.teleportTo(body.x, body.y, body.z);
            helper.assertTrue(!RangeModule.has(player) && !Signal.read(server, seat, shell).reachable(), "an unfitted body carried the signal on");
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }
    /**
     * A dormant shell its owner's list marks as passing the signal on ({@code KnownShell.relays}) is a node where the list says it is:
     * a shell past the seat's reach is reached through it, in one hop. Not one unmarked, gone or a wreck, nor the shell the player is
     * in (the body is that), nor any of them once its owner is offline. The list is written by hand: what marks an entry has its own
     * test ({@code LinkHopGameTests.aShellLeftWearingAPoweredRangeModuleIsListedAsPassingTheSignalOn}). All in one tick.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aDormantShellLeftWearingARangeModuleCarriesTheSignalOn(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        MinecraftServer server = space.getServer();
        LinkState.Place seat = new LinkState.Place(space.dimension(), new Vec3(215_700.5, 80.5, 610_000.5), 0f, 0f);
        double seatRange = Signal.range(server, seat);
        double range = RangeModule.range();
        LinkState.Place scout = new LinkState.Place(space.dimension(), seat.position().add(seatRange * 0.9, 0.0, 0.0), 0f, 0f);
        LinkState.Place shell = new LinkState.Place(space.dimension(), scout.position().add(range * 0.5, 0.0, 0.0), 0f, 0f);
        UUID id = new UUID(215_700L, 1L);
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, seat.position().x, seat.position().y, seat.position().z);
        boolean online = true;
        try {
            helper.assertTrue(!Signal.read(server, seat, shell).reachable(), "the seat reaches the shell with no scout");
            player.setData(ModAttachments.LINK, LinkState.NONE.withKnown(new LinkState.KnownShell(id, 1L, scout, false, false, Optional.empty(), false, true)));
            RelayGraph.Reading carried = Signal.read(server, seat, shell);
            helper.assertTrue(carried.reachable() && carried.hops() == 1, "the dormant scout did not carry the signal on: " + carried);

            player.setData(ModAttachments.LINK, LinkState.NONE.withKnown(new LinkState.KnownShell(id, 1L, scout, false, false, Optional.empty(), false, false)));
            helper.assertTrue(!Signal.read(server, seat, shell).reachable(), "an unmarked shell carried the signal on");
            player.setData(ModAttachments.LINK, LinkState.NONE.withKnown(new LinkState.KnownShell(id, 1L, scout, false, true, Optional.empty(), false, true)));
            helper.assertTrue(!Signal.read(server, seat, shell).reachable(), "a shell that is gone carried the signal on");
            player.setData(ModAttachments.LINK, LinkState.NONE.withKnown(new LinkState.KnownShell(id, 1L, scout, true, false, Optional.empty(), false, true)));
            helper.assertTrue(!Signal.read(server, seat, shell).reachable(), "a wreck carried the signal on");
            player.setData(ModAttachments.LINK, LinkState.NONE.withKnown(new LinkState.KnownShell(id, 1L, scout, false, false, Optional.of(seat), true, true)));
            helper.assertTrue(!Signal.read(server, seat, shell).reachable(), "a shell a link looked for and did not find carried the signal on");
            player.setData(ModAttachments.LINK, LinkState.NONE.withKnown(new LinkState.KnownShell(id, 1L, scout, false, false, Optional.empty(), false, true))
                    .withLink(new LinkState.Link(id, 1L, new CompoundTag(), seat)));
            helper.assertTrue(!Signal.read(server, seat, shell).reachable(), "the shell worn carried the signal on from where it was left");

            player.setData(ModAttachments.LINK, LinkState.NONE.withKnown(new LinkState.KnownShell(id, 1L, scout, false, false, Optional.empty(), false, true)));
            TestPlayers.remove(player);
            online = false;
            helper.assertTrue(!Signal.read(server, seat, shell).reachable(), "an offline player's shell carried the signal on");
            helper.succeed();
        } finally {
            player.setData(ModAttachments.LINK, LinkState.NONE);
            if (online) {
                TestPlayers.remove(player);
            }
        }
    }

    /**
     * A dormant shell wearing a Range Module that goes to low power is listed as passing the signal on no more once the list hears from
     * it ({@code Links.seen}, from {@code ShellOrders} every few ticks while it follows; the reviewer's finding on part 2): a shell spawned wearing
     * one is listed so, then its own store goes dark.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aDormantShellThatGoesDarkPassesTheSignalOnNoMore(GameTestHelper helper) {
        BlockPos origin = new BlockPos(219_700, 300, 0);
        TestAreas.inEntityTickingArea(helper, origin, 3, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            helper.assertTrue(Bodies.view(player).mounts().stream().anyMatch(mount -> mount.kind() == ModuleKind.SENSOR), "the test body has no sensor mount");
            TestPlayers.installModule(player, ModuleKind.SENSOR, 0, new ItemStack(ModItems.RANGE_MODULE.get()));
            BodyHost shell = BodyHost.spawn(player.serverLevel(), player.position().add(0.0, 3.0, 0.0), HostRole.SHELL, Bodies.data(player), player.getUUID());
            helper.assertTrue(listed(player, shell), "a shell the list first saw wearing a powered Range Module is not listed as passing the signal on");
            shell.setData(ModAttachments.ENERGY, new EnergyData(0f, shell.getData(ModAttachments.ENERGY).capacity(), true));
            shell.setOrder(ShellOrder.FOLLOW);
            helper.runAfterDelay(12, () -> {
                boolean still = listed(player, shell);
                shell.discard();
                helper.assertTrue(!still, "a dormant shell gone to low power is still listed as passing the signal on");
                helper.succeed();
            });
        });
    }

    /**
     * A shell parked in low power on a Charging Pad, wearing a Range Module: once the pad has charged it out of low power, its owner's list
     * has it passing the signal on again within a second ({@code Links.relayed}), with no save, link or order in between.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aDarkShellChargedOnAPadPassesTheSignalOnAgain(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos pos = new BlockPos(1_722_000, 200, 0);
        TestAreas.inEntityTickingArea(helper, space, pos, 3, () -> {
            space.getEntitiesOfClass(BodyHost.class, new AABB(pos).inflate(16)).forEach(BodyHost::discard);
            space.setBlock(pos, ModBlocks.CHARGING_PAD.get().defaultBlockState(), 3);
            ChargingPadBlockEntity pad = (ChargingPadBlockEntity) space.getBlockEntity(pos);
            ServerPlayer owner = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 20.5, pos.getY(), pos.getZ() + 0.5);
            TestPlayers.installModule(owner, ModuleKind.SENSOR, 0, new ItemStack(ModItems.RANGE_MODULE.get()));
            BodyHost shell = BodyHost.spawn(space, new Vec3(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5), HostRole.SHELL, Bodies.data(owner), owner.getUUID());
            helper.assertTrue(listed(owner, shell), "a shell left wearing a powered Range Module is not listed as passing the signal on, so this test shows nothing");
            shell.setData(ModAttachments.ENERGY, new EnergyData(0f, shell.getData(ModAttachments.ENERGY).capacity(), true));
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(!listed(owner, shell), "a shell in low power is still listed as passing the signal on"))
                    .thenIdle(25)
                    .thenExecute(() -> {
                        helper.assertTrue(!listed(owner, shell), "a shell in low power on a pad with no power is listed as passing the signal on");
                        pad.energy().receiveEnergy(1_000, false);
                    })
                    .thenWaitUntil(() -> helper.assertTrue(!shell.getData(ModAttachments.ENERGY).lowPower(), "the pad did not charge the shell, it holds "
                            + pad.storedEnergy() + " FE"))
                    .thenIdle(21)
                    .thenExecute(() -> {
                        boolean again = listed(owner, shell);
                        shell.discard();
                        space.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                        TestPlayers.remove(owner);
                        helper.assertTrue(again, "a shell charged out of low power is not listed as passing the signal on again");
                    })
                    .thenSucceed();
        });
    }

    private static boolean listed(ServerPlayer player, BodyHost shell) {
        return Links.state(player).known(shell.getUUID()).filter(LinkState.KnownShell::relays).isPresent();
    }
}
