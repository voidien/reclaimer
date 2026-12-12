package com.voidreclaimer.debug;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.voidreclaimer.ship.HelmSeat;
import com.voidreclaimer.space.hold.Holds;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.SubLevel;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/**
 * {@code /void_reclaimer debug vessel [<player>]} (debug-vessel, 2026-12-12): each step of the play-test recorder's vessel lookup
 * ({@link PlaytestRecorder#vessel}) for one player, and which step gave the answer the recorder writes, so a wrong {@code vessel} column
 * names the step that failed. Read only; works from the server console with a player named.
 */
public final class VesselReadout {
    private VesselReadout() {}

    /** The {@code vessel} node, put under {@code debug} (command/ModCommands). */
    public static LiteralArgumentBuilder<CommandSourceStack> node() {
        return Commands.literal("vessel")
                .executes(ctx -> reply(ctx.getSource(), ctx.getSource().getPlayerOrException()))
                .then(Commands.argument("player", EntityArgument.player())
                        .executes(ctx -> reply(ctx.getSource(), EntityArgument.getPlayer(ctx, "player"))));
    }

    private static int reply(CommandSourceStack source, ServerPlayer player) {
        for (String line : lines(player)) {
            source.sendSuccess(() -> Component.literal(line), false);
        }
        return 1;
    }

    /** The reply: a heading, the four steps in the recorder's order, and the answer with the step that gave it. */
    public static List<String> lines(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        List<String> lines = new ArrayList<>();
        lines.add("Vessel lookup for " + player.getGameProfile().getName() + " (the play-test recorder's vessel column):");
        UUID[] found = new UUID[4];

        SubLevel held = Holds.vesselOf(player);
        found[0] = held == null ? null : held.getUniqueId();
        lines.add("1 held: " + (held == null ? "none" : label(held)));

        String seat;
        if (player.getRootVehicle() instanceof HelmSeat helm) {
            found[1] = helm.vesselId();
            seat = found[1] == null ? "seated, ship gone" : labelIn(level, found[1]);
        } else {
            seat = "not seated";
        }
        lines.add("2 seat: " + seat);

        SubLevel tracked = Sable.HELPER.getTrackingOrVehicleSubLevel(player);
        found[2] = tracked == null ? null : tracked.getUniqueId();
        lines.add("3 tracked: " + (tracked == null ? "none" : label(tracked)));

        PlaytestRecorder.DeckHit deck = PlaytestRecorder.deckProbe(player);
        found[3] = deck == null ? null : deck.ship().getUniqueId();
        lines.add("4 deck: " + (deck == null ? "nothing within " + PlaytestRecorder.DECK_PROBE + " blocks"
                : label(deck.ship()) + ", hit " + BuiltInRegistries.BLOCK.getKey(deck.state().getBlock()) + " at " + deck.pos().getX() + " "
                        + deck.pos().getY() + " " + deck.pos().getZ() + " (ship coordinates)"));

        String answer = PlaytestRecorder.vessel(player);
        lines.add("Recorder writes: " + answer(level, answer, found));
        return lines;
    }

    /** The answer and the step that gave it: the first step, in the recorder's order, that found the answer's ship. */
    static String answer(ServerLevel level, String answer, UUID[] found) {
        if (answer.isEmpty()) {
            return "none (no step found a ship)";
        }
        String[] steps = {"held", "seat", "tracked", "deck"};
        for (int i = 0; i < found.length; i++) {
            if (found[i] != null) {
                return labelIn(level, found[i]) + (found[i].toString().equals(answer) ? " (from step " + (i + 1) + ", " + steps[i] + ")"
                        : " - but the recorder wrote " + answer + ", which step " + (i + 1) + " (" + steps[i] + ") did not find");
            }
        }
        return answer + " (from no step: the lookup changed between reads)";
    }

    /** How a ship is named here: its name and the first eight characters of its id, or the id alone when it has no name. */
    public static String label(SubLevel ship) {
        return label(ship.getName(), ship.getUniqueId());
    }

    static String label(@Nullable String name, UUID id) {
        String shortId = id.toString().substring(0, 8);
        return "Vessel " + (name == null || name.isBlank() ? shortId : name + " (" + shortId + ")");
    }

    private static String labelIn(ServerLevel level, UUID id) {
        SubLevel ship = SubLevelContainer.getContainer(level).getSubLevel(id);
        return ship == null || ship.isRemoved() ? label((String) null, id) + " (not loaded here)" : label(ship);
    }
}
