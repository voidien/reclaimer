package com.voidreclaimer.gametest.ships;

import com.voidreclaimer.api.event.ShipCrashEvent;
import com.voidreclaimer.api.event.ShipJumpEvent;
import com.voidreclaimer.debug.ShipSpeed;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.ship.HelmBlock;
import com.voidreclaimer.ship.HelmBlockEntity;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.ship.identity.ShipRegistry;
import com.voidreclaimer.ship.identity.VesselRegister;
import com.voidreclaimer.ship.motion.ShipResume;
import com.voidreclaimer.station.DockingClampBlockEntity.Status;
import com.voidreclaimer.station.StationAssembly;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.BoundingBox3i;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import dev.simulated_team.simulated.util.SimAssemblyHelper;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** A vessel's number, name and log ({@code ship/identity}) on real ships: given once it has a Helm, and kept while its Sable id changes. */
@GameTestHolder(AeronauticsGameTests.NAMESPACE)
@PrefixGameTestTemplate(false)
public final class ShipRegistryGameTests {
    /** Longer than a Helm waits between two looks at its vessel. */
    private static final int LOOK = 25;
    private static final BlockPos RESTARTED = new BlockPos(1_833_000, 200, 3_000);

    private ShipRegistryGameTests() {}

    /** A bar of three stones at {@code pos} put together as a ship, with a Helm on its middle or none. */
    static ServerSubLevel ship(GameTestHelper helper, ServerLevel level, BlockPos pos, boolean helm) {
        List<BlockPos> blocks = new ArrayList<>(List.of(pos.north(), pos, pos.south()));
        blocks.forEach(at -> level.setBlockAndUpdate(at, Blocks.STONE.defaultBlockState()));
        if (helm) {
            level.setBlockAndUpdate(pos.above(), ModBlocks.HELM.get().defaultBlockState().setValue(HelmBlock.FACING, Direction.SOUTH));
            blocks.add(pos.above());
            blocks.add(pos.above(2));
        }
        ServerSubLevel ship = SubLevelAssemblyHelper.assembleBlocks(level, pos, blocks, new BoundingBox3i(pos.north(), pos.south().above(2)));
        helper.assertTrue(ship != null, "no ship at " + pos.toShortString());
        return ship;
    }

    static VesselRegister.Entry entry(GameTestHelper helper, ServerLevel level, ServerSubLevel ship) {
        VesselRegister.Entry entry = ShipRegistry.of(level, ship);
        helper.assertTrue(entry != null, "a vessel with a Helm is not in the register");
        return entry;
    }

    @Nullable
    static HelmBlockEntity helmOf(ServerLevel level, ServerSubLevel ship) {
        return Ships.entitiesOf(level, ship).stream().filter(HelmBlockEntity.class::isInstance).map(HelmBlockEntity.class::cast).findFirst().orElse(null);
    }

    static void remove(ServerLevel level, ServerSubLevel... ships) {
        for (ServerSubLevel ship : ships) {
            if (ship != null && !ship.isRemoved()) {
                SubLevelContainer.getContainer(level).removeSubLevel(ship, SubLevelRemovalReason.REMOVED);
            }
        }
    }

