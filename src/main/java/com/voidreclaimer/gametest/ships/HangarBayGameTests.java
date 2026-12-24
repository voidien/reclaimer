package com.voidreclaimer.gametest.ships;

import com.voidreclaimer.debug.ShipSpeed;
import com.voidreclaimer.gametest.PlotTicks;
import com.voidreclaimer.gametest.RestartTests;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.cc.CCPeripheralGameTests;
import com.voidreclaimer.link.ShipWrites;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.ship.HelmBlockEntity;
import com.voidreclaimer.ship.HelmSeat;
import com.voidreclaimer.ship.PilotInput;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.ship.identity.ShipRegistry;
import com.voidreclaimer.ship.identity.VesselRegister;
import com.voidreclaimer.station.DockingClampBlock;
import com.voidreclaimer.station.DockingClampBlockEntity;
import com.voidreclaimer.station.HangarCradleBlockEntity;
import com.voidreclaimer.station.HangarRules.Status;
import com.voidreclaimer.station.StationAnchorBlockEntity;
import com.voidreclaimer.station.StationAssembly;
import dev.simulated_team.simulated.content.blocks.rope.RopeStrandHolderBlockEntity;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestSequence;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The Hangar Cradle: what a pad draws in and parks, what it turns away, and how it lets a ship go ({@code station/HangarCradleBlockEntity}). */
@GameTestHolder(AeronauticsGameTests.NAMESPACE)
@PrefixGameTestTemplate(false)
public final class HangarBayGameTests {
    /** Longer than a pad waits between two looks, and than its three looks before it tells a pilot no. */
    private static final int LOOK = 10, TOLD = 20;
    /** Longer than a ship may take from a pad's reach to its berth. */
    private static final int IN = 200;
    private static final PilotInput FORWARD = PilotInput.of(true, false, false, false, false, false, false, false, false, false, false, false);

    private HangarBayGameTests() {}

    /** Builds a hangar at {@code pos} and runs {@code steps} on it once its pad ticks; the ships are gone at the end of a test that passes. */
    private static void hangar(GameTestHelper helper, BlockPos pos, Consumer<Bay> steps) {
        hangar(helper, pos, false, Direction.UP, HangarRig.WIDE, steps);
    }

    private static void hangar(GameTestHelper helper, BlockPos pos, boolean station, Direction facing, int wide, Consumer<Bay> steps) {
        TestAreas.inEntityTickingArea(helper, pos, 1, () -> {
            HangarRig rig = new HangarRig(helper, pos, station, facing, wide);
            PlotTicks.whenAboardTicks(helper, () -> rig.ship(rig.carrier), LOOK, () -> {
                Bay bay = new Bay(helper, rig, helper.startSequence());
                steps.accept(bay);
                bay.then.thenExecute(rig::remove).thenSucceed();
            });
        });
    }

    /** A hangar, and the steps of its test. */
    private record Bay(GameTestHelper helper, HangarRig rig, GameTestSequence then) {
        /** Waits until the shuttle is parked, and has the pad say so. */
        Bay parked() {
            then.thenWaitUntil(() -> helper.assertTrue(!rig.flies(rig.shuttle), "not parked: " + rig.how()))
                    .thenExecute(() -> {
                        rig.assertStatus(Status.PARKED);
                        rig.assertOnThePad();
                        rig.assertLoad(rig.carrier);
                        helper.assertTrue(rig.cradles().stream().allMatch(HangarCradleBlockEntity::isParked) && rig.cradle().shipName().equals(rig.shuttle),
                                "a cradle does not know of " + rig.shuttle + ", but names " + rig.cradle().shipName());
                    });
            return this;
        }

        /** Waits a look and more, and has the pad be {@code status} with the shuttle still a ship. */
        Bay turnedAway(Status status) {
            then.thenExecuteAfter(LOOK, () -> {
                rig.assertStatus(status);
                helper.assertTrue(rig.flies(rig.shuttle), "it was parked");
            });
            return this;
        }

        Bay run(Runnable step) {
            then.thenExecute(step);
            return this;
        }

        Bay after(int ticks, Runnable step) {
            then.thenExecuteAfter(ticks, step);
            return this;
        }
    }

