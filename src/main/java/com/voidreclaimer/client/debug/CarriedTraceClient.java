package com.voidreclaimer.client.debug;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.client.ClientResets;
import com.voidreclaimer.debug.CarriedTrace;
import com.voidreclaimer.debug.CarriedTraceSummary;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;

/**
 * {@code /vrclient carriedtrace [on|off]} (carried-trace-switch, 2026-12-14, row n1213a-idea-coast-trace): switches the client's
 * {@code [carried-trace]} lines on in any game, without {@code -Dvoid_reclaimer.record=true}, and says what the current or last trace
 * saw ({@link CarriedTraceSummary}). Client only and read only: it sends nothing and moves nothing; the lines go to the log, which
 * {@code /vrclient record bundle} takes whole.
 */
public final class CarriedTraceClient {
    static {
        ClientResets.register("carried trace summary", () -> CarriedTrace.last() == null ? 0 : 1, CarriedTrace::clearClient);
    }

    private CarriedTraceClient() {}

    public static LiteralArgumentBuilder<CommandSourceStack> command() {
        return Commands.literal("carriedtrace")
                .executes(c -> status(c.getSource()))
                .then(Commands.literal("on").executes(c -> set(c.getSource(), true)))
                .then(Commands.literal("off").executes(c -> set(c.getSource(), false)));
    }

    private static int set(CommandSourceStack source, boolean on) {
        CarriedTrace.setClientOn(on);
        String line = on ? "Carried trace on: the next carry aboard, or getting up from a seat aboard, writes [carried-trace] lines to the log for " + CarriedTrace.TICKS + " ticks."
                : "Carried trace off (a -D" + com.voidreclaimer.debug.PlaytestRecorder.PROPERTY + "=true game keeps tracing).";
        source.sendSuccess(() -> Component.literal(line), false);
        VoidReclaimer.LOGGER.info("[carried-trace] {}", line);
        return 1;
    }

    private static int status(CommandSourceStack source) {
        var player = Minecraft.getInstance().player;
        int left = player == null ? 0 : CarriedTrace.left(player);
        CarriedTraceSummary sum = CarriedTrace.last();
        String line = "Carried trace " + (CarriedTrace.clientOn() || Boolean.getBoolean(com.voidreclaimer.debug.PlaytestRecorder.PROPERTY) ? "on" : "off")
                + (left > 0 && CarriedTrace.running(player) ? ", running (" + left + " ticks left)" : "") + ". "
                + (sum == null ? "No carry traced yet." : (left > 0 ? "So far: " : "Last: ") + sum.line());
        source.sendSuccess(() -> Component.literal(line), false);
        VoidReclaimer.LOGGER.info("[carried-trace] {}", line);
        return 1;
    }
}
