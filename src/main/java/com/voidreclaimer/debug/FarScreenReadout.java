package com.voidreclaimer.debug;

import com.voidreclaimer.link.FarMenus;
import com.voidreclaimer.link.FarScreenRow;
import com.voidreclaimer.link.RelayGraph;
import com.voidreclaimer.link.Signal;
import com.voidreclaimer.ship.Ships;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.commands.CommandSourceStack;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * {@code debug far} and {@code debug far N} (the owner's ideas n1117i-debug-far and n1117a-debug-farscreen): the player's far screens list
 * as the server reads it, and row N opened from afar for real, saying the network's reading from the body and each gate of
 * {@link FarMenus#GATES} it passed, then the one it stopped at, where several tell the player only "can't be opened from afar".
 */
public final class FarScreenReadout {
    private FarScreenReadout() {}

    /** {@code debug far}: the list, for the player running it. Returns the number of rows. */
    public static int list(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        say(source, rows(player));
        return FarMenus.rows(player).size();
    }

    /** {@code debug far N}: row N opened from afar, for the player running it. Returns 1 when it opened. */
    public static int open(CommandSourceStack source, int n) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        List<String> lines = open(player, n);
        say(source, lines);
        return lines.get(lines.size() - 1).startsWith("  opened from afar") ? 1 : 0;
    }

    private static void say(CommandSourceStack source, List<String> lines) {
        lines.forEach(line -> source.sendSuccess(() -> Component.literal(line), false));
    }

    /** The list, one line a row, numbered from 1, as the far screens list shows it. Nothing is loaded for it. */
    public static List<String> rows(ServerPlayer player) {
        List<FarScreenRow> rows = FarMenus.rows(player);
        List<String> lines = new ArrayList<>();
        if (rows.isEmpty()) {
            lines.add("No machine on " + player.getGameProfile().getName() + "'s far screens list.");
            return lines;
        }
        lines.add(player.getGameProfile().getName() + "'s far screens: " + rows.size() + " (debug far N opens row N)");
        for (int i = 0; i < rows.size(); i++) {
            lines.add("  " + (i + 1) + ". " + row(rows.get(i)));
        }
        return lines;
    }

    /** Row {@code n} (from 1) opened from afar for real, as the list's click opens it: the reading, the gates passed and where it stopped. */
    public static List<String> open(ServerPlayer player, int n) {
        List<FarScreenRow> rows = FarMenus.rows(player);
        List<String> lines = new ArrayList<>();
        if (n < 1 || n > rows.size()) {
            lines.add("No row " + n + ": " + player.getGameProfile().getName() + "'s far screens list has " + rows.size() + ".");
            return lines;
        }
        FarScreenRow row = rows.get(n - 1);
        lines.add("Row " + n + ": " + row(row));
        lines.add("  the network from the body: " + reading(player, row.place()));
        FarMenus.Opened opened = FarMenus.attempt(player, row.place());
        for (int gate = 0; gate < opened.stoppedAt() && gate < FarMenus.GATES.size(); gate++) {
            lines.add("  passed: " + FarMenus.GATES.get(gate));
        }
        if (opened.refusal() == null) {
            lines.add("  opened from afar: " + player.containerMenu.getClass().getSimpleName());
        } else {
            String gate = opened.stoppedAt() < FarMenus.GATES.size() ? FarMenus.GATES.get(opened.stoppedAt()) : "?";
            lines.add("  stopped at: " + gate + " (the player is told \"" + opened.refusal().getString() + "\")");
        }
        return lines;
    }

    /** "void_reclaimer:probe_launcher at void_reclaimer:deep_space 10 80 0: 42 blocks, ready, signal 0.83". */
    static String row(FarScreenRow row) {
        BlockPos pos = row.place().pos();
        String kind = row.kind().map(Object::toString).orElse("a machine not seen yet");
        String distance = row.sameDimension() ? String.format(Locale.ROOT, "%.0f blocks", row.distance())
                : FarScreenRow.NOT_LOADED.equals(row.status()) ? "no place to read" : "another dimension";
        return String.format(Locale.ROOT, "%s at %s %d %d %d: %s, %s, signal %.2f", kind, row.place().dimension().location(), pos.getX(), pos.getY(),
                pos.getZ(), distance, row.status(), row.strength());
    }

    /**
     * Whether the network reaches the machine from the body, how strongly, over how many nodes, which node reached the body, and what a
     * storm where the machine is took: "reaches it, strength 0.42, 2 nodes on the chain; the body heard by the node at 10.5 80.0 -300.2
     * (range 256); a storm takes 0.30 of it, strength 0.83 before".
     */
    private static String reading(ServerPlayer player, GlobalPos place) {
        ServerLevel level = player.server.getLevel(place.dimension());
        Vec3 at = level == null ? null : Ships.worldCentre(level, place.pos());
        if (at == null) {
            return "no place in the world to read it at (its dimension or ship is not loaded)";
        }
        Signal.BodyChain chain = Signal.chainFromBody(player, level.dimension(), at);
        RelayGraph.Reading reading = chain.reading();
        return String.format(Locale.ROOT, "%s, strength %.2f, %d %s on the chain", reading.reachable() ? "reaches it" : "does not reach it",
                reading.strength(), reading.hops(), reading.hops() == 1 ? "node" : "nodes") + heardBy(chain) + storm(chain);
    }

    /** "; the body heard by the node at X Y Z (range R)" (a lit relay or Range Module), or by the seat; nothing when no chain reaches. */
    static String heardBy(Signal.BodyChain chain) {
        RelayGraph.Node first = chain.first();
        if (first == null) {
            return "";
        }
        Vec3 at = first.place().position();
        return String.format(Locale.ROOT, "; the body heard by the %s at %.1f %.1f %.1f (range %.0f)", chain.fromSeat() ? "seat" : "node", at.x, at.y, at.z,
                first.range());
    }

    /** "; no storm", or "; a storm takes 0.30 of it, strength 0.83 before". */
    static String storm(Signal.BodyChain chain) {
        return chain.stormLoss() <= 0.0 ? "; no storm"
                : String.format(Locale.ROOT, "; a storm takes %.2f of it, strength %.2f before", chain.stormLoss(), chain.clear().strength());
    }
}
