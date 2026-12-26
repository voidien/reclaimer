package com.voidreclaimer.gametest.ships;

import com.voidreclaimer.api.event.HelmPilotEvent;
import com.voidreclaimer.compat.cc.CrewStationPeripheral;
import com.voidreclaimer.compat.cc.HelmPeripheral;
import com.voidreclaimer.earth.AtmosphericPortals;
import com.voidreclaimer.earth.RuinedEarth;
import com.voidreclaimer.gametest.HeldKeys;
import com.voidreclaimer.gametest.TestEventListeners;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.network.CrewControlsPayload;
import com.voidreclaimer.network.HelmReadoutPayload;
import com.voidreclaimer.network.PilotInputPayload;
import com.voidreclaimer.network.PilotMousePayload;
import com.voidreclaimer.network.ToggleFlightSettingPayload.Setting;
import com.voidreclaimer.network.ToggleFlightSettingPayload;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModEntities;
import com.voidreclaimer.ship.BunkBlockEntity;
import com.voidreclaimer.ship.CrewControls;
import com.voidreclaimer.ship.CrewStationBlockEntity;
import com.voidreclaimer.ship.HelmBlockEntity;
import com.voidreclaimer.ship.HelmSeat;
import com.voidreclaimer.ship.PilotInput;
import com.voidreclaimer.ship.PilotMouse;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.space.ModDimensions;
import com.voidreclaimer.station.DockingClampBlockEntity;
import com.voidreclaimer.station.StationAssembly;
import com.voidreclaimer.station.StationCoreBlockEntity;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;
import org.joml.Vector3d;

/**
 * Multi-seat bridges: a Crew Station's sitter rides and reads the vessel, one person flies at a time, and the controls go from hand to hand
 * ({@link CrewControls}; Aeronautics suite). The rule itself is a pure class with its own unit test ({@code ControlsTest}).
 */
@GameTestHolder(AeronauticsGameTests.NAMESPACE)
@PrefixGameTestTemplate(false)
public final class CrewStationGameTests {
    private static final PilotInput AHEAD = PilotInput.of(true, false, false, false, false, false, false, false, false, false, false, false);
    /** Past the ticks a double press is forgiven in. */
    private static final int SETTLED = 12;

    private CrewStationGameTests() {}

    /** A flying ship (its Helm, a stern engine, a bow jet) with a Crew Station behind the Helm and one before it. */
    private record Bridge(GameTestHelper helper, ServerLevel space, BlockPos pos, HelmBlockEntity helm, CrewStationBlockEntity one, CrewStationBlockEntity two) {
        ServerSubLevel ship() {
            return AeronauticsGameTests.shipNamed(space, pos);
        }

        /** A fresh survival player named {@code name}, standing over the Helm. */
        ServerPlayer player(String name) {
            Vec3 at = HelmSeat.worldSpot(space, helm.getBlockPos());
            return member(helper, space, name, at.add(0, 1, 0));
        }

        /** Whom this ship's Helm told of, in order: "+name" for a pilot seated, "-name" for one who left. */
        List<String> told() {
            return CrewStationGameTests.told(ship().getUniqueId());
        }

        void remove(ServerPlayer... players) {
            for (ServerPlayer player : players) {
                TestPlayers.remove(player);
            }
            AeronauticsGameTests.removeShip(space.getServer(), space, pos);
        }
    }

    private static List<String> told(UUID ship) {
        return TestEventListeners.HELM_PILOTS.stream().filter(event -> ship.equals(event.getShip()))
                .map(event -> (event instanceof HelmPilotEvent.Seated ? "+" : "-") + event.getPilotName()).toList();
    }

    private static ServerPlayer member(GameTestHelper helper, ServerLevel space, String name, Vec3 at) {
        ServerPlayer player = TestPlayers.joinAs(helper, UUID.randomUUID(), name);
        player.teleportTo(space, at.x, at.y, at.z, 0f, 0f);
        player.hasChangedDimension();
        player.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
        return player;
    }

