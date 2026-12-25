package com.voidreclaimer.client;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.client.debug.BackdropCheck;
import com.voidreclaimer.client.debug.ControlHistoryClient;
import com.voidreclaimer.client.debug.FrameCostClient;
import com.voidreclaimer.client.debug.OrientationProbe;
import com.voidreclaimer.client.debug.StandInCheck;
import com.voidreclaimer.client.debug.VanillaKitCheck;
import com.voidreclaimer.client.render.BlackHoleFar;
import com.voidreclaimer.client.render.CloudScannerRenderer;
import java.util.List;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;

/**
 * Empties {@link ClientResets} when the player leaves a world, and answers {@code /vrclient statics}, whose count (and result) leaves out
 * the lists the server sends, so a count straight after joining a world is a leak from the last one, and {@code /vrclient blackholes},
 * the black holes in sight as the last frame drew them ({@link BlackHoleFar#readout}), and {@code /vrclient clouds}, the Dust Sensor's cloud
 * outlines the last frame drew and what a frame of them costs ({@link CloudScannerRenderer#readout}).
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID, value = Dist.CLIENT)
public final class ClientResetEvents {
    private ClientResetEvents() {}

    @SubscribeEvent
    static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        List<String> failed = ClientResets.resetAll();
        if (!failed.isEmpty()) {
            VoidReclaimer.LOGGER.warn("[client] could not reset on leaving the world: {}", failed);
        }
    }

    private static int bodyGpu(net.minecraft.commands.CommandSourceStack source, boolean value) {
        int kept = com.voidreclaimer.client.render.body.BodyGpuParts.meshes();
        com.voidreclaimer.client.render.body.BodyGpuParts.set(value);
        source.sendSuccess(() -> Component.literal("Body parts from the graphics card: " + (value ? "on" : "off") + " (" + kept + " meshes were kept)"), false);
        return 1;
    }

    @SubscribeEvent
    static void onRegisterCommands(RegisterClientCommandsEvent event) {
        // /vrclient framecost: our client code's cost a frame (FrameCostClient).
        event.getDispatcher().register(Commands.literal("vrclient").then(FrameCostClient.command()));
        // /vrclient backdrop: a stand-in scene behind our screens, for checking how they read over space, sky or a sun (BackdropCheck).
        event.getDispatcher().register(Commands.literal("vrclient").then(BackdropCheck.command()));
        // /vrclient vanillakit: which vanilla container screens kit 3 restyled, and why the others were left alone (VanillaKitCheck).
        event.getDispatcher().register(Commands.literal("vrclient").then(VanillaKitCheck.command()));
        // /vrclient ar [pick]: what the client holds of the world and hud displays, and what the AR picker looks at (ArCheck).
        event.getDispatcher().register(Commands.literal("vrclient").then(com.voidreclaimer.client.debug.ArCheck.command()));
        // /vrclient hudgate: whether the HUD waits for the HUD Link, the server's hud.needsLink, and what waits (HudGateCheck).
        event.getDispatcher().register(Commands.literal("vrclient").then(com.voidreclaimer.client.debug.HudGateCheck.command()));
        // /vrclient sounds: each of our sound events, its own audio, a vanilla stand-in or silent; `play <event>` plays one (SoundsCheck).
        event.getDispatcher().register(Commands.literal("vrclient").then(com.voidreclaimer.client.debug.SoundsCheck.command()));
        // /vrclient standins: the fitted modules that draw the stand-in box, the art having no model for them yet (StandInCheck).
        event.getDispatcher().register(Commands.literal("vrclient").then(StandInCheck.command()));
        event.getDispatcher().register(Commands.literal("vrclient").then(com.voidreclaimer.client.debug.FlyRoll.command()));
        // /vrclient hatches: where the Sliding Hatch panels near you are drawn, mesh or renderer, and for how long (HatchCheck).
        event.getDispatcher().register(Commands.literal("vrclient").then(com.voidreclaimer.client.debug.HatchCheck.command()));
        // /vrclient inputs: the keys and look of the last seconds (ControlHistoryClient).
        event.getDispatcher().register(Commands.literal("vrclient").then(ControlHistoryClient.command()));
        // /vrclient orientation: the view, body heading, holding frame, velocity and camera rotation in numbers (OrientationProbe).
        event.getDispatcher().register(Commands.literal("vrclient").then(OrientationProbe.command()));
        // /vrclient camera: the third-person camera's wanted and actual distance, and what pulled it in (CameraProbe).
        event.getDispatcher().register(Commands.literal("vrclient").then(com.voidreclaimer.client.debug.CameraProbe.command()));
        // /vrclient camtest here|follow|at|show|stats|off: the ship cameras' benchmark, real, sensor and stylized pictures (CameraBench).
        event.getDispatcher().register(Commands.literal("vrclient").then(com.voidreclaimer.client.render.camera.CameraBench.command()));
        // /vrclient camcheck <case>|all|list: scripted cursor, roll and walk keys against the drawn camera, frame by frame (CamCheck).
        event.getDispatcher().register(Commands.literal("vrclient").then(com.voidreclaimer.client.debug.CamCheck.command()));
        // /vrclient carriedtrace [on|off]: the client's [carried-trace] lines in any game, and the last trace summed up (CarriedTraceClient).
        event.getDispatcher().register(Commands.literal("vrclient").then(com.voidreclaimer.client.debug.CarriedTraceClient.command()));
        // /vrclient held: the client's own copy of the local player's hold, then the server's (HeldProbe).
        event.getDispatcher().register(Commands.literal("vrclient").then(com.voidreclaimer.client.debug.HeldProbe.command()));
        // /vrclient poselag <ticks>: this client's ship poses held back (PoseLag).
        event.getDispatcher().register(Commands.literal("vrclient").then(com.voidreclaimer.client.debug.PoseLag.command()));
        // /vrclient holdack <ticks>|off: this client's teleport confirmations held back, so the server resends the teleport (AckHold).
        // /vrclient mute <ticks>|off: this client sends no moves, input or payloads, only the keepalive and chat (Mute).
        event.getDispatcher().register(Commands.literal("vrclient").then(com.voidreclaimer.client.debug.AckHold.command())
                .then(com.voidreclaimer.client.debug.Mute.command()));
        // /vrclient gravity: the gravity overlay, the pull on the body as an arrow, its sources and a graph (GravityOverlay).
        event.getDispatcher().register(Commands.literal("vrclient").then(com.voidreclaimer.client.debug.GravityOverlay.command()));
        // /vrclient holdlift: the hold-lift readout, why a held body does or doesn't lift off on Space (HoldLiftOverlay).
        event.getDispatcher().register(Commands.literal("vrclient").then(com.voidreclaimer.client.debug.HoldLiftOverlay.command()));
        // /vrclient pins: the HUD pins and where each is drawn; pins add <radius> and pins clear (PinsClient).
        event.getDispatcher().register(Commands.literal("vrclient").then(com.voidreclaimer.client.debug.PinsClient.command()));
        // /vrclient goggles nearest <block> [radius] and goggles at <pos>: what the goggles overlay says about a block (GogglesClient).
        event.getDispatcher().register(Commands.literal("vrclient").then(com.voidreclaimer.client.debug.GogglesClient.command()));
        // /vrclient record start|stop|status and /vrclient mark [text]: the play-test recorder's client files (PlaytestRecorder).
        event.getDispatcher().register(Commands.literal("vrclient").then(com.voidreclaimer.client.debug.PlaytestRecorder.recordCommand()));
        event.getDispatcher().register(Commands.literal("vrclient").then(com.voidreclaimer.client.debug.PlaytestRecorder.markCommand()));
        // /vrclient bodygpu on|off: body parts drawn from meshes kept on the graphics card, a dev switch (BodyGpuParts).
        event.getDispatcher().register(Commands.literal("vrclient").then(Commands.literal("bodygpu")
                .executes(c -> bodyGpu(c.getSource(), !com.voidreclaimer.client.render.body.BodyGpuParts.on()))
                .then(Commands.literal("on").executes(c -> bodyGpu(c.getSource(), true)))
                .then(Commands.literal("off").executes(c -> bodyGpu(c.getSource(), false)))));
        event.getDispatcher().register(Commands.literal("vrclient").then(Commands.literal("statics").executes(c -> {
            List<String> lines = ClientResets.lines();
            c.getSource().sendSuccess(() -> Component.literal(ClientResets.heading(lines.size())), false);
            for (String line : lines) {
                c.getSource().sendSuccess(() -> Component.literal("  " + line), false);
            }
            return ClientResets.held();
        })).then(Commands.literal("blackholes").executes(c -> {
            List<String> lines = BlackHoleFar.readout();
            send(c.getSource(), lines);
            return lines.size() - 1;
        })).then(Commands.literal("clouds").executes(c -> {
            List<String> lines = CloudScannerRenderer.readout();
            send(c.getSource(), lines);
            return lines.size();
        })));
    }

    /** The first line as it is, the rest indented under it. */
    private static void send(CommandSourceStack source, List<String> lines) {
        for (int i = 0; i < lines.size(); i++) {
            String line = (i == 0 ? "" : "  ") + lines.get(i);
            source.sendSuccess(() -> Component.literal(line), false);
        }
    }
}