    /** Askew, aside and three blocks up, it is turned true, drawn down and held; the comparators tell the three apart. */
    @GameTest(template = "empty", timeoutTicks = 500)
    public static void aSmallShipOverThePadIsDrawnInAndParked(GameTestHelper helper) {
        hangar(helper, new BlockPos(1_860_000, 200, 3_000), bay -> {
            HangarRig rig = bay.rig;
            bay.run(() -> {
                rig.assertStatus(Status.EMPTY);
                helper.assertTrue(rig.signal() == 0, "an empty pad's comparators read " + rig.signal());
                rig.put(3, 0.8, 11, -7, 0);
            }).after(LOOK, () -> {
                rig.assertStatus(Status.DRAWING);
                helper.assertTrue(rig.signal() == 7, "with a ship on its way in they read " + rig.signal());
            }).parked().run(() -> helper.assertTrue(rig.signal() == 15, "with one parked they read " + rig.signal()));
        });
    }

    /** From a ceiling as from a floor. */
    @GameTest(template = "empty", timeoutTicks = 500)
    public static void aPadThatFacesDownDrawsAShipUp(GameTestHelper helper) {
        hangar(helper, new BlockPos(1_860_100, 200, 3_000), false, Direction.DOWN, HangarRig.WIDE, bay -> bay.run(() -> bay.rig.put(2, -0.7, -9, 5, 0)).parked());
    }

    /** A carrier that flies and turns takes a ship that keeps up with it, and goes on as it went. */
    @GameTest(template = "empty", timeoutTicks = 500)
    public static void aCarrierThatFliesAndTurnsTakesAShipAlong(GameTestHelper helper) {
        hangar(helper, new BlockPos(1_860_200, 200, 3_000), bay -> {
            HangarRig rig = bay.rig;
            bay.run(() -> ShipSpeed.set(rig.ship(rig.carrier), new Vec3(1.2, 0.6, -0.8))).after(2, () -> ShipSpeed.spin(rig.ship(rig.carrier), new Vec3(3, 8, 0)))
                    .after(2, () -> rig.put(2.5, 0.6, 8, 5, 0)).after(LOOK, () -> rig.assertStatus(Status.DRAWING)).parked().run(() -> {
                        Vec3 speed = HeldDecks.speedOf(rig.ship(rig.carrier));
                        helper.assertTrue(speed.distanceTo(new Vec3(1.2, 0.6, -0.8)) < 0.6, "the carrier flies on at " + speed);
                        rig.cradle().release();
                    }).after(5, () -> {
                        Vec3 past = rig.past();
                        helper.assertTrue(past.y > 0.8 && past.length() < 1.3, "let go it leaves at " + past + " past the carrier, which goes " + HeldDecks.speedOf(rig.ship(rig.carrier)));
                        helper.assertTrue(rig.helm().matchedVessel() == rig.ship(rig.carrier), "its Helm does not match the carrier's speed, and would brake against it");
                    });
        });
    }

    /**
     * A pad tells its computers and the parked ship's Helm of its own two events, never the clamp's (n1224d-q-hangar-cc). A computer that
     * starts at the Helm's new place is handed the one kept for it, and is not told {@code vr_docked_here} on top.
     */
    @GameTest(template = "empty", timeoutTicks = 500)
    public static void aPadTellsItsOwnEventsAndNotTheClamps(GameTestHelper helper) {
        hangar(helper, new BlockPos(1_860_100, 200, 3_800), bay -> {
            HangarRig rig = bay.rig;
            CCPeripheralGameTests.TestComputer pad = new CCPeripheralGameTests.TestComputer("top"), in = new CCPeripheralGameTests.TestComputer("left"),
                    out = new CCPeripheralGameTests.TestComputer("right");
            bay.run(() -> {
                listen(helper, rig, rig.cradles().getLast().getBlockPos(), pad);
                rig.put(1, 0, 0, 0, 0);
            }).parked().run(() -> {
                assertHeard(helper, pad, "vr_hangar_parked", "top", rig.shuttle);
                listen(helper, rig, rig.helm().getBlockPos(), in);
            }).after(LOOK, () -> {
                assertHeard(helper, in, "vr_hangar_parked", "left", rig.carrier);
                pad.events.clear();
                rig.cradle().release();
            }).after(5, () -> {
                assertHeard(helper, pad, "vr_hangar_left", "top", rig.shuttle);
                listen(helper, rig, rig.helm().getBlockPos(), out);
                assertHeard(helper, out, "vr_hangar_left", "right", rig.carrier);
            });
        });
    }

