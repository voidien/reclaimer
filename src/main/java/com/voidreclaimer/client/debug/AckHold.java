package com.voidreclaimer.client.debug;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.client.ClientResets;
import com.voidreclaimer.debug.FrameCost;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundAcceptTeleportationPacket;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/**
 * {@code /vrclient holdack <ticks>} (the idea n1213a-idea-holdack): holds this client's confirmation of a server teleport
 * ({@code ServerboundAcceptTeleportationPacket}, sent from {@code ClientPacketListener.handleMovePlayer}; the seam is
 * {@code ClientAckHoldMixin}) for that many client ticks, so the server's vanilla resend of the teleport, 20 ticks on, happens every
 * time, as on a slow link: for a vessel's carry of a guest ({@code ship/motion/CarriedResend}) on any test client. The first held
 * confirmation opens the window, the resend's joins it, and both go out in order when it ends ({@link AckHoldQueue}). Off (0) by
 * default, at most {@link #CAP}; {@code off} or 0 sends what is held at once; leaving a world turns it off and drops what is held.
 * {@code -Dvoid_reclaimer.holdAck=N} arms it at every login, before a rejoin's carry reaches the client.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID, value = Dist.CLIENT)
public final class AckHold {
    /** The most ticks the command takes: ten seconds. */
    public static final int CAP = 200;

    private static final AckHoldQueue<ServerboundAcceptTeleportationPacket> QUEUE = new AckHoldQueue<>(CAP);
    /** Confirmations held since the hold was last set, for the readout. */
    private static int heldSoFar;

    static {
        ClientResets.register("teleport confirmations held (/vrclient holdack)", QUEUE::held, () -> {
            QUEUE.setTicks(0);
            QUEUE.clear();
            heldSoFar = 0;
        });
    }

    private AckHold() {}

    /** Called by the mixin with the confirmation the client is about to send: true if it is held instead. */
    public static boolean hold(ServerboundAcceptTeleportationPacket ack) {
        boolean held = QUEUE.offer(ack);
        if (held) {
            heldSoFar++;
            VoidReclaimer.LOGGER.info("[holdack] held the confirmation of teleport {} for {} ticks", ack.getId(), QUEUE.ticks());
        }
        return held;
    }

    /** {@code -Dvoid_reclaimer.holdAck=N} ({@code VR_HOLDACK=N} to quick.sh start or mp.sh join) arms the hold at every login. */
    @SubscribeEvent
    static void onLoggingIn(ClientPlayerNetworkEvent.LoggingIn event) {
        int ticks = Integer.getInteger("void_reclaimer.holdAck", 0);
        if (ticks > 0) {
            heldSoFar = 0;
            QUEUE.setTicks(ticks);
            VoidReclaimer.LOGGER.info("[holdack] armed at login: {} ticks (-Dvoid_reclaimer.holdAck)", QUEUE.ticks());
        }
    }

    @SubscribeEvent
    static void onClientTick(ClientTickEvent.Post event) {
        long started = FrameCost.start();
        if (QUEUE.held() > 0) {
            send(QUEUE.tick());
        }
        FrameCost.end(FrameCost.ACK_HOLD_TICK, started);
    }

    private static void send(List<ServerboundAcceptTeleportationPacket> acks) {
        ClientPacketListener connection = Minecraft.getInstance().getConnection();
        if (connection == null) {
            return;
        }
        for (ServerboundAcceptTeleportationPacket ack : acks) {
            VoidReclaimer.LOGGER.info("[holdack] sent the held confirmation of teleport {}", ack.getId());
            connection.send(ack);
        }
    }

    public static LiteralArgumentBuilder<CommandSourceStack> command() {
        return Commands.literal("holdack").executes(c -> say(c.getSource()))
                .then(Commands.literal("off").executes(c -> set(c.getSource(), 0)))
                .then(Commands.argument("ticks", IntegerArgumentType.integer(0, CAP))
                        .executes(c -> set(c.getSource(), IntegerArgumentType.getInteger(c, "ticks"))));
    }

    private static int set(CommandSourceStack source, int ticks) {
        heldSoFar = 0;
        send(QUEUE.setTicks(ticks));
        return say(source);
    }

    private static int say(CommandSourceStack source) {
        int ticks = QUEUE.ticks();
        String line = ticks == 0 ? "Teleport confirmations: sent at once (holdack off)"
                : "Teleport confirmations: held " + ticks + " ticks on this client only (" + QUEUE.held() + " held now, " + heldSoFar
                        + " so far)" + (ticks > 20 ? "; the server resends each teleport" : "; 20 or fewer: no resend")
                        + ". /vrclient holdack off turns it off";
        source.sendSuccess(() -> Component.literal(line), false);
        return ticks;
    }
}
