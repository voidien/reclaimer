package com.voidreclaimer.network;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.VoidReclaimerRegistries;
import com.voidreclaimer.api.blackhole.VesselStanding;
import com.voidreclaimer.api.body.ModuleKind;
import com.voidreclaimer.asteroid.OreProspector;
import com.voidreclaimer.body.Cosmetics;
import com.voidreclaimer.core.BackupCoreList;
import com.voidreclaimer.dust.DustData;
import com.voidreclaimer.dust.DustKinds;
import com.voidreclaimer.dust.SensorPulse;
import com.voidreclaimer.fabricator.FabricatorRules;
import com.voidreclaimer.fabricator.StockOrder;
import com.voidreclaimer.fabricator.StockOrders;
import com.voidreclaimer.fabricator.StorageView;
import com.voidreclaimer.flight.FlightInput;
import com.voidreclaimer.link.FarScreenRow;
import com.voidreclaimer.link.ShellOrder;
import com.voidreclaimer.link.ShellRow;
import com.voidreclaimer.link.WreckFinder;
import com.voidreclaimer.relic.RelicScanner;
import com.voidreclaimer.ship.Attitude;
import com.voidreclaimer.ship.DockingApproach;
import com.voidreclaimer.ship.HelmBlockEntity;
import com.voidreclaimer.ship.PilotInput;
import com.voidreclaimer.ship.jump.JumpDrives;
import com.voidreclaimer.ship.jump.JumpList;
import com.voidreclaimer.space.GravityMode;
import com.voidreclaimer.space.GravitySync;
import com.voidreclaimer.space.OrbitReadout;
import com.voidreclaimer.space.SpinSync;
import com.voidreclaimer.station.DockingClampBlockEntity;
import io.netty.buffer.Unpooled;
import java.io.IOException;
import java.lang.reflect.Array;
import java.lang.reflect.Field;
import java.lang.reflect.RecordComponent;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/**
 * Every message {@link ModPayloads} registers comes back from its {@code STREAM_CODEC} as it was sent, with nothing left over.
 *
 * <p>The list of messages is read from the registration calls in {@code ModPayloads.java} itself. Calling {@link ModPayloads#register}
 * needs NeoForge's network registry, which only exists once the game has started, and this test runs in {@code fastTest}, where it has
 * not; scanning the package for classes would also find messages that are written but never registered. Reading the calls lists exactly
 * what is registered, and the test checks that it found as many messages as there are {@code registrar.} calls, so a call written another
 * way fails here instead of being missed.
 *
 * <p>Most messages are checked in every run, {@code fastTest} included. The few whose samples need the game (an item, a block or text)
 * are listed apart in {@link #gameSamples} and checked only where the game has started: the full {@code ./gradlew test}.
 *
 * <p>Each sample uses values unlike each other, so a codec that swaps two fields of one type, or drops one, sends back something else.
 * Doubles that a codec writes as floats use values a float holds exactly.
 */
class EveryPayloadRoundTripsTest {
    private static final String SOURCE = "src/main/java/com/voidreclaimer/network/ModPayloads.java";
    private static final Pattern CALL = Pattern.compile("registrar\\.playTo(?:Client|Server)\\(\\s*([A-Z][\\w.]*)\\.TYPE\\s*,\\s*\\1\\.STREAM_CODEC\\s*,");

    private static final UUID SHIP = UUID.fromString("c74ed503-57ff-432c-921b-8b5d283e9a22");
    private static final UUID SHELL = UUID.fromString("0a89fb70-437e-45d2-a200-39a999f09ad9");
    private static final BlockPos AT = new BlockPos(-3, 70, 12);
    private static final BlockPos THERE = new BlockPos(1_500_016, -40, -7);
    private static final ResourceLocation RECIPE = VoidReclaimer.id("fabricator/plate");
    private static final GlobalPos CORE = GlobalPos.of(Level.OVERWORLD, new BlockPos(8, 64, -9));
    private static final GlobalPos SPACE = GlobalPos.of(ResourceKey.create(Registries.DIMENSION, VoidReclaimer.id("deep_space")),
            new BlockPos(-20, 90, 33));