    private static void listen(GameTestHelper helper, HangarRig rig, BlockPos block, CCPeripheralGameTests.TestComputer computer) {
        try {
            helper.assertTrue(Boolean.TRUE.equals(CCPeripheralGameTests.Lookup.whole(rig.space, block).call(computer, "listen")[0]), computer.name + " does not listen");
        } catch (dan200.computercraft.api.lua.LuaException e) {
            throw new IllegalStateException(e);
        }
    }

    /** That {@code computer} heard {@code event} and nothing else. */
    private static void assertHeard(GameTestHelper helper, CCPeripheralGameTests.TestComputer computer, Object... event) {
        helper.assertTrue(computer.events.size() == 1 && java.util.Arrays.equals(computer.events.getFirst(), event),
                "not " + java.util.Arrays.toString(event) + " alone: " + CCPeripheralGameTests.describe(computer));
    }

    /** Let go, it leaves with a push, whole, and is not taken back while it is over the pad; once it has been away it is. */
    @GameTest(template = "empty", timeoutTicks = 700)
    public static void aShipLetGoIsPushedOffAndNotTakenStraightBack(GameTestHelper helper) {
        hangar(helper, new BlockPos(1_860_300, 200, 3_000), bay -> {
            HangarRig rig = bay.rig;
            bay.run(() -> rig.put(1, 0, 0, 0, 0)).parked().run(() -> {
                helper.assertTrue(rig.cradle().release() == Status.LEAVING, "it was not let go");
                rig.assertLoad(rig.shuttle);
                helper.assertTrue(rig.load(rig.carrier) == 0, "the carrier kept a copy of the load");
                helper.assertTrue(rig.helm().matchedVessel() == null, "let go by a carrier at rest it matches one's speed");
                helper.assertTrue(rig.cradle().release() == Status.EMPTY, "there was a second one to let go");
            }).after(5, () -> {
                Vec3 past = rig.past();
                helper.assertTrue(past.y > 0.8 && past.length() < 1.2, "it leaves at " + past);
                rig.assertStatus(Status.LEAVING);
                // Stopped over the pad, as a pilot who thinks better of it.
                rig.put(2, 0, 0, 0, 0);
            }).after(60, () -> {
                rig.assertStatus(Status.LEAVING);
                helper.assertTrue(rig.flies(rig.shuttle) && rig.off().y > 3, "it was drawn back: " + rig.how());
                rig.put(6, 0, 0, 0, 0);
            }).after(LOOK, () -> {
                rig.assertStatus(Status.EMPTY);
                rig.put(2, 0, 0, 0, 0);
            }).parked();
        });
    }

    /** The pilot keeps the chair, and the vessel its name and number, in and out; a flight key held lets it go, but not the one that brought it. */
    @GameTest(template = "empty", timeoutTicks = 700)
    public static void aPilotStaysSeatedAndAKeyLetsTheShipGo(GameTestHelper helper) {
        hangar(helper, new BlockPos(1_860_400, 200, 3_000), bay -> {
            HangarRig rig = bay.rig;
            ServerPlayer[] pilot = new ServerPlayer[1];
            VesselRegister.Entry[] entry = new VesselRegister.Entry[1];
            bay.then.thenExecuteAfter(25, () -> {
                rig.helm().renameVessel(rig.shuttle);
                entry[0] = ShipRegistry.of(rig.space, rig.ship(rig.shuttle));
                helper.assertTrue(entry[0] != null, "the shuttle is not in the register");
                pilot[0] = seat(helper, rig);
                rig.put(1.5, 0, 0, 0, 0);
            });
            bay.then.thenWaitUntil(() -> helper.assertTrue(!rig.flies(rig.shuttle), "not parked: " + rig.cradle().padStatus()));
            bay.run(() -> press(pilot[0], FORWARD)).after(20, () -> {
                helper.assertTrue(rig.cradle().isParked(), "a key still held from the flight in let it go");
                double driven = HeldDecks.speedOf(rig.ship(rig.carrier)).length();
                helper.assertTrue(driven < 0.05, "the parked ship's Helm flies the carrier, at " + driven);
                press(pilot[0], PilotInput.NONE);
                HelmBlockEntity helm = helmUnder(helper, pilot[0]);
                helper.assertTrue(Ships.shipAt(rig.space, helm.getBlockPos()) == rig.ship(rig.carrier) && helm.pilot() == pilot[0], "the pilot does not sit at the parked Helm");
            }).after(LOOK, () -> press(pilot[0], FORWARD)).after(LOOK, () -> {
                helper.assertTrue(!rig.cradle().isParked(), "the key held did not let it go");
                HelmBlockEntity helm = helmUnder(helper, pilot[0]);
                var ship = Ships.shipAt(rig.space, helm.getBlockPos());
                helper.assertTrue(ship != null && ship != rig.ship(rig.carrier) && helm.pilot() == pilot[0], "the pilot is not aboard the ship let go");
                press(pilot[0], PilotInput.NONE);
            }).after(25, () -> {
                VesselRegister.Entry now = ShipRegistry.of(rig.space, rig.ship(rig.shuttle));
                helper.assertTrue(now != null && now.number() == entry[0].number() && now.name().equals(rig.shuttle), "it left as " + (now == null ? "none" : now.registry() + " " + now.name()) + ", not " + entry[0].registry());
                TestPlayers.remove(pilot[0]);
            });
        });
    }

