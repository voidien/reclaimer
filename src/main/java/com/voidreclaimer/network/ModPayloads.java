package com.voidreclaimer.network;

import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/** Registers all custom payloads. Handlers run on the main thread (the registrar's default). */
public final class ModPayloads {
    /** Bumped whenever a codec changes (the owner's cp-protocol call), so a client on an older jar is refused at login. */
    private static final String PROTOCOL_VERSION = "21";

    private ModPayloads() {}

    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar(PROTOCOL_VERSION);
        registrar.playToClient(ProbeChartPayload.TYPE, ProbeChartPayload.STREAM_CODEC, ProbeChartPayload::handle);
        registrar.playToClient(NoticePayload.TYPE, NoticePayload.STREAM_CODEC, NoticePayload::handle);
        registrar.playToClient(ObjectivesPayload.TYPE, ObjectivesPayload.STREAM_CODEC, ObjectivesPayload::handle);
        registrar.playToClient(HintPayload.TYPE, HintPayload.STREAM_CODEC, HintPayload::handle);
        registrar.playToClient(FabricatorStoragePayload.TYPE, FabricatorStoragePayload.STREAM_CODEC, FabricatorStoragePayload::handle);
        registrar.playToClient(FabricatorStorageViewPayload.TYPE, FabricatorStorageViewPayload.STREAM_CODEC, FabricatorStorageViewPayload::handle);
        registrar.playToClient(FabricatorPatternsPayload.TYPE, FabricatorPatternsPayload.STREAM_CODEC, FabricatorPatternsPayload::handle);
        registrar.playToClient(StationSharesPayload.TYPE, StationSharesPayload.STREAM_CODEC, StationSharesPayload::handle);
        registrar.playToClient(FabricatorPutRefusedPayload.TYPE, FabricatorPutRefusedPayload.STREAM_CODEC, FabricatorPutRefusedPayload::handle);
        registrar.playToClient(FabricatorOrdersPayload.TYPE, FabricatorOrdersPayload.STREAM_CODEC, FabricatorOrdersPayload::handle);
        registrar.playToClient(FabricatorFarBlockPayload.TYPE, FabricatorFarBlockPayload.STREAM_CODEC, FabricatorFarBlockPayload::handle);
        registrar.playToClient(GhostsPayload.TYPE, GhostsPayload.STREAM_CODEC, GhostsPayload::handle);
        registrar.playToServer(DisplayPointPayload.TYPE, DisplayPointPayload.STREAM_CODEC, DisplayPointPayload::handle);
        registrar.playToClient(ShipBalancePayload.TYPE, ShipBalancePayload.STREAM_CODEC, ShipBalancePayload::handle);
        registrar.playToServer(BalanceViewPayload.TYPE, BalanceViewPayload.STREAM_CODEC, BalanceViewPayload::handle);
        registrar.playToServer(ProbeAimPayload.TYPE, ProbeAimPayload.STREAM_CODEC, ProbeAimPayload::handle);
        registrar.playToServer(FabricatorActionPayload.TYPE, FabricatorActionPayload.STREAM_CODEC, FabricatorActionPayload::handle);
        registrar.playToServer(FabricatorStorageActionPayload.TYPE, FabricatorStorageActionPayload.STREAM_CODEC, FabricatorStorageActionPayload::handle);
        registrar.playToServer(FabricatorPatternPayload.TYPE, FabricatorPatternPayload.STREAM_CODEC, FabricatorPatternPayload::handle);
        registrar.playToServer(StationSharePayload.TYPE, StationSharePayload.STREAM_CODEC, StationSharePayload::handle);
        registrar.playToServer(ThrustInputPayload.TYPE, ThrustInputPayload.STREAM_CODEC, ThrustInputPayload::handle);
        registrar.playToServer(BodyCrashPayload.TYPE, BodyCrashPayload.STREAM_CODEC, BodyCrashPayload::handle);
        registrar.playToServer(GForcePayload.TYPE, GForcePayload.STREAM_CODEC, GForcePayload::handle);
        registrar.playToServer(BodyHeadingPayload.TYPE, BodyHeadingPayload.STREAM_CODEC, BodyHeadingPayload::handle);
        registrar.playToServer(PilotInputPayload.TYPE, PilotInputPayload.STREAM_CODEC, PilotInputPayload::handle);
        registrar.playToServer(PilotMousePayload.TYPE, PilotMousePayload.STREAM_CODEC, PilotMousePayload::handle);
        registrar.playToServer(ToggleFlightSettingPayload.TYPE, ToggleFlightSettingPayload.STREAM_CODEC, ToggleFlightSettingPayload::handle);
        registrar.playToServer(PickDampenerFramePayload.TYPE, PickDampenerFramePayload.STREAM_CODEC, PickDampenerFramePayload::handle);
        registrar.playToServer(SensorPulsePayload.TYPE, SensorPulsePayload.STREAM_CODEC, SensorPulsePayload::handle);
        registrar.playToServer(ReplicatorActionPayload.TYPE, ReplicatorActionPayload.STREAM_CODEC, ReplicatorActionPayload::handle);
        registrar.playToServer(DesignsSeenPayload.TYPE, DesignsSeenPayload.STREAM_CODEC, DesignsSeenPayload::handle);
        registrar.playToServer(OpenInventoryPayload.TYPE, OpenInventoryPayload.STREAM_CODEC, OpenInventoryPayload::handle);
        registrar.playToServer(WakerHoldPayload.TYPE, WakerHoldPayload.STREAM_CODEC, WakerHoldPayload::handle);
        registrar.playToClient(WreckWordsPayload.TYPE, WreckWordsPayload.STREAM_CODEC, WreckWordsPayload::handle);
        registrar.playToServer(NaniteRangePayload.TYPE, NaniteRangePayload.STREAM_CODEC, NaniteRangePayload::handle);
        registrar.playToServer(TetherRecallPayload.TYPE, TetherRecallPayload.STREAM_CODEC, TetherRecallPayload::handle);
        registrar.playToServer(CoreActionPayload.TYPE, CoreActionPayload.STREAM_CODEC, CoreActionPayload::handle);
        registrar.playToServer(RespawnChoicePayload.TYPE, RespawnChoicePayload.STREAM_CODEC, RespawnChoicePayload::handle);
        registrar.playToServer(BodyActionPayload.TYPE, BodyActionPayload.STREAM_CODEC, BodyActionPayload::handle);
        registrar.playToServer(OrderShellPayload.TYPE, OrderShellPayload.STREAM_CODEC, OrderShellPayload::handle);
        registrar.playToServer(OpenUplinkPayload.TYPE, OpenUplinkPayload.STREAM_CODEC, OpenUplinkPayload::handle);
        registrar.playToServer(SeparateBodyPayload.TYPE, SeparateBodyPayload.STREAM_CODEC, SeparateBodyPayload::handle);
        registrar.playToServer(BodyPushPayload.TYPE, BodyPushPayload.STREAM_CODEC, BodyPushPayload::handle);
        registrar.playToServer(UnlinkPayload.TYPE, UnlinkPayload.STREAM_CODEC, UnlinkPayload::handle);
        registrar.playToServer(PickShellPayload.TYPE, PickShellPayload.STREAM_CODEC, PickShellPayload::handle);
        registrar.playToServer(OpenFarScreenPayload.TYPE, OpenFarScreenPayload.STREAM_CODEC, OpenFarScreenPayload::handle);
        registrar.playToServer(RenameBlockPayload.TYPE, RenameBlockPayload.STREAM_CODEC, RenameBlockPayload::handle);
        registrar.playToServer(PinBlockPayload.TYPE, PinBlockPayload.STREAM_CODEC, PinBlockPayload::handle);
        registrar.playToClient(PinPlacesPayload.TYPE, PinPlacesPayload.STREAM_CODEC, PinPlacesPayload::handle);
        registrar.playToServer(ControlSettingPayload.TYPE, ControlSettingPayload.STREAM_CODEC, ControlSettingPayload::handle);
        registrar.playToServer(AskFarScreensPayload.TYPE, AskFarScreensPayload.STREAM_CODEC, AskFarScreensPayload::handle);
        registrar.playToServer(AskControlRowsPayload.TYPE, AskControlRowsPayload.STREAM_CODEC, AskControlRowsPayload::handle);
        registrar.playToServer(AskBlockNamePayload.TYPE, AskBlockNamePayload.STREAM_CODEC, AskBlockNamePayload::handle);
        registrar.playToServer(AskJumpListPayload.TYPE, AskJumpListPayload.STREAM_CODEC, AskJumpListPayload::handle);
        registrar.playToServer(ChooseJumpPayload.TYPE, ChooseJumpPayload.STREAM_CODEC, ChooseJumpPayload::handle);
        registrar.playToServer(MarkJumpPayload.TYPE, MarkJumpPayload.STREAM_CODEC, MarkJumpPayload::handle);
        registrar.playToServer(WaypointPayload.TYPE, WaypointPayload.STREAM_CODEC, WaypointPayload::handle);
        registrar.playToServer(HopShellPayload.TYPE, HopShellPayload.STREAM_CODEC, HopShellPayload::handle);
        registrar.playToServer(RecoverShellPayload.TYPE, RecoverShellPayload.STREAM_CODEC, RecoverShellPayload::handle);
        registrar.playToClient(LaunchStreakPayload.TYPE, LaunchStreakPayload.STREAM_CODEC, LaunchStreakPayload::handle);
        registrar.playToClient(HeldStatePayload.TYPE, HeldStatePayload.STREAM_CODEC, HeldStatePayload::handle);
        registrar.playToClient(GForceStatePayload.TYPE, GForceStatePayload.STREAM_CODEC, GForceStatePayload::handle);
        registrar.playToClient(EngageThrustersPayload.TYPE, EngageThrustersPayload.STREAM_CODEC, EngageThrustersPayload::handle);
        registrar.playToClient(ClosingWarningPayload.TYPE, ClosingWarningPayload.STREAM_CODEC, ClosingWarningPayload::handle);
        registrar.playToClient(CrashShakePayload.TYPE, CrashShakePayload.STREAM_CODEC, CrashShakePayload::handle);
        registrar.playToClient(ServerConfigPayload.TYPE, ServerConfigPayload.STREAM_CODEC, ServerConfigPayload::handle);
        registrar.playToClient(CrewTurnPayload.TYPE, CrewTurnPayload.STREAM_CODEC, CrewTurnPayload::handle);
        registrar.playToClient(DebugAttractorPayload.TYPE, DebugAttractorPayload.STREAM_CODEC, DebugAttractorPayload::handle);
        registrar.playToClient(BlackHoleNearPayload.TYPE, BlackHoleNearPayload.STREAM_CODEC, BlackHoleNearPayload::handle);
        registrar.playToClient(KnownBlackHolesPayload.TYPE, KnownBlackHolesPayload.STREAM_CODEC, KnownBlackHolesPayload::handle);
        registrar.playToClient(BlackHoleSightPayload.TYPE, BlackHoleSightPayload.STREAM_CODEC, BlackHoleSightPayload::handle);
        registrar.playToClient(GravimeterPayload.TYPE, GravimeterPayload.STREAM_CODEC, GravimeterPayload::handle);
        registrar.playToClient(SwarmStatusPayload.TYPE, SwarmStatusPayload.STREAM_CODEC, SwarmStatusPayload::handle);
        registrar.playToClient(HudPanelsPayload.TYPE, HudPanelsPayload.STREAM_CODEC, HudPanelsPayload::handle);
        registrar.playToClient(DisplayScenePayload.TYPE, DisplayScenePayload.STREAM_CODEC, DisplayScenePayload::handle);
        registrar.playToClient(GravityFieldsPayload.TYPE, GravityFieldsPayload.STREAM_CODEC, GravityFieldsPayload::handle);
        registrar.playToClient(ShipSpinsPayload.TYPE, ShipSpinsPayload.STREAM_CODEC, ShipSpinsPayload::handle);
        registrar.playToClient(AddSpeedPayload.TYPE, AddSpeedPayload.STREAM_CODEC, AddSpeedPayload::handle);
        registrar.playToClient(DampenerFrameVerdictPayload.TYPE, DampenerFrameVerdictPayload.STREAM_CODEC, DampenerFrameVerdictPayload::handle);
        registrar.playToClient(DebugStillPayload.TYPE, DebugStillPayload.STREAM_CODEC, DebugStillPayload::handle);
        registrar.playToClient(DebugLookPayload.TYPE, DebugLookPayload.STREAM_CODEC, DebugLookPayload::handle);
        registrar.playToServer(HeldMovePayload.TYPE, HeldMovePayload.STREAM_CODEC, HeldMovePayload::handle);
        registrar.playToClient(SensorEchoPayload.TYPE, SensorEchoPayload.STREAM_CODEC, SensorEchoPayload::handle);
        registrar.playToClient(StationPreviewPayload.TYPE, StationPreviewPayload.STREAM_CODEC, StationPreviewPayload::handle);
        registrar.playToClient(HelmReadoutPayload.TYPE, HelmReadoutPayload.STREAM_CODEC, HelmReadoutPayload::handle);
        registrar.playToClient(SignalMapperPayload.TYPE, SignalMapperPayload.STREAM_CODEC, SignalMapperPayload::handle);
        registrar.playToClient(SwarmMarksPayload.TYPE, SwarmMarksPayload.STREAM_CODEC, SwarmMarksPayload::handle);
        registrar.playToClient(WreckFinderPayload.TYPE, WreckFinderPayload.STREAM_CODEC, WreckFinderPayload::handle);
        registrar.playToClient(OreProspectorPayload.TYPE, OreProspectorPayload.STREAM_CODEC, OreProspectorPayload::handle);
        registrar.playToClient(RelicBeaconsPayload.TYPE, RelicBeaconsPayload.STREAM_CODEC, RelicBeaconsPayload::handle);
        registrar.playToServer(RelicScanPayload.TYPE, RelicScanPayload.STREAM_CODEC, RelicScanPayload::handle);
        registrar.playToClient(RelicScanPayload.Result.TYPE, RelicScanPayload.Result.STREAM_CODEC, RelicScanPayload.Result::handle);
        registrar.playToClient(ShellListPayload.TYPE, ShellListPayload.STREAM_CODEC, ShellListPayload::handle);
        registrar.playToClient(FarScreenListPayload.TYPE, FarScreenListPayload.STREAM_CODEC, FarScreenListPayload::handle);
        registrar.playToClient(ControlRowsPayload.TYPE, ControlRowsPayload.STREAM_CODEC, ControlRowsPayload::handle);
        registrar.playToClient(GridDronesPayload.TYPE, GridDronesPayload.STREAM_CODEC, GridDronesPayload::handle);
        registrar.playToClient(ControlSettingAnswerPayload.TYPE, ControlSettingAnswerPayload.STREAM_CODEC, ControlSettingAnswerPayload::handle);
        registrar.playToClient(BlockNamePayload.TYPE, BlockNamePayload.STREAM_CODEC, BlockNamePayload::handle);
        registrar.playToClient(JumpListPayload.TYPE, JumpListPayload.STREAM_CODEC, JumpListPayload::handle);
        registrar.playToClient(DeathShellsPayload.TYPE, DeathShellsPayload.STREAM_CODEC, DeathShellsPayload::handle);
        registrar.playToClient(DeathCoresPayload.TYPE, DeathCoresPayload.STREAM_CODEC, DeathCoresPayload::handle);
        registrar.playToServer(BlueprintFilePayload.TYPE, BlueprintFilePayload.STREAM_CODEC, BlueprintFilePayload::handle);
        registrar.playToClient(BlueprintFilePayload.Data.TYPE, BlueprintFilePayload.Data.STREAM_CODEC, BlueprintFilePayload.Data::handle);
    }
}
