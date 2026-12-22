package com.voidreclaimer.gametest.control;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.compat.cc.StationPeripheral;
import com.voidreclaimer.energy.EnergyTicker;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestEventListeners;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.helper.ChargingPadBlockEntity;
import com.voidreclaimer.helper.HelperDrone;
import com.voidreclaimer.helper.HelperDroneItem;
import com.voidreclaimer.helper.HelperLinks;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModDataComponents;
import com.voidreclaimer.registry.ModEntities;
import com.voidreclaimer.registry.ModItems;
import com.voidreclaimer.station.StationCoreBlockEntity;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Helper drone batteries. Each test sits in the middle of its own chunk, the only one sure to tick entities. None changes the
 * config: other drone tests share it. They set a drone's battery and compare it with a drone in the same place.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class HelperBatteryGameTests {
    private HelperBatteryGameTests() {}

    private static final int Y = 80, Z = 4_104;

    private static Container chest(ServerLevel level, BlockPos pos) {
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(pos, Blocks.CHEST.defaultBlockState(), 3);
        return (Container) level.getBlockEntity(pos);
    }

    private static void fill(ServerLevel level, BlockPos from, BlockPos to, Block block) {
        BlockPos.betweenClosed(from, to).forEach(pos -> level.setBlock(pos, block.defaultBlockState(), 3));
    }

    private static void clear(ServerLevel level, BlockPos around) {
        level.getEntitiesOfClass(HelperDrone.class, new AABB(around).inflate(24)).forEach(HelperDrone::discard);
        level.getEntitiesOfClass(ItemEntity.class, new AABB(around).inflate(24)).forEach(ItemEntity::discard);
        fill(level, around.offset(-7, -7, -7), around.offset(7, 7, 7), Blocks.AIR);
    }

    /** A sealed stone box, hollow two blocks to each side of {@code pos}. */
    private static void darkBox(ServerLevel level, BlockPos pos) {
        fill(level, pos.offset(-3, -3, -3), pos.offset(3, 3, 3), Blocks.STONE);
        fill(level, pos.offset(-2, -2, -2), pos.offset(2, 2, 2), Blocks.AIR);
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aFlatDroneFliesSlowlyAndAFullOneDoesNot(GameTestHelper helper) {
        BlockPos pos = new BlockPos(92_008, Y, Z);
        TestAreas.inEntityTickingArea(helper, pos, 7, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            clear(level, pos);
            BlockPos a = pos.west(6), b = pos.east(6), c = pos.west(6).south(3), d = pos.east(6).south(3);
            chest(level, a).setItem(0, new ItemStack(Items.STONE, 1));
            chest(level, b);
            chest(level, c).setItem(0, new ItemStack(Items.STONE, 1));
            chest(level, d);
            Vec3 flatFrom = Vec3.atCenterOf(a.above()), fullFrom = Vec3.atCenterOf(c.above());
            HelperDrone flat = HelperDrone.spawn(level, flatFrom, new HelperLinks(Optional.of(a), Optional.of(b)), null);
            HelperDrone full = HelperDrone.spawn(level, fullFrom, new HelperLinks(Optional.of(c), Optional.of(d)), null);
            flat.setBattery(0f);
            helper.assertTrue(flat.power() == 0.25f, "a flat drone's power: " + flat.power());
            helper.assertTrue(full.power() == 1f, "a full drone's power: " + full.power());
            helper.runAfterDelay(20, () -> {
                double flatMoved = flat.position().distanceTo(flatFrom), fullMoved = full.position().distanceTo(fullFrom);
                helper.assertTrue(fullMoved > 5.5, "the full drone moved " + fullMoved);
                helper.assertTrue(flatMoved > 1.0 && flatMoved < 2.5, "the flat drone moved " + flatMoved + ", the full one " + fullMoved);
                clear(level, pos);
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void flightSpendsTheBatteryAndAnIdleDroneInTheSunFillsUp(GameTestHelper helper) {
        BlockPos pos = new BlockPos(92_104, Y, Z);
        TestAreas.inEntityTickingArea(helper, pos, 7, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            clear(level, pos);
            BlockPos a = pos.west(6), b = pos.east(6);
            chest(level, a).setItem(0, new ItemStack(Items.STONE, 16));
            chest(level, b);
            HelperDrone flying = HelperDrone.spawn(level, Vec3.atCenterOf(a.above()), new HelperLinks(Optional.of(a), Optional.of(b)), null);
            HelperDrone idle = HelperDrone.spawn(level, Vec3.atCenterOf(pos.above(3)), HelperLinks.EMPTY, null);
            flying.setBattery(0.5f);
            idle.setBattery(0.5f);
            float sun = EnergyTicker.sunExposure(idle, idle.position());
            helper.assertTrue(sun > 0.5f, "no sun here: " + sun);
            helper.runAfterDelay(60, () -> {
                helper.assertTrue(flying.battery() < 0.5f, "flying did not cost anything: " + flying.battery());
                helper.assertTrue(idle.battery() > 0.51f, "an idle drone in the sun: " + idle.battery());
                clear(level, pos);
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aDroneInTheDarkGainsNothingUntilAStationCoreIsNear(GameTestHelper helper) {
        BlockPos pos = new BlockPos(92_200, Y, Z);
        TestAreas.inEntityTickingArea(helper, pos, 7, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            clear(level, pos);
            darkBox(level, pos);
            // The light engine works in its own time.
            helper.runAfterDelay(20, () -> {
                HelperDrone drone = HelperDrone.spawn(level, Vec3.atCenterOf(pos.above()), HelperLinks.EMPTY, null);
                drone.setBattery(0.5f);
                float sun = EnergyTicker.sunExposure(drone, drone.position());
                helper.assertTrue(sun == 0f, "the box is not dark: " + sun);
                helper.runAfterDelay(50, () -> {
                    helper.assertTrue(drone.battery() == 0.5f, "a drone gained charge in the dark: " + drone.battery());
                    level.setBlock(pos, ModBlocks.STATION_CORE.get().defaultBlockState(), 3);
                    StationCoreBlockEntity core = (StationCoreBlockEntity) level.getBlockEntity(pos);
                    helper.assertTrue(new StationPeripheral().getDronesCharging(core) == 1, "the core does not see the drone");
                    // A second for the station list, a second for the drone's next look, and a second of charging.
                    helper.runAfterDelay(60, () -> {
                        helper.assertTrue(drone.battery() > 0.53f, "a drone at a core: " + drone.battery());
                        level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                        clear(level, pos);
                        helper.succeed();
                    });
                });
            });
        });
    }

    /** Whether both a pad's goggles and its right-click say it has too little power; one saying it alone fails neither way. */
    private static boolean saysShort(ChargingPadBlockEntity pad) {
        String line = "charging_pad.short";
        boolean goggles = pad.goggleLines().toString().contains(line);
        if (goggles != pad.readout().toString().contains(line)) {
            throw new net.minecraft.gametest.framework.GameTestAssertException("the goggles say " + pad.goggleLines() + ", a right-click " + pad.readout());
        }
        return goggles;
    }

    /**
     * A pad charges a drone in reach, pays for it in Forge Energy, and pays nothing for one that is full or out of reach, or that another pad
     * has. With too little power for a drone that waits it says so, and not when another pad charges that drone.
     */
    @GameTest(template = "empty", timeoutTicks = 500)
    public static void aChargingPadChargesADroneAndPaysForIt(GameTestHelper helper) {
        BlockPos pos = new BlockPos(92_792, Y, Z);
        TestAreas.inEntityTickingArea(helper, pos, 7, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            clear(level, pos);
            darkBox(level, pos);
            helper.runAfterDelay(20, () -> {
                HelperDrone drone = HelperDrone.spawn(level, Vec3.atCenterOf(pos.above()), HelperLinks.EMPTY, null);
                HelperDrone far = HelperDrone.spawn(level, Vec3.atCenterOf(pos.offset(7, 2, 4)), HelperLinks.EMPTY, null);
                drone.setBattery(0.5f);
                far.setBattery(0.5f);
                BlockPos at = pos.below(2);
                level.setBlock(at, ModBlocks.CHARGING_PAD.get().defaultBlockState(), 3);
                ChargingPadBlockEntity pad = (ChargingPadBlockEntity) level.getBlockEntity(at);
                int cost = pad.energyPerTick() * 20;
                helper.runAfterDelay(45, () -> {
                    helper.assertTrue(drone.battery() == 0.5f && pad.dronesCharging() == 0, "a pad with no power charged: " + drone.battery());
                    helper.assertTrue(saysShort(pad), "a pad with no power and a drone in reach says " + pad.goggleLines() + " and " + pad.readout());
                    pad.energy().receiveEnergy(pad.energyCapacity(), false);
                    int full = pad.storedEnergy();
                    helper.runAfterDelay(70, () -> {
                        helper.assertTrue(drone.battery() > 0.51f, "a drone at a pad: " + drone.battery());
                        helper.assertTrue(pad.dronesCharging() == 1, "the pad charged " + pad.dronesCharging() + " drones, with one out of reach");
                        helper.assertTrue(!saysShort(pad), "a pad that charges its drone says " + pad.goggleLines() + " and " + pad.readout());
                        int spent = full - pad.storedEnergy();
                        helper.assertTrue(spent > 0 && spent % cost == 0, "the pad spent " + spent);
                        drone.setBattery(1f);
                        helper.runAfterDelay(25, () -> {
                            int before = pad.storedEnergy();
                            helper.runAfterDelay(45, () -> {
                                helper.assertTrue(pad.storedEnergy() == before, "a full drone cost " + (before - pad.storedEnergy()));
                                drone.setBattery(0.5f);
                                level.setBlock(at.above(), ModBlocks.CHARGING_PAD.get().defaultBlockState(), 3);
                                ChargingPadBlockEntity other = (ChargingPadBlockEntity) level.getBlockEntity(at.above());
                                other.energy().receiveEnergy(other.energyCapacity(), false);
                                int both = pad.storedEnergy() + other.storedEnergy();
                                helper.runAfterDelay(44, () -> {
                                    int paid = both - pad.storedEnergy() - other.storedEnergy();
                                    helper.assertTrue(paid > 0 && paid <= 3 * cost, "two pads paid " + paid + " for one drone in three looks at most");
                                    // A new pad, with no power, in reach of the drone the first still charges.
                                    level.setBlock(at.above(), Blocks.AIR.defaultBlockState(), 3);
                                    level.setBlock(at.above(), ModBlocks.CHARGING_PAD.get().defaultBlockState(), 3);
                                    ChargingPadBlockEntity empty = (ChargingPadBlockEntity) level.getBlockEntity(at.above());
                                    drone.setBattery(0.5f);
                                    helper.runAfterDelay(65, () -> {
                                        helper.assertTrue(pad.dronesCharging() == 1 && !saysShort(empty), "an empty pad whose drone another pad charges says " + empty.goggleLines());
                                        level.setBlock(at.above(), Blocks.AIR.defaultBlockState(), 3);
                                        level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
                                        clear(level, pos);
                                        helper.succeed();
                                    });
                                });
                            });
                        });
                    });
                });
            });
        });
    }

    /** Low, a drone leaves its job for a pad with power, stops in its reach and charges, then takes the job up where it left off, cargo and all. */
    @GameTest(template = "empty", timeoutTicks = 500)
    public static void aLowDroneGoesToAPadAndBackToItsJob(GameTestHelper helper) {
        BlockPos pos = new BlockPos(92_888, Y, Z);
        TestAreas.inEntityTickingArea(helper, pos, 7, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            clear(level, pos);
            BlockPos source = pos.offset(6, 0, 6);
            BlockPos destination = pos.offset(-6, 0, 6);
            chest(level, source).setItem(0, new ItemStack(Items.COBBLESTONE, 64));
            chest(level, destination);
            BlockPos at = pos.offset(-7, 0, -7);
            level.setBlock(at, ModBlocks.CHARGING_PAD.get().defaultBlockState(), 3);
            ChargingPadBlockEntity pad = (ChargingPadBlockEntity) level.getBlockEntity(at);
            pad.energy().receiveEnergy(pad.energyCapacity(), false);
            HelperDrone drone = HelperDrone.spawn(level, Vec3.atCenterOf(source.above(2)), new HelperLinks(Optional.of(source), Optional.of(destination)), null);
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(!drone.carried().isEmpty(), "the drone never loaded"))
                    // Low enough to fly slowly, so it still has its load when it next looks at its battery.
                    .thenExecute(() -> drone.setBattery(0.03f))
                    .thenWaitUntil(() -> helper.assertTrue(drone.goingHome(), "a low drone stayed at its job"))
                    .thenExecute(() -> helper.assertTrue(drone.mark() == com.voidreclaimer.helper.HelperStatus.GOING_HOME, "mark on the way: " + drone.mark()))
                    .thenWaitUntil(() -> helper.assertTrue(drone.status().getContents() instanceof TranslatableContents says && says.getKey().endsWith(".charging"), "the drone never reached the pad: " + drone.status().getContents()))
                    .thenWaitUntil(() -> helper.assertTrue(drone.mark() == com.voidreclaimer.helper.HelperStatus.CHARGING, "mark at the pad: " + drone.mark()))
                    .thenExecute(() -> helper.assertTrue(!drone.carried().isEmpty(), "the drone lost its cargo on the way"))
                    .thenWaitUntil(() -> helper.assertTrue(pad.dronesCharging() == 1 && drone.battery() > 0.04f, "the pad is not charging the drone: " + drone.battery()))
                    .thenExecute(() -> drone.setBattery(0.95f))
                    .thenWaitUntil(() -> helper.assertTrue(!drone.goingHome(), "a charged drone stayed at the pad"))
                    .thenWaitUntil(() -> helper.assertTrue(level.getBlockEntity(destination) instanceof Container chest && !chest.isEmpty(), "the drone never finished its job"))
                    .thenExecute(() -> {
                        level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
                        clear(level, pos);
                    })
                    .thenSucceed();
        });
    }

    /** With nowhere to charge, or at a place that goes away, a low drone just keeps working, and slower as ever. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aLowDroneWithNowhereToGoKeepsWorking(GameTestHelper helper) {
        // Further from any other test's pad than a drone looks.
        BlockPos pos = new BlockPos(93_288, Y, Z);
        TestAreas.inEntityTickingArea(helper, pos, 7, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            clear(level, pos);
            BlockPos at = pos.offset(-7, 0, -7);
            level.setBlock(at, ModBlocks.CHARGING_PAD.get().defaultBlockState(), 3);
            HelperDrone drone = HelperDrone.spawn(level, Vec3.atCenterOf(pos), HelperLinks.EMPTY, null);
            drone.setBattery(0.1f);
            helper.runAfterDelay(50, () -> {
                helper.assertTrue(!drone.goingHome(), "a drone went to a pad with no power");
                ChargingPadBlockEntity pad = (ChargingPadBlockEntity) level.getBlockEntity(at);
                pad.energy().receiveEnergy(pad.energyCapacity(), false);
                helper.startSequence()
                        .thenWaitUntil(() -> helper.assertTrue(drone.goingHome(), "a low drone did not go to a pad with power"))
                        .thenExecute(() -> level.setBlock(at, Blocks.AIR.defaultBlockState(), 3))
                        .thenWaitUntil(() -> helper.assertTrue(!drone.goingHome(), "a drone is still going to a pad that was broken"))
                        .thenExecute(() -> clear(level, pos))
                        .thenSucceed();
            });
        });
    }

    /**
     * A Station Anchor charges a drone too, at its share of a Station Core's rate (station.anchorDroneChargeShare): the same drone in the
     * same dark box gains that share of what a Core gives it over the same time.
     */
    @GameTest(template = "empty", timeoutTicks = 500)
    public static void anAnchorChargesADroneAtItsShareOfACores(GameTestHelper helper) {
        BlockPos pos = new BlockPos(94_696, Y, Z);
        TestAreas.inEntityTickingArea(helper, pos, 7, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            clear(level, pos);
            darkBox(level, pos);
            // The light engine works in its own time.
            helper.runAfterDelay(20, () -> {
                HelperDrone drone = HelperDrone.spawn(level, Vec3.atCenterOf(pos.above()), HelperLinks.EMPTY, null);
                drone.setBattery(0.2f);
                helper.assertTrue(EnergyTicker.sunExposure(drone, drone.position()) == 0f, "the box is not dark");
                level.setBlock(pos, ModBlocks.STATION_ANCHOR.get().defaultBlockState(), 3);
                // Two seconds for the station list and the drone's next look, then five of steady charging to measure.
                helper.runAfterDelay(40, () -> {
                    drone.setBattery(0.2f);
                    helper.runAfterDelay(100, () -> {
                        float atAnchor = drone.battery() - 0.2f;
                        level.setBlock(pos, ModBlocks.STATION_CORE.get().defaultBlockState(), 3);
                        helper.runAfterDelay(40, () -> {
                            drone.setBattery(0.2f);
                            helper.runAfterDelay(100, () -> {
                                float atCore = drone.battery() - 0.2f;
                                double share = com.voidreclaimer.Config.ANCHOR_DRONE_CHARGE_SHARE.get();
                                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                                clear(level, pos);
                                helper.assertTrue(atCore > 0.05f && atCore < 0.8f, "a drone at a Core gained " + atCore + " in five seconds");
                                helper.assertTrue(atAnchor > 0f && Math.abs(atAnchor / atCore - share) < 0.1,
                                        "a drone at an Anchor gained " + atAnchor + ", at a Core " + atCore + ": not the share of " + share);
                                helper.succeed();
                            });
                        });
                    });
                });
            });
        });
    }

    /** A Station Core is a place to charge too, and a low drone already in its reach stops work there until it is charged. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aLowDroneStopsAtAStationCore(GameTestHelper helper) {
        BlockPos pos = new BlockPos(94_504, Y, Z);
        TestAreas.inEntityTickingArea(helper, pos, 7, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            clear(level, pos);
            level.setBlock(pos.below(3), ModBlocks.STATION_CORE.get().defaultBlockState(), 3);
            HelperDrone drone = HelperDrone.spawn(level, Vec3.atCenterOf(pos), HelperLinks.EMPTY, null);
            drone.setBattery(0.1f);
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(drone.goingHome(), "a low drone did not stop at a Station Core"))
                    .thenExecute(() -> drone.setBattery(0.95f))
                    .thenWaitUntil(() -> helper.assertTrue(!drone.goingHome(), "a charged drone did not go back to work"))
                    .thenExecute(() -> {
                        level.setBlock(pos.below(3), Blocks.AIR.defaultBlockState(), 3);
                        clear(level, pos);
                    })
                    .thenSucceed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aFlatMinerDigsSlowly(GameTestHelper helper) {
        BlockPos pos = new BlockPos(92_296, Y, Z);
        TestAreas.inEntityTickingArea(helper, pos, 7, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            clear(level, pos);
            level.setBlock(pos, ModBlocks.ASTEROID_SILICATE.get().defaultBlockState(), 3);
            BlockPos chestPos = pos.west(5);
            chest(level, chestPos);
            HelperDrone drone = HelperDrone.spawn(level, Vec3.atCenterOf(pos.above()),
                    new HelperLinks(Optional.empty(), Optional.of(chestPos), Optional.of(pos)), null);
            drone.setBattery(0f);
            // 40 dig ticks at full power, 160 flat: at 80 ticks a full battery would have long finished.
            helper.runAfterDelay(80, () -> {
                helper.assertTrue(!level.getBlockState(pos).isAir(), "a flat miner dug at full speed");
                helper.startSequence()
                        .thenWaitUntil(() -> helper.assertTrue(level.getBlockState(pos).isAir(), "the flat miner never finished: " + drone.minePhase()))
                        .thenExecute(() -> clear(level, pos))
                        .thenSucceed();
            });
        });
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aDroneFromASaveWithNoBatteryLoadsFullAndWorks(GameTestHelper helper) {
        BlockPos pos = new BlockPos(92_408, Y, Z);
        TestAreas.inEntityTickingArea(helper, pos, 7, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            clear(level, pos);
            BlockPos a = pos.west(4), b = pos.east(4);
            chest(level, a).setItem(0, new ItemStack(Items.STONE, 5));
            chest(level, b);
            HelperDrone written = HelperDrone.spawn(level, Vec3.atCenterOf(a.above()), new HelperLinks(Optional.of(a), Optional.of(b)), null);
            CompoundTag tag = written.saveWithoutId(new CompoundTag());
            written.discard();
            helper.assertTrue(tag.contains("battery"), "the battery is not saved");
            // What this version's save looked like before: no battery, and the dig count as a whole number.
            tag.remove("battery");
            tag.remove("UUID");
            tag.putInt("dug", 7);
            HelperDrone old = new HelperDrone(ModEntities.HELPER_DRONE.get(), level);
            old.load(tag);
            level.addFreshEntity(old);
            helper.assertTrue(old.battery() == 1f, "an old drone's battery: " + old.battery());
            helper.assertTrue(old.saveWithoutId(new CompoundTag()).getFloat("dug") == 7f, "the old dig count is lost");
            helper.runAfterDelay(80, () -> {
                int delivered = ((Container) level.getBlockEntity(b)).countItem(Items.STONE);
                helper.assertTrue(delivered == 5, "an old drone delivered " + delivered);
                clear(level, pos);
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void theItemKeepsTheBatteryAndAFullDroneKeepsPlainItems(GameTestHelper helper) {
        BlockPos pos = new BlockPos(92_504, Y, Z);
        TestAreas.inEntityTickingArea(helper, pos, 7, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            clear(level, pos);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
            HelperDrone drone = HelperDrone.spawn(level, Vec3.atCenterOf(pos.east(1)), HelperLinks.EMPTY, player.getUUID());
            helper.assertTrue(!drone.toItem().has(ModDataComponents.HELPER_BATTERY.get()), "a full drone's item carries a battery component");
            drone.setBattery(0.3f);
            ItemStack item = drone.toItem();
            drone.discard();
            helper.assertTrue(HelperDroneItem.battery(item) == 0.3f, "the item's battery: " + HelperDroneItem.battery(item));
            helper.assertTrue(HelperDroneItem.battery(new ItemStack(ModItems.HELPER_DRONE.get())) == 1f, "a new item is not full");
            player.setItemInHand(InteractionHand.MAIN_HAND, item);
            item.use(level, player, InteractionHand.MAIN_HAND);
            var released = level.getEntitiesOfClass(HelperDrone.class, new AABB(pos).inflate(8));
            helper.assertTrue(released.size() == 1, "released drones: " + released.size());
            helper.assertTrue(released.get(0).battery() == 0.3f, "the released drone's battery: " + released.get(0).battery());
            player.discard();
            clear(level, pos);
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void anAddonCanChargeADroneThroughTheEvent(GameTestHelper helper) {
        BlockPos pos = new BlockPos(92_600, Y, Z);
        TestAreas.inEntityTickingArea(helper, pos, 7, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            clear(level, pos);
            darkBox(level, pos);
            helper.runAfterDelay(20, () -> {
                HelperDrone charged = HelperDrone.spawn(level, Vec3.atCenterOf(pos.above()), HelperLinks.EMPTY, null);
                HelperDrone plain = HelperDrone.spawn(level, Vec3.atCenterOf(pos.below()), HelperLinks.EMPTY, null);
                charged.addTag(TestEventListeners.CHARGED_DRONE);
                charged.setBattery(0f);
                plain.setBattery(0f);
                helper.runAfterDelay(50, () -> {
                    helper.assertTrue(charged.battery() > 0.5f, "the listener's charge: " + charged.battery());
                    helper.assertTrue(plain.battery() == 0f, "a drone without the tag gained " + plain.battery());
                    clear(level, pos);
                    helper.succeed();
                });
            });
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void theStatusKeepsItsPhaseAndAddsTheBattery(GameTestHelper helper) {
        BlockPos pos = new BlockPos(92_696, Y, Z);
        TestAreas.inEntityTickingArea(helper, pos, 7, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            clear(level, pos);
            HelperDrone drone = HelperDrone.spawn(level, Vec3.atCenterOf(pos), HelperLinks.EMPTY, null);
            drone.setBattery(0.42f);
            var status = drone.status();
            helper.assertTrue(((TranslatableContents) status.getContents()).getKey().endsWith(".status.idle"), "status: " + status.getContents());
            boolean battery = status.getSiblings().stream().anyMatch(part -> part.getContents() instanceof TranslatableContents key
                    && key.getKey().endsWith(".helper.battery") && "42".equals(String.valueOf(key.getArgs()[0])));
            helper.assertTrue(battery, "no battery in the status: " + status.getSiblings());
            clear(level, pos);
            helper.succeed();
        });
    }
}
