package com.voidreclaimer.gametest.world;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestEventListeners;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.link.RelayList;
import com.voidreclaimer.link.Relays;
import com.voidreclaimer.network.ProbeAimPayload;
import com.voidreclaimer.network.ProbeChartPayload;
import com.voidreclaimer.probe.ProbeChart;
import com.voidreclaimer.link.BodyHost;
import com.voidreclaimer.link.HostRole;
import com.voidreclaimer.probe.ProbeFlight;
import com.voidreclaimer.probe.ProbeFlights;
import com.voidreclaimer.probe.ProbeLauncherBlock;
import com.voidreclaimer.probe.ProbeLauncherBlockEntity;
import com.voidreclaimer.probe.ProbeMath;
import com.voidreclaimer.probe.ProbeMenu;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModItems;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The Probe Launcher. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ProbeLauncherGameTests {
    private ProbeLauncherGameTests() {}

    private static ProbeLauncherBlockEntity place(GameTestHelper helper, BlockPos at) {
        helper.setBlock(at, ModBlocks.PROBE_LAUNCHER.get());
        return (ProbeLauncherBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(at));
    }

    /** Coils lift its range, and only coils go in their slots. */
    @GameTest(template = "empty")
    public static void coilsTakeALauncherFurther(GameTestHelper helper) {
        ProbeLauncherBlockEntity launcher = place(helper, new BlockPos(1, 2, 1));
        double base = Config.PROBE_BASE_RANGE.get();
        helper.assertTrue(launcher.range() == base, "it starts at " + launcher.range());
        helper.assertFalse(launcher.coils().isItemValid(0, new ItemStack(Items.DIRT)), "dirt is a coil");
        for (int slot = 0; slot < 3; slot++) {
            launcher.coils().setStackInSlot(slot, new ItemStack(ModItems.LAUNCHER_COIL.get()));
        }
        helper.assertTrue(launcher.range() == base + 3 * Config.PROBE_RANGE_PER_COIL.get(), "three coils reach " + launcher.range());
        helper.succeed();
    }

    /** A shell and a Relay can be fired, and nothing else. */
    @GameTest(template = "empty")
    public static void aLauncherFiresShellsAndRelays(GameTestHelper helper) {
        ProbeLauncherBlockEntity launcher = place(helper, new BlockPos(1, 2, 1));
        helper.assertTrue(launcher.payload().isItemValid(0, new ItemStack(ModItems.DRONE_SHELL.get())), "it won't take a shell");
        helper.assertTrue(launcher.payload().isItemValid(0, new ItemStack(ModItems.RELAY.get())), "it won't take a Relay");
        helper.assertFalse(launcher.payload().isItemValid(0, new ItemStack(Items.TNT)), "it took TNT");
        helper.succeed();
    }

    /** All it holds and where it is aimed survive a save, and it spills what it holds when it breaks. */
    @GameTest(template = "empty")
    public static void aLauncherKeepsItsState(GameTestHelper helper) {
        BlockPos at = new BlockPos(1, 2, 1);
        ProbeLauncherBlockEntity launcher = place(helper, at);
        var level = helper.getLevel();
        launcher.payload().setStackInSlot(0, new ItemStack(ModItems.DRONE_SHELL.get()));
        launcher.casings().setStackInSlot(0, new ItemStack(ModItems.PROBE_CASING.get(), 5));
        launcher.coils().setStackInSlot(2, new ItemStack(ModItems.LAUNCHER_COIL.get()));
        launcher.energy().receiveEnergy(777, false);
        launcher.setTarget(new BlockPos(100, 64, -200));
        CompoundTag saved = launcher.saveWithoutMetadata(level.registryAccess());
        launcher.payload().setStackInSlot(0, ItemStack.EMPTY);
        launcher.casings().setStackInSlot(0, ItemStack.EMPTY);
        launcher.coils().setStackInSlot(2, ItemStack.EMPTY);
        launcher.setTarget(null);
        launcher.loadWithComponents(saved, level.registryAccess());
        helper.assertTrue(launcher.payload().getStackInSlot(0).is(ModItems.DRONE_SHELL.get()) && launcher.casings().getStackInSlot(0).getCount() == 5 && launcher.coilCount() == 1, "it lost what it held");
        helper.assertTrue(launcher.storedEnergy() == 777, "energy came back as " + launcher.storedEnergy());
        helper.assertTrue(new BlockPos(100, 64, -200).equals(launcher.target()), "the target came back as " + launcher.target());
        var world = helper.absolutePos(at);
        level.destroyBlock(world, false);
        int spilled = level.getEntitiesOfClass(ItemEntity.class, new AABB(world).inflate(2.0)).stream().mapToInt(item -> item.getItem().getCount()).sum();
        helper.assertTrue(spilled == 7, "it spilled " + spilled);
        helper.killAllEntitiesOfClass(ItemEntity.class);
        helper.succeed();
    }

    /** A shift-click finds the right slot, and adding to a stack still marks the launcher to be saved. */
    @GameTest(template = "empty")
    public static void aShiftClickSortsWhatGoesIntoALauncher(GameTestHelper helper) {
        ProbeLauncherBlockEntity launcher = place(helper, new BlockPos(1, 2, 1));
        var player = TestPlayers.join(helper);
        var menu = (ProbeMenu) launcher.createMenu(1, player.getInventory(), player);
        int firstPack = menu.slots.size() - 36;
        player.getInventory().setItem(9, new ItemStack(ModItems.PROBE_CASING.get(), 4));
        player.getInventory().setItem(10, new ItemStack(ModItems.LAUNCHER_COIL.get()));
        player.getInventory().setItem(11, new ItemStack(ModItems.RELAY.get()));
        player.getInventory().setItem(12, new ItemStack(Items.DIRT));
        for (int slot = firstPack; slot < firstPack + 4; slot++) {
            menu.quickMoveStack(player, slot);
        }
        helper.assertTrue(launcher.casings().getStackInSlot(0).getCount() == 4, "the casings went to " + launcher.casings().getStackInSlot(0));
        helper.assertTrue(launcher.coilCount() == 1, launcher.coilCount() + " coils went in");
        helper.assertTrue(launcher.payload().getStackInSlot(0).is(ModItems.RELAY.get()), "the payload is " + launcher.payload().getStackInSlot(0));
        helper.assertTrue(player.getInventory().getItem(12).is(Items.DIRT), "the dirt left the pack");
        var chunk = helper.getLevel().getChunkAt(launcher.getBlockPos());
        player.getInventory().setItem(13, new ItemStack(ModItems.PROBE_CASING.get(), 3));
        chunk.setUnsaved(false);
        menu.quickMoveStack(player, firstPack + 4);
        helper.assertTrue(launcher.casings().getStackInSlot(0).getCount() == 7, "the slot holds " + launcher.casings().getStackInSlot(0));
        helper.assertTrue(chunk.isUnsaved(), "casings added to a stack went in unsaved");
        helper.succeed();
    }

    /** Each thing a shot needs stops it, and a stopped shot costs nothing. Then it goes, and pays for all of it. */
    @GameTest(template = "empty")
    public static void aShotNeedsAllItsParts(GameTestHelper helper) {
        ProbeLauncherBlockEntity launcher = place(helper, new BlockPos(1, 2, 1));
        var level = helper.getLevel();
        BlockPos near = launcher.getBlockPos().offset(0, 0, 100);
        helper.assertTrue("no_payload".equals(launcher.fire(null)), "fired with no payload");
        launcher.payload().setStackInSlot(0, new ItemStack(ModItems.DRONE_SHELL.get()));
        helper.assertTrue("no_casing".equals(launcher.fire(null)), "fired with no casing");
        launcher.casings().setStackInSlot(0, new ItemStack(ModItems.PROBE_CASING.get(), 2));
        helper.assertTrue("no_target".equals(launcher.fire(null)), "fired at nothing");
        launcher.setTarget(launcher.getBlockPos().offset(0, 0, 300));
        helper.assertTrue("out_of_range".equals(launcher.fire(null)), "fired out of range");
        launcher.setTarget(near);
        helper.assertTrue("no_rotation".equals(launcher.fire(null)), "fired with no shaft");
        launcher.setSpeed(Config.PROBE_MIN_RPM.get());
        helper.assertTrue("no_energy".equals(launcher.fire(null)), "fired with no power");
        helper.assertTrue(launcher.casings().getStackInSlot(0).getCount() == 2 && !launcher.payload().getStackInSlot(0).isEmpty(), "a stopped shot cost something");
        launcher.energy().receiveEnergy(Integer.MAX_VALUE, false);
        UUID owner = UUID.randomUUID();
        String refused = launcher.fire(owner);
        helper.assertTrue(refused == null, "it stayed on " + refused);
        double distance = 100.0;
        int cost = ProbeMath.shotEnergy(distance, Config.PROBE_FE_BASE.get(), Config.PROBE_FE_PER_THOUSAND.get());
        helper.assertTrue(launcher.storedEnergy() == launcher.energyCapacity() - cost, "it has " + launcher.storedEnergy() + " FE after a shot of " + cost);
        helper.assertTrue(launcher.casings().getStackInSlot(0).getCount() == 1, "it used " + (2 - launcher.casings().getStackInSlot(0).getCount()) + " casings");
        helper.assertTrue(launcher.payload().getStackInSlot(0).isEmpty(), "the payload stayed");
        var flight = ProbeFlights.of(level).stream().filter(f -> f.target().equals(near)).findFirst().orElse(null);
        helper.assertTrue(flight != null, "no flight");
        helper.assertTrue(flight.payload().is(ModItems.DRONE_SHELL.get()) && flight.owner().filter(owner::equals).isPresent(), "the flight is " + flight);
        long ticks = flight.landsAt() - level.getGameTime();
        helper.assertTrue(ticks == ProbeMath.flightTicks(distance, Config.PROBE_SLOWEST.get()), "it flies for " + ticks);
        ProbeFlights.forget(level, near);
        helper.succeed();
    }

    /** A computer is nobody, so its shot's shell goes to whoever placed the launcher. */
    @GameTest(template = "empty")
    public static void aComputersShotIsForWhoPlacedTheLauncher(GameTestHelper helper) {
        ProbeLauncherBlockEntity launcher = place(helper, new BlockPos(1, 2, 1));
        BlockPos near = launcher.getBlockPos().offset(0, 0, 50);
        UUID placer = UUID.randomUUID();
        launcher.setOwner(placer);
        launcher.payload().setStackInSlot(0, new ItemStack(ModItems.DRONE_SHELL.get()));
        launcher.casings().setStackInSlot(0, new ItemStack(ModItems.PROBE_CASING.get()));
        launcher.energy().receiveEnergy(Integer.MAX_VALUE, false);
        launcher.setSpeed(Config.PROBE_MIN_RPM.get());
        launcher.setTarget(near);
        launcher.setOwner(null);
        String nobody = launcher.fire(null);
        helper.assertTrue("no_owner".equals(nobody), "with nobody to own the shell it answered " + nobody);
        helper.assertFalse(launcher.payload().getStackInSlot(0).isEmpty(), "the shell left for nobody");
        launcher.setOwner(placer);
        String answer = launcher.fire(null);
        helper.assertTrue(answer == null, "it answered " + answer);
        var flight = ProbeFlights.of(helper.getLevel()).stream().filter(f -> f.target().equals(near)).findFirst().orElse(null);
        helper.assertTrue(flight != null && flight.owner().filter(placer::equals).isPresent(), "the flight is " + flight);
        ProbeFlights.forget(helper.getLevel(), near);
        helper.succeed();
    }

    /** The screen aims and fires for the player who has it open, and for nobody else. */
    @GameTest(template = "empty")
    public static void theScreenAimsAndFires(GameTestHelper helper) {
        ProbeLauncherBlockEntity launcher = place(helper, new BlockPos(1, 2, 1));
        BlockPos at = launcher.getBlockPos();
        BlockPos near = at.offset(0, 0, 40);
        var player = TestPlayers.join(helper);
        player.teleportTo(at.getX() + 0.5, at.getY() + 1.0, at.getZ() + 0.5);
        var aim = new ProbeAimPayload(at, near);
        aim.aim(player);
        helper.assertTrue(launcher.target() == null, "aimed with no screen open");
        var menu = (ProbeMenu) launcher.createMenu(1, player.getInventory(), player);
        player.containerMenu = menu;
        ProbeLauncherBlockEntity other = place(helper, new BlockPos(3, 2, 1));
        new ProbeAimPayload(other.getBlockPos(), near).aim(player);
        helper.assertTrue(other.target() == null, "aimed a launcher whose screen isn't open");
        aim.aim(player);
        helper.assertTrue(near.equals(launcher.target()), "the target is " + launcher.target());
        launcher.payload().setStackInSlot(0, new ItemStack(ModItems.DRONE_SHELL.get()));
        launcher.casings().setStackInSlot(0, new ItemStack(ModItems.PROBE_CASING.get()));
        launcher.energy().receiveEnergy(Integer.MAX_VALUE, false);
        launcher.setSpeed(Config.PROBE_MIN_RPM.get());
        helper.assertTrue(menu.value(ProbeMenu.STATUS) == 0 && menu.value(ProbeMenu.FLIGHT_SECONDS) == 1, "status " + menu.value(ProbeMenu.STATUS) + ", " + menu.value(ProbeMenu.FLIGHT_SECONDS) + " s");
        helper.assertTrue(menu.clickMenuButton(player, ProbeMenu.FIRE), "the button did nothing");
        var flight = ProbeFlights.of(helper.getLevel()).stream().filter(f -> f.target().equals(near)).findFirst().orElse(null);
        helper.assertTrue(flight != null && flight.owner().filter(player.getUUID()::equals).isPresent(), "the flight is " + flight);
        helper.assertTrue(ProbeLauncherBlockEntity.WHY_NOT.get(menu.value(ProbeMenu.STATUS) - 1).equals("no_payload"), "status after firing " + menu.value(ProbeMenu.STATUS));
        ProbeFlights.forget(helper.getLevel(), near);
        TestPlayers.remove(player);
        helper.succeed();
    }

    /** Blind, it forgets its target and goes as far as it can the way it faces, and the screen's toggle sets that. */
    @GameTest(template = "empty")
    public static void aBlindShotGoesTheWayItFaces(GameTestHelper helper) {
        BlockPos spot = new BlockPos(1, 2, 1);
        helper.setBlock(spot, ModBlocks.PROBE_LAUNCHER.get().defaultBlockState().setValue(ProbeLauncherBlock.HORIZONTAL_FACING, Direction.EAST));
        var level = helper.getLevel();
        var launcher = (ProbeLauncherBlockEntity) level.getBlockEntity(helper.absolutePos(spot));
        BlockPos at = launcher.getBlockPos();
        var player = TestPlayers.join(helper);
        var menu = (ProbeMenu) launcher.createMenu(1, player.getInventory(), player);
        helper.assertTrue(menu.value(ProbeMenu.COMPASS) == 90 && menu.value(ProbeMenu.ELEVATION) == 0, "it faces " + menu.value(ProbeMenu.COMPASS) + " up " + menu.value(ProbeMenu.ELEVATION));
        launcher.setTarget(at.north(50));
        menu.clickMenuButton(player, ProbeMenu.TOGGLE_BLIND);
        helper.assertTrue(launcher.blind() && menu.value(ProbeMenu.BLIND) == 1, "the toggle did nothing");
        launcher.payload().setStackInSlot(0, new ItemStack(ModItems.DRONE_SHELL.get()));
        launcher.casings().setStackInSlot(0, new ItemStack(ModItems.PROBE_CASING.get()));
        launcher.energy().receiveEnergy(Integer.MAX_VALUE, false);
        launcher.setSpeed(Config.PROBE_MIN_RPM.get());
        launcher.setOwner(player.getUUID());
        helper.assertTrue(launcher.blocked() == null, "it says " + launcher.blocked());
        BlockPos aim = launcher.aim();
        helper.assertTrue(aim.getZ() == at.getZ() && aim.getY() == at.getY() && aim.getX() - at.getX() > launcher.range() - 4.0, "a blind shot goes to " + aim + " from " + at);
        helper.assertTrue(launcher.fire(null) == null, "it didn't fire");
        helper.assertTrue(ProbeFlights.of(level).stream().anyMatch(f -> f.target().equals(aim)), "no flight to " + aim);
        ProbeFlights.forget(level, aim);
        menu.clickMenuButton(player, ProbeMenu.TOGGLE_BLIND);
        helper.assertTrue(at.north(50).equals(launcher.aim()), "after blind it aims at " + launcher.aim());
        TestPlayers.remove(player);
        helper.succeed();
    }

    /** The map lists what is round the launcher and leaves the rest out, and comes through a packet unchanged. */
    @GameTest(template = "empty")
    public static void theMapShowsWhatIsInReach(GameTestHelper helper) {
        ProbeLauncherBlockEntity launcher = place(helper, new BlockPos(1, 2, 1));
        var level = helper.getLevel();
        var player = TestPlayers.join(helper);
        Vec3 from = launcher.place();
        double reach = launcher.range() * ProbeChart.VIEW;
        UUID near = UUID.randomUUID();
        UUID far = UUID.randomUUID();
        BlockPos nearBlock = launcher.getBlockPos().offset(100, 0, 100);
        BlockPos farBlock = launcher.getBlockPos().offset(5_000, 0, 0);
        Relays.note(level, new RelayList.Entry(near, nearBlock, Vec3.atCenterOf(nearBlock), true, java.util.Optional.empty(), false));
        Relays.note(level, new RelayList.Entry(far, farBlock, Vec3.atCenterOf(farBlock), true, java.util.Optional.empty(), false));
        var points = ProbeChart.points(player, from, reach);
        var expected = new ProbeChart.Point(nearBlock.getX(), nearBlock.getZ(), ProbeChart.RELAY_LIT);
        helper.assertTrue(points.contains(expected), "the near relay is missing from " + points);
        helper.assertTrue(points.stream().noneMatch(point -> point.x() == farBlock.getX()), "the far relay is on the map");
        var sent = ProbeChartPayload.of(from, points);
        helper.assertTrue(sent.marks().equals(points), "the packet's points are " + sent.marks());
        // Nothing will clear these: they name no real block, and the chunks they name are never loaded.
        level.setData(com.voidreclaimer.registry.ModAttachments.RELAYS, Relays.of(level).without(near).without(far));
        TestPlayers.remove(player);
        helper.succeed();
    }

    /** An addon can refuse a shot, and that costs nothing. */
    @GameTest(template = "empty")
    public static void anAddonCanRefuseAShot(GameTestHelper helper) {
        ProbeLauncherBlockEntity launcher = place(helper, new BlockPos(1, 2, 1));
        BlockPos at = launcher.getBlockPos();
        launcher.payload().setStackInSlot(0, new ItemStack(ModItems.RELAY.get()));
        launcher.casings().setStackInSlot(0, new ItemStack(ModItems.PROBE_CASING.get()));
        launcher.energy().receiveEnergy(Integer.MAX_VALUE, false);
        launcher.setSpeed(Config.PROBE_MIN_RPM.get());
        launcher.setTarget(at.offset(0, TestEventListeners.REFUSED_PROBE_RISE, 0));
        String answer = launcher.fire(null);
        helper.assertTrue("refused".equals(answer), "it answered " + answer);
        helper.assertTrue(!launcher.payload().getStackInSlot(0).isEmpty() && launcher.storedEnergy() == launcher.energyCapacity(), "a refused shot cost something");
        helper.succeed();
    }

    /** A shell comes down in a far place nobody has loaded: first a capsule, then the shell, and its chunk stays for a while. */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aShellLandsFarAway(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos target = new BlockPos(209_000, 300, 8);
        UUID owner = UUID.randomUUID();
        ProbeFlights.launch(space, new ItemStack(ModItems.DRONE_SHELL.get()), target, owner, 1);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(space.isPositionEntityTicking(target) && space.getBlockState(target).is(ModBlocks.PROBE_CAPSULE.get()), "no capsule"))
                .thenWaitUntil(() -> helper.assertFalse(space.getEntitiesOfClass(BodyHost.class, new AABB(target).inflate(8.0)).isEmpty(), "no shell"))
                .thenExecute(() -> {
                    BodyHost shell = space.getEntitiesOfClass(BodyHost.class, new AABB(target).inflate(8.0)).get(0);
                    helper.assertTrue(shell.role() == HostRole.SHELL && owner.equals(shell.owner()), "it is a " + shell.role() + " of " + shell.owner());
                    helper.assertTrue(space.getBlockState(target).isAir(), "the capsule stayed");
                    helper.assertTrue(TestEventListeners.LANDED_PROBES.contains(target), "no landing event");
                    var flight = ProbeFlights.of(space).stream().filter(f -> f.target().equals(target)).findFirst().orElse(null);
                    helper.assertTrue(flight != null && flight.delivered(), "its chunk went: " + flight);
                    helper.assertTrue(flight.until() - space.getGameTime() > (Config.PROBE_LOAD_SECONDS.get() - 1) * 20, "it holds for " + (flight.until() - space.getGameTime()));
                    shell.discard();
                    ProbeFlights.hurry(space);
                })
                .thenIdle(2)
                .thenExecute(() -> helper.assertTrue(ProbeFlights.of(space).stream().noneMatch(f -> f.target().equals(target)), "it held on past its time"))
                .thenSucceed();
    }

    /** Aimed into rock it comes down on top, and a block lands powered, because nothing out there will power it. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aBlockLandsOnTopOfRock(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos target = new BlockPos(209_400, 300, 8);
        BlockPos above = target.above(2);
        TestAreas.inLoadedArea(helper, target, 2, () -> {
            space.setBlock(target, ModBlocks.ASTEROID_SILICATE.get().defaultBlockState(), 3);
            space.setBlock(target.above(), ModBlocks.ASTEROID_SILICATE.get().defaultBlockState(), 3);
            space.setBlock(above, Blocks.AIR.defaultBlockState(), 3);
            ProbeFlights.launch(space, new ItemStack(ModItems.CHARGING_PAD.get()), target, null, 1);
            helper.succeedWhen(() -> {
                helper.assertTrue(space.getBlockState(above).is(ModBlocks.CHARGING_PAD.get()), "nothing landed on the rock");
                var pad = (com.voidreclaimer.helper.ChargingPadBlockEntity) space.getBlockEntity(above);
                helper.assertTrue(pad.energy().getEnergyStored() > pad.energy().getMaxEnergyStored() / 2, "it landed with " + pad.energy().getEnergyStored() + " FE");
                space.setBlock(above, Blocks.AIR.defaultBlockState(), 3);
                ProbeFlights.forget(space, target);
            });
        });
    }

    /** Where things fall it comes down on the ground, and a Relay lands lit. In a level of its own: a Relay in deep space would be on every test's signal map. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aRelayLandsOnTheGround(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos high = helper.absolutePos(new BlockPos(2, 20, 2));
        ProbeFlights.launch(level, new ItemStack(ModItems.RELAY.get()), high, null, 1);
        helper.succeedWhen(() -> {
            // The first solid thing under the sky, which in a test is the roof of its barrier, so the height isn't known.
            BlockPos ground = BlockPos.betweenClosedStream(high.atY(level.getMinBuildHeight()), high.atY(level.getMaxBuildHeight() - 1))
                    .filter(spot -> level.getBlockState(spot).is(ModBlocks.RELAY.get())).findFirst().map(BlockPos::immutable).orElse(null);
            helper.assertTrue(ground != null, "no relay came down");
            helper.assertTrue(!level.getBlockState(ground.below()).isAir(), "it hangs in the air at " + ground);
            var relay = (com.voidreclaimer.link.RelayBlockEntity) level.getBlockEntity(ground);
            helper.assertTrue(relay.energy().getEnergyStored() > relay.energyCapacity() / 2, "it landed with " + relay.energy().getEnergyStored() + " FE");
            level.setBlock(ground, Blocks.AIR.defaultBlockState(), 3);
            ProbeFlights.forget(level, high);
        });
    }

    /** A level that refuses a shell leaves it in its flight, which holds the only copy: an addon can cancel an entity joining. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aRefusedShellWaitsInItsFlight(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos target = new BlockPos(210_600, TestEventListeners.REFUSED_SHELL_Y, 8);
        ProbeFlights.launch(space, new ItemStack(ModItems.DRONE_SHELL.get()), target, UUID.randomUUID(), 1);
        helper.startSequence()
                .thenExecuteAfter(Config.PROBE_UNFOLD_SECONDS.get() * 20 + 60, () -> {
                    var flight = ProbeFlights.of(space).stream().filter(f -> f.target().equals(target)).findFirst().orElse(null);
                    helper.assertTrue(flight != null && !flight.delivered(), "a refused shell ended its flight: " + flight);
                    ProbeFlights.forget(space, target);
                    space.setBlock(target, Blocks.AIR.defaultBlockState(), 3);
                })
                .thenSucceed();
    }

    /** A listener that throws is an addon's fault: the probe still moves on, or it would land again at every start and take the world with it. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aFailingListenerCantStopALanding(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos target = new BlockPos(209_800, TestEventListeners.FAILING_PROBE_Y, 8);
        TestAreas.inLoadedArea(helper, target, 2, () -> {
            ProbeFlights.launch(space, new ItemStack(Items.STONE), target, null, 1);
            helper.succeedWhen(() -> {
                helper.assertTrue(ProbeFlights.of(space).stream().anyMatch(f -> f.target().equals(target) && f.delivered()), "it never moved on");
                space.setBlock(target, Blocks.AIR.defaultBlockState(), 3);
                ProbeFlights.forget(space, target);
            });
        });
    }

    /** A listener can fire another probe as one lands, and the tick that landed the first must not write over it. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aLandingCanFireAnother(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos target = new BlockPos(210_200, TestEventListeners.CHAINED_PROBE_Y, 8);
        BlockPos next = target.above(TestEventListeners.CHAINED_PROBE_RISE);
        TestAreas.inLoadedArea(helper, target, 2, () -> {
            ProbeFlights.launch(space, new ItemStack(Items.STONE), target, null, 1);
            helper.succeedWhen(() -> {
                helper.assertTrue(ProbeFlights.of(space).stream().anyMatch(f -> f.target().equals(target) && f.delivered()), "the first hasn't landed");
                helper.assertTrue(ProbeFlights.of(space).stream().anyMatch(f -> f.target().equals(next)), "the second was lost");
                space.setBlock(target, Blocks.AIR.defaultBlockState(), 3);
                ProbeFlights.forget(space, target);
                ProbeFlights.forget(space, next);
            });
        });
    }

    /** A flight is saved whole, at every stage of its way. */
    @GameTest(template = "empty")
    public static void aFlightSurvivesASave(GameTestHelper helper) {
        var ops = helper.getLevel().registryAccess().createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE);
        ProbeFlight flight = new ProbeFlight(new UUID(5L, 6L), new ItemStack(ModItems.DRONE_SHELL.get()), new BlockPos(1, 2, 3), java.util.Optional.of(new UUID(1L, 2L)), 40L, java.util.Optional.of(new BlockPos(1, 5, 3)), 90L);
        for (ProbeFlight each : java.util.List.of(flight, new ProbeFlight(new UUID(7L, 8L), ItemStack.EMPTY, new BlockPos(1, 2, 3), java.util.Optional.empty(), 40L, java.util.Optional.empty(), 0L))) {
            var saved = ProbeFlight.CODEC.encodeStart(ops, each).getOrThrow();
            ProbeFlight read = ProbeFlight.CODEC.parse(ops, saved).getOrThrow();
            helper.assertTrue(read.id().equals(each.id()) && ItemStack.isSameItemSameComponents(read.payload(), each.payload()) && read.target().equals(each.target()) && read.owner().equals(each.owner())
                    && read.landsAt() == each.landsAt() && read.spot().equals(each.spot()) && read.until() == each.until(), "it came back as " + read);
        }
        helper.succeed();
    }

    /**
     * A payload that can't be read, from a mod that has gone (an unknown item, or a known one with a gone mod's component), is kept as
     * saved: the flight waits where it is, lands nothing, holds no chunk, and writes the payload back as it was.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aPayloadThatCannotBeReadWaitsKeptAsSaved(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        var ops = space.registryAccess().createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE);
        BlockPos target = new BlockPos(225_600, 300, 8);
        java.util.List<ProbeFlight> waiting = new java.util.ArrayList<>();
        for (boolean component : new boolean[] {false, true}) {
            CompoundTag gone = com.voidreclaimer.debug.UnreadReadout.unreadableItem(component);
            var saved = (CompoundTag) ProbeFlight.CODEC.encodeStart(ops, new ProbeFlight(UUID.randomUUID(), new ItemStack(Items.STICK),
                    target.offset(component ? 16 : 0, 0, 0), java.util.Optional.empty(), space.getGameTime(), java.util.Optional.empty(), 0L)).getOrThrow();
            saved.put("payload", gone.copy());
            ProbeFlight read = ProbeFlight.CODEC.parse(ops, saved).getOrThrow();
            helper.assertTrue(read.waitsUnread() && !read.delivered() && read.payload().isEmpty(), "a gone mod's payload read as " + read);
            var again = (CompoundTag) ProbeFlight.CODEC.encodeStart(ops, read).getOrThrow();
            helper.assertTrue(gone.equals(again.get("payload")), "it was written back as " + again.get("payload"));
            waiting.add(read);
        }
        var flights = new java.util.ArrayList<>(ProbeFlights.of(space));
        flights.addAll(waiting);
        space.setData(com.voidreclaimer.registry.ModAttachments.PROBE_FLIGHTS, java.util.List.copyOf(flights));
        helper.startSequence()
                .thenIdle(45)
                .thenExecute(() -> {
                    for (ProbeFlight each : waiting) {
                        var now = ProbeFlights.of(space).stream().filter(flight -> flight.id().equals(each.id())).findFirst().orElse(null);
                        helper.assertTrue(now != null && now.waitsUnread() && now.spot().isEmpty(), "it moved on as " + now);
                        helper.assertFalse(space.isLoaded(each.target()), "it holds the chunk at " + each.target().toShortString());
                    }
                    ProbeFlights.forget(space, target);
                    ProbeFlights.forget(space, target.offset(16, 0, 0));
                })
                .thenSucceed();
    }

    /** Forge Energy goes in up to its buffer, and funnels reach its payload and casings but not its coils. */
    @GameTest(template = "empty")
    public static void aLauncherTakesPowerAndItems(GameTestHelper helper) {
        BlockPos at = new BlockPos(1, 2, 1);
        ProbeLauncherBlockEntity launcher = place(helper, at);
        var level = helper.getLevel();
        var world = helper.absolutePos(at);
        var energy = level.getCapability(Capabilities.EnergyStorage.BLOCK, world, null);
        helper.assertTrue(energy != null && energy.receiveEnergy(Integer.MAX_VALUE, false) == launcher.energyCapacity(), "it took " + launcher.storedEnergy());
        helper.assertTrue(energy.extractEnergy(100, false) == 0, "energy came back out");
        var items = level.getCapability(Capabilities.ItemHandler.BLOCK, world, null);
        helper.assertTrue(items != null && items.getSlots() == 2, "a funnel sees " + (items == null ? 0 : items.getSlots()) + " slots");
        helper.succeed();
    }

    /**
     * A spectator opens neither a Probe Launcher nor a Data Monolith: no menu, so no client left without the block's place, which a
     * spectator's right-click never sent. A new launcher put in the same place is not the one a screen was opened on.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aSpectatorOpensNoLauncherOrMonolith(GameTestHelper helper) {
        BlockPos pos = new BlockPos(273_800, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            level.setBlock(pos, ModBlocks.PROBE_LAUNCHER.get().defaultBlockState(), 3);
            level.setBlock(pos.east(), ModBlocks.DATA_MONOLITH.get().defaultBlockState(), 3);
            var launcher = (ProbeLauncherBlockEntity) level.getBlockEntity(pos);
            var monolith = (com.voidreclaimer.monolith.MonolithBlockEntity) level.getBlockEntity(pos.east());
            var player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 2, pos.getZ() + 0.5);
            player.setGameMode(net.minecraft.world.level.GameType.SPECTATOR);
            boolean launcherOpened = player.openMenu(launcher).isPresent();
            boolean monolithOpened = player.openMenu(monolith).isPresent();
            player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
            helper.assertTrue(!launcherOpened && !monolithOpened && player.containerMenu == player.inventoryMenu,
                    "a spectator opened the launcher " + launcherOpened + ", the Monolith " + monolithOpened);
            player.openMenu(launcher);
            var menu = player.containerMenu;
            helper.assertTrue(menu instanceof ProbeMenu && menu.stillValid(player), "the launcher's screen did not open: " + menu);
            // What the client's menu reads first is the block's place, written by the block entity for every way of opening it.
            for (var provider : java.util.List.<net.minecraft.world.MenuProvider>of(launcher, monolith)) {
                var written = new net.minecraft.network.RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(), level.registryAccess());
                provider.writeClientSideData(menu, written);
                BlockPos read = written.readableBytes() > 0 ? written.readBlockPos() : null;
                BlockPos want = provider == launcher ? pos : pos.east();
                helper.assertTrue(want.equals(read), provider.getDisplayName().getString() + " sends the client " + read + ", want " + want);
            }
            level.removeBlock(pos, false);
            level.setBlock(pos, ModBlocks.PROBE_LAUNCHER.get().defaultBlockState(), 3);
            helper.assertTrue(!menu.stillValid(player), "the screen stayed valid on a new launcher in the same place");
            player.closeContainer();
            TestPlayers.remove(player);
            level.removeBlock(pos, false);
            level.removeBlock(pos.east(), false);
            level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(3)).forEach(net.minecraft.world.entity.Entity::discard);
            helper.succeed();
        });
    }
}