    private static ServerPlayer seat(GameTestHelper helper, HangarRig rig) {
        HelmBlockEntity helm = rig.helm();
        Vec3 where = Ships.shipAt(rig.space, helm.getBlockPos()).logicalPose().transformPosition(Vec3.atBottomCenterOf(helm.getBlockPos()));
        ServerPlayer joined = TestPlayers.survivalInDeepSpace(helper, where.x, where.y + 1, where.z);
        ServerPlayer pilot = rig.space.getServer().getPlayerList().getPlayer(joined.getUUID());
        helper.assertTrue(helm.seat(pilot), "the pilot could not sit");
        press(pilot, PilotInput.NONE);
        return pilot;
    }

    private static void press(ServerPlayer pilot, PilotInput keys) {
        pilot.setData(ModAttachments.PILOT_INPUT, keys);
    }

    private static HelmBlockEntity helmUnder(GameTestHelper helper, ServerPlayer pilot) {
        helper.assertTrue(pilot.getVehicle() instanceof HelmSeat, "the pilot was thrown out of the chair");
        var at = pilot.serverLevel().getBlockEntity(((HelmSeat) pilot.getVehicle()).helmPos());
        helper.assertTrue(at instanceof HelmBlockEntity, "no Helm where the seat is: " + at);
        return (HelmBlockEntity) at;
    }

    /** A key held stops the pad drawing a ship in, and it is not drawn again before it has been away. */
    @GameTest(template = "empty", timeoutTicks = 500)
    public static void aPilotMayThinkBetterOfIt(GameTestHelper helper) {
        hangar(helper, new BlockPos(1_860_000, 200, 3_200), bay -> {
            HangarRig rig = bay.rig;
            ServerPlayer[] pilot = new ServerPlayer[1];
            bay.run(() -> {
                pilot[0] = seat(helper, rig);
                rig.put(3, 0, 0, 0, 0);
            }).after(LOOK, () -> {
                rig.assertStatus(Status.DRAWING);
                press(pilot[0], FORWARD);
            }).after(LOOK, () -> {
                rig.assertStatus(Status.LEAVING);
                press(pilot[0], PilotInput.NONE);
                rig.put(3, 0, 0, 0, 0);
            }).after(40, () -> {
                helper.assertTrue(rig.flies(rig.shuttle) && Math.abs(rig.off().y - 4.5) < 0.3, "it was drawn on all the same: " + rig.how());
                // One that flies over with a key held is only passing.
                rig.put(7, 0, 0, 0, 0);
            }).after(LOOK, () -> {
                rig.assertStatus(Status.EMPTY);
                press(pilot[0], FORWARD);
                rig.put(3, 0, 0, 0, 0);
            }).turnedAway(Status.EMPTY).run(() -> TestPlayers.remove(pilot[0]));
        });
    }