    private static void bridge(GameTestHelper helper, int x, boolean stations, Consumer<Bridge> then) {
        BlockPos pos = new BlockPos(x, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        AeronauticsGameTests.helmShip(helper, pos, false, log -> {
            if (stations) {
                space.setBlock(pos.offset(0, 1, 1), ModBlocks.CREW_STATION.get().defaultBlockState(), 3);
                space.setBlock(pos.offset(0, 1, -2), ModBlocks.CREW_STATION.get().defaultBlockState(), 3);
            }
        }, log -> {
            AeronauticsGameTests.nameShip(server, space, pos);
            AeronauticsGameTests.whenAboardTicks(helper, space, pos, 2, () -> {
                HelmBlockEntity helm = AeronauticsGameTests.helmOf(helper, space, pos);
                BlockPos at = helm.getBlockPos();
                CrewStationBlockEntity one = space.getBlockEntity(at.south()) instanceof CrewStationBlockEntity found ? found : null;
                CrewStationBlockEntity two = space.getBlockEntity(at.north(2)) instanceof CrewStationBlockEntity found ? found : null;
                helper.assertTrue(stations == (one != null && two != null), "the stations did not come aboard: " + one + ", " + two);
                then.accept(new Bridge(helper, space, pos, helm, one, two));
            });
        });
    }

    private static List<Packet<?>> lines(ServerPlayer player) {
        return TestPlayers.recordPackets(player, ClientboundSystemChatPacket.class);
    }

    /** The keys, after {@code controls.}, of the action bar lines about the controls among {@code sent}. */
    private static List<String> keys(List<Packet<?>> sent) {
        String start = "message.void_reclaimer.controls.";
        return sent.stream().map(packet -> ((ClientboundSystemChatPacket) packet)).filter(ClientboundSystemChatPacket::overlay)
                .map(packet -> packet.content().getContents() instanceof TranslatableContents text ? text.getKey() : "")
                .filter(key -> key.startsWith(start)).map(key -> key.substring(start.length())).toList();
    }

    private static String name(net.minecraft.world.entity.player.Player player) {
        return player == null ? "nobody" : player.getGameProfile().getName();
    }

    private static void flies(GameTestHelper helper, HelmBlockEntity helm, ServerPlayer who, String when) {
        helper.assertTrue(name(helm.pilot()).equals(name(who)), when + ": " + name(helm.pilot()) + " flies, not " + name(who));
    }

    /** The one in the station's chair rides, and is told what the pilot is told and who flies; their keys, mouse and switches are nothing to the vessel. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aCrewMemberRidesAndReadsAndDoesNotFly(GameTestHelper helper) {
        bridge(helper, 1_843_000, true, b -> {
            ServerPlayer pilot = b.player("vrPilot");
            ServerPlayer crew = b.player("vrCrew");
            ServerPlayer third = b.player("vrThird");
            helper.assertTrue(b.helm.seat(pilot), "the pilot could not sit");
            helper.assertTrue(b.one.seat(crew) && crew.getVehicle() instanceof HelmSeat, "the crew member could not sit");
            helper.assertTrue(!b.one.seat(third) && third.getVehicle() == null, "two sat in one station");
            var heard = TestPlayers.record(crew, HelmReadoutPayload.TYPE, CrewControlsPayload.TYPE);
            List<Packet<?>> said = lines(crew);
            boolean parked = b.helm.parked();
            PilotInputPayload.take(pilot, AHEAD);
            PilotInputPayload.take(crew, AHEAD);
            PilotMousePayload.take(crew, new PilotMousePayload(30f, 10f));
            for (Setting setting : List.of(Setting.PARKING_HOLD, Setting.MATCH_SPEED, Setting.MAG_CLAMPS, Setting.DAMPENER, Setting.RCS_LOCK, Setting.AIM_STEERING)) {
                ToggleFlightSettingPayload.toggle(crew, new ToggleFlightSettingPayload(setting));
            }
            var before = com.voidreclaimer.flight.FlightSettings.DEFAULT;
            helper.assertTrue(crew.getData(ModAttachments.PILOT_INPUT).equals(PilotInput.NONE), "a key of one who does not fly was taken");
            helper.assertTrue(crew.getData(ModAttachments.PILOT_MOUSE).equals(PilotMouse.NONE), "the mouse of one who does not fly was taken");
            helper.assertTrue(crew.getData(ModAttachments.FLIGHT_SETTINGS).equals(before) && b.helm.parked() == parked, "a switch of one who does not fly was taken");
            helper.assertTrue(keys(said).equals(java.util.Collections.nCopies(6, "other_flies")), "refused switches said " + keys(said));
            Vec3 from = crew.position();
            helper.runAfterDelay(40, () -> {
                flies(helper, b.helm, pilot, "with the pilot in the Helm");
                helper.assertTrue(crew.getVehicle() instanceof HelmSeat seat && seat.atStation()
                        && seat.position().distanceTo(HelmSeat.worldSpot(b.space, b.one.getBlockPos()).add(0, HelmSeat.SEAT_HEIGHT, 0)) < 1.0, "the crew member did not ride along");
                helper.assertTrue(crew.position().distanceTo(from) > 1.0, "the ship hardly moved: " + crew.position().distanceTo(from));
                CrewControlsPayload view = heard.lastSent(CrewControlsPayload.class);
                helper.assertTrue(view != null && view.chair().equals(b.one.getBlockPos()) && view.helm().equals(java.util.Optional.of(b.helm.getBlockPos()))
                        && !view.flies() && view.flier().equals("vrPilot") && view.dampener() && view.rcsLock(), "the crew member was told " + view);
                HelmReadoutPayload read = heard.lastSent(HelmReadoutPayload.class);
                helper.assertTrue(read != null && read.readout().speed() > 0.5 && read.readout().thrusters() == 2, "the crew member read " + read);
                helper.assertTrue(b.told().equals(List.of("+vrPilot")), "the Helm told of " + b.told());
                helper.assertTrue(b.helm.controls().crew().equals(List.of(new CrewControls.Member("vrPilot", false, true), new CrewControls.Member("vrCrew", true, false))),
                        "the crew is " + b.helm.controls().crew());
                b.remove(pilot, crew, third);
                helper.succeed();
            });
        });
    }

    /** A press at a Crew Station asks; only the one flying hands over; then the new hand's keys fly the ship and the old one's do nothing. */
    @GameTest(template = "empty", timeoutTicks = 500)
    public static void theControlsAreAskedForAndHandedOver(GameTestHelper helper) {
        bridge(helper, 1_848_000, true, b -> {
            ServerPlayer pilot = b.player("vrPilot");
            ServerPlayer crew = b.player("vrCrew");
            ServerPlayer third = b.player("vrThird");
            helper.assertTrue(b.helm.seat(pilot) && b.one.seat(crew) && b.two.seat(third), "someone could not sit");
            List<Packet<?>> toPilot = lines(pilot);
            List<Packet<?>> toCrew = lines(crew);
            List<Packet<?>> toThird = lines(third);
            var pilotHears = TestPlayers.record(pilot, CrewControlsPayload.TYPE, HelmReadoutPayload.TYPE);
            helper.startSequence().thenIdle(3).thenExecute(() -> {
                helper.assertTrue(pilotHears.count(CrewControlsPayload.class) == 0, "a pilot who simply flies was told of the controls");
                CrewControls.key(crew);
                flies(helper, b.helm, pilot, "after an ask");
                helper.assertTrue(keys(toPilot).equals(List.of("asks")) && keys(toCrew).equals(List.of("asked")), "an ask said " + keys(toPilot) + " and " + keys(toCrew));
                CrewControls.key(third);
                helper.assertTrue(keys(toThird).equals(List.of("another_asks")), "a second ask said " + keys(toThird));
            }).thenIdle(45).thenExecute(() -> {
                flies(helper, b.helm, pilot, "while asked");
                helper.assertTrue(keys(toPilot).equals(List.of("asks", "asks")), "the ask was not read again: " + keys(toPilot));
                PilotInputPayload.take(pilot, AHEAD);
                CrewControls.key(pilot);
                flies(helper, b.helm, crew, "after the pilot handed over");
                helper.assertTrue(pilot.getData(ModAttachments.PILOT_INPUT).equals(PilotInput.NONE), "the old hand's keys are still held");
                PilotInputPayload.take(pilot, AHEAD);
                helper.assertTrue(pilot.getData(ModAttachments.PILOT_INPUT).equals(PilotInput.NONE) && !b.helm.flyingAsked(), "the old hand still flies");
                PilotInputPayload.take(crew, AHEAD);
                helper.assertTrue(b.helm.flyingAsked(), "the new hand's keys do nothing");
                pilotHears.clear();
            }).thenIdle(30).thenExecute(() -> {
                helper.assertTrue(b.helm.readout().speed() > 0.5, "the crew member does not fly the ship: " + b.helm.readout().speed() + " b/s");
                helper.assertTrue(b.told().equals(List.of("+vrPilot", "-vrPilot", "+vrCrew")), "the Helm told of " + b.told());
                CrewControlsPayload view = pilotHears.lastSent(CrewControlsPayload.class);
                helper.assertTrue(view != null && !view.flies() && view.flier().equals("vrCrew") && view.chair().equals(b.helm.getBlockPos()), "the Helm's sitter was told " + view);
                helper.assertTrue(pilotHears.lastSent(HelmReadoutPayload.class) != null, "the Helm's sitter reads the vessel no more");
                HelmPeripheral helmLua = new HelmPeripheral();
                CrewStationPeripheral lua = new CrewStationPeripheral();
                helper.assertTrue(helmLua.getCrew(b.helm).toString().equals("[{name=vrPilot, seat=helm, flies=false}, {name=vrCrew, seat=station, flies=true}, "
                        + "{name=vrThird, seat=station, flies=false}]") && "vrCrew".equals(helmLua.getPilot(b.helm)), "a computer reads the crew " + helmLua.getCrew(b.helm)
                        + ", flown by " + helmLua.getPilot(b.helm));
                helper.assertTrue("vrCrew".equals(lua.getSitter(b.one)) && lua.isFlying(b.one) && lua.hasHelm(b.one) && "vrThird".equals(lua.getSitter(b.two)) && !lua.isFlying(b.two),
                        "a computer reads the stations " + lua.getSitter(b.one) + " " + lua.isFlying(b.one) + ", " + lua.getSitter(b.two) + " " + lua.isFlying(b.two));
                CrewControls.key(crew);
                flies(helper, b.helm, pilot, "after the crew member gave them back");
                helper.assertTrue(crew.getData(ModAttachments.PILOT_INPUT).equals(PilotInput.NONE), "the one who gave them back still holds a key");
            }).thenIdle(3).thenExecute(() -> {
                helper.assertTrue(pilotHears.lastSent(CrewControlsPayload.class).flies(), "the Helm's sitter was not told they fly again");
                helper.assertTrue(b.told().equals(List.of("+vrPilot", "-vrPilot", "+vrCrew", "-vrCrew", "+vrPilot")), "the Helm told of " + b.told());
                b.remove(pilot, crew, third);
            }).thenSucceed();
        });
    }

    private static void gives(GameTestHelper helper, Bridge b, String name, Object... answer) {
        Object[] said = new HelmPeripheral().giveControls(b.helm, name).getResult();
        helper.assertTrue(java.util.Arrays.equals(said, answer), "giveControls(" + name + ") answered " + java.util.Arrays.toString(said));
    }

    /** A computer gives the controls to whoever is seated, whoever flies; both are told as after a hand-over. Never to one who is not seated, or who flies. */
    @GameTest(template = "empty", timeoutTicks = 500)
    public static void aComputerGivesTheControlsToOneWhoIsSeated(GameTestHelper helper) {
        bridge(helper, 1_866_000, true, b -> {
            ServerPlayer pilot = b.player("vrPilot");
            ServerPlayer crew = b.player("vrCrew");
            ServerPlayer third = b.player("vrThird");
            helper.assertTrue(b.helm.seat(pilot) && b.one.seat(crew), "someone could not sit");
            List<Packet<?>> toPilot = lines(pilot);
            List<Packet<?>> toCrew = lines(crew);
            helper.startSequence().thenIdle(3).thenExecute(() -> {
                gives(helper, b, "vrThird", false, "not_seated");
                gives(helper, b, "vrNobody", false, "not_seated");
                gives(helper, b, "vrPilot", false, "already_flies");
                flies(helper, b.helm, pilot, "after three refusals");
                helper.assertTrue(keys(toPilot).isEmpty() && keys(toCrew).isEmpty(), "a refusal said " + keys(toPilot) + " and " + keys(toCrew));
                PilotInputPayload.take(pilot, AHEAD);
                gives(helper, b, "vrCrew", true);
                flies(helper, b.helm, crew, "after a computer gave them the controls");
                helper.assertTrue(pilot.getData(ModAttachments.PILOT_INPUT).equals(PilotInput.NONE), "the old hand's keys are still held");
                helper.assertTrue(keys(toPilot).equals(List.of("handed")) && keys(toCrew).equals(List.of("took")), "they were told " + keys(toPilot) + " and " + keys(toCrew));
                CrewControls.key(crew);
                flies(helper, b.helm, crew, "after a press made just as the controls came");
                gives(helper, b, "vrCrew", false, "already_flies");
            }).thenIdle(3).thenExecute(() -> {
                helper.assertTrue(b.told().equals(List.of("+vrPilot", "-vrPilot", "+vrCrew")), "the Helm told of " + b.told());
                gives(helper, b, "vrPilot", true);
                flies(helper, b.helm, pilot, "given back by a computer");
            }).thenIdle(3).thenExecute(() -> {
                helper.assertTrue(keys(toPilot).equals(List.of("handed", "took")), "the Helm's sitter was told " + keys(toPilot));
                b.remove(pilot, crew, third);
            }).thenSucceed();
        });
    }

    /** With nobody flying a press takes them at once; let go of, the vessel is as with an empty Helm: its parking hold holds. */
    @GameTest(template = "empty", timeoutTicks = 500)
    public static void withNobodyFlyingAPressTakesThem(GameTestHelper helper) {
        bridge(helper, 1_849_000, true, b -> {
            ServerPlayer crew = b.player("vrCrew");
            ServerPlayer sitter = b.player("vrSitter");
            helper.assertTrue(b.one.seat(crew), "the crew member could not sit");
            b.helm.setParked(true);
            helper.assertTrue(b.helm.pilot() == null && b.helm.parkingHolds(), "someone at a station flies without asking");
            CrewControls.key(crew);
            flies(helper, b.helm, crew, "after a press with nobody flying");
            helper.assertTrue(b.one.flies() && !b.helm.parkingHolds(), "the station does not know its sitter flies");
            helper.assertTrue(b.helm.seat(sitter), "a Helm flown from a station could not be sat in");
            flies(helper, b.helm, crew, "with someone sitting down at the Helm");
            ToggleFlightSettingPayload.toggle(crew, new ToggleFlightSettingPayload(Setting.PARKING_HOLD));
            helper.assertTrue(!b.helm.parked(), "whoever flies cannot work the parking hold");
            b.helm.setParked(true);
            helper.startSequence().thenIdle(SETTLED).thenExecute(() -> {
                CrewControls.key(crew);
                flies(helper, b.helm, sitter, "given back");
            }).thenIdle(SETTLED).thenExecute(() -> {
                CrewControls.key(sitter);
                helper.assertTrue(b.helm.pilot() == null && b.helm.sitter() == sitter, "the Helm's sitter could not let go: " + name(b.helm.pilot()) + " flies");
                helper.assertTrue(b.helm.parkingHolds(), "let go of, the vessel is not held by its parking hold");
                PilotInputPayload.take(sitter, AHEAD);
                helper.assertTrue(!b.helm.flyingAsked() && sitter.getData(ModAttachments.PILOT_INPUT).equals(PilotInput.NONE), "one who let go still flies");
                sitter.stopRiding();
                helper.assertTrue(b.helm.seat(sitter), "the sitter could not sit again");
                flies(helper, b.helm, sitter, "who let go, got up and sat down again");
            }).thenExecute(() -> b.remove(crew, sitter)).thenSucceed();
        });
    }

    /** Clicks the chair at {@code chair}, aboard. */
    private static void sit(GameTestHelper helper, ServerPlayer player, BlockPos chair) {
        player.serverLevel().getBlockState(chair).useWithoutItem(player.serverLevel(), player,
                new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(chair), net.minecraft.core.Direction.UP, chair, false));
        helper.assertTrue(sits(player, chair), "a click on the chair put them on " + player.getVehicle());
    }

