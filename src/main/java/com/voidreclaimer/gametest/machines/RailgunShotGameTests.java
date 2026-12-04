package com.voidreclaimer.gametest.machines;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestEventListeners;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.railgun.CargoCrate;
import com.voidreclaimer.railgun.CargoRailgunBlockEntity;
import com.voidreclaimer.railgun.RailgunCatcherBlockEntity;
import com.voidreclaimer.railgun.RailgunFlight;
import com.voidreclaimer.railgun.RailgunFlights;
import com.voidreclaimer.railgun.RailgunMath;
import com.voidreclaimer.railgun.SensorLink;
import com.voidreclaimer.registry.ModBlocks;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** A railgun's shot: what it needs, what it costs, and how a crate ends. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class RailgunShotGameTests {
    private static final net.minecraft.resources.ResourceLocation STORM = net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("void_reclaimer_test", "test_storm");

    private RailgunShotGameTests() {}

    private static CargoRailgunBlockEntity gun(ServerLevel level, BlockPos pos) {
        level.setBlock(pos, ModBlocks.CARGO_RAILGUN.get().defaultBlockState(), 3);
        return (CargoRailgunBlockEntity) level.getBlockEntity(pos);
    }

    private static RailgunCatcherBlockEntity catcher(ServerLevel level, BlockPos pos) {
        level.setBlock(pos, ModBlocks.RAILGUN_CATCHER.get().defaultBlockState(), 3);
        return (RailgunCatcherBlockEntity) level.getBlockEntity(pos);
    }

    private static SensorLink link(ServerLevel level, BlockPos catcher) {
        return new SensorLink(GlobalPos.of(level.dimension(), catcher), Vec3.atCenterOf(catcher));
    }

    private static List<CompoundTag> stacks(ServerLevel level) {
        return List.of((CompoundTag) new ItemStack(Items.IRON_INGOT, 40).save(level.registryAccess()), (CompoundTag) new ItemStack(Items.GOLD_INGOT, 3).save(level.registryAccess()));
    }

    private static List<CargoCrate> cratesAt(ServerLevel level, BlockPos pos) {
        return level.getEntitiesOfClass(CargoCrate.class, new AABB(pos).inflate(6.0));
    }

    private static Optional<RailgunFlight> flightTo(ServerLevel level, BlockPos catcher) {
        return RailgunFlights.of(level).stream().filter(flight -> flight.link().catcher().pos().equals(catcher)).findFirst();
    }

    private static void clear(ServerLevel level, BlockPos catcher) {
        flightTo(level, catcher).ifPresent(flight -> RailgunFlights.forget(level, flight.id()));
        cratesAt(level, catcher).forEach(CargoCrate::discard);
        level.setBlock(catcher, Blocks.AIR.defaultBlockState(), 3);
    }

    /** Each thing a shot needs stops it, and it costs nothing then. Then all it holds goes at once, and it has to wait to fire again. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aShotTakesTheWholeCrate(GameTestHelper helper) {
        BlockPos pos = new BlockPos(214_400, 80, 0);
        BlockPos far = pos.south(20);
        TestAreas.inLoadedArea(helper, pos, 3, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            CargoRailgunBlockEntity gun = gun(space, pos);
            catcher(space, far);
            helper.assertTrue("empty".equals(gun.fire()), "fired empty");
            gun.crate().setItem(3, new ItemStack(Items.IRON_INGOT, 40));
            gun.crate().setItem(9, new ItemStack(Items.GOLD_INGOT, 3));
            helper.assertTrue("no_target".equals(gun.fire()), "fired with no Catcher");
            gun.setTarget(new SensorLink(GlobalPos.of(space.dimension(), far), new Vec3(40_000_000.0, 80.0, 0.0)));
            helper.assertTrue("out_of_range".equals(gun.fire()), "fired out of range");
            UUID owner = UUID.randomUUID();
            gun.setTarget(link(space, far), owner);
            helper.assertTrue("no_energy".equals(gun.fire()), "fired with no power");
            helper.assertTrue(gun.load() == 2, "a stopped shot took something");
            gun.energy().receiveEnergy(Integer.MAX_VALUE, false);
            String answer = gun.fire();
            helper.assertTrue(answer == null, "it answered " + answer);
            helper.assertTrue(gun.load() == 0, "it kept " + gun.load() + " stacks");
            helper.assertTrue(gun.storedEnergy() == gun.energyCapacity() - Config.RAILGUN_SHOT_FE.get(), "it has " + gun.storedEnergy() + " FE");
            var flight = flightTo(space, far).orElse(null);
            helper.assertTrue(flight != null && flight.stacks().size() == 2 && flight.owner().filter(owner::equals).isPresent(), "the flight is " + flight);
            long ticks = flight.landsAt() - flight.leftAt();
            helper.assertTrue(ticks == RailgunMath.flightTicks(20.0, Config.RAILGUN_SPEED.get()), "it flies for " + ticks);
            gun.crate().setItem(0, new ItemStack(Items.DIRT));
            helper.assertTrue("reloading".equals(gun.fire()), "it fired again at once");
            clear(space, far);
            space.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            cratesAt(space, pos).forEach(CargoCrate::discard);
            helper.succeed();
        });
    }

    /** A redstone signal fires it, as the signal comes on and only then. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aSignalFiresItOnce(GameTestHelper helper) {
        BlockPos pos = new BlockPos(214_800, 80, 0);
        BlockPos far = pos.south(20);
        TestAreas.inLoadedArea(helper, pos, 3, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            CargoRailgunBlockEntity gun = gun(space, pos);
            catcher(space, far);
            gun.setTarget(link(space, far), null);
            gun.energy().receiveEnergy(Integer.MAX_VALUE, false);
            gun.crate().setItem(0, new ItemStack(Items.IRON_INGOT));
            helper.runAfterDelay(2, () -> {
                space.setBlock(pos.north(), Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
                helper.assertTrue(gun.load() == 0, "a signal didn't fire it");
                clear(space, far);
                space.setBlock(pos.north(), Blocks.AIR.defaultBlockState(), 3);
                space.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                helper.succeed();
            });
        });
    }

    /** A signal already on is no reason to fire, however long it stays. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aHeldSignalDoesNotFire(GameTestHelper helper) {
        BlockPos pos = new BlockPos(215_200, 80, 0);
        BlockPos far = pos.south(20);
        TestAreas.inLoadedArea(helper, pos, 3, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            CargoRailgunBlockEntity gun = gun(space, pos);
            catcher(space, far);
            gun.setTarget(link(space, far), null);
            gun.energy().receiveEnergy(Integer.MAX_VALUE, false);
            space.setBlock(pos.north(), Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
            gun.crate().setItem(0, new ItemStack(Items.IRON_INGOT));
            space.setBlock(pos.east(), Blocks.STONE.defaultBlockState(), 3);
            helper.assertTrue(gun.load() == 1, "a change beside it fired it with the signal still on");
            gun.crate().clearContent();
            clear(space, far);
            space.setBlock(pos.north(), Blocks.AIR.defaultBlockState(), 3);
            space.setBlock(pos.east(), Blocks.AIR.defaultBlockState(), 3);
            space.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            helper.succeed();
        });
    }

    /** An addon can refuse a shot, and that costs nothing. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void anAddonCanRefuseACrate(GameTestHelper helper) {
        BlockPos pos = new BlockPos(215_600, 80, 0);
        BlockPos far = pos.south(20);
        TestAreas.inLoadedArea(helper, pos, 3, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            CargoRailgunBlockEntity gun = gun(space, pos);
            catcher(space, far);
            gun.setTarget(link(space, far), null);
            gun.energy().receiveEnergy(Integer.MAX_VALUE, false);
            for (int slot = 0; slot < TestEventListeners.REFUSED_CRATE_STACKS; slot++) {
                gun.crate().setItem(slot, new ItemStack(Items.DIRT));
            }
            String answer = gun.fire();
            helper.assertTrue("refused".equals(answer), "it answered " + answer);
            helper.assertTrue(gun.load() == TestEventListeners.REFUSED_CRATE_STACKS && gun.storedEnergy() == gun.energyCapacity(), "a refused shot cost something");
            gun.crate().clearContent();
            space.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            clear(space, far);
            helper.succeed();
        });
    }

    /** A Catcher with power and room takes the lot and pays for it, an addon hears, and the flight goes only at a save once its chunk is safe. */
    @GameTest(template = "empty", timeoutTicks = 700)
    public static void aCatcherCatchesACrate(GameTestHelper helper) {
        BlockPos at = new BlockPos(216_000, 80, 0);
        TestAreas.inLoadedArea(helper, at, 3, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            RailgunCatcherBlockEntity catcher = catcher(space, at);
            catcher.energy().receiveEnergy(Integer.MAX_VALUE, false);
            RailgunFlights.launch(space, stacks(space), link(space, at), null, Vec3.ZERO, 1);
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(flightTo(space, at).filter(RailgunFlight::done).isPresent(), "it hasn't arrived"))
                    .thenExecute(() -> {
                        helper.assertTrue(catcher.load() == 2, "it caught " + catcher.load() + " stacks");
                        helper.assertTrue(catcher.crate().countItem(Items.IRON_INGOT) == 40, "it holds " + catcher.crate().countItem(Items.IRON_INGOT) + " iron");
                        helper.assertTrue(catcher.storedEnergy() == catcher.energyCapacity() - Config.RAILGUN_CATCH_FE.get(), "it has " + catcher.storedEnergy() + " FE");
                        helper.assertTrue(cratesAt(space, at).isEmpty(), "a caught crate came down too");
                        helper.assertTrue(TestEventListeners.CAUGHT_CRATES.contains(at), "no event");
                        NeoForge.EVENT_BUS.post(new LevelEvent.Save(space));
                        helper.assertTrue(flightTo(space, at).isPresent(), "a save straight after took the flight, before its chunk was safe");
                    })
                    .thenExecuteAfter(420, () -> {
                        NeoForge.EVENT_BUS.post(new LevelEvent.Save(space));
                        helper.assertTrue(flightTo(space, at).isEmpty(), "the flight outlived a save long after");
                        catcher.crate().clearContent();
                        space.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
                    })
                    .thenSucceed();
        });
    }

    /** A flight that arrives again adds nothing, however it got its second chance. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aCatcherCatchesOnlyOnce(GameTestHelper helper) {
        BlockPos at = new BlockPos(220_000, 80, 0);
        TestAreas.inLoadedArea(helper, at, 3, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            RailgunCatcherBlockEntity catcher = catcher(space, at);
            catcher.energy().receiveEnergy(Integer.MAX_VALUE, false);
            RailgunFlights.launch(space, stacks(space), link(space, at), null, Vec3.ZERO, 1);
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(flightTo(space, at).filter(RailgunFlight::done).isPresent(), "it hasn't arrived"))
                    .thenExecute(() -> {
                        var flight = flightTo(space, at).orElseThrow();
                        var ops = space.registryAccess().createSerializationContext(NbtOps.INSTANCE);
                        var read = RailgunFlight.CODEC.parse(ops, RailgunFlight.CODEC.encodeStart(ops, flight).getOrThrow()).getOrThrow();
                        catcher.loadWithComponents(catcher.saveWithoutMetadata(space.registryAccess()), space.registryAccess());
                        space.setData(com.voidreclaimer.registry.ModAttachments.RAILGUN_FLIGHTS, RailgunFlights.of(space).stream().map(each -> each.id().equals(flight.id()) ? read : each).toList());
                    })
                    .thenWaitUntil(() -> helper.assertTrue(flightTo(space, at).filter(RailgunFlight::done).isPresent(), "it didn't arrive again"))
                    .thenExecute(() -> {
                        helper.assertTrue(catcher.crate().countItem(Items.IRON_INGOT) == 40, "after arriving twice it holds " + catcher.crate().countItem(Items.IRON_INGOT) + " iron");
                        helper.assertTrue(catcher.storedEnergy() == catcher.energyCapacity() - Config.RAILGUN_CATCH_FE.get(), "it paid twice: " + catcher.storedEnergy());
                        helper.assertTrue(cratesAt(space, at).isEmpty(), "a crate came down as well");
                        catcher.crate().clearContent();
                        clear(space, at);
                    })
                    .thenSucceed();
        });
    }

    /** A gun placed against a signal already on isn't fired by the next thing to change beside it. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aGunPlacedOnASignalWaitsForTheNext(GameTestHelper helper) {
        BlockPos pos = new BlockPos(220_400, 80, 0);
        BlockPos far = pos.south(20);
        TestAreas.inLoadedArea(helper, pos, 3, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            space.setBlock(pos.north(), Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
            CargoRailgunBlockEntity gun = gun(space, pos);
            catcher(space, far);
            gun.setTarget(link(space, far), null);
            gun.energy().receiveEnergy(Integer.MAX_VALUE, false);
            gun.crate().setItem(0, new ItemStack(Items.IRON_INGOT));
            // A new block entity reads the world on the tick after it is placed.
            helper.runAfterDelay(2, () -> {
                space.setBlock(pos.east(), Blocks.STONE.defaultBlockState(), 3);
                helper.assertTrue(gun.load() == 1, "it fired on a signal that was already on");
                gun.crate().clearContent();
                clear(space, far);
                space.setBlock(pos.north(), Blocks.AIR.defaultBlockState(), 3);
                space.setBlock(pos.east(), Blocks.AIR.defaultBlockState(), 3);
                space.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                helper.succeed();
            });
        });
    }

    /** With too little power it can't catch: the crate comes down over it with everything in it, and it spends nothing. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void withNoPowerACrateComesDown(GameTestHelper helper) {
        BlockPos at = new BlockPos(216_400, 80, 0);
        TestAreas.inLoadedArea(helper, at, 3, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            RailgunCatcherBlockEntity catcher = catcher(space, at);
            catcher.energy().receiveEnergy(Config.RAILGUN_CATCH_FE.get() - 1, false);
            UUID owner = UUID.randomUUID();
            RailgunFlights.launch(space, stacks(space), link(space, at), owner, Vec3.ZERO, 1);
            helper.succeedWhen(() -> {
                helper.assertFalse(cratesAt(space, at).isEmpty(), "no crate");
                CargoCrate crate = cratesAt(space, at).get(0);
                helper.assertTrue(crate.load() == 2 && owner.equals(crate.owner()), "it holds " + crate.load() + " for " + crate.owner());
                helper.assertTrue(catcher.load() == 0 && catcher.storedEnergy() == Config.RAILGUN_CATCH_FE.get() - 1, "the Catcher changed");
                clear(space, at);
            });
        });
    }

    /** A crate holding a stack it can't read whole (a gone mod's component) is not caught: it comes down whole, that stack as saved (rule 9). */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aCatcherLetsACrateItCantReadFall(GameTestHelper helper) {
        BlockPos at = new BlockPos(215_000, 80, 0);
        TestAreas.inLoadedArea(helper, at, 3, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            RailgunCatcherBlockEntity catcher = catcher(space, at);
            catcher.energy().receiveEnergy(Integer.MAX_VALUE, false);
            CompoundTag pickaxe = (CompoundTag) new ItemStack(Items.IRON_PICKAXE).save(space.registryAccess());
            CompoundTag components = new CompoundTag();
            components.putInt("gone_mod:affix", 1);
            pickaxe.put("components", components);
            List<CompoundTag> stacks = new java.util.ArrayList<>(stacks(space));
            stacks.add(pickaxe);
            RailgunFlights.launch(space, stacks, link(space, at), null, Vec3.ZERO, 1);
            helper.succeedWhen(() -> {
                helper.assertFalse(cratesAt(space, at).isEmpty(), "no crate came down");
                net.minecraft.nbt.ListTag held = cratesAt(space, at).get(0).saveWithoutId(new CompoundTag()).getList("items", net.minecraft.nbt.Tag.TAG_COMPOUND);
                helper.assertTrue(held.size() == 3 && held.getCompound(2).getCompound("components").contains("gone_mod:affix"), "the crate holds " + held);
                helper.assertTrue(catcher.load() == 0, "the Catcher caught " + catcher.load() + " stacks");
                clear(space, at);
            });
        });
    }

    /** With no room for all of it nothing is split off: it comes down whole. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aFullCatcherLetsACrateFall(GameTestHelper helper) {
        BlockPos at = new BlockPos(216_800, 80, 0);
        TestAreas.inLoadedArea(helper, at, 3, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            RailgunCatcherBlockEntity catcher = catcher(space, at);
            catcher.energy().receiveEnergy(Integer.MAX_VALUE, false);
            for (int slot = 0; slot < catcher.crate().getContainerSize() - 1; slot++) {
                catcher.crate().setItem(slot, new ItemStack(Items.DIRT, 64));
            }
            RailgunFlights.launch(space, stacks(space), link(space, at), null, Vec3.ZERO, 1);
            helper.succeedWhen(() -> {
                helper.assertFalse(cratesAt(space, at).isEmpty(), "no crate");
                helper.assertTrue(cratesAt(space, at).get(0).load() == 2, "it holds " + cratesAt(space, at).get(0).load());
                helper.assertTrue(catcher.crate().countItem(Items.IRON_INGOT) == 0, "part of it was split off");
                helper.assertTrue(catcher.storedEnergy() == catcher.energyCapacity(), "a Catcher that caught nothing paid");
                catcher.crate().clearContent();
                clear(space, at);
            });
        });
    }

    /** With nothing there, in a place nobody has loaded, it loads the place itself and comes down. */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void withNoCatcherACrateComesDownThere(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos at = new BlockPos(217_600, 80, 0);
        RailgunFlights.launch(space, stacks(space), link(space, at), null, Vec3.ZERO, 1);
        helper.succeedWhen(() -> {
            helper.assertFalse(cratesAt(space, at).isEmpty(), "no crate");
            cratesAt(space, at).forEach(CargoCrate::discard);
            flightTo(space, at).ifPresent(flight -> RailgunFlights.forget(space, flight.id()));
        });
    }

    private static RailgunFlight halfway(ServerLevel space, BlockPos middle, UUID id, UUID owner) {
        long now = space.getGameTime();
        BlockPos catcher = middle.north(1_000);
        var flight = new RailgunFlight(id, stacks(space), link(space, catcher), Optional.of(owner), Vec3.atCenterOf(middle.south(1_000)), now - 1_000L, now + 1_000L, Optional.empty(), 0L);
        space.setData(com.voidreclaimer.registry.ModAttachments.RAILGUN_FLIGHTS, java.util.stream.Stream.concat(RailgunFlights.of(space).stream(), java.util.stream.Stream.of(flight)).toList());
        return flight;
    }

    /** Knocked off course it never reaches the Catcher: it comes down where it was hit, in a chunk it loads itself, drifting on along its way, for whoever linked the gun. */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aKnockedCrateDriftsFromWhereItWasHit(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos middle = new BlockPos(218_400, 80, 0);
        UUID owner = UUID.randomUUID();
        var flight = halfway(space, middle, UUID.randomUUID(), owner);
        RailgunFlights.knock(space, flight.id());
        helper.succeedWhen(() -> {
            helper.assertFalse(cratesAt(space, middle).isEmpty(), "no crate near where it was hit");
            CargoCrate crate = cratesAt(space, middle).get(0);
            helper.assertTrue(crate.load() == 2 && owner.equals(crate.owner()) && crate.getUUID().equals(flight.id()), "it holds " + crate.load() + " for " + crate.owner());
            helper.assertTrue(crate.getDeltaMovement().z < -0.01, "it isn't going on its way: " + crate.getDeltaMovement());
            helper.assertTrue(Math.abs(crate.getDeltaMovement().x) > 0.001, "it isn't going aside: " + crate.getDeltaMovement());
            crate.discard();
            RailgunFlights.forget(space, flight.id());
        });
    }

    /** A storm does that by itself, and calm weather never does. Weather is the whole level's and the chance is a config, so this runs alone. */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "railgun_storm")
    public static void aStormKnocksACrate(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos middle = new BlockPos(219_400, 80, 0);
        UUID id = UUID.randomUUID();
        double chance = Config.RAILGUN_HAZARD_CHANCE.get();
        Config.RAILGUN_HAZARD_CHANCE.set(1.0);
        halfway(space, middle, id, UUID.randomUUID());
        java.util.function.BooleanSupplier knocked = () -> RailgunFlights.of(space).stream().anyMatch(flight -> flight.id().equals(id) && flight.knocked().isPresent());
        helper.startSequence()
                .thenExecuteAfter(45, () -> {
                    helper.assertFalse(knocked.getAsBoolean(), "calm weather knocked a crate");
                    space.setData(com.voidreclaimer.registry.ModAttachments.WEATHER, new com.voidreclaimer.weather.WeatherState(Optional.of(STORM), 0, 1_000, 1f, -1));
                })
                .thenWaitUntil(() -> helper.assertTrue(knocked.getAsBoolean(), "the storm didn't knock it"))
                .thenExecute(() -> {
                    Config.RAILGUN_HAZARD_CHANCE.set(chance);
                    space.setData(com.voidreclaimer.registry.ModAttachments.WEATHER, com.voidreclaimer.weather.WeatherState.NONE);
                    cratesAt(space, middle).forEach(CargoCrate::discard);
                    RailgunFlights.forget(space, id);
                })
                .thenSucceed();
    }

    /** A flight reads back from a save as not done, so what it delivered can't be lost if that never reached the disk. */
    @GameTest(template = "empty")
    public static void aFinishedFlightIsSavedAsNotFinished(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var ops = level.registryAccess().createSerializationContext(NbtOps.INSTANCE);
        var flight = new RailgunFlight(new UUID(1L, 2L), stacks(level), link(level, BlockPos.ZERO), Optional.of(new UUID(3L, 4L)), new Vec3(1.0, 2.0, 3.0), 10L, 20L, Optional.of(new Vec3(4.0, 5.0, 6.0)), 15L);
        var read = RailgunFlight.CODEC.parse(ops, RailgunFlight.CODEC.encodeStart(ops, flight).getOrThrow()).getOrThrow();
        helper.assertFalse(read.done(), "it read back as done");
        helper.assertTrue(read.knocked().equals(flight.knocked()), "its place off course came back as " + read.knocked());
        helper.assertTrue(read.id().equals(flight.id()) && read.stacks().equals(flight.stacks()) && read.owner().equals(flight.owner()) && read.landsAt() == 20L, "it came back as " + read);
        helper.succeed();
    }
}