    /** One sample of each registered message, by the name {@code ModPayloads.java} gives it. */
    private static Map<String, Supplier<Object>> samples() {
        Map<String, Supplier<Object>> s = new LinkedHashMap<>();
        s.put("ProbeChartPayload", () -> new ProbeChartPayload(-12, 70, 300, List.of(5, -3, 900, 0)));
        s.put("EditVesselPayload", () -> new EditVesselPayload(AT, Optional.of("Second Wind"), Optional.of(false)));
        s.put("VesselCallsPayload", () -> new VesselCallsPayload(Map.of(new java.util.UUID(5, -9), "Second Wind")));
        s.put("VesselLogPayload", () -> new VesselLogPayload(AT, "Second Wind", true, new VesselLogPayload.Log(412, 37, 10_250.5, 3, 2)));
        s.put("HintPayload", () -> new HintPayload(VoidReclaimer.id("first_cloud"), true));
        s.put("FabricatorPatternsPayload", () -> new FabricatorPatternsPayload(AT, List.of(RECIPE, ResourceLocation.withDefaultNamespace("stick")), 4));
        s.put("FabricatorOrdersPayload", () -> new FabricatorOrdersPayload(AT, List.of(
                new StockOrders.Standing(new StockOrder(RECIPE, 16), 3, StockOrders.State.SHORT, FabricatorRules.Result.MISSING_ITEMS),
                new StockOrders.Standing(new StockOrder(ResourceLocation.withDefaultNamespace("bowl"), 2), 9, StockOrders.State.STOCKED,
                        FabricatorRules.Result.QUEUED)), 5));
        s.put("FabricatorFarBlockPayload", () -> {
            CompoundTag tag = new CompoundTag();
            tag.putInt("Progress", 37);
            tag.putString("Recipe", RECIPE.toString());
            return new FabricatorFarBlockPayload(AT, tag, new DustData(Map.of(DustKinds.ICE, 12.5f, DustKinds.METALLIC, 3.25f)));
        });
        s.put("ProbeAimPayload", () -> new ProbeAimPayload(AT, THERE));
        s.put("DisplayPointPayload", () -> new DisplayPointPayload(com.voidreclaimer.marks.display.DisplayPoints.Kind.CLICK, VoidReclaimer.id("world"), 7,
                "ui", "button", new net.minecraft.world.phys.Vec3(1.5, -2, 3.25)));
        s.put("FabricatorActionPayload", () -> new FabricatorActionPayload(AT, FabricatorActionPayload.Action.CANCEL, Optional.of(RECIPE), 6));
        s.put("ThrustInputPayload", () -> new ThrustInputPayload(new FlightInput((byte) 0b0101_1010)));
        s.put("BodyCrashPayload", () -> new BodyCrashPayload(1.5, -2.25, 3.125));
        s.put("GForcePayload", () -> new GForcePayload(4.75f));
        s.put("BodyHeadingPayload", () -> new BodyHeadingPayload(true, 91.5f, -12.25f, 3.125f));
        s.put("PilotInputPayload", () -> new PilotInputPayload(new PilotInput((short) 0b1010_0110_0101)));
        s.put("ControlsKeyPayload", () -> ControlsKeyPayload.INSTANCE);
        s.put("CrewControlsPayload", () -> new CrewControlsPayload(new BlockPos(-1, 60, -2), java.util.Optional.of(new BlockPos(4, 70, 5)), true, "Ada", false, true, false));
        s.put("PilotMousePayload", () -> new PilotMousePayload(0.375f, -1.5f));
        s.put("ToggleFlightSettingPayload", () -> new ToggleFlightSettingPayload(ToggleFlightSettingPayload.Setting.RCS_LOCK));
        s.put("DampenerFrameVerdictPayload", () -> new DampenerFrameVerdictPayload(true, java.util.Optional.of(new java.util.UUID(7L, 0x0fed_cba9_8765_4321L))));
        s.put("CarveBrushPayload", () -> new CarveBrushPayload(com.voidreclaimer.hull.CarveBrush.COLUMN));
        s.put("CarvePatternPayload", () -> new CarvePatternPayload(3, 7, true));
        s.put("DomeWidthPayload", () -> new DomeWidthPayload(11));
        s.put("MarkingPayload", () -> new MarkingPayload(com.voidreclaimer.VoidReclaimer.id("landing_circle")));
        s.put("PlateShapePayload", () -> new PlateShapePayload(Optional.of(com.voidreclaimer.hull.PlateShape.INNER_CORNER), Optional.of(new net.minecraft.world.phys.BlockHitResult(
                new net.minecraft.world.phys.Vec3(7.25, 81.5, -3.75), net.minecraft.core.Direction.NORTH, new net.minecraft.core.BlockPos(7, 81, -4), false))));
        s.put("PickDampenerFramePayload", () -> new PickDampenerFramePayload(java.util.Optional.of(new java.util.UUID(0x1234_5678_9abc_def0L, 42L))));
        s.put("SensorPulsePayload", SensorPulsePayload::new);
        s.put("EngageThrustersPayload", EngageThrustersPayload::new);
        s.put("ReplicatorActionPayload", () -> new ReplicatorActionPayload(ReplicatorActionPayload.Action.MOVE, Optional.of(RECIPE), 2, 5, 11));
        s.put("DesignsSeenPayload", () -> new DesignsSeenPayload(List.of(RECIPE, VoidReclaimer.id("mechanical_drill"))));
        s.put("OpenInventoryPayload", OpenInventoryPayload::new);
        s.put("NaniteRangePayload", () -> new NaniteRangePayload(23));
        s.put("WakerHoldPayload", () -> new WakerHoldPayload(true));
        s.put("TetherRecallPayload", () -> new TetherRecallPayload(true));
        s.put("CoreActionPayload", () -> new CoreActionPayload(AT, true, "Core by the drill"));
        s.put("RespawnChoicePayload", () -> new RespawnChoicePayload(Optional.of(CORE), Optional.of(SHELL)));
        s.put("BodyActionPayload", () -> new BodyActionPayload(BodyActionPayload.Action.REPAIR, "hull", ModuleKind.SENSOR, 3, 7,
                new Cosmetics(ResourceKey.create(VoidReclaimerRegistries.CASING, VoidReclaimer.id("brass")), 0x123456,
                        ResourceKey.create(VoidReclaimerRegistries.TRAIL, VoidReclaimer.id("sparks")),
                        Map.of("hull", new Cosmetics.SectionPaint(Optional.of(Cosmetics.ANDESITE), Optional.of(0xABCDEF))), 0x00FF7F),
                true, new BlockHitResult(new Vec3(1.5, 2.25, -3.125), Direction.EAST, new BlockPos(1, 2, -4), false)));
        s.put("OrderShellPayload", () -> new OrderShellPayload(Optional.of(AT), SHELL, ShellOrder.FOLLOW));
        s.put("OpenUplinkPayload", OpenUplinkPayload::new);
        s.put("SeparateBodyPayload", SeparateBodyPayload::new);
        s.put("BodyPushPayload", () -> new BodyPushPayload(-0.5, 0.25, 0.125));
        s.put("UnlinkPayload", UnlinkPayload::new);
        s.put("PickShellPayload", () -> new PickShellPayload(Optional.of(THERE), SHELL));
        s.put("OpenFarScreenPayload", () -> new OpenFarScreenPayload(SPACE));
        s.put("RenameBlockPayload", () -> new RenameBlockPayload(SPACE, net.minecraft.resources.ResourceLocation.withDefaultNamespace("chest"), "x".repeat(RenameBlockPayload.WIRE_LENGTH)));
        s.put("PinBlockPayload", () -> new PinBlockPayload(SPACE, net.minecraft.resources.ResourceLocation.withDefaultNamespace("chest"), true));
        s.put("PinPlacesPayload", () -> new PinPlacesPayload(List.of(new PinPlacesPayload.Place(SPACE, new Vec3(1.5, -40.25, 1e7)),
                new PinPlacesPayload.Place(GlobalPos.of(SPACE.dimension(), THERE), Vec3.ZERO))));
        s.put("AskFarScreensPayload", AskFarScreensPayload::new);
        s.put("AskControlRowsPayload", AskControlRowsPayload::new);
        s.put("ControlSettingPayload", () -> new ControlSettingPayload(SPACE, net.minecraft.resources.ResourceLocation.withDefaultNamespace("chest"),
                VoidReclaimer.id("gravity_generator/radius"), new ControlSettingPayload.Value.Step((byte) -1, true)));
        s.put("AskBlockNamePayload", () -> new AskBlockNamePayload(THERE));
        s.put("BlockNamePayload", () -> new BlockNamePayload(AT, Optional.of("\u2604".repeat(BlockNamePayload.NAME_CHARS))));
        s.put("AskJumpListPayload", () -> new AskJumpListPayload(Optional.of(AT)));
        s.put("ChooseJumpPayload", () -> new ChooseJumpPayload("Home rock", true));
        s.put("MarkJumpPayload", () -> new MarkJumpPayload("Ice field", true, Optional.of(THERE)));
        s.put("WaypointPayload", () -> new WaypointPayload(WaypointPayload.Action.ADD_AT, "Ice field", "Rock", Optional.of(new net.minecraft.world.phys.Vec3(1.5, -2, 3e7)), 0x43D5EA, true));
        s.put("HopShellPayload", () -> new HopShellPayload(SHELL));
        s.put("RecoverShellPayload", () -> new RecoverShellPayload(Optional.of(AT), SHELL));
        s.put("LaunchStreakPayload", () -> new LaunchStreakPayload(THERE, true));
        s.put("HeldStatePayload", () -> HeldStatePayload.held(42, SHIP, Direction.WEST, 0.0625, new Vec3(20_481_032.5, 2.0, 20_481_036.25),
                new Vec3(0.01, -0.08, 0.3), true, new Vec3(0.6, 0.0, -0.8), true, false, -137.5f).placedByServer());
        s.put("GForceStatePayload", () -> new GForceStatePayload(2.5f, 0.75f, 6.25f, 12.5f));
        s.put("ClosingWarningPayload", () -> new ClosingWarningPayload(2.75f, 40.5f));
        s.put("CrashShakePayload", () -> new CrashShakePayload(312.5f));
        s.put("SensorContactsPayload", () -> new SensorContactsPayload(512, List.of(
                new SensorContactsPayload.Far(SHIP, new Vec3(1.5e7 + 0.25, 70.125, -3.0e7 - 0.5), new Vec3(-12.5, 0.25, 3.0), 24.5f, true, true),
                new SensorContactsPayload.Far(new java.util.UUID(5, 6), new Vec3(1, 2, 3), Vec3.ZERO, 7f, false, false))));
        s.put("BalanceViewPayload", () -> new BalanceViewPayload(true));
        s.put("ShipBalancePayload", () -> new ShipBalancePayload(Optional.of(new com.voidreclaimer.ship.balance.ShipBalance(SHIP, 1234.5,
                new Vec3(1.5e7 + 0.25, 70.125, -3.0e7 - 0.5), new Vec3(-310.75, 88.5, 1_204.0625), List.of(
                        new com.voidreclaimer.ship.balance.ShipBalance.Thruster(THERE, new Vec3(1_500_017.5, -38.5, -5.5), new Vec3(0.0, 0.6, -0.8), 12.5, 40.0, 0.75, true),
                        new com.voidreclaimer.ship.balance.ShipBalance.Thruster(AT, new Vec3(-2.5, 70.5, 12.5), new Vec3(1.0, 0.0, 0.0), 0.0, 8.25, 0.125, false))))));
        s.put("CrewTurnPayload", () -> new CrewTurnPayload(new org.joml.Quaternionf(0.125f, -0.5f, 0.25f, 0.8125f), true));
        s.put("DebugAttractorPayload", () -> new DebugAttractorPayload(true, 10.5, -20.25, 30.125, 7.5f));
        s.put("BlackHoleNearPayload", () -> new BlackHoleNearPayload(1.5, 2.5, 3.5, 40.0, 0.125, 900.0, 80.0));
        s.put("KnownBlackHolesPayload", () -> new KnownBlackHolesPayload(List.of(
                new KnownBlackHolesPayload.Known(new Vec3(1e6, 64.5, -2e6), 48.0, VoidReclaimer.id("dense"))), true));
        s.put("BlackHoleSightPayload", () -> new BlackHoleSightPayload(List.of(new BlackHoleSightPayload.Seen(new Vec3(-5.5, 6.25, 7.125), 30.0, 4000.0))));
        s.put("GravimeterPayload", () -> new GravimeterPayload(Optional.of(
                new GravimeterPayload.Reading(new Vec3(100.5, 64.25, -8.75), 22.0, VoidReclaimer.id("dense"), true)),
                Optional.of(new GravimeterPayload.Vessel(new com.voidreclaimer.space.OrbitPlot.Hole(new Vec3(1.5e6 + 0.5, 64.25, -2e6 - 0.75), 4.5e6, 48.0, 960.0),
                        new Vec3(1.5e6 + 300.125, 70.5, -2e6 + 12.25), new Vec3(-1.5, 0.25, 96.125)))));
        s.put("SwarmStatusPayload", () -> new SwarmStatusPayload(Optional.of(new SwarmStatusPayload.Status(5_000_000_000L, 3, 75, 0))));
        s.put("HudPanelsPayload", () -> new HudPanelsPayload(List.of(new com.voidreclaimer.marks.ProgramPanel(12, "Reactor",
                List.of(new com.voidreclaimer.marks.ProgramPanel.Line(1, "Fuel 82%", 0x55FF55), new com.voidreclaimer.marks.ProgramPanel.Line(3, "Online", -1)),
                List.of(new com.voidreclaimer.marks.ProgramPanel.Gauge(2, "Heat", 0.3f, -1))))));
        s.put("DisplayScenePayload", () -> new DisplayScenePayload(new com.voidreclaimer.marks.display.DisplayChange.Layer(VoidReclaimer.id("world"), 12, "hull",
                com.voidreclaimer.marks.ar.ArGroup.NEW.update(com.voidreclaimer.marks.ar.ArGroup.Options.NONE
                        .withFrame(com.voidreclaimer.marks.ar.ArGroup.Frame.VESSEL).withVessel(SHIP.toString()).withPlace(1.5, -2.25, 3.125)
                        .withYaw(45).withScale(2).withShown(false)))));
        s.put("GravityFieldsPayload", () -> new GravityFieldsPayload(
                List.of(new GravitySync.Sent(GravityMode.PLANE, Optional.of(SHIP), new Vec3(1.5e7 + 0.5, 64.5, 2.5), Direction.WEST, 41.2, -0.04,
                        Optional.of(new Vec3(3.5, 4.5, 5.5)))),
                List.of(new GravitySync.Far(SHIP, new Vec3(1.5e7 + 0.25, 90.0, -40.75), 0.1, -0.2, 0.3, 0.927, new Vec3(8.5, 64.5, 2.5),
                        new Vec3(1.0, 2.0, 3.0)))));
        s.put("ShipSpinsPayload", () -> new ShipSpinsPayload(List.of(new SpinSync.Spin(SHIP, new Vec3(0.01, -0.02, 0.03), new Vec3(5.5, 6.5, 7.5)))));
        s.put("AddSpeedPayload", () -> new AddSpeedPayload(0.5, -1.25, 2.0, java.util.Optional.of(new AddSpeedPayload.Frame(new java.util.UUID(7L, 9L), new net.minecraft.world.phys.Vec3(736_600.25, -651.5, 9_000.125), new net.minecraft.world.phys.Vec3(0.5, -0.125, 0.75)))));
        s.put("DebugStillPayload", () -> new DebugStillPayload(true));
        s.put("DebugLookPayload", () -> new DebugLookPayload(-1.5, 2.5, -3.5, true));
        s.put("HeldMovePayload", () -> new HeldMovePayload(SHIP, Direction.SOUTH, new Vec3(20_481_032.5, 2.0, 20_481_036.25), new Vec3(0.02, -0.04, 0.06),
                new Vec3(0.0, 0.6, 0.8)));
        s.put("SensorEchoPayload", () -> new SensorEchoPayload(new Vec3(0.5, -0.5, 0.25), SensorPulse.Strength.MODERATE, Optional.of(DustKinds.ICE)));
        s.put("StationPreviewPayload", () -> new StationPreviewPayload(true, new BlockPos(-1, 60, -2), new BlockPos(4, 70, 5),
                List.of(new BlockPos(-1, 60, -2), new BlockPos(4, 70, 5)), List.of(new BlockPos(4, 70, 5))));
        s.put("HelmReadoutPayload", () -> new HelmReadoutPayload(new HelmBlockEntity.Readout(true, 12,
                new double[] {0.5, -0.5, 0.25, -0.25, 1.0, -1.0}, new double[] {0.125, -0.125, 0.75, -0.75, 0.0, 1.5}, 320.5, 1000.0, 4500, 9000,
                new double[] {1.5, -2.5, 3.5}, new double[] {0.25, 0.5, -0.75}, new Attitude(5.5, -10.25, 270.0), "Gull", true, "Ring station",
                new DockingApproach("Ring station", 24.5, -1.25, new double[] {0.5, -0.25, 0.125}, 3.5, 1.75, 4.0, true, false, true,
                        DockingClampBlockEntity.Status.MISALIGNED, new Vec3(1_000_000.5, 64.25, -3.125)),
                40.0, 2.5, 0.75, 1.0, "Ice field", true,
                new OrbitReadout(VesselStanding.Standing.ORBIT, 4.5, 3.25, 9.5, 600.0, 1.5, 12.0, true))));
        s.put("SignalMapperPayload", () -> new SignalMapperPayload(new byte[] {1, -2, 3, 127, -128, 0, 42}, 96));
        s.put("ServerConfigPayload", () -> new ServerConfigPayload("[flight]\n\trollSpeed = 123.0\n# \u00e9\n".getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        s.put("SwarmMarksPayload", () -> new SwarmMarksPayload(java.util.List.of(
                new com.voidreclaimer.dyson.SwarmMapping.Mark(412.5, -87.25, false, java.util.Optional.of(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("void_reclaimer", "distress"))),
                new com.voidreclaimer.dyson.SwarmMapping.Mark(-20_000.0, 5.5, true, java.util.Optional.empty()))));
        s.put("WreckFinderPayload", () -> new WreckFinderPayload(List.of(new WreckFinder.Mark(new Vec3(10.5, 20.5, -30.5), true, false),
                new WreckFinder.Mark(new Vec3(-1.25, 0.0, 2.5), false, true))));
        s.put("RelicBeaconsPayload", () -> new RelicBeaconsPayload(List.of(new com.voidreclaimer.relic.RelicBeacons.Beacon(AT, com.voidreclaimer.api.relic.RelicSignal.DISTRESS), new com.voidreclaimer.relic.RelicBeacons.Beacon(THERE, ResourceLocation.fromNamespaceAndPath("somepack", "hum")))));
        s.put("RelicScanPayload", RelicScanPayload::new);
        s.put("RelicScanPayload.Result", () -> new RelicScanPayload.Result(List.of(new RelicScanner.Mark(AT, 3, com.voidreclaimer.api.relic.RelicSignal.ANOMALY), new RelicScanner.Mark(THERE, 1, ResourceLocation.fromNamespaceAndPath("somepack", "hum")))));
        s.put("ShellListPayload", () -> new ShellListPayload(Optional.of(AT), List.of(
                new ShellRow(SHELL, 2, "void_reclaimer:deep_space", 140.5, ShellRow.READY, 0.75f, true, 0.5f)), true));
        s.put("FarScreenListPayload", () -> new FarScreenListPayload(List.of(
                new FarScreenRow(SPACE, Optional.of(VoidReclaimer.id("fabricator")), 64.5, FarScreenRow.READY, 0.25f))));
        s.put("GridDronesPayload", EveryPayloadRoundTripsTest::gridDronesAtTheCaps);
        s.put("JumpListPayload", () -> new JumpListPayload(List.of(new JumpList.Row("Home rock", "mark", 2500.5, 12_000L, "")), true,
                new JumpDrives.Pool(2, 6_000L, 20_000L), "Ice field", 80, Optional.of(AT)));
        s.put("DeathShellsPayload", () -> new DeathShellsPayload(List.of(
                new ShellRow(SHELL, 4, "minecraft:overworld", 12.25, ShellRow.READY, 0.5f, false, 1.0f)), true, 42, 18));
        // The list's waiting cores stay on the server by design, so the sample has none.
        s.put("DeathCoresPayload", () -> new DeathCoresPayload(new BackupCoreList(List.of(new BackupCoreList.Entry(CORE, "Core 1", 3, Optional.of(SHIP))),
                Optional.of(CORE))));
        s.put("BlueprintFilePayload", () -> new BlueprintFilePayload("Dev", "my vessel.nbt"));
        s.put("BlueprintFilePayload.Data", () -> new BlueprintFilePayload.Data("Dev", "ship.nbt", new byte[] {10, 20, -30, 40, 0, -1}));
        return s;
    }

    /**
     * The tab's rows at their caps (the grid's 256 rows and the far list's 256, each row with a name of 32 characters and 8 lines of 48),
     * every character one UTF-8 takes three bytes for, so the sample is the largest answer {@code control/ControlRows} can send.
     */
    private static ControlRowsPayload controlRowsAtTheCaps() {
        String name = "\u2604".repeat(ControlRowsPayload.NAME_CHARS);
        List<ControlRowsPayload.Section> sections = new ArrayList<>();
        for (int s = 0; s < 2; s++) {
            List<ControlRowsPayload.Row> rows = new ArrayList<>();
            for (int r = 0; r < ControlRowsPayload.MOST_SECTION_ROWS; r++) {
                List<String> lines = new ArrayList<>();
                for (int l = 0; l < ControlRowsPayload.MOST_LINES; l++) {
                    lines.add(String.valueOf((char) ('\u2600' + l)).repeat(ControlRowsPayload.LINE_CHARS - String.valueOf(r).length()) + r);
                }
                GlobalPos place = GlobalPos.of(SPACE.dimension(), new BlockPos(30_000_000 - r, -64 + s, -29_999_999 + r));
                List<ControlRowsPayload.Setting> settings = new ArrayList<>();
                // The answer's settings all on the first section's first rows, each row full: every kind on the first, choices at their caps after.
                for (int i = 0; s == 0 && r * ControlRowsPayload.MOST_ROW_SETTINGS < ControlRowsPayload.MOST_SETTINGS && i < ControlRowsPayload.MOST_ROW_SETTINGS; i++) {
                    settings.add(settingAtTheCaps(r, i));
                }
                rows.add(new ControlRowsPayload.Row(place, r % 2 == 0 ? Optional.empty() : Optional.of(VoidReclaimer.id("gravity_generator_" + r)),
                        r % 5 == 0 ? ResourceLocation.fromNamespaceAndPath("an_addon", "pipe_row_" + r) : VoidReclaimer.id("block"),
                        r == 0 ? -1.0 : r + 0.5, r % 3 == 0 ? "out_of_reach" : "ready", r / 256f, Optional.of(name), lines,
                        r == 1 ? Optional.empty() : Optional.of(new java.util.UUID(-1L - r, Long.MIN_VALUE + s)), settings));
            }
            sections.add(new ControlRowsPayload.Section(s == 0 ? VoidReclaimer.id("station") : ControlRowsPayload.REMOTE,
                    s == 0 ? Optional.of("\u2604".repeat(ControlRowsPayload.TITLE_CHARS)) : Optional.empty(), rows, s == 0 ? 7 : 0));
        }
        return new ControlRowsPayload(sections);
    }

    /**
     * Row {@code r}'s setting {@code i}: on row 0 a toggle and a number first, then choices of the most options of the most characters, one
     * UTF-8 takes three bytes for, each with a value text of the most bytes {@link ControlRowsPayload#fit} keeps.
     */
    private static ControlRowsPayload.Setting settingAtTheCaps(int r, int i) {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath("an_addon", "machine_" + r + "/setting_" + i);
        Component display = Component.literal("\u2604".repeat(38) + r % 10);
        ControlRowsPayload.Kind kind;
        if (r == 0 && i == 0) {
            kind = new ControlRowsPayload.Kind.Toggle(true);
        } else if (r == 0 && i == 1) {
            kind = new ControlRowsPayload.Kind.Slider(-1, 64, 0.05, 0.5, 0.35);
        } else {
            List<String> options = new ArrayList<>();
            for (int o = 0; o < ControlRowsPayload.MOST_OPTIONS; o++) {
                options.add(String.valueOf((char) ('\u2600' + o)).repeat(ControlRowsPayload.OPTION_CHARS));
            }
            kind = new ControlRowsPayload.Kind.Choice(options, i == 2 ? -1 : i % ControlRowsPayload.MOST_OPTIONS);
        }
        return new ControlRowsPayload.Setting(id, kind, display, i % 2 == 0);
    }

    /**
     * The Control tab's largest answer stays under the 1 MB a clientbound custom payload may take (vanilla's {@code
     * ClientboundCustomPayloadPacket}), and its caps hold a full grid and a full far list.
     */
    @Test
    void theControlRowsAtTheirCapsFitOnePacket() throws ReflectiveOperationException {
        assumeTrue(gameStarted(), "the rows' settings carry text, which needs the game: ./gradlew test runs this, fastTest does not");
        assertTrue(ControlRowsPayload.MOST_SECTION_ROWS >= com.voidreclaimer.control.GridRows.CAP
                && ControlRowsPayload.MOST_SECTION_ROWS >= com.voidreclaimer.link.FarScreens.MOST
                && ControlRowsPayload.MOST_ROWS >= com.voidreclaimer.control.GridRows.CAP + com.voidreclaimer.link.FarScreens.MOST,
                "a section's cap is under a grid's or the far list's");
        RegistryAccess registries = RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
        ControlRowsPayload sample = controlRowsAtTheCaps();
        ControlRowsPayload.Setting full = sample.sections().get(0).rows().get(1).settings().get(0);
        assertTrue(full.display() == ControlRowsPayload.fit(full.display(), registries), "the sample's value text is over the cap fit keeps");
        Component longer = Component.literal(full.display().getString() + "\u2604".repeat(4));
        assertEquals(Component.literal("\u2604".repeat(ControlRowsPayload.VALUE_CHARS)), ControlRowsPayload.fit(longer, registries),
                "a value text over the cap is not sent cut to its plain text");
        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), registries);
        ControlRowsPayload.STREAM_CODEC.encode(buf, sample);
        int bytes = buf.readableBytes();
        assertTrue(bytes < 1_048_576, "the Control rows at their caps take " + bytes + " bytes, over the 1 MB a clientbound payload may take");
        assertTrue(bytes > 512 * 1_000, "the sample at the caps is only " + bytes + " bytes: it is not at the caps");
    }