    private static boolean sits(ServerPlayer player, BlockPos chair) {
        return player.getVehicle() instanceof HelmSeat seat && seat.helmPos().equals(chair);
    }

    /** A key held as they sit down at the Helm flies the vessel once their client knows of the seat, with no new press; let go, it stops asking; Leave Seat gets up. */
    @GameTest(template = "empty", timeoutTicks = 500)
    public static void aKeyHeldAsThePilotSitsDownFliesTheShip(GameTestHelper helper) {
        bridge(helper, 1_942_000, false, b -> {
            ServerPlayer pilot = b.player("vrPilot");
            BlockPos chair = b.helm.getBlockPos();
            HeldKeys keys = HeldKeys.of(helper, pilot).press(HeldKeys.FORWARD);
            Vec3[] from = new Vec3[1];
            helper.startSequence().thenIdle(5).thenExecute(() -> {
                helper.assertTrue(pilot.getData(ModAttachments.FLIGHT_INPUT).forwardAxis() == 1, "flying with W down the server has no thrust");
                sit(helper, pilot, chair);
                helper.assertTrue(!b.helm.flyingAsked(), "the vessel has the key before their client can know of the seat");
                from[0] = pilot.position();
            }).thenIdle(40).thenExecute(() -> {
                helper.assertTrue(sits(pilot, chair), "a key held as they sat down got them up");
                helper.assertTrue(pilot.getData(ModAttachments.PILOT_INPUT).equals(AHEAD), "the vessel was asked " + pilot.getData(ModAttachments.PILOT_INPUT));
                helper.assertTrue(!pilot.getData(ModAttachments.FLIGHT_INPUT).isThrusting(), "their own body still thrusts in the chair");
                helper.assertTrue(pilot.position().distanceTo(from[0]) > 1.0, "the vessel moved only " + pilot.position().distanceTo(from[0]));
                keys.release(HeldKeys.FORWARD);
            }).thenIdle(3).thenExecute(() -> {
                helper.assertTrue(sits(pilot, chair) && !b.helm.flyingAsked(), "the key let go, the vessel is still asked to fly");
                keys.leaveSeat();
            }).thenIdle(10).thenExecute(() -> {
                helper.assertTrue(!pilot.isPassenger(), "Leave Seat does not get the pilot up");
                b.remove(pilot);
            }).thenSucceed();
        });
    }