    /** Too fast, askew and on its side it is turned away and its pilot told why, once; mended, it is taken. */
    @GameTest(template = "empty", timeoutTicks = 700)
    public static void aShipTooFastOrAskewIsTurnedAwayAndItsPilotTold(GameTestHelper helper) {
        hangar(helper, new BlockPos(1_860_100, 200, 3_200), bay -> {
            HangarRig rig = bay.rig;
            ServerPlayer[] pilot = new ServerPlayer[1];
            java.util.concurrent.atomic.AtomicReference<List<net.minecraft.network.protocol.Packet<?>>> heard = new java.util.concurrent.atomic.AtomicReference<>();
            bay.run(() -> {
                pilot[0] = seat(helper, rig);
                heard.set(TestPlayers.recordPackets(pilot[0], ClientboundSystemChatPacket.class));
                rig.put(2, -2, 0, 0, 3);
            }).turnedAway(Status.TOO_FAST).run(() -> rig.put(2, 0, 25, 0, 0)).after(TOLD + LOOK, () -> {
                rig.assertStatus(Status.ASKEW);
                helper.assertTrue(told(heard.get(), "askew") == 1 && told(heard.get(), "too_fast") == 0, "the pilot heard " + heard.get());
                rig.put(2, 0, 0, 25, 0);
            }).turnedAway(Status.ASKEW).run(() -> rig.put(2, 0, 0, 0, 0)).parked().run(() -> {
                helper.assertTrue(told(heard.get(), "drawing") == 1 && told(heard.get(), "parked") == 1, "the pilot heard " + heard.get());
                TestPlayers.stopRecording(pilot[0]);
                TestPlayers.remove(pilot[0]);
            });
        });
    }

    /** How often the pilot was told {@code what}. */
    private static long told(List<net.minecraft.network.protocol.Packet<?>> heard, String what) {
        return heard.stream().filter(packet -> packet instanceof ClientboundSystemChatPacket chat && chat.content().getContents() instanceof TranslatableContents said
                && said.getKey().equals("message.void_reclaimer.hangar.pilot." + what)).count();
    }