    /**
     * The drones a grid lists at their caps (256 drones, each with an owner's name of 32 characters, 3 bytes each in UTF-8, a status and a
     * next stop of 32, and all six links), one in two not loaded.
     */
    private static GridDronesPayload gridDronesAtTheCaps() {
        List<GridDronesPayload.Drone> drones = new ArrayList<>();
        for (int d = 0; d < GridDronesPayload.MOST; d++) {
            List<GridDronesPayload.Link> links = new ArrayList<>();
            for (int l = 0; l < GridDronesPayload.MOST_LINKS; l++) {
                links.add(new GridDronesPayload.Link(com.voidreclaimer.control.GridDrones.KINDS.get(l), new BlockPos(20_480_000 + d, -64 + l, -29_999_999),
                        (d + l) % 2 == 0));
            }
            boolean loaded = d % 2 == 0;
            drones.add(new GridDronesPayload.Drone(new java.util.UUID(d, -d), d % 7 == 0 ? Optional.empty() : Optional.of("\u2604".repeat(GridDronesPayload.OWNER_CHARS)),
                    GlobalPos.of(SPACE.dimension(), new BlockPos(30_000_000 - d, 319, -29_999_999)), loaded ? d + 0.5 : -1.0,
                    loaded ? "w".repeat(GridDronesPayload.WORD_CHARS) : GridDronesPayload.NOT_LOADED, loaded ? "f".repeat(GridDronesPayload.WORD_CHARS) : "",
                    loaded ? d / 256f : -1f, links));
        }
        return new GridDronesPayload(drones, 3);
    }