    /** Keys held as they sit down at a Crew Station neither get them up nor fly the vessel; given the controls, the key still down flies it with no new press. */
    @GameTest(template = "empty", timeoutTicks = 500)
    public static void aKeyHeldAsTheCrewSitsDownDoesNothing(GameTestHelper helper) {
        bridge(helper, 1_943_000, true, b -> {
            ServerPlayer crew = b.player("vrCrew");
            BlockPos chair = b.one.getBlockPos();
            HeldKeys keys = HeldKeys.of(helper, crew).press(HeldKeys.FORWARD, HeldKeys.JUMP);
            helper.startSequence().thenIdle(5).thenExecute(() -> {
                helper.assertTrue(crew.getData(ModAttachments.FLIGHT_INPUT).forwardAxis() == 1, "flying with W down the server has no thrust");
                sit(helper, crew, chair);
            }).thenIdle(40).thenExecute(() -> {
                helper.assertTrue(sits(crew, chair), "keys held as they sat down got them up");
                helper.assertTrue(crew.getData(ModAttachments.PILOT_INPUT).equals(PilotInput.NONE) && b.helm.pilot() == null, "keys held as they sat down fly the vessel");
                helper.assertTrue(!crew.getData(ModAttachments.FLIGHT_INPUT).isThrusting(), "their own body still thrusts in the chair");
                keys.release(HeldKeys.FORWARD, HeldKeys.JUMP);
            }).thenIdle(3).thenExecute(() -> keys.press(HeldKeys.FORWARD)).thenIdle(5).thenExecute(() -> {
                helper.assertTrue(sits(crew, chair), "a key pressed in the chair got them up");
                CrewControls.key(crew);
                flies(helper, b.helm, crew, "after the controls key");
            }).thenIdle(5).thenExecute(() -> {
                helper.assertTrue(sits(crew, chair) && crew.getData(ModAttachments.PILOT_INPUT).equals(AHEAD),
                        "given the controls with W down, the vessel was asked " + crew.getData(ModAttachments.PILOT_INPUT));
                keys.leaveSeat();
            }).thenIdle(10).thenExecute(() -> {
                helper.assertTrue(!crew.isPassenger(), "Leave Seat does not get them up");
                b.remove(crew);
            }).thenSucceed();
        });
    }

