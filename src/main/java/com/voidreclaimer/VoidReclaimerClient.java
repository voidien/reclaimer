package com.voidreclaimer;

import com.voidreclaimer.client.hud.DeathMarkerLayer;
import com.voidreclaimer.client.hud.DustSensorLayer;
import com.voidreclaimer.client.hud.EnergyBarLayer;
import com.voidreclaimer.client.hud.FlightHudLayer;
import com.voidreclaimer.client.input.ClientReplicatorController;
import com.voidreclaimer.client.input.ClientSensorController;
import com.voidreclaimer.client.input.ModKeyMappings;
import com.voidreclaimer.client.render.DeepSpaceEffects;
import com.voidreclaimer.client.screen.BackupCoreScreen;
import com.voidreclaimer.core.BackupCoreBlock;
import com.voidreclaimer.network.SensorEchoPayload;
import com.voidreclaimer.replicator.ReplicatorData;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.client.event.RegisterDimensionSpecialEffectsEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

@Mod(value = VoidReclaimer.MOD_ID, dist = Dist.CLIENT)
public final class VoidReclaimerClient {
    public VoidReclaimerClient(IEventBus modBus, ModContainer container) {
        net.createmod.ponder.foundation.PonderIndex.addPlugin(new com.voidreclaimer.client.ponder.VoidReclaimerPonderPlugin());
        container.registerConfig(ModConfig.Type.CLIENT, ClientConfig.SPEC);
        // flight/Handling is both sides' (it keeps the server's players too), so the client registers its share here.
        com.voidreclaimer.client.ClientResets.register("rock raise looks (flight/Handling)", com.voidreclaimer.flight.Handling::clientKept,
                com.voidreclaimer.flight.Handling::forgetClient);
        // Mods > Void Reclaimer > Config: lists the client and common settings.
        container.registerExtensionPoint(net.neoforged.neoforge.client.gui.IConfigScreenFactory.class,
                net.neoforged.neoforge.client.gui.ConfigurationScreen::new);
        modBus.addListener(VoidReclaimerClient::onRegisterDimensionEffects);
        modBus.addListener(VoidReclaimerClient::onRegisterGuiLayers);
        modBus.addListener(VoidReclaimerClient::onRegisterParticles);
        modBus.addListener(ModKeyMappings::register);
        modBus.addListener((net.neoforged.neoforge.client.event.RegisterMenuScreensEvent event) ->
        {
            event.register(com.voidreclaimer.registry.ModMenus.BODY_INVENTORY.get(), com.voidreclaimer.client.screen.BodyInventoryScreen::new);
            event.register(com.voidreclaimer.registry.ModMenus.PROBE_LAUNCHER.get(), com.voidreclaimer.client.screen.ProbeScreen::new);
            event.register(com.voidreclaimer.registry.ModMenus.FABRICATOR.get(), com.voidreclaimer.client.screen.FabricatorScreen::new);
            event.register(com.voidreclaimer.registry.ModMenus.MONOLITH.get(), com.voidreclaimer.client.screen.MonolithScreen::new);
            event.register(com.voidreclaimer.registry.ModMenus.GRAVITY_GENERATOR.get(), com.voidreclaimer.client.screen.GravityGeneratorScreen::new);
            event.register(com.voidreclaimer.registry.ModMenus.ARTIFICIAL_MASS.get(), com.voidreclaimer.client.screen.ArtificialMassScreen::new);
            event.register(com.voidreclaimer.registry.ModMenus.REPAIR_BAY.get(), com.voidreclaimer.client.screen.RepairBayScreen::new);
            event.register(com.voidreclaimer.registry.ModMenus.STATION_ANCHOR.get(), com.voidreclaimer.client.screen.StationAnchorScreen::new);
            event.register(com.voidreclaimer.registry.ModMenus.STATION_CORE.get(), com.voidreclaimer.client.screen.StationCoreScreen::new);
            event.register(com.voidreclaimer.registry.ModMenus.RUNNER.get(), com.voidreclaimer.client.screen.RunnerScreen::new);
            event.register(com.voidreclaimer.registry.ModMenus.MATTER_EXTRACTOR.get(), com.voidreclaimer.client.screen.MatterExtractorScreen::new);
        });
        modBus.addListener(VoidReclaimerClient::onRegisterClientExtensions);
        modBus.addListener(VoidReclaimerClient::onRegisterRenderers);
        com.voidreclaimer.client.render.MachineRotorRenderer.init();
        com.voidreclaimer.client.render.SuitRackRenderer.init();
        com.voidreclaimer.client.render.PoweredPressRenderer.init();
        com.voidreclaimer.client.render.RecyclerRenderer.init();
        modBus.addListener(VoidReclaimerClient::onRegisterItemColors);
        modBus.addListener(VoidReclaimerClient::onRegisterBlockColors);
        if (com.voidreclaimer.compat.cc.CCCompat.isLoaded()) {
            com.voidreclaimer.client.render.CCTurtleModellers.register(modBus);
        }
        // Each Holo Projector mode's picture: ours, then RegisterHoloRenderersEvent for addons, once every mod's listeners are in.
        modBus.addListener((net.neoforged.fml.event.lifecycle.FMLClientSetupEvent event) ->
                event.enqueueWork(com.voidreclaimer.client.render.holo.HoloRenderers::collect));
        // Our fluids poured into the world render see-through, as water does (the default for a mod's fluid is solid).
        modBus.addListener((net.neoforged.fml.event.lifecycle.FMLClientSetupEvent event) -> {
            for (var fluid : com.voidreclaimer.registry.ModFluids.ALL) {
                net.minecraft.client.renderer.ItemBlockRenderTypes.setRenderLayer(fluid.source().get(), net.minecraft.client.renderer.RenderType.translucent());
                net.minecraft.client.renderer.ItemBlockRenderTypes.setRenderLayer(fluid.flowing().get(), net.minecraft.client.renderer.RenderType.translucent());
            }
        });
        // A pool of dust poured into the world renders see-through (a mod fluid's default layer is solid).
        modBus.addListener((net.neoforged.fml.event.lifecycle.FMLClientSetupEvent event) -> net.minecraft.client.renderer.ItemBlockRenderTypes.setRenderLayer(
                com.voidreclaimer.dust.DustFluid.SOURCE.get(), net.minecraft.client.renderer.RenderType.translucent()));
        SensorEchoPayload.clientHandler = ClientSensorController::onEcho;
        com.voidreclaimer.network.EngageThrustersPayload.clientHandler = com.voidreclaimer.client.input.ClientFlightController::engageNow;
        com.voidreclaimer.network.PinPlacesPayload.clientHandler = com.voidreclaimer.client.hud.ClientPinPlaces::onPlaces;
        com.voidreclaimer.network.BlockNamePayload.clientHandler = com.voidreclaimer.client.ClientBlockNames::onAnswer;
        com.voidreclaimer.compat.create.GoggleNames.names = com.voidreclaimer.client.ClientBlockNames::name;
        com.voidreclaimer.network.StationPreviewPayload.clientHandler = com.voidreclaimer.client.render.StationPreviewRenderer::onPreview;
        com.voidreclaimer.flight.ThrusterFlight.pushed = com.voidreclaimer.client.input.ClientFlightController::onPush;
        com.voidreclaimer.flight.ThrusterFlight.crashed = com.voidreclaimer.client.input.ClientFlightController::onCrash;
        com.voidreclaimer.flight.InteriorSpeedLimit.wanted = player -> ClientConfig.SPEED_LIMIT_NEAR_VESSELS.get();
        com.voidreclaimer.network.AddSpeedPayload.clientHandler = com.voidreclaimer.client.input.ClientFlightController::onAddedSpeed;
        com.voidreclaimer.network.CrewTurnPayload.clientHandler = com.voidreclaimer.client.input.ClientFlightRoll::onCrewTurn;
        com.voidreclaimer.network.CrewControlsPayload.clientHandler = com.voidreclaimer.client.input.ClientControls::onView;
        com.voidreclaimer.network.HelmReadoutPayload.clientHandler = com.voidreclaimer.client.input.ClientPilotController::onReadout;
        com.voidreclaimer.network.LaunchStreakPayload.clientHandler = com.voidreclaimer.client.render.DeepSpaceEffects::onLaunchStreak;
        com.voidreclaimer.network.HeldStatePayload.clientHandler = com.voidreclaimer.client.hold.HeldClient::onState;
        com.voidreclaimer.network.GForceStatePayload.clientHandler = com.voidreclaimer.client.hud.ClientGForceState::onState;
        com.voidreclaimer.network.ClosingWarningPayload.clientHandler = com.voidreclaimer.client.hud.ClientClosing::onWarning;
        com.voidreclaimer.network.CrashShakePayload.clientHandler = com.voidreclaimer.client.camera.CrashShake::onShake;
        com.voidreclaimer.network.ServerConfigPayload.clientHandler = com.voidreclaimer.client.ClientConfigSync::onServerConfig;
        com.voidreclaimer.network.BlackHoleNearPayload.clientHandler = com.voidreclaimer.client.hud.ClientBlackHole::onNear;
        com.voidreclaimer.network.KnownBlackHolesPayload.clientHandler = com.voidreclaimer.client.hud.BlackHoleMarkLayer::onKnown;
        com.voidreclaimer.network.BlackHoleSightPayload.clientHandler = com.voidreclaimer.client.render.BlackHoleFar::onSight;
        com.voidreclaimer.network.GravimeterPayload.clientHandler = com.voidreclaimer.client.hud.GravimeterLayer::onReading;
        com.voidreclaimer.network.SwarmStatusPayload.clientHandler = com.voidreclaimer.client.hud.SwarmStatusLayer::onStatus;
        com.voidreclaimer.network.HudPanelsPayload.clientHandler = com.voidreclaimer.client.hud.ProgramPanelsLayer::onPanels;
        com.voidreclaimer.network.DisplayScenePayload.clientHandler = com.voidreclaimer.client.render.ar.ArClientScenes::onChange;
        com.voidreclaimer.network.SensorContactsPayload.clientHandler = com.voidreclaimer.client.hud.FarContacts::onContacts;
        com.voidreclaimer.network.ShipBalancePayload.clientHandler = com.voidreclaimer.client.render.ar.BalanceView::onBalance;
        com.voidreclaimer.network.GravityFieldsPayload.clientHandler = com.voidreclaimer.client.ClientGravityFields::onFields;
        com.voidreclaimer.space.GravityFields.clientSent = com.voidreclaimer.client.ClientGravityFields::forLevel;
        com.voidreclaimer.space.GravityFields.clientFarPose = com.voidreclaimer.client.ClientGravityFields::farPose;
        com.voidreclaimer.network.ShipSpinsPayload.clientHandler = com.voidreclaimer.client.ClientShipSpins::onSpins;
        com.voidreclaimer.space.SpinFields.clientSpins = com.voidreclaimer.client.ClientShipSpins::forLevel;
        com.voidreclaimer.blackhole.BlackHoleGravity.clientHole = com.voidreclaimer.client.hud.ClientBlackHole::get;
        com.voidreclaimer.blackhole.BlackHoleGravity.clientHoleMadeUp = com.voidreclaimer.client.hud.ClientBlackHole::madeUp;
        ReplicatorData.clientSyncListener = ClientReplicatorController::onSync;
        com.voidreclaimer.replicator.ReplicatorSync.clientDelay = com.voidreclaimer.client.debug.ReplicatorLag::hold;
        BackupCoreBlock.screenOpener = pos -> Minecraft.getInstance().setScreen(new BackupCoreScreen(pos));
        com.voidreclaimer.network.DeathShellsPayload.clientHandler = com.voidreclaimer.client.screen.DeathScreenCores::onShells;
        com.voidreclaimer.network.DeathCoresPayload.clientHandler = com.voidreclaimer.client.screen.DeathScreenCores::onCores;
        com.voidreclaimer.network.ProbeChartPayload.clientHandler = com.voidreclaimer.client.screen.ProbeScreen::showChart;
        com.voidreclaimer.network.GhostsPayload.clientHandler = com.voidreclaimer.client.render.WearGhostRenderer::onGhosts;
        com.voidreclaimer.network.BlueprintFilePayload.Data.clientHandler = com.voidreclaimer.client.render.BlueprintHolograms::onData;
        com.voidreclaimer.network.NoticePayload.clientHandler = com.voidreclaimer.client.screen.NoticeToast::onNotice;
        com.voidreclaimer.network.WreckWordsPayload.clientHandler = com.voidreclaimer.client.input.ClientWakerController::onWords;
        com.voidreclaimer.network.ObjectivesPayload.clientHandler = com.voidreclaimer.client.screen.ClientObjectives::set;
        com.voidreclaimer.network.HintPayload.clientHandler = com.voidreclaimer.client.hud.HintCardLayer::onHint;
        com.voidreclaimer.network.DebugAttractorPayload.clientHandler = com.voidreclaimer.client.render.DebugBlackHole::onAttractor;
        com.voidreclaimer.network.DebugLookPayload.clientHandler = com.voidreclaimer.client.camera.DebugLookClient::onLook;
        com.voidreclaimer.network.SignalMapperPayload.clientHandler = com.voidreclaimer.client.hud.SignalMapperLayer::onMap;
        com.voidreclaimer.network.SwarmMarksPayload.clientHandler = com.voidreclaimer.client.hud.SignalMapperLayer::onSwarmMarks;
        com.voidreclaimer.network.WreckFinderPayload.clientHandler = com.voidreclaimer.client.hud.WreckFinderLayer::onMarks;
        com.voidreclaimer.network.RelicScanPayload.Result.clientHandler = com.voidreclaimer.client.hud.RelicScannerLayer::onResult;
        com.voidreclaimer.network.RelicBeaconsPayload.clientHandler = com.voidreclaimer.client.render.RelicBeaconRenderer::onBeacons;
        com.voidreclaimer.network.OreProspectorPayload.clientHandler = com.voidreclaimer.client.hud.OreProspectorLayer::onMarks;
        com.voidreclaimer.network.ShellListPayload.clientHandler = payload ->
                Minecraft.getInstance().setScreen(new com.voidreclaimer.client.screen.ShellPickerScreen(payload));
        // The far list's rows go to an open Control tab only: no other screen shows them, and one that comes after it closed is dropped.
        com.voidreclaimer.network.FarScreenListPayload.clientHandler = payload -> {
            if (Minecraft.getInstance().screen instanceof com.voidreclaimer.client.screen.ControlScreen control) {
                control.rows(payload.rows());
            }
        };
        // The Control tab's sections go to an open tab only: no other screen shows them, and one that comes after it closed is dropped.
        com.voidreclaimer.network.ControlRowsPayload.clientHandler = payload -> {
            if (Minecraft.getInstance().screen instanceof com.voidreclaimer.client.screen.ControlScreen control) {
                control.sections(payload);
            }
        };
        // The grid's helper drones, sent after each rows answer, likewise go to an open tab only.
        com.voidreclaimer.network.GridDronesPayload.clientHandler = payload -> {
            if (Minecraft.getInstance().screen instanceof com.voidreclaimer.client.screen.ControlScreen control) {
                control.drones(payload);
            }
        };
        // An answer to a setting written from the Control tab goes to an open tab only; one that comes after it closed is dropped.
        com.voidreclaimer.network.ControlSettingAnswerPayload.clientHandler = payload -> {
            if (Minecraft.getInstance().screen instanceof com.voidreclaimer.client.screen.ControlScreen control) {
                control.answer(payload);
            }
        };
        com.voidreclaimer.network.VesselCallsPayload.clientHandler = com.voidreclaimer.client.hud.VesselCalls::onCalls;
        com.voidreclaimer.network.VesselLogPayload.clientHandler = payload -> {
            if (Minecraft.getInstance().screen == null) {
                Minecraft.getInstance().setScreen(new com.voidreclaimer.client.screen.VesselLogScreen(payload));
            }
        };
        // The jump list the same way: only over the game or the list itself.
        com.voidreclaimer.network.JumpListPayload.clientHandler = payload -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.screen == null || mc.screen instanceof com.voidreclaimer.client.screen.JumpListScreen) {
                mc.setScreen(new com.voidreclaimer.client.screen.JumpListScreen(payload));
            }
        };
    }

    /** Our fluids use vanilla water's textures, tinted; poured into the world, the gases are drawn faint and speckled (machine/FluidLook). */
    private static void onRegisterClientExtensions(net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent event) {
        for (var fluid : com.voidreclaimer.registry.ModFluids.ALL) {
            event.registerFluidType(new net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions() {
                @Override
                public net.minecraft.resources.ResourceLocation getStillTexture() {
                    return net.minecraft.resources.ResourceLocation.withDefaultNamespace("block/water_still");
                }

                @Override
                public net.minecraft.resources.ResourceLocation getFlowingTexture() {
                    return net.minecraft.resources.ResourceLocation.withDefaultNamespace("block/water_flow");
                }

                @Override
                public int getTintColor() {
                    return fluid.tint();
                }

                // A block poured into the world: a gas faint and speckled, a liquid its plain tint (machine/FluidLook).
                @Override
                public int getTintColor(net.minecraft.world.level.material.FluidState state, net.minecraft.world.level.BlockAndTintGetter getter,
                                        net.minecraft.core.BlockPos pos) {
                    return com.voidreclaimer.machine.FluidLook.worldTint(fluid.tint(), state.getFluidType().isLighterThanAir(),
                            pos.getX(), pos.getY(), pos.getZ());
                }
            }, fluid.type());
        }
        // Dust: a faint shimmer in its kind's colour (row n1221c-dust-fluid-look); vanilla water's textures stand in until its own are drawn.
        event.registerFluidType(new net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions() {
            @Override
            public net.minecraft.resources.ResourceLocation getStillTexture() {
                return net.minecraft.resources.ResourceLocation.withDefaultNamespace("block/water_still");
            }

            @Override
            public net.minecraft.resources.ResourceLocation getFlowingTexture() {
                return net.minecraft.resources.ResourceLocation.withDefaultNamespace("block/water_flow");
            }

            @Override
            public int getTintColor() {
                return 0x99C0C0C0;
            }

            @Override
            public int getTintColor(net.neoforged.neoforge.fluids.FluidStack stack) {
                net.minecraft.client.multiplayer.ClientLevel level = net.minecraft.client.Minecraft.getInstance().level;
                return com.voidreclaimer.dust.DustFluid.kindOf(stack)
                        .filter(kind -> level != null)
                        .map(kind -> 0x99000000 | (com.voidreclaimer.dust.DustKinds.color(level.registryAccess(), kind) & 0xFFFFFF))
                        .orElse(getTintColor());
            }

            // A pool poured into the world: its kind is its block entity's, which the chunk being drawn holds.
            @Override
            public int getTintColor(net.minecraft.world.level.material.FluidState state, net.minecraft.world.level.BlockAndTintGetter getter,
                                    net.minecraft.core.BlockPos pos) {
                net.minecraft.client.multiplayer.ClientLevel level = net.minecraft.client.Minecraft.getInstance().level;
                if (level != null && getter.getBlockEntity(pos) instanceof com.voidreclaimer.dust.DustPoolBlockEntity pool && pool.kind() != null) {
                    return 0x99000000 | (com.voidreclaimer.dust.DustKinds.color(level.registryAccess(), pool.kind()) & 0xFFFFFF);
                }
                return getTintColor();
            }
        }, com.voidreclaimer.dust.DustFluid.TYPE.get());
    }

    /**
     * A machine's turning shaft: Flywheel's visual where Flywheel draws, which then skips the renderer (its default), and the renderer where it
     * does not (its backend off, a Ponder scene).
     */
    private static <T extends com.simibubi.create.content.kinetics.base.KineticBlockEntity> void machineRotor(net.neoforged.neoforge.client.event.EntityRenderersEvent.RegisterRenderers event, net.minecraft.world.level.block.entity.BlockEntityType<T> type) {
        event.registerBlockEntityRenderer(type, com.voidreclaimer.client.render.MachineRotorRenderer::new);
        dev.engine_room.flywheel.lib.visualization.SimpleBlockEntityVisualizer.builder(type)
                .factory(com.voidreclaimer.client.render.MachineRotorVisual<T>::new)
                .apply();
    }

    private static void onRegisterRenderers(net.neoforged.neoforge.client.event.EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(com.voidreclaimer.registry.ModEntities.CARGO_CRATE.get(), com.voidreclaimer.client.render.CargoCrateRenderer::new);
        event.registerEntityRenderer(com.voidreclaimer.registry.ModEntities.HELM_SEAT.get(), net.minecraft.client.renderer.entity.NoopRenderer::new);
        event.registerEntityRenderer(com.voidreclaimer.registry.ModEntities.HELPER_DRONE.get(), com.voidreclaimer.client.render.HelperDroneRenderer::new);
        event.registerEntityRenderer(com.voidreclaimer.registry.ModEntities.DEBRIS_ROCK.get(), com.voidreclaimer.client.render.DebrisRockRenderer::new);
        event.registerEntityRenderer(com.voidreclaimer.registry.ModEntities.BODY_HOST.get(), com.voidreclaimer.client.render.body.BodyHostRenderer::new);
        event.registerBlockEntityRenderer(com.voidreclaimer.registry.ModBlockEntities.AIRSHIP_PROPELLER.get(), com.voidreclaimer.client.render.AirshipPropellerRenderer::new);
        dev.engine_room.flywheel.lib.visualization.SimpleBlockEntityVisualizer.builder(com.voidreclaimer.registry.ModBlockEntities.AIRSHIP_PROPELLER.get())
                .factory(com.voidreclaimer.client.render.AirshipPropellerVisual::new)
                .skipVanillaRender(propeller -> false)
                .apply();
        machineRotor(event, com.voidreclaimer.registry.ModBlockEntities.ELECTROLYZER.get());
        machineRotor(event, com.voidreclaimer.registry.ModBlockEntities.SPINNER.get());
        machineRotor(event, com.voidreclaimer.registry.ModBlockEntities.CLOUD_SIPHON.get());
        machineRotor(event, com.voidreclaimer.registry.ModBlockEntities.MASS_DRIVER_BASE.get());
        machineRotor(event, com.voidreclaimer.registry.ModBlockEntities.QUANTUM_RECEIVER.get());
        machineRotor(event, com.voidreclaimer.registry.ModBlockEntities.SOLAR_TRACKER.get());
        machineRotor(event, com.voidreclaimer.registry.ModBlockEntities.SOLAR_TRACKER_MK2.get());
        machineRotor(event, com.voidreclaimer.registry.ModBlockEntities.STEAM_TURBINE.get());
        event.registerBlockEntityRenderer(com.voidreclaimer.registry.ModBlockEntities.DATA_MONOLITH.get(), com.voidreclaimer.client.render.MonolithGhostRenderer::new);
        event.registerBlockEntityRenderer(com.voidreclaimer.registry.ModBlockEntities.SHIELD_PYLON.get(), com.voidreclaimer.client.render.MonolithGhostRenderer::new);
        event.registerBlockEntityRenderer(com.voidreclaimer.registry.ModBlockEntities.HULL_LINK.get(), com.voidreclaimer.client.render.HullLinkRenderer::new);
        event.registerBlockEntityRenderer(com.voidreclaimer.registry.ModBlockEntities.STORAGE_LABEL.get(), com.voidreclaimer.client.render.StorageLabelRenderer::new);
        event.registerBlockEntityRenderer(com.voidreclaimer.registry.ModBlockEntities.CHEMICAL_THRUSTER.get(), com.voidreclaimer.client.render.ThrusterPlumeRenderer::new);
        event.registerBlockEntityRenderer(com.voidreclaimer.registry.ModBlockEntities.ION_THRUSTER.get(), com.voidreclaimer.client.render.ThrusterPlumeRenderer::new);
        event.registerBlockEntityRenderer(com.voidreclaimer.registry.ModBlockEntities.RCS_THRUSTER.get(), com.voidreclaimer.client.render.ThrusterPlumeRenderer::new);
        event.registerBlockEntityRenderer(com.voidreclaimer.registry.ModBlockEntities.BIO_ENGINE.get(), com.voidreclaimer.client.render.ThrusterPlumeRenderer::new);
        event.registerBlockEntityRenderer(com.voidreclaimer.registry.ModBlockEntities.GRAVITY_GENERATOR.get(), com.voidreclaimer.client.render.GravityPreviewRenderer::new);
        event.registerBlockEntityRenderer(com.voidreclaimer.registry.ModBlockEntities.HELM.get(), com.voidreclaimer.client.render.HelmRenderer::new);
        event.registerBlockEntityRenderer(com.voidreclaimer.registry.ModBlockEntities.SLIDING_HATCH.get(), com.voidreclaimer.client.render.SlidingHatchRenderer::new);
        event.registerBlockEntityRenderer(com.voidreclaimer.registry.ModBlockEntities.HANGAR_DOOR.get(), com.voidreclaimer.client.render.HangarDoorRenderer::new);
        event.registerBlockEntityRenderer(com.voidreclaimer.registry.ModBlockEntities.ENGINE_BELL.get(), com.voidreclaimer.client.render.EngineBellRenderer::new);
        event.registerBlockEntityRenderer(com.voidreclaimer.registry.ModBlockEntities.SOLAR_WING.get(), com.voidreclaimer.client.render.SolarWingRenderer::new);
        event.registerBlockEntityRenderer(com.voidreclaimer.registry.ModBlockEntities.IRIS_HATCH.get(), com.voidreclaimer.client.render.IrisHatchRenderer::new);
        event.registerBlockEntityRenderer(com.voidreclaimer.registry.ModBlockEntities.SHELF.get(), com.voidreclaimer.client.render.ShelfRenderer::new);
        event.registerBlockEntityRenderer(com.voidreclaimer.registry.ModBlockEntities.TABLE.get(), com.voidreclaimer.client.render.TableRenderer::new);
        event.registerBlockEntityRenderer(com.voidreclaimer.registry.ModBlockEntities.SUIT_RACK.get(), com.voidreclaimer.client.render.SuitRackRenderer::new);
        event.registerBlockEntityRenderer(com.voidreclaimer.registry.ModBlockEntities.POWERED_PRESS.get(), com.voidreclaimer.client.render.PoweredPressRenderer::new);
        event.registerBlockEntityRenderer(com.voidreclaimer.registry.ModBlockEntities.RECYCLER.get(), com.voidreclaimer.client.render.RecyclerRenderer::new);
        event.registerBlockEntityRenderer(com.voidreclaimer.registry.ModBlockEntities.FLOATING_CLUTTER.get(), com.voidreclaimer.client.render.FloatingClutterRenderer::new);
        event.registerBlockEntityRenderer(com.voidreclaimer.registry.ModBlockEntities.WALL_SCREEN.get(), com.voidreclaimer.client.render.VideoScreenRenderer::new);
        event.registerBlockEntityRenderer(com.voidreclaimer.registry.ModBlockEntities.REGISTRY_PLATE.get(), com.voidreclaimer.client.render.RegistryPlateRenderer::new);
        event.registerBlockEntityRenderer(com.voidreclaimer.registry.ModBlockEntities.VIDEO_SCREEN.get(), com.voidreclaimer.client.render.VideoScreenRenderer::new);
        event.registerBlockEntityRenderer(com.voidreclaimer.registry.ModBlockEntities.LAUNCH_CONTROLLER.get(), com.voidreclaimer.client.render.LaunchComplexRenderer::new);
        event.registerBlockEntityRenderer(com.voidreclaimer.registry.ModBlockEntities.HOLO_PROJECTOR.get(), com.voidreclaimer.client.render.holo.HoloProjectorRenderer::new);
        event.registerBlockEntityRenderer(com.voidreclaimer.registry.ModBlockEntities.SPIRE.get(), com.voidreclaimer.client.render.SpireTowerRenderer::new);
    }

    /** The items drawn with a colour that is not in their texture. */
    private static void onRegisterItemColors(net.neoforged.neoforge.client.event.RegisterColorHandlersEvent.Item event) {
        // A Dust Bucket's dust, the model's second layer, in its kind's colour, solid (the fluid's own tint is see-through).
        event.register((stack, layer) -> {
            var level = net.minecraft.client.Minecraft.getInstance().level;
            var kind = stack.get(com.voidreclaimer.registry.ModDataComponents.DUST_KIND.get());
            return layer != 1 || level == null || kind == null ? 0xFFFFFFFF
                    : 0xFF000000 | com.voidreclaimer.dust.DustKinds.color(level.registryAccess(), kind);
        }, com.voidreclaimer.registry.ModItems.DUST_BUCKET.get());
        // A Carved Block's pieces, in the colours their own blocks have where no place is asked for.
        event.register((stack, layer) -> {
            var of = com.voidreclaimer.client.render.CarvedModel.tinted(stack.get(com.voidreclaimer.registry.ModDataComponents.CARVING.get()), net.minecraft.core.Direction.NORTH, layer);
            return of == null ? -1 : 0xFF000000 | event.getBlockColors().getColor(of, null, null, com.voidreclaimer.client.render.CarvedModel.ownTint(layer));
        }, com.voidreclaimer.registry.ModItems.CARVED_BLOCK.get());
    }

    /** A ship light's face takes its dye's colour, brighter while it shines ({@link com.voidreclaimer.hull.LightTint}); the models carry tint index 0 on it. */
    private static void onRegisterBlockColors(net.neoforged.neoforge.client.event.RegisterColorHandlersEvent.Block event) {
        var lamp = com.voidreclaimer.registry.ModBlocks.HULL_LAMP.get();
        var strip = com.voidreclaimer.registry.ModBlocks.LIGHT_STRIP.get();
        event.register((state, level, pos, tintIndex) -> com.voidreclaimer.hull.LightTint.of(
                state.getValue(com.voidreclaimer.hull.ShipLightBlock.COLOR), state.getValue(com.voidreclaimer.hull.ShipLightBlock.LIT)), lamp,
                com.voidreclaimer.registry.ModBlocks.HULL_LAMP_SHAPED.get(), strip);
        event.register((state, level, pos, tintIndex) -> com.voidreclaimer.hull.LightTint.lens(state.getValue(com.voidreclaimer.hull.ShipLightBlock.COLOR),
                state.getValue(com.voidreclaimer.hull.ShipLightBlock.LIT)), com.voidreclaimer.registry.ModBlocks.NAV_LIGHT.get(), com.voidreclaimer.registry.ModBlocks.ALARM_LIGHT.get());
        // A Carved Block's pieces take the colours their own blocks would have there.
        event.register((state, level, pos, tintIndex) -> {
            var carving = level != null && pos != null && level.getBlockEntity(pos) instanceof com.voidreclaimer.hull.CarvedBlockEntity carved ? carved.carving() : null;
            var of = com.voidreclaimer.client.render.CarvedModel.tinted(carving, state.getValue(com.voidreclaimer.hull.CarvedBlock.FACING), tintIndex);
            return of == null ? -1 : event.getBlockColors().getColor(of, level, pos, com.voidreclaimer.client.render.CarvedModel.ownTint(tintIndex));
        }, com.voidreclaimer.registry.ModBlocks.CARVED_BLOCK.get());
        // A Marking is the colour of its dye.
        event.register((state, level, pos, tintIndex) -> level != null && pos != null && level.getBlockEntity(pos) instanceof com.voidreclaimer.hull.MarkingBlockEntity marking
                && marking.marking().dyed() ? marking.color().getTextureDiffuseColor() : -1, com.voidreclaimer.registry.ModBlocks.MARKING.get());
        // What is painted into a plate's side too: the tint's number says which side (StenciledPlateModel).
        event.register((state, level, pos, tintIndex) -> level != null && pos != null && com.voidreclaimer.client.render.StenciledPlateModel.tinted(tintIndex) instanceof net.minecraft.core.Direction side
                && level.getBlockEntity(pos) instanceof com.voidreclaimer.hull.StenciledPlateBlockEntity plate && plate.on(side) instanceof com.voidreclaimer.hull.StenciledPlateBlockEntity.Side painted
                ? painted.paint().color().getTextureDiffuseColor() : -1,
                com.voidreclaimer.registry.ModBlocks.HULL.values().stream().map(set -> set.stenciled().get()).toArray(net.minecraft.world.level.block.Block[]::new));
        // A Cover Frame's look takes the colours the covering block would have there: grass its biome's, a lamp its dye's.
        event.register((state, level, pos, tintIndex) -> {
            var cover = level == null || pos == null ? null : com.voidreclaimer.hull.CoverFrame.coverAt(level, pos);
            return cover == null ? -1 : event.getBlockColors().getColor(cover, level, pos, tintIndex);
        }, com.voidreclaimer.registry.ModBlocks.COVER_FRAMES.values().stream()
                .flatMap(set -> java.util.stream.Stream.of(set.block().get(), set.shaped().get())).toArray(net.minecraft.world.level.block.Block[]::new));
    }

    private static void onRegisterDimensionEffects(RegisterDimensionSpecialEffectsEvent event) {
        event.register(DeepSpaceEffects.ID, new DeepSpaceEffects());
        event.register(com.voidreclaimer.client.render.RuinedEarthEffects.ID, new com.voidreclaimer.client.render.RuinedEarthEffects());
    }

    private static void onRegisterParticles(net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent event) {
        event.registerSpriteSet(com.voidreclaimer.registry.ModParticles.ACID_DROP.get(), com.voidreclaimer.client.render.AcidDropParticle.Provider::new);
    }

    private static void onRegisterGuiLayers(RegisterGuiLayersEvent registering) {
        // Every layer is timed for /vrclient framecost on its way in: `event` is the real event with each layer it is given wrapped.
        com.voidreclaimer.client.debug.FrameCostClient.Layers event = com.voidreclaimer.client.debug.FrameCostClient.timed(registering);
        event.replaceLayer(VanillaGuiLayers.FOOD_LEVEL, EnergyBarLayer::render);
        event.replaceLayer(VanillaGuiLayers.PLAYER_HEALTH, com.voidreclaimer.client.hud.HealthBarLayer::render);
        event.replaceLayer(VanillaGuiLayers.EXPERIENCE_BAR, com.voidreclaimer.client.hud.CapacityBarLayer::render);
        // Over the camera's overlays (the vignette and the pumpkin) and under the rest of the HUD, as a vignette of its own.
        event.registerAbove(VanillaGuiLayers.CAMERA_OVERLAYS, com.voidreclaimer.client.hud.GForceEdgeLayer.ID, com.voidreclaimer.client.hud.GForceEdgeLayer::render);
        event.registerAbove(VanillaGuiLayers.HOTBAR, VoidReclaimer.id("link_static"), com.voidreclaimer.client.hud.StaticLayer::render);
        event.registerAbove(VanillaGuiLayers.HOTBAR, VoidReclaimer.id("flight"), FlightHudLayer::render);
        // After vanilla's stacks over the hotbar (health, energy, air) have set their heights: it stands over them.
        event.registerAbove(VanillaGuiLayers.AIR_LEVEL, com.voidreclaimer.client.hud.FallingLayer.ID, com.voidreclaimer.client.hud.FallingLayer::render);
        event.registerAbove(VanillaGuiLayers.HOTBAR, VoidReclaimer.id("pilot"), com.voidreclaimer.client.hud.PilotHudLayer::render);
        // The centre slot: drawn over the crosshair, under everything at the edges and the corners.
        event.registerAbove(VanillaGuiLayers.CROSSHAIR, com.voidreclaimer.client.hud.ProgradeLayer.ID, com.voidreclaimer.client.hud.ProgradeLayer::render);
        event.registerAbove(VanillaGuiLayers.CROSSHAIR, com.voidreclaimer.client.hud.DriftLayer.ID, com.voidreclaimer.client.hud.DriftLayer::render);
        event.registerAbove(com.voidreclaimer.client.hud.ProgradeLayer.ID, com.voidreclaimer.client.hud.DockingLayer.ID, com.voidreclaimer.client.hud.DockingLayer::render);
        event.registerAbove(VanillaGuiLayers.HOTBAR, VoidReclaimer.id("planetary_grid"), com.voidreclaimer.client.hud.PlanetaryGridLayer::render);
        // Above the chat, so a long chat line runs behind the card, not across its text; the card hides while the chat is open.
        event.registerAbove(VanillaGuiLayers.CHAT, VoidReclaimer.id("hint"), com.voidreclaimer.client.hud.HintCardLayer::render);
        // The camera benchmark's three pictures (/vrclient camtest, a debug tool): over the chat, off until asked.
        event.registerAbove(VanillaGuiLayers.CHAT, com.voidreclaimer.client.render.camera.CameraBench.ID, com.voidreclaimer.client.render.camera.CameraBench::render);
        // The gravity overlay (/vrclient gravity, a debug tool): over the chat, off until asked.
        event.registerAbove(VanillaGuiLayers.CHAT, com.voidreclaimer.client.debug.GravityOverlay.ID, com.voidreclaimer.client.debug.GravityOverlay::render);
        // The hold-lift readout (/vrclient holdlift, a debug tool): over the chat, off until asked.
        event.registerAbove(VanillaGuiLayers.CHAT, com.voidreclaimer.client.debug.HoldLiftOverlay.ID, com.voidreclaimer.client.debug.HoldLiftOverlay::render);
        // Registered after the hint card, so it draws just before it: the card reads how high the stack reached this frame.
        event.registerAbove(VanillaGuiLayers.HOTBAR, com.voidreclaimer.client.hud.RightOfHotbarLayer.ID, com.voidreclaimer.client.hud.RightOfHotbarLayer::render);
        // The body's cluster at the bottom left (the UI redo), drawn before the chat, which rises over it.
        event.registerAbove(VanillaGuiLayers.HOTBAR, com.voidreclaimer.client.hud.BodyClusterLayer.ID, com.voidreclaimer.client.hud.BodyClusterLayer::render);
        // Registered before every marker layer, so it draws after them all: the labels of all their marks, placed together.
        event.registerAbove(VanillaGuiLayers.BOSS_OVERLAY, com.voidreclaimer.client.hud.MarkLabels.ID, com.voidreclaimer.client.hud.MarkLabels::render);
        // The program panels (hud-link-cc): after the top right corner's pieces, which it starts under, and before the labels, which keep out of it.
        event.registerAbove(VanillaGuiLayers.BOSS_OVERLAY, com.voidreclaimer.client.hud.ProgramPanelsLayer.ID, com.voidreclaimer.client.hud.ProgramPanelsLayer::render);
        event.registerAbove(VanillaGuiLayers.BOSS_OVERLAY, VoidReclaimer.id("rock_markers"), com.voidreclaimer.client.hud.RockMarkerLayer::render);
        event.registerAbove(VanillaGuiLayers.BOSS_OVERLAY, VoidReclaimer.id("signal_bars"), com.voidreclaimer.client.hud.HudCorners.topRight(com.voidreclaimer.client.hud.SignalBarsLayer::render));
        event.registerAbove(VanillaGuiLayers.BOSS_OVERLAY, VoidReclaimer.id("signal_mapper"), com.voidreclaimer.client.hud.HudCorners.topRight(com.voidreclaimer.client.hud.SignalMapperLayer::render));
        event.registerAbove(VanillaGuiLayers.BOSS_OVERLAY, com.voidreclaimer.client.hud.SwarmStatusLayer.ID, com.voidreclaimer.client.hud.HudCorners.topRight(com.voidreclaimer.client.hud.SwarmStatusLayer::render));
        event.registerAbove(VanillaGuiLayers.BOSS_OVERLAY, VoidReclaimer.id("wreck_finder"), com.voidreclaimer.client.hud.WreckFinderLayer::render);
        event.registerAbove(VanillaGuiLayers.BOSS_OVERLAY, VoidReclaimer.id("black_hole_marks"), com.voidreclaimer.client.hud.BlackHoleMarkLayer::render);
        event.registerAbove(VanillaGuiLayers.BOSS_OVERLAY, VoidReclaimer.id("discovery_marks"), com.voidreclaimer.client.hud.DiscoveryLayer::render);
        // After the found marks: a full mark of one they show already is only its kind, beside theirs.
        event.registerAbove(VanillaGuiLayers.BOSS_OVERLAY, VoidReclaimer.id("gravimeter"), com.voidreclaimer.client.hud.GravimeterLayer::render);
        event.registerAbove(VanillaGuiLayers.BOSS_OVERLAY, VoidReclaimer.id("relic_scanner"), com.voidreclaimer.client.hud.RelicScannerLayer::render);
        event.registerAbove(VanillaGuiLayers.BOSS_OVERLAY, VoidReclaimer.id("ore_prospector"), com.voidreclaimer.client.hud.OreProspectorLayer::render);
        event.registerAbove(VanillaGuiLayers.BOSS_OVERLAY, VoidReclaimer.id("death_marker"), DeathMarkerLayer::render);
        event.registerAbove(VanillaGuiLayers.BOSS_OVERLAY, VoidReclaimer.id("way_home"), com.voidreclaimer.client.hud.WayHomeLayer::render);
        event.registerAbove(VanillaGuiLayers.BOSS_OVERLAY, VoidReclaimer.id("station_markers"), com.voidreclaimer.client.hud.StationMarkerLayer::render);
        event.registerAbove(VanillaGuiLayers.BOSS_OVERLAY, com.voidreclaimer.client.hud.ContactLayer.ID, com.voidreclaimer.client.hud.ContactLayer::render);
        event.registerAbove(VanillaGuiLayers.BOSS_OVERLAY, com.voidreclaimer.client.hud.TargetLeadLayer.ID, com.voidreclaimer.client.hud.TargetLeadLayer::render);
        // The Orbital Computer's burn hint: where to point for a circle (its plan's PR (5)).
        event.registerAbove(VanillaGuiLayers.BOSS_OVERLAY, com.voidreclaimer.client.hud.OrbitBurnLayer.ID, com.voidreclaimer.client.hud.OrbitBurnLayer::render);
        // The blocks shown on the HUD from the Control tab (the Control Panel plan's PR 52).
        event.registerAbove(VanillaGuiLayers.BOSS_OVERLAY, com.voidreclaimer.client.hud.PinnedBlockSource.ID, com.voidreclaimer.client.hud.PinnedBlockSource::render);
        // After every real marker layer, so the fake marks of /vrphoto markers stack their labels with the real ones.
        event.registerAbove(VanillaGuiLayers.BOSS_OVERLAY, com.voidreclaimer.client.hud.DebugMarkers.ID, com.voidreclaimer.client.hud.DebugMarkers::render);
        event.registerAbove(VanillaGuiLayers.BOSS_OVERLAY, VoidReclaimer.id("pinned_objective"), com.voidreclaimer.client.hud.HudCorners.topLeft(com.voidreclaimer.client.hud.PinnedObjectiveLayer::render));
        event.registerAbove(VanillaGuiLayers.BOSS_OVERLAY, VoidReclaimer.id("dust_sensor"), DustSensorLayer::render);
        // Registered last, so it draws first after the boss bars: the pinned objective reads where it ended this frame.
        event.registerAbove(VanillaGuiLayers.BOSS_OVERLAY, com.voidreclaimer.client.hud.TopCentreLayer.ID, com.voidreclaimer.client.hud.TopCentreLayer::render);
        // Over everything, the chat too: for its second the boot is the whole screen's.
        event.registerAboveAll(com.voidreclaimer.client.hud.BootLayer.ID, com.voidreclaimer.client.hud.BootLayer::render);
    }
}