    /** The drones answer at its caps fits one packet, and its cap holds a grid's. */
    @Test
    void theGridDronesAtTheirCapsFitOnePacket() {
        assertTrue(GridDronesPayload.MOST >= com.voidreclaimer.control.GridRows.CAP, "the drones' cap is under a grid's");
        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
        GridDronesPayload.STREAM_CODEC.encode(buf, gridDronesAtTheCaps());
        int bytes = buf.readableBytes();
        assertTrue(bytes < 1_048_576, "the drones at their caps take " + bytes + " bytes, over the 1 MB a clientbound payload may take");
        assertTrue(bytes > 256 * 100, "the sample at the caps is only " + bytes + " bytes: it is not at the caps");
    }

    /** A name over its cap is cut, never between the halves of a character outside the Basic Multilingual Plane. */
    @Test
    void aLongNameIsCutToItsCap() {
        assertEquals("abc", ControlRowsPayload.cap("abcdef", 3));
        assertEquals("abcdef", ControlRowsPayload.cap("abcdef", 6));
        String comet = "ab\uD83D\uDE80cd";
        assertEquals("ab", ControlRowsPayload.cap(comet, 3));
        assertEquals("ab\uD83D\uDE80", ControlRowsPayload.cap(comet, 4));
    }

    /**
     * The messages whose samples need the game: an item, a block or text can only be made, and its codec's class only loads, once the
     * game's registries are built, which a {@code fastTest} run never does (it fails with "Could not initialize class ItemStack" or
     * "Style$Serializer"). They are checked by {@link #theMessagesThatNeedTheGameComeBackToo} in the full unit run ({@code ./gradlew test},
     * in every build and the full CI), which boots the game, and skipped in {@code fastTest}. Keep this list to those.
     */
    private static Map<String, Supplier<Object>> gameSamples() {
        Map<String, Supplier<Object>> s = new LinkedHashMap<>();
        s.put("ControlRowsPayload", EveryPayloadRoundTripsTest::controlRowsAtTheCaps);
        s.put("ControlSettingAnswerPayload", () -> new ControlSettingAnswerPayload(SPACE, VoidReclaimer.id("gravity_generator/strength"), true,
                Component.translatable("screen.void_reclaimer.gravity_generator.percent", 40)));
        s.put("NoticePayload", () -> new NoticePayload(Component.literal("Hull breach"), Component.literal("Two blocks gone"), true));
        s.put("WreckWordsPayload", () -> new WreckWordsPayload(new com.voidreclaimer.relic.WreckWords(Component.literal("The Lots"), Component.literal("Forty seats."), true)));
        s.put("ObjectivesPayload", () -> new ObjectivesPayload(List.of(
                new ObjectivesPayload.Entry(Component.literal("Gather dust"), Component.literal("Fly into a cloud"), 0.25f, Component.literal("3 of 12")),
                new ObjectivesPayload.Entry(Component.literal("Build a drill"), Component.literal("Open the replicator"), 0.75f, Component.literal("")))));
        s.put("FabricatorStoragePayload", () -> new FabricatorStoragePayload(AT, List.of(new ItemStack(Items.IRON_INGOT, 12), ItemStack.EMPTY,
                new ItemStack(Items.STICK, 64))));
        s.put("FabricatorStorageViewPayload", () -> new FabricatorStorageViewPayload(AT, new StorageView.View(List.of(
                new StorageView.Entry(new ItemStack(Items.COPPER_INGOT), 5_000_000_000L), new StorageView.Entry(new ItemStack(Items.BOWL), 3L)), 7)));
        s.put("FabricatorStorageActionPayload", () -> new FabricatorStorageActionPayload(AT, FabricatorStorageActionPayload.Action.CLOSE,
                new ItemStack(Items.GOLD_NUGGET, 9), 5));
        s.put("FabricatorPutRefusedPayload", () -> new FabricatorPutRefusedPayload(AT, com.voidreclaimer.fabricator.StorageRefusal.NO_PLACE, new ItemStack(Items.GOLD_INGOT)));
        s.put("FabricatorPatternPayload", () -> new FabricatorPatternPayload(AT, 4, new ItemStack(Items.REDSTONE, 2)));
        s.put("StationSharePayload", () -> new StationSharePayload(AT, java.util.UUID.nameUUIDFromBytes("friend".getBytes()), true));
        s.put("StationSharesPayload", () -> new StationSharesPayload(AT, true, java.util.Optional.of(java.util.UUID.nameUUIDFromBytes("builder".getBytes())),
                List.of(new StationSharesPayload.Named(java.util.UUID.nameUUIDFromBytes("friend".getBytes()), "Friend"))));
        s.put("GhostsPayload", () -> new GhostsPayload(SHIP, List.of(AT, THERE), List.of(Blocks.STONE.defaultBlockState(), Blocks.GLASS.defaultBlockState())));
        s.put("OreProspectorPayload", () -> new OreProspectorPayload(List.of(new OreProspector.Mark(AT, Blocks.IRON_ORE),
                new OreProspector.Mark(THERE, Blocks.COPPER_ORE))));
        return s;
    }