    /** The one flying from a station gets up, dies or logs out: the Helm's sitter flies, or with none the vessel is as one whose pilot left. */
    @GameTest(template = "empty", timeoutTicks = 500)
    public static void whenTheOneFlyingIsGoneTheHelmsSitterFlies(GameTestHelper helper) {
        bridge(helper, 1_850_000, true, b -> {
            ServerPlayer pilot = b.player("vrPilot");
            ServerPlayer up = b.player("vrUp");
            ServerPlayer dies = b.player("vrDies");
            ServerPlayer out = b.player("vrOut");
            b.helm.setParked(true);
            CrewStationBlockEntity[] at = {b.one, b.two, b.one};
            ServerPlayer[] who = {up, dies, out};
            for (int i = 0; i < 3; i++) {
                helper.assertTrue(at[i].seat(who[i]), "crew member " + i + " could not sit");
                CrewControls.key(who[i]);
                flies(helper, b.helm, who[i], "with an empty Helm");
                if (i == 0) {
                    helper.assertTrue(b.helm.seat(pilot), "the pilot could not sit");
                    up.stopRiding();
                    flies(helper, b.helm, pilot, "after the one flying got up");
                    pilot.stopRiding();
                } else if (i == 1) {
                    helper.assertTrue(b.helm.seat(pilot), "the pilot could not sit");
                    dies.setHealth(0f);
                    flies(helper, b.helm, pilot, "after the one flying died");
                    pilot.stopRiding();
                } else {
                    TestPlayers.remove(out);
                    helper.assertTrue(b.helm.pilot() == null && b.helm.parkingHolds(), "after the one flying logged out, " + name(b.helm.pilot()) + " flies, parked "
                            + b.helm.parkingHolds());
                }
            }
            b.remove(pilot, up, dies);
            helper.succeed();
        });
    }