    /** Two new vessels with a Helm get a number and a name each, no two the same, and one without a Helm gets neither. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aNewVesselWithAHelmIsNumberedAndNamed(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_831_000, 200, 3_000);
        ServerLevel level = TestPlayers.deepSpace(helper);
        TestAreas.inLoadedArea(helper, pos, 8, () -> {
            ServerSubLevel one = ship(helper, level, pos, true);
            ServerSubLevel two = ship(helper, level, pos.east(4), true);
            ServerSubLevel bare = ship(helper, level, pos.west(4), false);
            helper.runAfterDelay(LOOK, () -> {
                VesselRegister.Entry first = entry(helper, level, one);
                VesselRegister.Entry second = entry(helper, level, two);
                boolean none = ShipRegistry.of(level, bare) == null && (bare.getName() == null || bare.getName().isEmpty());
                String names = one.getName() + " and " + two.getName();
                boolean known = ShipResume.known(level).containsAll(List.of(one.getUniqueId(), bare.getUniqueId()));
                remove(level, one, two, bare);
                helper.assertTrue(first.number() != second.number(), "both are " + first.registry());
                helper.assertTrue(!first.name().isEmpty() && names.equals(first.name() + " and " + second.name()) && !first.name().equals(second.name()),
                        "named " + names + ", in the register " + first.name() + " and " + second.name());
                helper.assertTrue(none, "a vessel with no Helm was registered, or named " + bare.getName());
                helper.assertTrue(known, "the first start would not know these vessels as ones from before");
                helper.succeed();
            });
        });
    }

    /**
     * {@code debug vessels} lists a plate that carries another number than its ship's, by both, until the plate has looked; a new one that
     * carries none is listed so too, and the ship's Helm, which is right, never.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void theVesselListNamesAPlateWithAnotherShipsNumber(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_867_500, 200, 3_000);
        TestAreas.inLoadedArea(helper, pos, 3, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            ServerSubLevel ship = ship(helper, space, pos, true);
            String id = ship.getUniqueId().toString().substring(0, 8);
            helper.startSequence().thenExecuteAfter(LOOK, () -> {
                String own = entry(helper, space, ship).registry();
                BlockPos at = helmOf(space, ship).getBlockPos().above(2);
                space.setBlockAndUpdate(at, ModBlocks.REGISTRY_PLATE.get().defaultBlockState());
                List<String> none = about(space, id);
                net.minecraft.nbt.CompoundTag tag = new net.minecraft.nbt.CompoundTag();
                tag.putInt("vessel_number", 987_654);
                space.getBlockEntity(at).loadWithComponents(tag, space.registryAccess());
                List<String> other = about(space, id);
                helper.assertTrue(none.size() == 1 && none.getFirst().contains("registry_plate at ") && none.getFirst().endsWith("carries no number, but its ship " + id + " is " + own),
                        "a new plate reads " + none);
                helper.assertTrue(other.size() == 1 && other.getFirst().contains("carries " + VesselRegister.registry(987_654) + ", but its ship " + id + " is " + own),
                        "a plate with another's number reads " + other);
            }).thenExecuteAfter(LOOK, () -> {
                List<String> after = about(space, id);
                remove(space, ship);
                helper.assertTrue(after.isEmpty(), "once it has looked it still reads " + after);
            }).thenSucceed();
        });
    }

    private static List<String> about(ServerLevel level, String ship) {
        return com.voidreclaimer.debug.VesselsReadout.lines(level.getServer()).stream().filter(line -> line.contains("but its ship " + ship)).toList();
    }

    /** A loose rock or a wreck is known to the game by the id it has for a name: with a Helm on it, it keeps that and gets no number. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aLooseRockWithAHelmKeepsItsOwnName(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_831_400, 200, 3_000);
        ServerLevel level = TestPlayers.deepSpace(helper);
        TestAreas.inLoadedArea(helper, pos, 8, () -> {
            ServerSubLevel rock = ship(helper, level, pos, true);
            rock.setName(com.voidreclaimer.asteroid.Fracture.PIECE_NAME);
            ServerSubLevel vessel = ship(helper, level, pos.east(4), true);
            helper.runAfterDelay(LOOK, () -> {
                entry(helper, level, vessel);
                boolean listed = ShipRegistry.of(level.getServer()).of(rock.getUniqueId()) != null;
                String name = rock.getName();
                remove(level, rock, vessel);
                helper.assertTrue(!listed && com.voidreclaimer.asteroid.Fracture.PIECE_NAME.equals(name), "a rock was registered: " + listed + ", and is called " + name);
                helper.succeed();
            });
        });
    }

    /** One from before the register, with no name, is numbered and stays unnamed, until it is given one. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aVesselFromBeforeStaysUnnamed(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_831_100, 200, 3_000);
        ServerLevel level = TestPlayers.deepSpace(helper);
        TestAreas.inLoadedArea(helper, pos, 8, () -> {
            ServerSubLevel ship = ship(helper, level, pos, true);
            ShipRegistry.of(level.getServer()).staysUnnamed(ship.getUniqueId());
            helper.startSequence().thenExecuteAfter(LOOK, () -> {
                VesselRegister.Entry entry = entry(helper, level, ship);
                helper.assertTrue(entry.name().isEmpty() && (ship.getName() == null || ship.getName().isEmpty()), "it was named " + entry.name());
                helper.assertTrue(helmOf(level, ship).renameVessel("Old Friend"), "it could not be named");
            }).thenExecuteAfter(LOOK, () -> {
                String name = ship.getName();
                remove(level, ship);
                helper.assertTrue("Old Friend".equals(name), "given a name, it is called " + name);
            }).thenSucceed();
        });
    }

    /** Docked, its Sable id ends; let go it comes back under another. Renamed at its Helm meanwhile, it leaves with the new name. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aVesselKeepsItsNumberThroughADock(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_832_000, 200, 3_000);
        TestAreas.inLoadedArea(helper, pos, 8, () -> {
            DockRig rig = new DockRig(helper, pos);
            ServerLevel level = rig.space;
            ServerSubLevel before = rig.ship(rig.freighter);
            level.setBlockAndUpdate(rig.the(rig.freighter, Blocks.BARREL).above(), ModBlocks.HELM.get().defaultBlockState());
            int[] number = new int[1];
            helper.startSequence().thenExecuteAfter(LOOK, () -> {
                number[0] = entry(helper, level, before).number();
                helper.assertTrue(rig.clamp(rig.station, true).dock() == Status.DOCKED, "it did not dock");
            }).thenExecuteAfter(LOOK, () -> {
                ServerSubLevel station = rig.ship(rig.station);
                helper.assertTrue(ShipRegistry.of(level, station) == null && rig.station.equals(station.getName()), "the station was taken for the vessel: " + station.getName());
                HelmBlockEntity helm = helmOf(level, station);
                helper.assertTrue(helm.vesselEntry() != null && helm.vesselEntry().number() == number[0], "docked, its Helm lost its number");
                helper.assertTrue(helm.renameVessel("Test Homespun"), "it could not be renamed docked");
                helper.assertTrue("Test Homespun".equals(rig.clamp(rig.station, true).dockedName()), "its clamp still calls it " + rig.clamp(rig.station, true).dockedName());
                helper.assertTrue(rig.clamp(rig.station, true).release() == Status.RELEASED, "it was not let go");
            }).thenExecuteAfter(LOOK, () -> {
                ServerSubLevel after = rig.ship("Test Homespun");
                VesselRegister.Entry entry = entry(helper, level, after);
                boolean another = !after.getUniqueId().equals(before.getUniqueId());
                remove(level, after);
                rig.remove();
                helper.assertTrue(another, "its Sable id never changed, so this proves nothing");
                helper.assertTrue(entry.number() == number[0] && entry.name().equals("Test Homespun"), "let go it is " + entry.registry() + " " + entry.name());
            }).thenSucceed();
        });
    }

    /** Set down as blocks and put together again, it is the vessel it was. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aVesselSetDownAndPutTogetherAgainIsTheSame(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_831_200, 200, 3_000);
        ServerLevel level = TestPlayers.deepSpace(helper);
        TestAreas.inLoadedArea(helper, pos, 8, () -> {
            ServerSubLevel ship = ship(helper, level, pos, true);
            String[] was = new String[2];
            helper.startSequence().thenExecuteAfter(LOOK, () -> {
                was[0] = entry(helper, level, ship).registry() + entry(helper, level, ship).name();
                BlockPos helm = helmOf(level, ship).getBlockPos();
                SimAssemblyHelper.disassembleSubLevel(level, ship, helm, pos.above(), Rotation.NONE, true);
            }).thenExecuteAfter(LOOK, () -> {
                helper.assertTrue(level.getBlockState(pos.above()).is(ModBlocks.HELM.get()), "it was not set down");
                List<BlockPos> blocks = List.of(pos.north(), pos, pos.south(), pos.above(), pos.above(2));
                SubLevelAssemblyHelper.assembleBlocks(level, pos, blocks, new BoundingBox3i(pos.north(), pos.south().above(2))).setName(null);
            }).thenExecuteAfter(LOOK, () -> {
                ServerSubLevel again = nearest(level, pos);
                VesselRegister.Entry entry = entry(helper, level, again);
                String now = entry.registry() + again.getName();
                remove(level, again);
                helper.assertTrue(now.equals(was[0]), "it was " + was[0] + " and is " + now);
            }).thenSucceed();
        });
    }

    /**
     * A block carrying the number of a vessel that is put away, as one of two halves of it or a copy in Creative does, does not take it: the vessel
     * comes back to its own number and log (the review of ship identity).
     */
    @GameTest(template = "empty", timeoutTicks = 900, batch = "vessel_number_away")
    public static void aVesselPutAwayKeepsItsNumber(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_858_000, 200, 3_000);
        ServerLevel level = TestPlayers.deepSpace(helper);
        TestAreas.inLoadedArea(helper, pos, 8, () -> {
            ServerSubLevel ship = ship(helper, level, pos, true);
            VesselRegister register = ShipRegistry.of(level.getServer());
            int[] number = new int[2];
            var steps = helper.startSequence().thenExecuteAfter(LOOK, () -> number[0] = entry(helper, level, ship).number());
            com.voidreclaimer.gametest.VesselReloads.away(helper, steps, level, () -> ship, () -> {
                // Another vessel, far enough off to stay loaded, with a block on it that carries that number.
                BlockPos far = pos.east(400);
                level.setChunkForced(far.getX() >> 4, far.getZ() >> 4, true);
                level.getChunk(far);
                ServerSubLevel other = ship(helper, level, far, false);
                number[1] = ShipRegistry.claim(level, other, number[0]).number();
                remove(level, other);
                level.setChunkForced(far.getX() >> 4, far.getZ() >> 4, false);
            });
            steps.thenWaitUntil(() -> helper.assertTrue(com.voidreclaimer.gametest.VesselReloads.loaded(level, ship.getUniqueId()) != null, "the vessel has not come back"))
                    .thenExecuteAfter(LOOK, () -> {
                        ServerSubLevel back = com.voidreclaimer.gametest.VesselReloads.loaded(level, ship.getUniqueId());
                        VesselRegister.Entry mine = register.of(back.getUniqueId());
                        remove(level, back);
                        helper.assertTrue(number[1] != number[0], "a vessel put away lost its number " + number[0] + " to another");
                        helper.assertTrue(mine != null && mine.number() == number[0], "back, it is " + (mine == null ? "in no register" : mine.registry()) + ", not " + number[0]);
                    }).thenSucceed();
        });
    }

    /** A later start forgets an unnamed ship from before the register once it is gone, and keeps one that is still about. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aLaterStartForgetsTheUnnamedThatAreGone(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_859_200, 200, 3_000);
        ServerLevel level = TestPlayers.deepSpace(helper);
        TestAreas.inLoadedArea(helper, pos, 8, () -> {
            ServerSubLevel ship = ship(helper, level, pos, false);
            java.util.UUID gone = java.util.UUID.randomUUID();
            helper.runAfterDelay(LOOK, () -> {
                VesselRegister register = new VesselRegister();
                register.staysUnnamed(ship.getUniqueId());
                register.staysUnnamed(gone);
                ShipRegistry.forgetGone(level.getServer(), register);
                boolean kept = register.isFromBefore(ship.getUniqueId()), left = register.isFromBefore(gone);
                remove(level, ship);
                helper.assertTrue(kept && !left, "one still about is kept: " + kept + ", one gone is too: " + left);
                helper.succeed();
            });
        });
    }

    /** The first start with a register notes every ship the world has, and it is the server's start that does it. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void theFirstStartKeepsWhatIsThereUnnamed(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_858_800, 200, 3_000);
        ServerLevel level = TestPlayers.deepSpace(helper);
        TestAreas.inLoadedArea(helper, pos, 8, () -> {
            ServerSubLevel ship = ship(helper, level, pos, false);
            helper.runAfterDelay(LOOK, () -> {
                VesselRegister fresh = new VesselRegister();
                ShipRegistry.keepUnnamed(level.getServer(), fresh);
                boolean noted = fresh.isFromBefore(ship.getUniqueId());
                remove(level, ship);
                boolean heard = java.util.Arrays.stream(ShipRegistry.class.getDeclaredMethods())
                        .anyMatch(method -> method.isAnnotationPresent(net.neoforged.bus.api.SubscribeEvent.class)
                                && method.getParameterTypes()[0] == net.neoforged.neoforge.event.server.ServerStartedEvent.class);
                helper.assertTrue(noted && heard, "a ship the world has is noted: " + noted + ", at the server's start: " + heard);
                helper.succeed();
            });
        });
    }

    static ServerSubLevel nearest(ServerLevel level, BlockPos pos) {
        ServerSubLevel best = null;
        double least = 16;
        for (ServerSubLevel ship : SubLevelContainer.getContainer(level).getAllSubLevels()) {
            var at = ship.logicalPose().position();
            double away = Vec3.atCenterOf(pos).distanceTo(new Vec3(at.x, at.y, at.z));
            if (!ship.isRemoved() && away < least) {
                least = away;
                best = ship;
            }
        }
        return best;
    }

    /** The log counts what the vessel flies, its jumps, and a crash once however many blocks it broke. At rest it counts nothing. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aVesselsLogCountsItsWayJumpsAndCrashes(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_831_300, 200, 3_000);
        ServerLevel level = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, level, pos, 2, () -> {
            ServerSubLevel ship = ship(helper, level, pos, true);
            UUID id = ship.getUniqueId();
            double[] flown = new double[1];
            helper.startSequence().thenExecuteAfter(2 * LOOK, () -> {
                flown[0] = entry(helper, level, ship).distance();
                BlockPos stone = StationAssembly.blocksOf(level, ship).stream().filter(at -> level.getBlockState(at).is(Blocks.STONE)).findFirst().orElseThrow();
                NeoForge.EVENT_BUS.post(new ShipCrashEvent(level, stone, 20, 1, false));
                NeoForge.EVENT_BUS.post(new ShipCrashEvent(level, stone, 20, 1, false));
                NeoForge.EVENT_BUS.post(new ShipJumpEvent.Post(level, UUID.randomUUID(), null, Vec3.ZERO, Vec3.ZERO, "", 0, 0, List.of(id)));
                ShipSpeed.set(ship, new Vec3(0, 0, 2));
            }).thenExecuteAfter(60, () -> {
                VesselRegister.Entry entry = entry(helper, level, ship);
                String log = entry.distance() + " b, " + entry.jumps() + " jumps, " + entry.crashes() + " crashes";
                remove(level, ship);
                helper.assertTrue(flown[0] == 0, "at rest it flew " + flown[0]);
                helper.assertTrue(entry.distance() > 3 && entry.distance() < 8 && entry.jumps() == 1 && entry.crashes() == 1,
                        "three seconds at 2 blocks a second, a jump and a crash of two blocks read " + log);
            }).thenSucceed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aVesselsNameAndLogOutliveARestartBeforeRestart(GameTestHelper helper) {
        ServerLevel level = TestPlayers.deepSpace(helper);
        TestAreas.inLoadedArea(helper, RESTARTED, 3, () -> {
            ServerSubLevel ship = ship(helper, level, RESTARTED, true);
            helper.startSequence().thenExecuteAfter(LOOK, () -> {
                VesselRegister.Entry entry = entry(helper, level, ship);
                helper.assertTrue(helmOf(level, ship).renameVessel("Second Wind Too"), "it could not be named");
                ShipRegistry.of(level.getServer()).moved(entry, 1234.5);
                ShipRegistry.of(level.getServer()).jumped(entry);
            }).thenIdle(LOOK).thenSucceed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aVesselsNameAndLogOutliveARestartAfterRestart(GameTestHelper helper) {
        ServerLevel level = TestPlayers.deepSpace(helper);
        TestAreas.inLoadedArea(helper, RESTARTED, 3, () -> helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(StationGameTests.shipNamed(level, "Second Wind Too") != null, "the vessel is not back"))
                .thenExecuteAfter(LOOK, () -> {
                    ServerSubLevel ship = StationGameTests.shipNamed(level, "Second Wind Too");
                    VesselRegister.Entry entry = entry(helper, level, ship);
                    int carried = helmOf(level, ship).vesselEntry() == null ? 0 : helmOf(level, ship).vesselEntry().number();
                    long same = ShipRegistry.of(level.getServer()).all().stream().filter(one -> one.name().equals("Second Wind Too")).count();
                    remove(level, ship);
                    helper.assertTrue(entry.distance() == 1234.5 && entry.jumps() == 1 && carried == entry.number() && same == 1,
                            "back as " + entry.registry() + " with " + entry.distance() + " b and " + entry.jumps() + " jumps, its Helm says " + carried + ", " + same + " by that name");
                }).thenSucceed());
    }
}