    private static Path root() {
        Path path = Path.of("").toAbsolutePath();
        while (!Files.exists(path.resolve("CLAUDE.md"))) {
            path = path.getParent();
        }
        return path;
    }

    /** The messages {@code ModPayloads.java} registers, by the name it writes, in its order. */
    private static List<String> registered() throws IOException {
        String source = Files.readString(root().resolve(SOURCE));
        List<String> names = new ArrayList<>();
        Matcher matcher = CALL.matcher(source);
        while (matcher.find()) {
            names.add(matcher.group(1));
        }
        int calls = source.split("registrar\\.", -1).length - 1;
        assertEquals(calls, names.size(), "a registration in " + SOURCE + " written another way than registrar.playTo...(X.TYPE, X.STREAM_CODEC, ...): "
                + "this test can no longer list every message");
        assertTrue(names.size() > 50, "found only " + names.size() + " messages in " + SOURCE);
        return names;
    }

    /** The class a name in {@code ModPayloads.java} means: a nested one ("RelicScanPayload.Result") is {@code RelicScanPayload$Result}. */
    private static Class<?> classOf(String name) throws ClassNotFoundException {
        return Class.forName(ModPayloads.class.getPackageName() + "." + name.replace('.', '$'));
    }

    @Test
    void everyRegisteredMessageHasASample() throws IOException {
        List<String> registered = registered();
        Map<String, Supplier<Object>> samples = samples();
        Map<String, Supplier<Object>> game = gameSamples();
        Set<String> missing = new TreeSet<>(registered);
        missing.removeAll(samples.keySet());
        missing.removeAll(game.keySet());
        assertTrue(missing.isEmpty(), "registered in ModPayloads with no sample: " + missing + ". Add one to samples() in " + getClass().getSimpleName()
                + ", or to gameSamples() if it needs an item, a block or text");
        Set<String> stale = new TreeSet<>(samples.keySet());
        stale.addAll(game.keySet());
        stale.removeAll(registered);
        assertTrue(stale.isEmpty(), "a sample for a message ModPayloads no longer registers: " + stale);
        Set<String> both = new TreeSet<>(samples.keySet());
        both.retainAll(game.keySet());
        assertTrue(both.isEmpty(), "a sample in both lists: " + both);
    }

