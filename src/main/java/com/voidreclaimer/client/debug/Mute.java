package com.voidreclaimer.client.debug;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.client.ClientResets;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/**
 * {@code /vrclient mute <ticks>} (the owner's Build it on n1218m-idea-vrclient-mute): for that many client ticks this client stays connected
 * but sends nothing a playing client sends ({@link MuteFilter}: no moves, no vehicle moves, no input, no payloads; the keepalive, pong,
 * chat and commands still go), so a test client, or {@code mp.sh}, can reproduce a guest gone quiet, past the ship frame's range, without
 * pulling a cable. What it would have sent is dropped, not held: when the mute ends the client sends where it is now. Off (0) by default,
 * at most {@link #CAP}; {@code off} or 0 ends it at once; leaving a world ends it. The seam is {@code ClientMuteMixin}.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID, value = Dist.CLIENT)
public final class Mute {
    /** The most ticks the command takes: two minutes (the keepalive still goes, so the server keeps the connection). */
    public static final int CAP = 2400;

    private static int left;
    private static int dropped;

    static {
        ClientResets.register("ticks left muted (/vrclient mute)", () -> left, () -> {
            left = 0;
            dropped = 0;
        });
    }

    private Mute() {}

    /** Called by the mixin with each packet this client's connection is about to send: true when it is dropped instead. */
    public static boolean drops(Packet<?> packet) {
        if (left <= 0 || MuteFilter.passes(packet)) {
            return false;
        }
        dropped++;
        return true;
    }

    @SubscribeEvent
    static void onClientTick(ClientTickEvent.Post event) {
        long started = com.voidreclaimer.debug.FrameCost.start();
        if (left > 0 && --left == 0) {
            VoidReclaimer.LOGGER.info("[mute] ended: {} packets dropped", dropped);
        }
        com.voidreclaimer.debug.FrameCost.end(com.voidreclaimer.debug.FrameCost.MUTE_TICK, started);
    }

    public static LiteralArgumentBuilder<CommandSourceStack> command() {
        return Commands.literal("mute").executes(c -> say(c.getSource()))
                .then(Commands.literal("off").executes(c -> set(c.getSource(), 0)))
                .then(Commands.argument("ticks", IntegerArgumentType.integer(0, CAP))
                        .executes(c -> set(c.getSource(), IntegerArgumentType.getInteger(c, "ticks"))));
    }

    private static int set(CommandSourceStack source, int ticks) {
        left = ticks;
        dropped = 0;
        VoidReclaimer.LOGGER.info("[mute] {} ticks", ticks);
        return say(source);
    }

    private static int say(CommandSourceStack source) {
        String line = left == 0 ? "Mute off: this client sends as usual"
                : "Muted for " + left + " more ticks: this client sends no moves, input or payloads (" + dropped
                        + " dropped so far), only the keepalive, chat and commands. /vrclient mute off ends it";
        source.sendSuccess(() -> Component.literal(line), false);
        return left;
    }
}
