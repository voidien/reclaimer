package com.voidreclaimer.gametest.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.compat.cc.ChargingPadPeripheral;
import com.voidreclaimer.gametest.world.DriftingRockGameTests;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestEventListeners;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.helper.ChargingPadBlockEntity;
import com.voidreclaimer.helper.HelperDrone;
import com.voidreclaimer.helper.HelperLinks;
import com.voidreclaimer.registry.ModBlocks;
import dan200.computercraft.api.lua.LuaException;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * CC track, item 8: a computer at a Charging Pad lists the drones in its reach, gives one a job (a ferry, a miner or a collector, with the rules
 * a player's sneak-use has) and takes it away; a drone given a ferry this way really ferries.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class CCDroneJobGameTests {
    private static final Optional<Integer> NONE = Optional.empty();

    private CCDroneJobGameTests() {}

    private static ChestBlockEntity chest(ServerLevel level, BlockPos pos) {
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(pos, Blocks.CHEST.defaultBlockState(), 3);
        return (ChestBlockEntity) level.getBlockEntity(pos);
    }

    private static void removeDrones(ServerLevel level, BlockPos around) {
        level.getEntitiesOfClass(HelperDrone.class, new AABB(around).inflate(60)).forEach(HelperDrone::discard);
        level.getEntitiesOfClass(ItemEntity.class, new AABB(around).inflate(60)).forEach(ItemEntity::discard);
    }

    /** Runs a call a script makes and says what it threw, or null when it did not throw. */
    private static String refusal(Lua call) {
        try {
            call.run();
            return null;
        } catch (LuaException e) {
            return e.getMessage();
        }
    }

    private interface Lua {
        void run() throws LuaException;
    }

    private static Map<String, Object> only(List<Map<String, Object>> drones, String id) {
        return drones.stream().filter(drone -> id.equals(drone.get("id"))).findFirst().orElse(null);
    }

    private static boolean at(Object table, BlockPos pos) {
        return table instanceof Map<?, ?> map && Integer.valueOf(pos.getX()).equals(map.get("x")) && Integer.valueOf(pos.getY()).equals(map.get("y"))
                && Integer.valueOf(pos.getZ()).equals(map.get("z"));
    }

    @GameTest(template = "empty", timeoutTicks = 900)
    public static void aComputerAtTheChargingPadGivesItsDronesTheirJobs(GameTestHelper helper) {
        BlockPos pos = new BlockPos(520_200, 80, 0);
        TestAreas.inEntityTickingArea(helper, pos, 6, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            removeDrones(level, pos);
            ChargingPadPeripheral lua = new ChargingPadPeripheral();
            level.setBlock(pos, ModBlocks.CHARGING_PAD.get().defaultBlockState(), 3);
            ChargingPadBlockEntity pad = (ChargingPadBlockEntity) level.getBlockEntity(pos);
            requireMethods(helper, pos, level);
            BlockPos from = pos.east(3);
            BlockPos to = pos.east(6);
            BlockPos rock = pos.west(3);
            BlockPos air = pos.north(3);
            chest(level, from).setItem(0, new ItemStack(Items.STONE, 20));
            chest(level, to);
            level.setBlock(rock, asteroidRock().defaultBlockState(), 3);
            level.setBlock(air, Blocks.AIR.defaultBlockState(), 3);
            HelperDrone near = HelperDrone.spawn(level, Vec3.atCenterOf(pos.above(2)), HelperLinks.EMPTY, null);
            HelperDrone far = HelperDrone.spawn(level, Vec3.atCenterOf(pos.east(16)).add(0, 2, 0), HelperLinks.EMPTY, null);
            // Inside the cube of the pad's range but outside the sphere of it: not in reach.
            HelperDrone corner = HelperDrone.spawn(level, Vec3.atCenterOf(pos.east(7).south(7)), HelperLinks.EMPTY, null);
            helper.assertTrue(corner.position().distanceTo(Vec3.atCenterOf(pos)) > pad.range(), "the corner drone is meant to be out of reach");
            String id = near.getUUID().toString();

            List<Map<String, Object>> seen = lua.getDrones(pad);
            helper.assertTrue(seen.size() == 1 && id.equals(seen.get(0).get("id")), "only the drone in reach is listed: " + seen);
            helper.assertTrue("none".equals(seen.get(0).get("job")) && Boolean.FALSE.equals(seen.get(0).get("complete"))
                    && Boolean.FALSE.equals(seen.get(0).get("carrying")), "a drone with no job reads as none: " + seen.get(0));

            String far1 = refusal(() -> lua.clearJob(pad, far.getUUID().toString()));
            helper.assertTrue(far1 != null && far1.contains("in reach"), "a drone out of reach is refused: " + far1);
            String nobody = refusal(() -> lua.clearJob(pad, "not a drone"));
            helper.assertTrue(nobody != null && nobody.contains("no drone"), "an id that is no drone is refused: " + nobody);
            String unknown = refusal(() -> lua.clearJob(pad, UUID.randomUUID().toString()));
            helper.assertTrue(unknown != null && unknown.contains("no drone"), "an unknown drone is refused: " + unknown);

            String noChest = refusal(() -> lua.setFerry(pad, id, air.getX(), air.getY(), air.getZ(), to.getX(), to.getY(), to.getZ()));
            helper.assertTrue(noChest != null && noChest.contains("no inventory") && near.links().source().isEmpty(), "a source that holds nothing is refused and changes nothing: " + noChest);
            String noRock = refusal(() -> lua.setMine(pad, id, air.getX(), air.getY(), air.getZ(), to.getX(), to.getY(), to.getZ()));
            helper.assertTrue(noRock != null && noRock.contains("no asteroid rock") && !near.links().mining(), "a mine point that is not rock is refused: " + noRock);

            Runnable setMine = () -> {
                try {
                    lua.setMine(pad, id, rock.getX(), rock.getY(), rock.getZ(), to.getX(), to.getY(), to.getZ());
                } catch (LuaException e) {
                    throw new AssertionError(e.getMessage());
                }
            };
            setMine.run();
            Map<String, Object> mining = only(lua.getDrones(pad), id);
            helper.assertTrue("mine".equals(mining.get("job")) && at(mining.get("mine"), rock) && at(mining.get("destination"), to) && !mining.containsKey("source")
                    && Boolean.TRUE.equals(mining.get("complete")), "a mine job reads back: " + mining);
            helper.assertTrue(near.links().dimension().isPresent(), "the links are made in the drone's dimension");

            try {
                lua.setCollect(pad, id, pos.getX(), pos.getY() + 4, pos.getZ(), NONE, NONE, NONE);
            } catch (LuaException e) {
                helper.fail("setCollect: " + e.getMessage());
                return;
            }
            Map<String, Object> collecting = only(lua.getDrones(pad), id);
            helper.assertTrue("collect".equals(collecting.get("job")) && at(collecting.get("collect"), pos.above(4)) && !collecting.containsKey("mine")
                    && !collecting.containsKey("destination"), "a collect job reads back: " + collecting);

            // An optional Dust Tank position (the owner's answer of 2026-12-21, n1221f-cc-collect-tank): checked, then kept as the destination.
            BlockPos tankAt = pos.south(3);
            level.setBlockAndUpdate(tankAt, com.voidreclaimer.registry.ModBlocks.DUST_TANK.get().defaultBlockState());
            String noTank = refusal(() -> lua.setCollect(pad, id, pos.getX(), pos.getY() + 5, pos.getZ(), Optional.of(air.getX()), Optional.of(air.getY()), Optional.of(air.getZ())));
            helper.assertTrue(noTank != null && noTank.contains("no Dust Tank") && near.links().collect().equals(Optional.of(pos.above(4)))
                    && near.links().destination().isEmpty(), "a tank position with no Dust Tank is refused and changes nothing: " + noTank + " " + near.links());
            String part = refusal(() -> lua.setCollect(pad, id, pos.getX(), pos.getY() + 5, pos.getZ(), Optional.of(tankAt.getX()), Optional.of(tankAt.getY()), NONE));
            helper.assertTrue(part != null && part.contains("all three") && near.links().destination().isEmpty(), "a tank position missing a number is refused: " + part);
            String toTank = refusal(() -> lua.setCollect(pad, id, pos.getX(), pos.getY() + 5, pos.getZ(), Optional.of(tankAt.getX()), Optional.of(tankAt.getY()),
                    Optional.of(tankAt.getZ())));
            Map<String, Object> tanked = only(lua.getDrones(pad), id);
            helper.assertTrue(toTank == null && "collect".equals(tanked.get("job")) && at(tanked.get("collect"), pos.above(5)) && at(tanked.get("destination"), tankAt),
                    "a collect job with a Dust Tank reads back its tank as the destination: " + toTank + " " + tanked);

            // The fluid aboard (n1221g-cc-drone-fluid): none, a fluid that reads, and one from a mod that is gone, named as saved.
            helper.assertTrue(Integer.valueOf(0).equals(collecting.get("fluidAmount")) && !collecting.containsKey("fluid"), "a drone with no fluid reads some: " + collecting);
            near.setFluidTag((net.minecraft.nbt.CompoundTag) new net.neoforged.neoforge.fluids.FluidStack(net.minecraft.world.level.material.Fluids.WATER, 1_500)
                    .save(level.registryAccess()));
            Map<String, Object> wet = only(lua.getDrones(pad), id);
            helper.assertTrue("minecraft:water".equals(wet.get("fluid")) && Integer.valueOf(1_500).equals(wet.get("fluidAmount"))
                    && Boolean.TRUE.equals(wet.get("carrying")), "1,500 mB of water aboard reads as: " + wet + "; the drone's fluid as saved " + near.fluidTag());
            net.minecraft.nbt.CompoundTag gone = new net.minecraft.nbt.CompoundTag();
            gone.putString("id", "gone_mod:sludge");
            gone.putInt("amount", 700);
            near.setFluidTag(gone);
            Map<String, Object> unread = only(lua.getDrones(pad), id);
            helper.assertTrue("gone_mod:sludge".equals(unread.get("fluid")) && Integer.valueOf(700).equals(unread.get("fluidAmount")),
                    "a fluid from a gone mod reads as: " + unread);
            String wetBusy = refusal(() -> lua.setFerry(pad, id, from.getX(), from.getY(), from.getZ(), to.getX(), to.getY(), to.getZ()));
            helper.assertTrue(wetBusy != null && wetBusy.contains("carrying") && near.links().collecting(), "a drone with fluid aboard keeps its job: " + wetBusy);
            near.setFluidTag(null);
            String mixed = refusal(() -> lua.setFerry(pad, id, from.getX(), from.getY(), from.getZ(), tankAt.getX(), tankAt.getY(), tankAt.getZ()));
            helper.assertTrue(mixed != null && mixed.contains("nothing can move") && near.links().collecting(), "a ferry from a chest to a Dust Tank is refused: " + mixed);

            near.setCarried(new ItemStack(Items.COBBLESTONE, 3));
            String busy = refusal(() -> lua.setFerry(pad, id, from.getX(), from.getY(), from.getZ(), to.getX(), to.getY(), to.getZ()));
            helper.assertTrue(busy != null && busy.contains("carrying") && near.links().collecting(), "a drone that carries something keeps its job: " + busy);
            helper.assertTrue(Boolean.TRUE.equals(only(lua.getDrones(pad), id).get("carrying")), "it reads as carrying");
            try {
                lua.clearJob(pad, id);
            } catch (LuaException e) {
                helper.fail("clearJob: " + e.getMessage());
                return;
            }
            helper.assertTrue("none".equals(only(lua.getDrones(pad), id).get("job")) && near.carried().getCount() == 3, "a cleared drone has no job and keeps its load");
            near.setCarried(ItemStack.EMPTY);

            try {
                lua.setFerry(pad, id, from.getX(), from.getY(), from.getZ(), to.getX(), to.getY(), to.getZ());
            } catch (LuaException e) {
                helper.fail("setFerry: " + e.getMessage());
                return;
            }
            Map<String, Object> ferry = only(lua.getDrones(pad), id);
            helper.assertTrue("ferry".equals(ferry.get("job")) && at(ferry.get("source"), from) && at(ferry.get("destination"), to), "a ferry reads back: " + ferry);
            helper.assertTrue(near.links().source().equals(java.util.Optional.of(from)) && near.links().destination().equals(java.util.Optional.of(to)), "the drone has the links: " + near.links());
            // 6 blocks each way at 0.35 blocks a tick: two round trips take well under 300 ticks.
            helper.runAfterDelay(300, () -> {
                int moved = 0;
                var handler = level.getCapability(net.neoforged.neoforge.capabilities.Capabilities.ItemHandler.BLOCK, to, null);
                for (int i = 0; handler != null && i < handler.getSlots(); i++) {
                    moved += handler.getStackInSlot(i).is(Items.STONE) ? handler.getStackInSlot(i).getCount() : 0;
                }
                helper.assertTrue(moved == 20, "a drone given its ferry by a computer ferries: " + moved + " stones arrived");
                removeDrones(level, pos);
                level.removeBlock(pos, false);
                helper.succeed();
            });
        });
    }

    /**
     * The repair job's link (block wear PR 7a, the owner's answers of 2026-11-18): a computer at a Charging Pad gives a drone the job of
     * repairing round that pad, which reads back as {@code repair} with the pad; the link outlives the drone's save; a place with no pad is
     * refused and the job kept; a sneak-use of a drone item on a pad sets it on the item; the drone flies to the pad and waits there, and with
     * the pad broken it holds still.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aRepairDroneIsLinkedToAPadAndWaitsThere(GameTestHelper helper) {
        BlockPos pos = new BlockPos(528_000, 80, 0);
        TestAreas.inEntityTickingArea(helper, pos, 4, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            removeDrones(level, pos);
            ChargingPadPeripheral lua = new ChargingPadPeripheral();
            level.setBlock(pos, ModBlocks.CHARGING_PAD.get().defaultBlockState(), 3);
            ChargingPadBlockEntity pad = (ChargingPadBlockEntity) level.getBlockEntity(pos);
            HelperDrone drone = HelperDrone.spawn(level, Vec3.atCenterOf(pos.east(6).above(2)), HelperLinks.EMPTY, null);
            String id = drone.getUUID().toString();
            try {
                lua.setRepair(pad, id);
            } catch (LuaException e) {
                helper.fail("setRepair: " + e.getMessage());
                return;
            }
            Map<String, Object> read = only(lua.getDrones(pad), id);
            helper.assertTrue("repair".equals(read.get("job")) && at(read.get("repair"), pos) && Boolean.TRUE.equals(read.get("complete")),
                    "a repair job reads back: " + read);

            net.minecraft.nbt.CompoundTag saved = new net.minecraft.nbt.CompoundTag();
            drone.saveWithoutId(saved);
            HelperDrone copy = new HelperDrone(com.voidreclaimer.registry.ModEntities.HELPER_DRONE.get(), level);
            copy.load(saved);
            helper.assertTrue(copy.links().repair().equals(Optional.of(pos)) && copy.links().repairing(), "the repair pad did not outlive a save: " + copy.links());

            Optional<String> none = com.voidreclaimer.helper.DroneJobs.repair(level, drone, pos.west(3));
            helper.assertTrue(none.isPresent() && none.get().contains("no Charging Pad") && drone.links().repair().equals(Optional.of(pos)),
                    "a place with no pad was taken, or the job lost: " + none + ", " + drone.links());

            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 2.5);
            ItemStack item = new ItemStack(com.voidreclaimer.registry.ModItems.HELPER_DRONE.get());
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, item);
            player.setShiftKeyDown(true);
            item.useOn(new net.minecraft.world.item.context.UseOnContext(player, net.minecraft.world.InteractionHand.MAIN_HAND,
                    new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(pos), net.minecraft.core.Direction.UP, pos, false)));
            HelperLinks onItem = com.voidreclaimer.helper.HelperDroneItem.links(item);
            TestPlayers.remove(player);
            helper.assertTrue(onItem.repair().equals(Optional.of(pos)) && onItem.source().isEmpty(), "a sneak-use on a pad set " + onItem);

            helper.runAfterDelay(120, () -> {
                double away = drone.position().distanceTo(Vec3.atCenterOf(pos));
                boolean waits = drone.repairPhase() == com.voidreclaimer.helper.Repairing.Phase.AT_PAD && drone.mark() == com.voidreclaimer.helper.HelperStatus.WAITING;
                level.removeBlock(pos, false);
                helper.runAfterDelay(5, () -> {
                    com.voidreclaimer.helper.Repairing.Phase gone = drone.repairPhase();
                    removeDrones(level, pos);
                    helper.assertTrue(waits && away < 4.0, "the drone did not wait at its pad: " + drone.repairPhase() + ", " + drone.mark() + ", "
                            + String.format(java.util.Locale.ROOT, "%.1f", away) + " blocks off");
                    helper.assertTrue(gone == com.voidreclaimer.helper.Repairing.Phase.NO_PAD, "with its pad broken the drone is " + gone);
                    helper.succeed();
                });
            });
        });
    }

    /**
     * The watch drone (2026-11-19, the Watch Drone Calls page): a computer at a Charging Pad sets a drone to watch from that pad, which reads back
     * as job {@code watch} and outlives a save; a sneak-use on the pad with a Storm Scanner in the offhand sets the same on the item (without
     * the scanner it is still a repair link); the drone flies to the pad and watches there, its mark saying it works; with the pad broken it
     * holds still, and one linked to a pad in a chunk nobody loaded holds still and never loads it.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aWatchDroneIsLinkedToAPadAndWatchesThere(GameTestHelper helper) {
        BlockPos pos = new BlockPos(528_400, 80, 0);
        TestAreas.inEntityTickingArea(helper, pos, 4, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            removeDrones(level, pos);
            ChargingPadPeripheral lua = new ChargingPadPeripheral();
            level.setBlock(pos, ModBlocks.CHARGING_PAD.get().defaultBlockState(), 3);
            ChargingPadBlockEntity pad = (ChargingPadBlockEntity) level.getBlockEntity(pos);
            HelperDrone drone = HelperDrone.spawn(level, Vec3.atCenterOf(pos.east(6).above(2)), HelperLinks.EMPTY.withRepair(pos), null);
            // A second drone linked to a pad in a chunk nobody loaded (helper/CLAUDE.md): it reads as no pad, and the chunk stays unloaded.
            BlockPos far = new BlockPos(528_400, 80, 61_000);
            helper.assertFalse(level.getChunkSource().hasChunk(far.getX() >> 4, far.getZ() >> 4), "the far chunk was loaded before the drone looked");
            HelperDrone farDrone = HelperDrone.spawn(level, Vec3.atCenterOf(pos.west(4).above(2)), HelperLinks.EMPTY.withWatch(far), null);
            String id = drone.getUUID().toString();
            try {
                lua.setWatch(pad, id);
            } catch (LuaException e) {
                helper.fail("setWatch: " + e.getMessage());
                return;
            }
            Map<String, Object> read = only(lua.getDrones(pad), id);
            helper.assertTrue("watch".equals(read.get("job")) && at(read.get("watch"), pos) && Boolean.TRUE.equals(read.get("complete"))
                    && !read.containsKey("repair"), "a watch job reads back: " + read);

            net.minecraft.nbt.CompoundTag saved = new net.minecraft.nbt.CompoundTag();
            drone.saveWithoutId(saved);
            HelperDrone copy = new HelperDrone(com.voidreclaimer.registry.ModEntities.HELPER_DRONE.get(), level);
            copy.load(saved);
            helper.assertTrue(copy.links().watch().equals(Optional.of(pos)) && copy.links().watching(), "the watch pad did not outlive a save: " + copy.links());

            Optional<String> none = com.voidreclaimer.helper.DroneJobs.watch(level, drone, pos.west(3));
            helper.assertTrue(none.isPresent() && none.get().contains("no Charging Pad") && drone.links().watch().equals(Optional.of(pos)),
                    "a place with no pad was taken, or the job lost: " + none + ", " + drone.links());

            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 2.5);
            ItemStack item = new ItemStack(com.voidreclaimer.registry.ModItems.HELPER_DRONE.get());
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, item);
            player.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, new ItemStack(com.voidreclaimer.registry.ModItems.STORM_SCANNER.get()));
            player.setShiftKeyDown(true);
            net.minecraft.world.phys.BlockHitResult hit = new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(pos), net.minecraft.core.Direction.UP, pos, false);
            item.useOn(new net.minecraft.world.item.context.UseOnContext(player, net.minecraft.world.InteractionHand.MAIN_HAND, hit));
            HelperLinks withScanner = com.voidreclaimer.helper.HelperDroneItem.links(item);
            // The same item in another player's hand: a second use by the first one in this tick would be its first press, still held.
            ServerPlayer other = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 2.5);
            other.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, item);
            other.setShiftKeyDown(true);
            item.useOn(new net.minecraft.world.item.context.UseOnContext(other, net.minecraft.world.InteractionHand.MAIN_HAND, hit));
            HelperLinks without = com.voidreclaimer.helper.HelperDroneItem.links(item);
            TestPlayers.remove(player);
            TestPlayers.remove(other);
            helper.assertTrue(withScanner.watch().equals(Optional.of(pos)) && withScanner.repair().isEmpty(), "a sneak-use on a pad with a Storm Scanner set " + withScanner);
            helper.assertTrue(without.repair().equals(Optional.of(pos)) && without.watch().isEmpty(), "a sneak-use on a pad with no scanner set " + without);

            helper.runAfterDelay(120, () -> {
                double away = drone.position().distanceTo(Vec3.atCenterOf(pos));
                com.voidreclaimer.helper.Watching.Phase there = drone.watchPhase();
                com.voidreclaimer.helper.HelperStatus mark = drone.mark();
                level.removeBlock(pos, false);
                helper.runAfterDelay(5, () -> {
                    com.voidreclaimer.helper.Watching.Phase gone = drone.watchPhase();
                    com.voidreclaimer.helper.HelperStatus goneMark = drone.mark();
                    com.voidreclaimer.helper.Watching.Phase farPhase = farDrone.watchPhase();
                    boolean farLoaded = level.getChunkSource().hasChunk(far.getX() >> 4, far.getZ() >> 4);
                    removeDrones(level, pos);
                    helper.assertFalse(farLoaded, "a drone watching from a pad in a chunk that is not loaded loaded it");
                    helper.assertTrue(farPhase == com.voidreclaimer.helper.Watching.Phase.NO_PAD, "a drone linked to a pad in an unloaded chunk is " + farPhase);
                    helper.assertTrue(there == com.voidreclaimer.helper.Watching.Phase.WATCHING && away < 4.0, "the drone did not watch at its pad: " + there
                            + ", " + String.format(java.util.Locale.ROOT, "%.1f", away) + " blocks off");
                    helper.assertTrue(mark == com.voidreclaimer.helper.HelperStatus.WORKING, "a drone watching at its pad is marked " + mark);
                    helper.assertTrue(gone == com.voidreclaimer.helper.Watching.Phase.NO_PAD && goneMark == com.voidreclaimer.helper.HelperStatus.WAITING,
                            "with its pad broken the drone is " + gone + ", marked " + goneMark);
                    helper.succeed();
                });
            });
        });
    }

    /**
     * The watch drone's warnings (PR 2): at its pad it tells each change of its level's weather once, to a player within its watch and to a
     * computer listening to the pad, and not to its owner far away with no relay network to reach them; a warning an addon cancels is told
     * to nobody, and stays told; a storm's end names the storm; a debris rock on course for the pad is told. The pad's redstone (PR 3)
     * lights a lamp beside it at each stage's strength, the cancelled warning's too, goes dark when the storm is over, and falls when the
     * drone is gone.
     */
    @GameTest(template = "empty", timeoutTicks = 500, batch = "watch_weather")
    public static void aWatchDroneTellsEachChangeOfTheWeatherAndRocksOnCourse(GameTestHelper helper) {
        BlockPos pos = new BlockPos(528_800, 80, 0);
        TestAreas.inEntityTickingArea(helper, pos, 4, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            removeDrones(level, pos);
            level.setData(com.voidreclaimer.registry.ModAttachments.WEATHER, com.voidreclaimer.weather.WeatherState.NONE);
            ChargingPadPeripheral lua = new ChargingPadPeripheral();
            level.setBlock(pos, ModBlocks.CHARGING_PAD.get().defaultBlockState(), 3);
            ChargingPadBlockEntity pad = (ChargingPadBlockEntity) level.getBlockEntity(pos);
            BlockPos lamp = pos.east();
            level.setBlock(lamp, net.minecraft.world.level.block.Blocks.REDSTONE_LAMP.defaultBlockState(), 3);
            CCPeripheralGameTests.TestComputer computer = new CCPeripheralGameTests.TestComputer("top");
            helper.assertTrue(lua.listen(pad, computer) && !lua.listen(pad, computer), "listen answers true once, then false");
            ServerPlayer near = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 6.5);
            ServerPlayer owner = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 300.5);
            List<net.minecraft.network.protocol.Packet<?>> nearSaid = TestPlayers.recordPackets(near, net.minecraft.network.protocol.game.ClientboundSystemChatPacket.class);
            List<net.minecraft.network.protocol.Packet<?>> ownerSaid = TestPlayers.recordPackets(owner, net.minecraft.network.protocol.game.ClientboundSystemChatPacket.class);
            HelperDrone drone = HelperDrone.spawn(level, Vec3.atCenterOf(pos.above(2)), HelperLinks.EMPTY.withWatch(pos), owner.getUUID());
            Runnable tidy = () -> {
                level.setData(com.voidreclaimer.registry.ModAttachments.WEATHER, com.voidreclaimer.weather.WeatherState.NONE);
                lua.stopListening(pad, computer);
                TestPlayers.stopRecording(near);
                TestPlayers.stopRecording(owner);
                TestPlayers.remove(near);
                TestPlayers.remove(owner);
                level.getEntitiesOfClass(com.voidreclaimer.weather.DebrisRock.class, new AABB(pos).inflate(60)).forEach(rock -> rock.discard());
                removeDrones(level, pos);
            };
            ResourceLocation storm = ResourceLocation.fromNamespaceAndPath("void_reclaimer_test", "test_storm");
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(drone.watchPhase() == com.voidreclaimer.helper.Watching.Phase.WATCHING, "not watching yet"))
                    .thenExecuteAfter(30, () -> signal(helper, level, lua, pad, lamp, 0, "calm"))
                    .thenExecute(() -> level.setData(com.voidreclaimer.registry.ModAttachments.WEATHER,
                            new com.voidreclaimer.weather.WeatherState(Optional.empty(), 0, 0, 0f, 200)))
                    .thenExecuteAfter(30, () -> {
                        Object[] told = lastWatch(computer);
                        helper.assertTrue(told != null && "forming".equals(told[2]) && told[3] == null && told[4] instanceof Integer s && s > 190 && s <= 200,
                                "forming weather told the computer " + java.util.Arrays.toString(told));
                        helper.assertTrue(watchLines(nearSaid).equals(List.of("message.void_reclaimer.helper.watch.forming")),
                                "a player within the watch read " + watchLines(nearSaid));
                        signal(helper, level, lua, pad, lamp, 5, "forming weather");
                        level.setData(com.voidreclaimer.registry.ModAttachments.WEATHER, new com.voidreclaimer.weather.WeatherState(Optional.of(storm), 100, 100, 0.8f, -1));
                    })
                    .thenExecuteAfter(30, () -> {
                        Object[] told = lastWatch(computer);
                        helper.assertTrue(told != null && "warning".equals(told[2]) && storm.toString().equals(told[3]), "a warning told the computer " + java.util.Arrays.toString(told));
                        signal(helper, level, lua, pad, lamp, 10, "a warning");
                        drone.addTag(TestEventListeners.QUIET_WATCH);
                        level.setData(com.voidreclaimer.registry.ModAttachments.WEATHER, new com.voidreclaimer.weather.WeatherState(Optional.of(storm), 0, 100, 0.8f, -1));
                    })
                    .thenExecuteAfter(30, () -> {
                        helper.assertTrue(watchCount(computer) == 2 && watchLines(nearSaid).size() == 2, "a cancelled warning was told: "
                                + watchCount(computer) + " events, " + watchLines(nearSaid));
                        signal(helper, level, lua, pad, lamp, 15, "an active storm whose warning was cancelled");
                        drone.removeTag(TestEventListeners.QUIET_WATCH);
                        level.setData(com.voidreclaimer.registry.ModAttachments.WEATHER, new com.voidreclaimer.weather.WeatherState(Optional.empty(), 0, 0, 0f, 5000));
                    })
                    .thenExecuteAfter(30, () -> {
                        Object[] told = lastWatch(computer);
                        helper.assertTrue(watchCount(computer) == 3 && told != null && "over".equals(told[2]) && storm.toString().equals(told[3]),
                                "the end of the storm told the computer " + java.util.Arrays.toString(told) + ", " + watchCount(computer) + " events");
                        signal(helper, level, lua, pad, lamp, 0, "the storm over");
                        // A rock 20 blocks out, passing 8 blocks over the pad.
                        com.voidreclaimer.weather.DebrisRock.launch(level, Vec3.atCenterOf(pos).add(20, 8, 0), new Vec3(-0.5, 0, 0));
                    })
                    .thenExecuteAfter(30, () -> {
                        Object[] told = lastWatch(computer);
                        List<String> lines = watchLines(nearSaid);
                        List<String> ownerLines = watchLines(ownerSaid);
                        int rocks = lua.getWatchSignal(pad);
                        boolean rocksLit = level.getBlockState(lamp).getValue(net.minecraft.world.level.block.RedstoneLampBlock.LIT);
                        tidy.run();
                        helper.assertTrue(rocks == 15 && rocksLit, "a rock on course gave " + rocks + ", the lamp lit " + rocksLit);
                        helper.assertTrue(told != null && "rocks".equals(told[2]) && Integer.valueOf(1).equals(told[5]), "a rock on course told the computer "
                                + java.util.Arrays.toString(told));
                        helper.assertTrue(lines.equals(List.of("message.void_reclaimer.helper.watch.forming", "message.void_reclaimer.helper.watch.warning",
                                "message.void_reclaimer.helper.watch.over", "message.void_reclaimer.helper.watch.rocks_one")), "a player within the watch read " + lines);
                        helper.assertTrue(ownerLines.isEmpty(), "the owner, far off with no relay network, read " + ownerLines);
                    })
                    // The drone is gone: the signal falls within two seconds.
                    .thenExecuteAfter(60, () -> {
                        signal(helper, level, lua, pad, lamp, 0, "the drone gone");
                        level.removeBlock(lamp, false);
                        level.removeBlock(pos, false);
                    })
                    .thenSucceed();
        });
    }

    /**
     * Drifting asteroids PR 3: a watch drone tells of a drifting rock coming on course for its pad, and not of one going away or one that
     * is still, though both are within its reach ({@code WatchWarnings.driftingOnCourse}). Only its {@code rocks} events are read: a test
     * beside it may change the level's weather.
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aWatchDroneTellsOfADriftingRockComingButNotOfOneGoingAwayOrStill(GameTestHelper helper) {
        ServerLevel level = TestPlayers.deepSpace(helper);
        BlockPos pos = new BlockPos(346_200, 230, 11_000);
        TestAreas.inEntityTickingArea(helper, level, pos, 20, () -> {
            removeDrones(level, pos);
            ChargingPadPeripheral lua = new ChargingPadPeripheral();
            level.setBlock(pos, ModBlocks.CHARGING_PAD.get().defaultBlockState(), 3);
            ChargingPadBlockEntity pad = (ChargingPadBlockEntity) level.getBlockEntity(pos);
            CCPeripheralGameTests.TestComputer computer = new CCPeripheralGameTests.TestComputer("top");
            lua.listen(pad, computer);
            HelperDrone drone = HelperDrone.spawn(level, Vec3.atCenterOf(pos.above(2)), HelperLinks.EMPTY.withWatch(pos), UUID.randomUUID());
            List<dev.ryanhcode.sable.sublevel.ServerSubLevel> rocks = new java.util.ArrayList<>();
            Runnable tidy = () -> {
                lua.stopListening(pad, computer);
                rocks.forEach(rock -> DriftingRockGameTests.remove(level, rock));
                removeDrones(level, pos);
                level.removeBlock(pos, false);
            };
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(drone.watchPhase() == com.voidreclaimer.helper.Watching.Phase.WATCHING, "not watching yet"))
                    .thenExecute(() -> {
                        // Within reach, 8 blocks over the pad's height: one going away west, one still to the south.
                        rocks.add(drift(helper, level, pos.offset(-12, 8, 0), -0.5));
                        rocks.add(drift(helper, level, pos.offset(0, 8, 12), 0.0));
                    })
                    .thenExecuteAfter(40, () -> {
                        long told = rocksTold(computer);
                        if (told != 0) {
                            tidy.run();
                            helper.fail("a rock going away and a still one were told as on course, " + told + " times");
                        }
                        // And one coming west over the pad.
                        rocks.add(drift(helper, level, pos.offset(12, 8, 0), -0.5));
                    })
                    .thenExecuteAfter(40, () -> {
                        Object[] last = null;
                        for (Object[] event : computer.events) {
                            if (com.voidreclaimer.compat.cc.CCEventBridge.WATCH.equals(event[0]) && "rocks".equals(event[2])) {
                                last = event;
                            }
                        }
                        long told = rocksTold(computer);
                        tidy.run();
                        helper.assertTrue(told == 1 && last != null && Integer.valueOf(1).equals(last[5]),
                                "a drifting rock coming over the pad was told " + told + " times, last " + java.util.Arrays.toString(last));
                    })
                    .thenSucceed();
        });
    }

    /** A test rock about {@code at}, lifted to drift along x at {@code east} blocks a second (west when below 0), with no tumble. */
    private static dev.ryanhcode.sable.sublevel.ServerSubLevel drift(GameTestHelper helper, ServerLevel level, BlockPos at, double east) {
        com.voidreclaimer.asteroid.AsteroidBody body = new com.voidreclaimer.asteroid.AsteroidBody(Vec3.atCenterOf(at), 4, 3.5, 3.8,
                com.voidreclaimer.dust.DustKinds.SILICATE, at.asLong(), com.voidreclaimer.asteroid.AsteroidBody.Size.SMALL);
        List<BlockPos> blocks = com.voidreclaimer.asteroid.DriftingRocks.blocksOf(body);
        var rock = com.voidreclaimer.asteroid.AsteroidChunkGenerator.blockFor(body.kind());
        blocks.forEach(pos -> level.setBlock(pos, rock, 3));
        var ship = com.voidreclaimer.asteroid.DriftingRocks.lift(level, blocks, new com.voidreclaimer.asteroid.DriftingRocks.Motion(
                new org.joml.Vector3d(east, 0, 0), new org.joml.Vector3d()));
        helper.assertTrue(ship != null, "Sable made no ship of the test rock at " + at);
        return ship;
    }

    private static long rocksTold(CCPeripheralGameTests.TestComputer computer) {
        return computer.events.stream().filter(event -> com.voidreclaimer.compat.cc.CCEventBridge.WATCH.equals(event[0]) && "rocks".equals(event[2])).count();
    }

    /**
     * A pad's watch signal is not saved, so a pad loaded again tells its neighbours once on its first tick: a lamp lit from before the save,
     * with no watch drone left to light it, goes dark (the watch drone, PR 3). The pad is put down without telling its neighbours, as a
     * chunk loads it.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aPadLoadedAgainLetsALampItNoLongerLightsGoDark(GameTestHelper helper) {
        BlockPos pos = new BlockPos(529_400, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            BlockPos lamp = pos.east();
            level.setBlock(lamp, net.minecraft.world.level.block.Blocks.REDSTONE_LAMP.defaultBlockState()
                    .setValue(net.minecraft.world.level.block.RedstoneLampBlock.LIT, true), net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
            level.setBlock(pos, ModBlocks.CHARGING_PAD.get().defaultBlockState(), net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
            helper.runAfterDelay(10, () -> {
                boolean lit = level.getBlockState(lamp).getValue(net.minecraft.world.level.block.RedstoneLampBlock.LIT);
                level.removeBlock(lamp, false);
                level.removeBlock(pos, false);
                helper.assertFalse(lit, "a lamp the pad no longer lights stayed lit after the pad was loaded again");
                helper.succeed();
            });
        });
    }

    /** The pad gives {@code strength}, and the lamp beside it is lit for any. */
    private static void signal(GameTestHelper helper, ServerLevel level, ChargingPadPeripheral lua, ChargingPadBlockEntity pad, BlockPos lamp, int strength,
                               String when) {
        int given = lua.getWatchSignal(pad);
        int read = level.getSignal(lamp.west(), net.minecraft.core.Direction.EAST);
        boolean lit = level.getBlockState(lamp).getValue(net.minecraft.world.level.block.RedstoneLampBlock.LIT);
        helper.assertTrue(given == strength && read == strength && lit == (strength > 0), "with " + when + " the pad gave " + given + " (the world read "
                + read + "), the lamp lit " + lit + "; wanted " + strength);
    }

    /** The watch lines (action bar) a player was sent, by key. */
    private static List<String> watchLines(List<net.minecraft.network.protocol.Packet<?>> said) {
        List<String> keys = new java.util.ArrayList<>();
        for (net.minecraft.network.protocol.Packet<?> packet : said) {
            if (packet instanceof net.minecraft.network.protocol.game.ClientboundSystemChatPacket chat && chat.overlay()
                    && chat.content().getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents line
                    && line.getKey().startsWith("message.void_reclaimer.helper.watch.")) {
                keys.add(line.getKey());
            }
        }
        return keys;
    }

    private static Object[] lastWatch(CCPeripheralGameTests.TestComputer computer) {
        Object[] last = null;
        for (Object[] event : computer.events) {
            if (com.voidreclaimer.compat.cc.CCEventBridge.WATCH.equals(event[0])) {
                last = event;
            }
        }
        return last;
    }

    private static long watchCount(CCPeripheralGameTests.TestComputer computer) {
        return computer.events.stream().filter(event -> com.voidreclaimer.compat.cc.CCEventBridge.WATCH.equals(event[0])).count();
    }

    /** The rule of {@code helper/CLAUDE.md}: a link far away is looked at as nothing there, and its chunk is never loaded to look. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aJobPointInAChunkThatIsNotLoadedIsRefusedAndNeverLoadsIt(GameTestHelper helper) {
        BlockPos pos = new BlockPos(520_400, 80, 0);
        TestAreas.inEntityTickingArea(helper, pos, 4, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            removeDrones(level, pos);
            ChargingPadPeripheral lua = new ChargingPadPeripheral();
            level.setBlock(pos, ModBlocks.CHARGING_PAD.get().defaultBlockState(), 3);
            ChargingPadBlockEntity pad = (ChargingPadBlockEntity) level.getBlockEntity(pos);
            BlockPos to = pos.east(4);
            chest(level, to);
            HelperDrone drone = HelperDrone.spawn(level, Vec3.atCenterOf(pos.above(2)), HelperLinks.EMPTY, null);
            String id = drone.getUUID().toString();
            // Far from every other test, so nothing else holds its chunk.
            BlockPos far = new BlockPos(520_400, 80, 61_000);
            int chunkX = far.getX() >> 4;
            int chunkZ = far.getZ() >> 4;
            helper.assertFalse(level.getChunkSource().hasChunk(chunkX, chunkZ), "the far chunk was loaded before the script looked");

            String source = refusal(() -> lua.setFerry(pad, id, far.getX(), far.getY(), far.getZ(), to.getX(), to.getY(), to.getZ()));
            helper.assertTrue(source != null && source.contains("no inventory") && drone.links().source().isEmpty(), "a far source is refused: " + source);
            String destination = refusal(() -> lua.setFerry(pad, id, to.getX(), to.getY(), to.getZ(), far.getX(), far.getY(), far.getZ()));
            helper.assertTrue(destination != null && destination.contains("no inventory") && drone.links().destination().isEmpty(), "a far destination is refused: " + destination);
            String rock = refusal(() -> lua.setMine(pad, id, far.getX(), far.getY(), far.getZ(), to.getX(), to.getY(), to.getZ()));
            helper.assertTrue(rock != null && rock.contains("no asteroid rock") && !drone.links().mining(), "a far mine point is refused: " + rock);
            helper.assertFalse(level.getChunkSource().hasChunk(chunkX, chunkZ), "a script's job loaded the far chunk to look at it");

            removeDrones(level, pos);
            level.removeBlock(pos, false);
            helper.succeed();
        });
    }

    /**
     * The owner's answer of 2026-11-14, "a per-owner rule": a pad remembers the player who placed it (not a fake player, and through a save), and
     * a computer at it gives jobs only to that player's drones and to drones with no owner; a pad with no owner directs only those.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aComputerAtAPadDirectsOnlyItsOwnersDrones(GameTestHelper helper) {
        BlockPos pos = new BlockPos(521_600, 80, 0);
        TestAreas.inEntityTickingArea(helper, pos, 4, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            removeDrones(level, pos);
            ChargingPadPeripheral lua = new ChargingPadPeripheral();
            level.setBlock(pos, ModBlocks.CHARGING_PAD.get().defaultBlockState(), 3);
            ChargingPadBlockEntity pad = (ChargingPadBlockEntity) level.getBlockEntity(pos);
            BlockPos barePos = pos.west(3);
            level.setBlock(barePos, ModBlocks.CHARGING_PAD.get().defaultBlockState(), 3);
            ChargingPadBlockEntity bare = (ChargingPadBlockEntity) level.getBlockEntity(barePos);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 5, pos.getZ() + 0.5);

            ModBlocks.CHARGING_PAD.get().setPlacedBy(level, pos, level.getBlockState(pos), FakePlayerFactory.getMinecraft(level), ItemStack.EMPTY);
            helper.assertTrue(pad.owner().isEmpty(), "a fake player (a deployer's) became the pad's owner: " + pad.owner());
            ModBlocks.CHARGING_PAD.get().setPlacedBy(level, pos, level.getBlockState(pos), player, ItemStack.EMPTY);
            helper.assertTrue(pad.owner().equals(Optional.of(player.getUUID())), "a pad placed by a player is not theirs: " + pad.owner());
            ChargingPadBlockEntity loaded = new ChargingPadBlockEntity(pos, level.getBlockState(pos));
            loaded.loadWithComponents(pad.saveWithFullMetadata(level.registryAccess()), level.registryAccess());
            helper.assertTrue(loaded.owner().equals(pad.owner()), "a saved pad forgot its owner: " + loaded.owner());

            HelperDrone mine = HelperDrone.spawn(level, Vec3.atCenterOf(pos.above(2)), HelperLinks.EMPTY, player.getUUID());
            HelperDrone theirs = HelperDrone.spawn(level, Vec3.atCenterOf(pos.above(2).south()), HelperLinks.EMPTY, UUID.randomUUID());
            HelperDrone nobodys = HelperDrone.spawn(level, Vec3.atCenterOf(pos.above(2).north()), HelperLinks.EMPTY, null);
            String mineId = mine.getUUID().toString(), theirsId = theirs.getUUID().toString(), nobodysId = nobodys.getUUID().toString();
            BlockPos dust = pos.above(6);

            List<Map<String, Object>> seen = lua.getDrones(pad);
            helper.assertTrue(seen.size() == 3, "all three drones are listed, whoever owns them: " + seen);
            helper.assertTrue(Boolean.TRUE.equals(only(seen, mineId).get("yours")) && Boolean.FALSE.equals(only(seen, theirsId).get("yours"))
                    && Boolean.TRUE.equals(only(seen, nobodysId).get("yours")), "yours is wrong: " + seen);

            String other = refusal(() -> lua.setCollect(pad, theirsId, dust.getX(), dust.getY(), dust.getZ(), NONE, NONE, NONE));
            helper.assertTrue(other != null && other.contains("another player") && !theirs.links().collecting(), "another player's drone took a job: " + other);
            String otherClear = refusal(() -> lua.clearJob(pad, theirsId));
            helper.assertTrue(otherClear != null && otherClear.contains("another player"), "another player's drone had its job cleared: " + otherClear);
            String own = refusal(() -> lua.setCollect(pad, mineId, dust.getX(), dust.getY(), dust.getZ(), NONE, NONE, NONE));
            helper.assertTrue(own == null && mine.links().collecting(), "the owner's drone was refused: " + own);
            String free = refusal(() -> lua.setCollect(pad, nobodysId, dust.getX(), dust.getY(), dust.getZ(), NONE, NONE, NONE));
            helper.assertTrue(free == null && nobodys.links().collecting(), "a drone with no owner was refused: " + free);

            // A pad with no owner (placed by a machine, or before pads had owners) directs only drones with none.
            helper.assertTrue(bare.owner().isEmpty(), "a pad nobody placed has an owner: " + bare.owner());
            String unowned = refusal(() -> lua.clearJob(bare, mineId));
            helper.assertTrue(unowned != null && unowned.contains("no owner") && mine.links().collecting(), "a pad with no owner directed a player's drone: " + unowned);
            String unownedFree = refusal(() -> lua.clearJob(bare, nobodysId));
            helper.assertTrue(unownedFree == null && !nobodys.links().collecting(), "a pad with no owner was refused a drone with none: " + unownedFree);

            removeDrones(level, pos);
            level.removeBlock(pos, false);
            level.removeBlock(barePos, false);
            helper.succeed();
        });
    }

    /**
     * The watch drone's rock marks (PR 4): a rock on course for the pad a player's own drone watches from is marked for that player, and
     * not for another player beside them; a drone loaded from its save still tells whose it is; a drone whose pad is gone marks nothing.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aWatchDronesOwnerIsShownTheRocksOnCourseForItsPad(GameTestHelper helper) {
        BlockPos pos = new BlockPos(530_200, 80, 0);
        TestAreas.inEntityTickingArea(helper, pos, 4, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            removeDrones(level, pos);
            level.setBlock(pos, ModBlocks.CHARGING_PAD.get().defaultBlockState(), 3);
            ServerPlayer owner = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 6.5);
            ServerPlayer other = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 1, pos.getZ() - 5.5);
            HelperDrone drone = HelperDrone.spawn(level, Vec3.atCenterOf(pos.above(2)), HelperLinks.EMPTY.withWatch(pos), owner.getUUID());
            List<com.voidreclaimer.weather.DebrisRock> launched = new java.util.ArrayList<>();
            Runnable tidy = () -> {
                TestPlayers.remove(owner);
                TestPlayers.remove(other);
                launched.forEach(rock -> rock.discard());
                removeDrones(level, pos);
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            };
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(drone.watchPhase() == com.voidreclaimer.helper.Watching.Phase.WATCHING, "not watching yet"))
                    .thenExecute(() -> {
                        // A rock 20 blocks out, passing 8 blocks over the pad.
                        launched.add(com.voidreclaimer.weather.DebrisRock.launch(level, Vec3.atCenterOf(pos).add(20, 8, 0), new Vec3(-0.5, 0, 0)));
                        var forOwner = com.voidreclaimer.helper.WatchMarks.onCourse(level, owner);
                        var forOther = com.voidreclaimer.helper.WatchMarks.onCourse(level, other);
                        helper.assertTrue(forOwner.equals(launched), "the owner was shown " + forOwner + " of " + launched);
                        helper.assertTrue(forOther.isEmpty(), "another player was shown " + forOther);

                        HelperDrone loaded = new HelperDrone(com.voidreclaimer.registry.ModEntities.HELPER_DRONE.get(), level);
                        loaded.load(drone.saveWithoutId(new net.minecraft.nbt.CompoundTag()));
                        helper.assertTrue(loaded.syncedOwner().equals(Optional.of(owner.getUUID())), "a drone loaded again tells its owner as " + loaded.syncedOwner());

                        level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                    })
                    .thenWaitUntil(() -> helper.assertTrue(drone.watchPhase() == com.voidreclaimer.helper.Watching.Phase.NO_PAD, "still at a pad: " + drone.watchPhase()))
                    .thenExecute(() -> {
                        var forOwner = com.voidreclaimer.helper.WatchMarks.onCourse(level, owner);
                        tidy.run();
                        helper.assertTrue(forOwner.isEmpty(), "with its pad gone the owner was shown " + forOwner);
                    })
                    .thenSucceed();
        });
    }

    private static Block asteroidRock() {
        return BuiltInRegistries.BLOCK.getTag(ModBlocks.ASTEROID_BLOCKS).orElseThrow().stream().findFirst().orElseThrow().value();
    }

    private static void requireMethods(GameTestHelper helper, BlockPos pos, ServerLevel level) {
        var lookup = CCPeripheralGameTests.Lookup.of(level, pos);
        helper.assertTrue(lookup.type != null, "CC offers no peripheral for the Charging Pad");
        for (String name : List.of("getDrones", "setFerry", "setMine", "setCollect", "clearJob")) {
            helper.assertTrue(lookup.methods.contains(name), "the Charging Pad peripheral lacks " + name + ": " + lookup.methods);
        }
    }
}