    /** A setting write's every value kind comes back as sent, NaN included (the server refuses it, not the codec), and a kind that is none is refused. */
    @Test
    void everyKindOfSettingValueComesBack() {
        for (ControlSettingPayload.Value value : List.of(new ControlSettingPayload.Value.Step((byte) 1, false), new ControlSettingPayload.Value.Step((byte) -1, true),
                new ControlSettingPayload.Value.On(true), new ControlSettingPayload.Value.On(false), new ControlSettingPayload.Value.Option("x".repeat(ControlSettingPayload.OPTION_CHARS)),
                new ControlSettingPayload.Value.Number(-0.35), new ControlSettingPayload.Value.Number(Double.NaN))) {
            io.netty.buffer.ByteBuf buf = Unpooled.buffer();
            ControlSettingPayload.Value.STREAM_CODEC.encode(buf, value);
            assertEquals(value, ControlSettingPayload.Value.STREAM_CODEC.decode(buf), "a setting value changed on the way");
            assertEquals(0, buf.readableBytes(), value + " left bytes over");
        }
        io.netty.buffer.ByteBuf none = Unpooled.buffer().writeByte(9);
        org.junit.jupiter.api.Assertions.assertThrows(io.netty.handler.codec.DecoderException.class, () -> ControlSettingPayload.Value.STREAM_CODEC.decode(none));
    }