    /** A pad too narrow for it takes none. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aShipTooBigForThePadIsTurnedAway(GameTestHelper helper) {
        hangar(helper, new BlockPos(1_860_200, 200, 3_200), false, Direction.UP, 2, bay -> bay.run(() -> bay.rig.put(1, 0, 0, 0, 0)).turnedAway(Status.TOO_BIG));
    }

    /** A block on the pad, a rope to the world, a station and a loose rock: none is taken, and the shuttle is once each is mended. */
    @GameTest(template = "empty", timeoutTicks = 700)
    public static void whatIsBlockedHeldAStationOrARockIsNotTaken(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_860_300, 200, 3_200);
        hangar(helper, pos, bay -> {
            HangarRig rig = bay.rig;
            BlockPos post = pos.offset(2, 14, 1);
            BlockPos[] crate = new BlockPos[1];
            bay.run(() -> {
                crate[0] = rig.cradle().getBlockPos().above();
                rig.space.setBlockAndUpdate(crate[0], Blocks.OAK_PLANKS.defaultBlockState());
                rig.put(2, 0, 0, 0, 0);
            }).turnedAway(Status.BLOCKED).run(() -> {
                rig.put(4.5, 0, 0, 0, 0);
                rig.space.setBlockAndUpdate(crate[0], Blocks.AIR.defaultBlockState());
                rig.space.setBlockAndUpdate(post.above(), Blocks.IRON_BLOCK.defaultBlockState());
                rig.space.setBlockAndUpdate(post, BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("simulated", "rope_connector"))
                        .defaultBlockState().setValue(BlockStateProperties.FACING, Direction.DOWN));
                // Off until the rope is on: tied before the move, it would drag the shuttle.
                rig.cradle().setOn(false);
            }).after(LOOK, () -> rig.put(2, 0, 0, 0, 0)).after(LOOK, () -> {
                helper.assertTrue(rope(rig, post), "no rope to the world");
                rig.cradle().setOn(true);
            }).turnedAway(Status.HELD).run(() -> {
                rig.cradle().setOn(false);
                rig.space.destroyBlock(post, false);
                rig.space.setBlockAndUpdate(post.above(), Blocks.AIR.defaultBlockState());
            }).after(3, () -> {
                StationAssembly.mark(rig.ship(rig.shuttle), new StationAnchorBlockEntity(BlockPos.ZERO, ModBlocks.STATION_ANCHOR.get().defaultBlockState()));
                rig.put(2, 0, 0, 0, 0);
            }).after(LOOK, () -> rig.cradle().setOn(true)).turnedAway(Status.STATION).run(() -> {
                rig.ship(rig.shuttle).setUserDataTag(new net.minecraft.nbt.CompoundTag());
                rig.ship(rig.shuttle).setName(com.voidreclaimer.asteroid.AsteroidTugBlockEntity.ROCK_NAME);
            }).after(LOOK, () -> {
                rig.assertStatus(Status.EMPTY);
                StationGameTests.shipNamed(rig.space, com.voidreclaimer.asteroid.AsteroidTugBlockEntity.ROCK_NAME).setName(rig.shuttle);
                rig.put(2, 0, 0, 0, 0);
            }).parked();
        });
    }

    private static boolean rope(HangarRig rig, BlockPos post) {
        var aboard = Ships.entitiesOf(rig.space, rig.ship(rig.shuttle)).stream().filter(RopeStrandHolderBlockEntity.class::isInstance)
                .map(RopeStrandHolderBlockEntity.class::cast).findFirst().orElseThrow();
        return aboard.getBehavior().createRope(((RopeStrandHolderBlockEntity) rig.space.getBlockEntity(post)).getBehavior(), false);
    }

    /** A station's pad parks a ship and lets it go like a ship's. */
    @GameTest(template = "empty", timeoutTicks = 500)
    public static void aStationsPadParksAShipToo(GameTestHelper helper) {
        hangar(helper, new BlockPos(1_860_400, 200, 3_200), true, Direction.UP, HangarRig.WIDE, bay -> {
            HangarRig rig = bay.rig;
            bay.run(() -> {
                helper.assertTrue(StationAssembly.isStation(rig.ship(rig.carrier)), "the carrier is no station, so this proves nothing");
                rig.put(2, 0.5, -8, 0, 0);
            }).parked().run(() -> helper.assertTrue(rig.cradle().release() == Status.LEAVING, "it was not let go")).after(5, () -> {
                rig.assertLoad(rig.shuttle);
                helper.assertTrue(rig.past().y > 0.8, "it leaves at " + rig.past());
            });
        });
    }

    /** Switched off, by hand or by a signal at any cradle, it takes nothing and reads 0; a ship parked stays, and can still be let go. */
    @GameTest(template = "empty", timeoutTicks = 700)
    public static void anOffPadTakesNothingAndKeepsWhatItHolds(GameTestHelper helper) {
        hangar(helper, new BlockPos(1_860_000, 200, 3_400), bay -> {
            HangarRig rig = bay.rig;
            BlockPos[] signal = new BlockPos[1];
            bay.run(() -> {
                rig.cradle().setOn(false);
                rig.put(2, 0, 0, 0, 0);
            }).turnedAway(Status.OFF).run(() -> {
                helper.assertTrue(rig.signal() == 0 && rig.cradles().stream().allMatch(HangarCradleBlockEntity::isOff), "off, its comparators read " + rig.signal());
                // Under the pad's edge, in the floor.
                signal[0] = rig.cradles().getFirst().getBlockPos().below();
                rig.space.setBlockAndUpdate(signal[0], Blocks.REDSTONE_BLOCK.defaultBlockState());
                rig.cradles().getLast().setOn(true);
            }).turnedAway(Status.OFF).run(() -> {
                helper.assertTrue(rig.cradle().isPowered() && !rig.cradle().isOff(), "a signal at one cradle is not the pad's");
                rig.space.setBlockAndUpdate(signal[0], Blocks.IRON_BLOCK.defaultBlockState());
            }).parked().run(() -> rig.cradle().setOn(false)).after(LOOK, () -> {
                rig.assertStatus(Status.PARKED);
                helper.assertTrue(rig.cradle().release() == Status.LEAVING, "off, it did not let go");
            }).after(LOOK, () -> {
                helper.assertTrue(rig.flies(rig.shuttle), "off, it took the ship back");
                rig.assertStatus(Status.OFF);
            });
        });
    }

    /** A cradle broken frees the ship, whole and once, with the number its Helm knew; the pad is none until it is a full rectangle again. */
    @GameTest(template = "empty", timeoutTicks = 500)
    public static void aBrokenCradleFreesTheShip(GameTestHelper helper) {
        hangar(helper, new BlockPos(1_860_100, 200, 3_400), bay -> {
            HangarRig rig = bay.rig;
            BlockPos[] broken = new BlockPos[1];
            int[] number = new int[1];
            CCPeripheralGameTests.TestComputer beside = new CCPeripheralGameTests.TestComputer("top");
            bay.run(() -> rig.put(1, 0, 0, 0, 0)).parked().run(() -> {
                broken[0] = rig.cradles().getLast().getBlockPos();
                listen(helper, rig, rig.cradle().getBlockPos(), beside);
                HelmBlockEntity helm = rig.helm();
                number[0] = helm.vesselEntry().number();
                // A rename has the Helm look again on its next tick: here, with no pad holding it and its ship not made yet.
                helper.assertTrue(helm.renameVessel(rig.shuttle), "it could not be renamed parked");
                rig.space.destroyBlock(broken[0], false);
                RegistryPlateGameTests.tick(rig.space, helm);
                helper.assertTrue(helm.vesselEntry() != null && helm.vesselEntry().number() == number[0], "as it leaves, its Helm took its carrier's number");
            }).after(LOOK, () -> {
                rig.assertLoad(rig.shuttle);
                assertHeard(helper, beside, "vr_hangar_left", "top", rig.shuttle);
                helper.assertTrue(rig.helm().vesselEntry().number() == number[0], "it left as another vessel than " + number[0]);
                helper.assertTrue(rig.load(rig.carrier) == 0, "the carrier kept a copy");
                rig.assertStatus(Status.UNEVEN);
                rig.space.setBlockAndUpdate(broken[0], ModBlocks.HANGAR_CRADLE.get().defaultBlockState());
            }).after(LOOK, () -> {
                helper.assertTrue(rig.flies(rig.shuttle), "mended, the pad took it straight back");
                rig.assertStatus(Status.LEAVING);
            });
        });
    }

    /**
     * A parked ship's piston runs to its end and stands out longer than the pad's look at its cells takes, as a cargo door opened in the hangar
     * does: what it pushed leaves with the ship.
     */
    @GameTest(template = "empty", timeoutTicks = 500)
    public static void aDoorOpenedWhileParkedLeavesWithItsShip(GameTestHelper helper) {
        hangar(helper, new BlockPos(1_860_000, 200, 3_800), bay -> {
            HangarRig rig = bay.rig;
            DockRig[] piston = new DockRig[1];
            bay.run(() -> {
                piston[0] = rig.pistonOnTheShuttle();
                rig.put(1, 0, 0, 0, 0);
            }).parked().run(() -> {
                piston[0].push(rig.carrier);
                piston[0].stopPushing(rig.carrier);
            }).after(25, () -> helper.assertTrue(rig.cradle().release() == Status.LEAVING, "it was not let go")).after(LOOK, () -> {
                piston[0].assertTookItsPiston(rig.carrier);
                rig.assertLoad(rig.shuttle);
            });
        });
    }

    /** A carrier docks to a station with a ship parked aboard: its pad holds it still, and lets it go from there. */
    @GameTest(template = "empty", timeoutTicks = 500)
    public static void aCarrierDocksWithAShipParkedAboard(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_860_200, 200, 3_400);
        hangar(helper, pos, bay -> {
            HangarRig rig = bay.rig;
            String host = "vr_test_" + pos.getX() + "_host";
            bay.run(() -> rig.put(1, 0, 0, 0, 0)).parked().run(() -> {
                // An Anchor, a stone and a clamp whose face is at the carrier's floor.
                BlockPos anchor = pos.offset(2, -1, -4);
                rig.space.setBlockAndUpdate(anchor.south(2), Blocks.AIR.defaultBlockState());
                var built = StationRigs.anchorStation(rig.space.getServer(), rig.space, anchor, host, 1, (level, top) -> level.setBlockAndUpdate(anchor.south(2),
                        ModBlocks.DOCKING_CLAMP.get().defaultBlockState().setValue(DockingClampBlock.FACING, Direction.SOUTH)));
                helper.assertTrue(built == StationAssembly.Result.ASSEMBLED, "the station: " + built);
            }).after(5, () -> {
                DockingClampBlockEntity clamp = clamp(rig, host);
                helper.assertTrue(clamp.dock() == DockingClampBlockEntity.Status.DOCKED, "the carrier did not dock: " + clamp.status());
            }).after(LOOK, () -> {
                helper.assertTrue(!rig.flies(rig.shuttle), "the carrier's docking freed the ship parked aboard");
                HangarCradleBlockEntity cradle = rig.cradles(host).getFirst();
                helper.assertTrue(cradle.padStatus() == Status.PARKED && cradle.shipName().equals(rig.shuttle) && rig.load(host) == 5,
                        "aboard the station the pad is " + cradle.padStatus() + " with " + cradle.shipName() + ", " + rig.load(host) + " diamonds aboard");
                helper.assertTrue(clamp(rig, host).release() == DockingClampBlockEntity.Status.RELEASED, "the carrier was not let go");
            }).after(LOOK, () -> {
                rig.assertStatus(Status.PARKED);
                rig.assertLoad(rig.carrier);
                helper.assertTrue(rig.cradle().release() == Status.LEAVING, "the ship was not let go");
                rig.assertLoad(rig.shuttle);
                StationRigs.remove(rig.space.getServer(), rig.space, pos, host);
            });
        });
    }

    private static DockingClampBlockEntity clamp(HangarRig rig, String name) {
        return Ships.entitiesOf(rig.space, rig.ship(name)).stream().filter(DockingClampBlockEntity.class::isInstance).map(DockingClampBlockEntity.class::cast)
                .findFirst().orElseThrow();
    }

    private static final BlockPos PARKED_SPOT = new BlockPos(1_860_300, 200, 3_400);
    private static final BlockPos CRASH_SPOT = new BlockPos(1_860_400, 200, 3_400);

    /** Parks the shuttle at {@code pos} and hands over the rig once it is; for the first half of a restart test, which leaves the ships there. */
    private static void park(GameTestHelper helper, BlockPos pos, Consumer<HangarRig> then) {
        TestAreas.inEntityTickingArea(helper, pos, 1, () -> {
            HangarRig rig = new HangarRig(helper, pos);
            helper.startSequence().thenWaitUntil(() -> PlotTicks.assertAboard(helper, rig.ship(rig.carrier), "the pad"))
                    // Past the write that putting the two together made, so the parking's own comes at once.
                    .thenExecuteAfter(ShipWrites.GAP + 5, () -> {
                        rig.space.getServer().saveEverything(true, true, true);
                        rig.put(1, 0, 0, 0, 0);
                    })
                    .thenWaitUntil(() -> helper.assertTrue(!rig.flies(rig.shuttle), "not parked: " + rig.cradle().padStatus()))
                    .thenExecuteAfter(LOOK, () -> then.accept(rig));
        });
    }

    /** After a restart the ship at {@code pos} is parked, there once, and is let go whole. */
    private static void stillParked(GameTestHelper helper, BlockPos pos) {
        TestAreas.inEntityTickingArea(helper, pos, 1, () -> {
            HangarRig rig = HangarRig.found(helper, pos);
            boolean[] was = new boolean[2];
            int[] loads = new int[2];
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(rig.flies(rig.carrier) && PlotTicks.aboard(rig.ship(rig.carrier)), "the carrier is not back"))
                    .thenExecuteAfter(60, () -> {
                        was[0] = rig.flies(rig.shuttle);
                        was[1] = rig.cradle().isParked();
                        loads[0] = rig.load(rig.carrier);
                        rig.cradle().release();
                    })
                    .thenExecuteAfter(5, () -> {
                        loads[1] = rig.flies(rig.shuttle) ? rig.load(rig.shuttle) : -1;
                        rig.remove();
                        helper.assertTrue(!was[0] && was[1] && loads[0] == 5, "back, the shuttle flies: " + was[0] + ", is parked: " + was[1] + ", diamonds aboard the carrier: " + loads[0]);
                        helper.assertTrue(loads[1] == 5, "let go after the restart it holds " + loads[1] + " of 5 diamonds");
                    })
                    .thenSucceed();
        });
    }

    /** A ship parked when the server stops is parked when it is back. */
    @GameTest(template = "empty", timeoutTicks = 500)
    public static void aParkedShipOutlivesARestartBeforeRestart(GameTestHelper helper) {
        park(helper, PARKED_SPOT, rig -> helper.succeed());
    }

    @GameTest(template = "empty", timeoutTicks = 500)
    public static void aParkedShipOutlivesARestartAfterRestart(GameTestHelper helper) {
        stillParked(helper, PARKED_SPOT);
    }

    /** A crash just after a ship was parked, before the level's next save: it is there once, parked. */
    @GameTest(template = "empty", timeoutTicks = 500)
    public static void aShipJustParkedOutlivesACrashBeforeRestart(GameTestHelper helper) {
        park(helper, CRASH_SPOT, rig -> RestartTests.crash());
    }

    @GameTest(template = "empty", timeoutTicks = 500)
    public static void aShipJustParkedOutlivesACrashAfterRestart(GameTestHelper helper) {
        stillParked(helper, CRASH_SPOT);
    }
}