    /** The Helm broken under one who flies by it from a station: they are told of as gone, once, the Helm's sitter is not, and the station is a seat again. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aHelmBrokenUnderACrewMemberFlyingTellsOfThem(GameTestHelper helper) {
        bridge(helper, 1_851_000, true, b -> {
            ServerPlayer pilot = b.player("vrPilot");
            ServerPlayer crew = b.player("vrCrew");
            helper.assertTrue(b.one.seat(crew), "the crew member could not sit");
            CrewControls.key(crew);
            helper.assertTrue(b.helm.seat(pilot), "the sitter could not sit");
            UUID ship = b.ship().getUniqueId();
            helper.startSequence().thenIdle(3).thenExecute(() -> {
                helper.assertTrue(told(ship).equals(List.of("+vrCrew")), "before, the Helm told of " + told(ship));
                b.space.setBlock(b.helm.getBlockPos(), Blocks.AIR.defaultBlockState(), 3);
            }).thenIdle(3).thenExecute(() -> {
                helper.assertTrue(told(ship).equals(List.of("+vrCrew", "-vrCrew")), "a Helm broken told of " + told(ship));
                helper.assertTrue(crew.getVehicle() instanceof HelmSeat && !b.one.flies() && b.one.helm() == null, "the station is not a plain seat again");
                helper.assertTrue(pilot.getVehicle() == null, "the Helm's sitter still sits on nothing");
                b.remove(pilot, crew);
            }).thenSucceed();
        });
    }

    /** On a vessel with no Helm, and on no vessel, a station is a seat and nothing more. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aStationWithNoHelmIsOnlyASeat(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_852_000, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        space.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, true);
        helper.runAfterDelay(5, () -> {
            AeronauticsGameTests.clearArea(server, space, pos);
            space.setBlock(pos, Blocks.STONE.defaultBlockState(), 3);
            space.setBlock(pos.above(), ModBlocks.CREW_STATION.get().defaultBlockState(), 3);
            BlockPos loose = pos.offset(5, 0, 5);
            space.setBlock(loose, ModBlocks.CREW_STATION.get().defaultBlockState(), 3);
            AeronauticsGameTests.command(server, space, pos, "sable assemble connected " + pos.getX() + " " + pos.getY() + " " + pos.getZ());
            AeronauticsGameTests.nameShip(server, space, pos);
            AeronauticsGameTests.whenAboardTicks(helper, space, pos, 2, () -> {
                CrewStationBlockEntity aboard = (CrewStationBlockEntity) Ships.entitiesOf(space, AeronauticsGameTests.shipNamed(space, pos)).stream()
                        .filter(CrewStationBlockEntity.class::isInstance).findFirst().orElseThrow();
                ServerPlayer one = member(helper, space, "vrOne", Vec3.atCenterOf(pos.above(2)));
                ServerPlayer two = member(helper, space, "vrTwo", Vec3.atCenterOf(loose.above()));
                helper.assertTrue(aboard.seat(one), "a station with no Helm could not be sat in");
                helper.assertTrue(((CrewStationBlockEntity) space.getBlockEntity(loose)).seat(two), "a station on no vessel could not be sat in");
                var heard = TestPlayers.record(one, HelmReadoutPayload.TYPE, CrewControlsPayload.TYPE);
                List<Packet<?>> said = lines(one);
                List<Packet<?>> saidTwo = lines(two);
                helper.runAfterDelay(15, () -> {
                    CrewControls.key(one);
                    CrewControls.key(two);
                    helper.assertTrue(keys(said).equals(List.of("no_helm")) && keys(saidTwo).equals(List.of("no_helm")), "the key said " + keys(said) + ", " + keys(saidTwo));
                    helper.assertTrue(!aboard.flies() && CrewControls.flownBy(one) == null, "someone flies a vessel with no Helm");
                    helper.assertTrue(CrewControlsPayload.seatOnly(aboard.getBlockPos()).equals(heard.lastSent(CrewControlsPayload.class))
                            && heard.count(HelmReadoutPayload.class) == 0, "a plain seat's sitter was told " + heard);
                    helper.assertTrue(one.getVehicle() instanceof HelmSeat && two.getVehicle() instanceof HelmSeat, "someone lost their seat");
                    TestPlayers.remove(one);
                    TestPlayers.remove(two);
                    space.setBlock(loose, Blocks.AIR.defaultBlockState(), 3);
                    AeronauticsGameTests.removeShip(server, space, pos);
                    helper.succeed();
                });
            });
        });
    }

    /** A Helm with no Crew Station aboard is what it was: the key does nothing, its pilot is told nothing new, and a pilot who gets up leaves it empty. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aHelmWithNoStationIsAsItWas(GameTestHelper helper) {
        bridge(helper, 1_853_000, false, b -> {
            ServerPlayer pilot = b.player("vrPilot");
            helper.assertTrue(b.helm.seat(pilot), "the pilot could not sit");
            var heard = TestPlayers.record(pilot, HelmReadoutPayload.TYPE, CrewControlsPayload.TYPE);
            List<Packet<?>> said = lines(pilot);
            PilotInputPayload.take(pilot, AHEAD);
            helper.startSequence().thenIdle(20).thenExecute(() -> {
                CrewControls.key(pilot);
                flies(helper, b.helm, pilot, "after the key on a vessel with no station");
                helper.assertTrue(b.helm.flyingAsked(), "the key let the pilot's keys go");
            }).thenIdle(20).thenExecute(() -> {
                helper.assertTrue(keys(said).isEmpty() && heard.count(CrewControlsPayload.class) == 0, "the pilot was told of controls: " + keys(said) + ", " + heard);
                helper.assertTrue(heard.count(HelmReadoutPayload.class) >= 39 && heard.count(HelmReadoutPayload.class) <= 42, "the pilot was read the vessel "
                        + heard.count(HelmReadoutPayload.class) + " times in 40 ticks");
                helper.assertTrue(b.helm.readout().speed() > 0.5, "the pilot does not fly");
                pilot.stopRiding();
                helper.assertTrue(b.helm.pilot() == null && b.helm.sitter() == null, "the Helm still has a pilot");
            }).thenIdle(2).thenExecute(() -> {
                helper.assertTrue(b.told().equals(List.of("+vrPilot", "-vrPilot")), "the Helm told of " + b.told());
                b.remove(pilot);
            }).thenSucceed();
        });
    }

    /** Who flies is not saved, and a saved station seat knows it is one: after a restart it is the Helm's sitter who flies. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void whoFliesIsNotSaved(GameTestHelper helper) {
        bridge(helper, 1_854_000, true, b -> {
            ServerPlayer crew = b.player("vrCrew");
            ServerPlayer sitter = b.player("vrSitter");
            helper.assertTrue(b.one.seat(crew) && b.helm.seat(sitter), "someone could not sit");
            CrewControls.key(sitter);
            CrewControls.key(crew);
            HelmSeat flown = (HelmSeat) crew.getVehicle();
            helper.assertTrue(b.one.flies() && flown.flies() != null, "the crew member does not fly");
            CompoundTag saved = flown.saveWithoutId(new CompoundTag());
            HelmSeat back = new HelmSeat(ModEntities.HELM_SEAT.get(), b.space);
            back.load(saved);
            boolean station = back.atStation();
            BlockPos flies = back.flies();
            BlockPos chair = back.helmPos();
            back.discard();
            helper.assertTrue(station && flies == null && chair.equals(b.one.getBlockPos()), "a seat back from a save: at a station " + station + ", flies " + flies + ", at " + chair);
            CompoundTag helms = sitter.getVehicle().saveWithoutId(new CompoundTag());
            helper.assertTrue(!helms.contains("station") && helms.contains("helm") && helms.contains("ship"), "a Helm's own seat is saved as " + helms);
            b.remove(crew, sitter);
            helper.succeed();
        });
    }

    /** A crew member flying stays seated, and flying, as the vessel docks and is let go; nobody is told of a new pilot. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void theOneFlyingFliesOnThroughADock(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_855_000, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        space.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, true);
        int x = pos.getX(), y = pos.getY(), z = pos.getZ();
        String vessel = "vr_test_" + x;
        helper.startSequence().thenIdle(5).thenExecute(() -> {
            AeronauticsGameTests.clearArea(server, space, pos);
            AeronauticsGameTests.command(server, space, pos, "fill " + x + " " + y + " " + (z + 5) + " " + x + " " + y + " " + (z + 8) + " minecraft:stone");
            space.setBlock(pos.offset(0, 1, 8), ModBlocks.HELM.get().defaultBlockState(), 3);
            space.setBlock(pos.offset(0, 1, 5), ModBlocks.CREW_STATION.get().defaultBlockState(), 3);
            AeronauticsGameTests.command(server, space, pos, "sable assemble connected " + x + " " + y + " " + (z + 5));
            // In the tick it is made, or the ship register may name it first and gives that name back at the release.
            AeronauticsGameTests.nameShip(server, space, pos.south(6));
        }).thenIdle(2).thenExecute(() -> {
            space.setBlock(pos, ModBlocks.STATION_CORE.get().defaultBlockState(), 3);
            space.setBlock(pos.south(), Blocks.STONE.defaultBlockState(), 3);
            AeronauticsGameTests.command(server, space, pos, "setblock " + x + " " + y + " " + (z + 2) + " void_reclaimer:docking_clamp[facing=south]");
            // A Helm of the base's own, nearer the docked Crew Station than its vessel's: it is still not the one it works with.
            space.setBlock(pos.offset(0, 1, 1), ModBlocks.HELM.get().defaultBlockState(), 3);
            StationCoreBlockEntity core = (StationCoreBlockEntity) space.getBlockEntity(pos);
            core.setStationName("CrewDock");
            helper.assertTrue(StationAssembly.assemble(core) == StationAssembly.Result.ASSEMBLED, "station assembly failed");
        }).thenIdle(5).thenExecute(() -> {
            ServerSubLevel visitor = StationGameTests.shipNamed(space, vessel);
            RigidBodyHandle.of(visitor).teleport(new Vector3d(visitor.logicalPose().position()).add(0, 0, -1.9), new Quaterniond(visitor.logicalPose().orientation()));
        }).thenIdle(5).thenExecute(() -> {
            ServerSubLevel visitor = StationGameTests.shipNamed(space, vessel);
            UUID id = visitor.getUniqueId();
            Vec3 middle = new Vec3(visitor.logicalPose().position().x(), visitor.logicalPose().position().y(), visitor.logicalPose().position().z());
            HelmBlockEntity helm = Ships.helmNearest(space, visitor, middle);
            CrewStationBlockEntity station = (CrewStationBlockEntity) space.getBlockEntity(Ships.chairNearest(space, visitor, middle, CrewStationBlockEntity.class));
            ServerPlayer sitter = member(helper, space, "vrSitter", middle.add(0, 3, 0));
            ServerPlayer crew = member(helper, space, "vrCrew", middle.add(0, 3, 0));
            helper.assertTrue(station.seat(crew), "the crew member could not sit");
            CrewControls.key(crew);
            helper.assertTrue(helm.seat(sitter), "the sitter could not sit");
            flies(helper, helm, crew, "before the dock");
            DockingClampBlockEntity clamp = StationGameTests.clampOf(space, "CrewDock");
            helper.runAfterDelay(3, () -> {
                int told = TestEventListeners.HELM_PILOTS.size();
                helper.assertTrue(told(id).equals(List.of("+vrCrew")), "before the dock the Helm told of " + told(id));
                var docked = clamp.dock();
                helper.assertTrue(docked == DockingClampBlockEntity.Status.DOCKED, "the clamp did not dock: " + docked);
                helper.runAfterDelay(25, () -> {
                    helper.assertTrue(crew.getVehicle() instanceof HelmSeat && sitter.getVehicle() instanceof HelmSeat, "docking threw someone out of a chair");
                    HelmBlockEntity in = (HelmBlockEntity) space.getBlockEntity(((HelmSeat) sitter.getVehicle()).helmPos());
                    flies(helper, in, crew, "docked");
                    helper.assertTrue(CrewControls.helmOf(crew) == in, "docked, the station works with another Helm");
                    CrewStationBlockEntity held = (CrewStationBlockEntity) space.getBlockEntity(((HelmSeat) crew.getVehicle()).helmPos());
                    CrewControls.key(crew);
                    flies(helper, in, sitter, "given back while docked");
                    helper.runAfterDelay(SETTLED, () -> {
                        helper.assertTrue(held.helm() == in, "with nobody flying from it, a docked station works with " + held.helm());
                        CrewControls.key(crew);
                        CrewControls.key(sitter);
                        flies(helper, in, crew, "handed over while docked");
                        // The Helm tells of the hand-over at its next tick, before the release.
                        helper.runAfterDelay(3, () -> helper.assertTrue(clamp.release() == DockingClampBlockEntity.Status.RELEASED, "the clamp did not let go"));
                        helper.runAfterDelay(28, () -> {
                            // By its seat, not its name: the register may have named the vessel before the test did, and gives that name back.
                            ServerSubLevel free = crew.getVehicle() instanceof HelmSeat seat ? Ships.shipAt(space, seat.helmPos()) : null;
                            boolean aboard = free != null && free != StationGameTests.shipNamed(space, "CrewDock") && crew.getVehicle() instanceof HelmSeat seat && seat.atStation()
                                    && space.getBlockEntity(seat.helmPos()) instanceof CrewStationBlockEntity;
                            HelmBlockEntity out = CrewControls.flownBy(crew);
                            String where = "vessel " + free + ", rides " + crew.getVehicle() + (crew.getVehicle() instanceof HelmSeat seat ? " at " + seat.helmPos() + ", a station's "
                                    + seat.atStation() + ", on " + Ships.shipAt(space, seat.helmPos()) + ", where stands " + space.getBlockState(seat.helmPos()) : "");
                            boolean own = out != null && Ships.shipAt(space, out.getBlockPos()) == free && out.sitter() == sitter;
                            List<String> since = TestEventListeners.HELM_PILOTS.subList(told, TestEventListeners.HELM_PILOTS.size()).stream()
                                    .filter(event -> event.getPilotName().equals("vrCrew") || event.getPilotName().equals("vrSitter"))
                                    .filter(event -> event.getLevel() == space && event.getHelm().distSqr(in.getBlockPos()) < 10_000
                                            || out != null && event.getHelm().distSqr(out.getBlockPos()) < 10_000)
                                    .map(event -> (event instanceof HelmPilotEvent.Seated ? "+" : "-") + event.getPilotName()).toList();
                            TestPlayers.remove(crew);
                            TestPlayers.remove(sitter);
                            StationGameTests.remove(server, space, pos, "CrewDock");
                            if (free != null) {
                                StationGameTests.remove(server, space, pos, free.getName());
                            }
                            helper.assertTrue(aboard, "let go, the crew member is not in the vessel's station: " + where);
                            helper.assertTrue(own, "let go, the crew member flies " + out);
                            helper.assertTrue(since.isEmpty(), "the release told of a pilot, though the same one flies: " + since);
                            helper.succeed();
                        });
                    });
                });
            });
        });
    }

    /** Whoever lies in a Bunk lies in it still once the vessel has docked and been let go, though a Crew Station and the Helm stand right beside it. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aSleeperStaysInTheBunkThroughADock(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_931_000, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        space.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, true);
        int x = pos.getX(), y = pos.getY(), z = pos.getZ();
        String vessel = "vr_test_" + x;
        helper.startSequence().thenIdle(5).thenExecute(() -> {
            AeronauticsGameTests.clearArea(server, space, pos);
            AeronauticsGameTests.command(server, space, pos, "fill " + x + " " + y + " " + (z + 5) + " " + x + " " + y + " " + (z + 8) + " minecraft:stone");
            space.setBlock(pos.offset(0, 1, 8), ModBlocks.HELM.get().defaultBlockState(), 3);
            space.setBlock(pos.offset(0, 1, 6), ModBlocks.BUNK.get().defaultBlockState(), 3);
            space.setBlock(pos.offset(0, 1, 5), ModBlocks.CREW_STATION.get().defaultBlockState(), 3);
            AeronauticsGameTests.command(server, space, pos, "sable assemble connected " + x + " " + y + " " + (z + 5));
            AeronauticsGameTests.nameShip(server, space, pos.south(6));
        }).thenIdle(2).thenExecute(() -> {
            space.setBlock(pos, ModBlocks.STATION_CORE.get().defaultBlockState(), 3);
            space.setBlock(pos.south(), Blocks.STONE.defaultBlockState(), 3);
            AeronauticsGameTests.command(server, space, pos, "setblock " + x + " " + y + " " + (z + 2) + " void_reclaimer:docking_clamp[facing=south]");
            StationCoreBlockEntity core = (StationCoreBlockEntity) space.getBlockEntity(pos);
            core.setStationName("BunkDock");
            helper.assertTrue(StationAssembly.assemble(core) == StationAssembly.Result.ASSEMBLED, "station assembly failed");
        }).thenIdle(5).thenExecute(() -> {
            ServerSubLevel visitor = StationGameTests.shipNamed(space, vessel);
            RigidBodyHandle.of(visitor).teleport(new Vector3d(visitor.logicalPose().position()).add(0, 0, -1.9), new Quaterniond(visitor.logicalPose().orientation()));
        }).thenIdle(5).thenExecute(() -> {
            ServerSubLevel visitor = StationGameTests.shipNamed(space, vessel);
            Vec3 middle = new Vec3(visitor.logicalPose().position().x(), visitor.logicalPose().position().y(), visitor.logicalPose().position().z());
            BunkBlockEntity bunk = (BunkBlockEntity) space.getBlockEntity(Ships.chairNearest(space, visitor, middle, BunkBlockEntity.class));
            ServerPlayer sleeper = member(helper, space, "vrSleeper", middle.add(0, 3, 0));
            helper.assertTrue(bunk.seat(sleeper), "the sleeper could not lie down");
            DockingClampBlockEntity clamp = StationGameTests.clampOf(space, "BunkDock");
            var docked = clamp.dock();
            helper.assertTrue(docked == DockingClampBlockEntity.Status.DOCKED, "the clamp did not dock: " + docked);
            helper.runAfterDelay(5, () -> {
                String at = lyingIn(space, sleeper);
                helper.assertTrue(at.isEmpty(), "docked, the sleeper " + at);
                helper.assertTrue(clamp.release() == DockingClampBlockEntity.Status.RELEASED, "the clamp did not let go");
                helper.runAfterDelay(5, () -> {
                    String after = lyingIn(space, sleeper);
                    ServerSubLevel free = sleeper.getVehicle() instanceof HelmSeat seat ? Ships.shipAt(space, seat.helmPos()) : null;
                    TestPlayers.remove(sleeper);
                    StationGameTests.remove(server, space, pos, "BunkDock");
                    if (free != null) {
                        StationGameTests.remove(server, space, pos, free.getName());
                    }
                    helper.assertTrue(after.isEmpty(), "let go, the sleeper " + after);
                    helper.succeed();
                });
            });
        });
    }

    /** What is wrong with {@code sleeper} lying in a Bunk, or "". */
    private static String lyingIn(ServerLevel space, ServerPlayer sleeper) {
        if (!(sleeper.getVehicle() instanceof HelmSeat seat)) {
            return "rides " + sleeper.getVehicle();
        }
        return space.getBlockEntity(seat.helmPos()) instanceof BunkBlockEntity bunk && bunk.occupant() == sleeper ? "" : "is in " + space.getBlockState(seat.helmPos());
    }