    @Test
    void aVesselsOrbitComesBackRoundAHoleOrARock() {
        Vec3 at = new Vec3(1.5e6 + 300.125, 70.5, -2e6 + 12.25);
        Vec3 velocity = new Vec3(-1.5, 0.25, 9.125);
        for (GravimeterPayload.Vessel vessel : List.of(
                new GravimeterPayload.Vessel(new com.voidreclaimer.space.OrbitPlot.Hole(new Vec3(1.5e6 + 0.5, 64.25, -2e6 - 0.75), 4.5e6, 48.0, 960.0), at, velocity),
                new GravimeterPayload.Vessel(new com.voidreclaimer.space.OrbitPlot.Rock(new Vec3(1.5e6 + 260.5, 64.25, -2e6 + 0.5), 0.0625, 28.5, 54.75), at, velocity))) {
            GravimeterPayload sent = new GravimeterPayload(Optional.empty(), Optional.of(vessel));
            io.netty.buffer.ByteBuf buf = Unpooled.buffer();
            GravimeterPayload.STREAM_CODEC.encode(buf, sent);
            assertEquals(sent, GravimeterPayload.STREAM_CODEC.decode(buf), "a vessel's orbit changed on the way");
            assertEquals(0, buf.readableBytes(), vessel + " left bytes over");
        }
        org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class, () -> new GravimeterPayload.Vessel(null, null, Vec3.ZERO, Vec3.ZERO),
                "a vessel's orbit round nothing");
    }

    @Test
    void everyRegisteredMessageComesBackAsItWasSent() throws Exception {
        check(samples(), RegistryAccess.EMPTY);
    }

    @Test
    void theMessagesThatNeedTheGameComeBackToo() throws Exception {
        assumeTrue(gameStarted(), "fastTest does not start the game; ./gradlew test does");
        check(gameSamples(), RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY));
    }

    /** Whether the game's registries are built, read without touching a class that needs them (which would break it for this run). */
    private static boolean gameStarted() throws ReflectiveOperationException {
        Field field = Bootstrap.class.getDeclaredField("isBootstrapped");
        field.setAccessible(true);
        return field.getBoolean(null);
    }

    /** Sends each sample through its message's codec and back, and fails naming every message that came back different. */
    private static void check(Map<String, Supplier<Object>> samples, RegistryAccess registries) throws IOException {
        List<String> wrong = new ArrayList<>();
        for (String name : registered()) {
            Supplier<Object> sample = samples.get(name);
            if (sample == null) {
                continue;
            }
            try {
                Class<?> type = classOf(name);
                @SuppressWarnings("unchecked")
                StreamCodec<RegistryFriendlyByteBuf, Object> codec = (StreamCodec<RegistryFriendlyByteBuf, Object>) type.getField("STREAM_CODEC").get(null);
                Object sent = sample.get();
                if (sent.getClass() != type) {
                    wrong.add(name + ": the sample is a " + sent.getClass().getName());
                    continue;
                }
                RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), registries);
                codec.encode(buf, sent);
                Object back = codec.decode(buf);
                String difference = difference(name, sent, back);
                if (difference != null) {
                    wrong.add(difference);
                } else if (buf.readableBytes() != 0) {
                    wrong.add(name + ": " + buf.readableBytes() + " bytes left over after reading");
                }
            } catch (Exception | LinkageError e) {
                wrong.add(name + ": " + e);
            }
        }
        if (!wrong.isEmpty()) {
            fail(wrong.size() + " message(s) changed on the way:\n  " + String.join("\n  ", wrong));
        }
    }

    /**
     * Where {@code back} differs from {@code sent}, or null when it does not. Records are compared field by field, so a field holding an
     * array or a hit result (which do not compare by value) is still compared by what it holds.
     */
    private static String difference(String where, Object sent, Object back) throws ReflectiveOperationException {
        if (sent == back) {
            return null;
        }
        if (sent == null || back == null) {
            return where + ": sent " + sent + ", came back " + back;
        }
        if (sent.getClass().isArray()) {
            if (!back.getClass().isArray() || Array.getLength(sent) != Array.getLength(back)) {
                return where + ": sent " + Array.getLength(sent) + " values, came back " + (back.getClass().isArray() ? Array.getLength(back) : back);
            }
            for (int i = 0; i < Array.getLength(sent); i++) {
                String inside = difference(where + "[" + i + "]", Array.get(sent, i), Array.get(back, i));
                if (inside != null) {
                    return inside;
                }
            }
            return null;
        }
        if (sent instanceof List<?> list && back instanceof List<?> other) {
            if (list.size() != other.size()) {
                return where + ": sent " + list.size() + " entries, came back " + other.size();
            }
            for (int i = 0; i < list.size(); i++) {
                String inside = difference(where + "[" + i + "]", list.get(i), other.get(i));
                if (inside != null) {
                    return inside;
                }
            }
            return null;
        }
        if (sent instanceof Optional<?> optional && back instanceof Optional<?> other) {
            if (optional.isPresent() != other.isPresent()) {
                return where + ": sent " + optional + ", came back " + other;
            }
            return optional.isPresent() ? difference(where, optional.get(), other.get()) : null;
        }
        if (sent instanceof BlockHitResult hit && back instanceof BlockHitResult other) {
            boolean same = hit.getType() == other.getType() && hit.getBlockPos().equals(other.getBlockPos()) && hit.getDirection() == other.getDirection()
                    && hit.getLocation().equals(other.getLocation()) && hit.isInside() == other.isInside();
            return same ? null : where + ": sent the hit " + hit.getBlockPos() + " " + hit.getDirection() + " " + hit.getLocation()
                    + ", came back " + other.getBlockPos() + " " + other.getDirection() + " " + other.getLocation();
        }
        if (sent instanceof ItemStack stack && back instanceof ItemStack other) {
            return ItemStack.matches(stack, other) ? null : where + ": sent " + stack + ", came back " + other;
        }
        if (sent instanceof Record && sent.getClass() == back.getClass()) {
            for (RecordComponent component : sent.getClass().getRecordComponents()) {
                component.getAccessor().setAccessible(true);
                String inside = difference(where + "." + component.getName(), component.getAccessor().invoke(sent), component.getAccessor().invoke(back));
                if (inside != null) {
                    return inside;
                }
            }
            return null;
        }
        return sent.equals(back) ? null : where + ": sent " + sent + ", came back " + back;
    }
}