    /** A crew member flying, and the Helm's sitter with them, come out of the Atmospheric Portal in their own chairs, the same one flying. */
    @GameTest(template = "empty", timeoutTicks = 600, batch = "crew_station_portal")
    public static void theCrewCrossesThePortalInItsChairs(GameTestHelper helper) {
        BlockPos origin = new BlockPos(1_856_000, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        ServerLevel earth = server.getLevel(RuinedEarth.DIMENSION);
        ShipPortalGameTests.force(space, origin);
        BlockPos ship = origin.east(ShipPortalGameTests.WIDTH / 2).above(1).north(5);
        String name = "vr_test_" + ship.getX();
        ServerPlayer[] crew = new ServerPlayer[2];
        boolean[] crossed = new boolean[1];
        helper.startSequence().thenIdle(5).thenExecute(() -> {
            AeronauticsGameTests.clearArea(server, space, origin);
            ShipPortalGameTests.buildFrame(space, origin, net.minecraft.core.Direction.EAST);
            helper.assertTrue(AtmosphericPortals.tryLight(space, origin.below()), "the frame did not light");
            AeronauticsGameTests.command(server, space, ship, "fill " + ship.getX() + " " + ship.getY() + " " + (ship.getZ() - 1) + " " + ship.getX() + " " + ship.getY() + " "
                    + (ship.getZ() + 1) + " minecraft:stone");
            AeronauticsGameTests.command(server, space, ship, "setblock " + ship.getX() + " " + (ship.getY() + 1) + " " + (ship.getZ() + 1) + " void_reclaimer:helm[facing=south]");
            AeronauticsGameTests.command(server, space, ship, "setblock " + ship.getX() + " " + (ship.getY() + 1) + " " + (ship.getZ() - 1) + " void_reclaimer:crew_station[facing=south]");
            AeronauticsGameTests.command(server, space, ship, "sable assemble connected " + ship.getX() + " " + ship.getY() + " " + ship.getZ());
            // In the tick it is made, as in the dock test: a ship the register named first crosses under that name, is not found, and lies where the next one lands.
            AeronauticsGameTests.nameShip(server, space, ship);
        }).thenIdle(2).thenExecute(() -> {
            ServerSubLevel body = StationGameTests.shipNamed(space, name);
            Vec3 at = Vec3.atCenterOf(ship.above(3));
            HelmBlockEntity helm = Ships.helmNearest(space, body, at);
            CrewStationBlockEntity station = (CrewStationBlockEntity) space.getBlockEntity(Ships.chairNearest(space, body, at, CrewStationBlockEntity.class));
            crew[0] = member(helper, space, "vrSitter", at);
            crew[1] = member(helper, space, "vrCrew", at);
            helper.assertTrue(station.seat(crew[1]), "the crew member could not sit");
            CrewControls.key(crew[1]);
            helper.assertTrue(helm.seat(crew[0]), "the sitter could not sit");
            flies(helper, helm, crew[1], "before the crossing");
            RigidBodyHandle.of(body).addLinearAndAngularVelocity(new Vector3d(0, 0, 3), new Vector3d());
        }).thenWaitUntil(() -> helper.assertTrue(StationGameTests.shipNamed(earth, name) != null, "not across yet")).thenIdle(20).thenExecute(() -> {
            ServerSubLevel arrived = StationGameTests.shipNamed(earth, name);
            ServerPlayer sitter = server.getPlayerList().getPlayer(crew[0].getUUID());
            ServerPlayer flier = server.getPlayerList().getPlayer(crew[1].getUUID());
            HelmBlockEntity helm = arrived == null ? null : Ships.helmNearest(earth, arrived, Vec3.ZERO);
            boolean seated = arrived != null && flier.getVehicle() instanceof HelmSeat seat && seat.atStation() && earth.getBlockEntity(seat.helmPos()) instanceof CrewStationBlockEntity
                    && Ships.shipAt(earth, seat.helmPos()) == arrived;
            String report = "the Helm's sitter " + (helm == null ? "-" : name(helm.sitter())) + ", flying " + (helm == null ? "-" : name(helm.pilot())) + ", the crew member rides "
                    + flier.getVehicle() + " in " + flier.level().dimension().location() + ", told " + (arrived == null ? "-" : told(arrived.getUniqueId()));
            boolean right = helm != null && helm.sitter() == sitter && helm.pilot() == flier;
            boolean quiet = arrived != null && told(arrived.getUniqueId()).isEmpty();
            TestPlayers.remove(sitter);
            TestPlayers.remove(flier);
            if (arrived != null) {
                AeronauticsGameTests.command(server, earth, BlockPos.containing(arrived.logicalPose().position().x(), arrived.logicalPose().position().y(),
                        arrived.logicalPose().position().z()), "sable remove @e[name=" + name + ",limit=1]");
            }
            ShipPortalGameTests.takeDownFrame(server, space, origin, net.minecraft.core.Direction.EAST);
            helper.assertTrue(seated, "the crew member did not cross in their chair: " + report);
            helper.assertTrue(right, "the wrong one flies beyond the portal: " + report);
            helper.assertTrue(quiet, "the crossing told of a pilot: " + report);
        }).thenSucceed();
    }
}
