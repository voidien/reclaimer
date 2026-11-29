package com.voidreclaimer.debug;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.voidreclaimer.core.BackupCoreList;
import com.voidreclaimer.core.BackupCores;
import com.voidreclaimer.core.CoresGone;
import com.voidreclaimer.station.AnchorMissed;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * {@code /void_reclaimer debug ledger [player]} and its two writers (the owner's idea {@code t1119e-ledger-debug}): the two ledgers that tell a
 * player what happened while they were away, which a look in a client could not reach without a second account. A ledger is filled for an owner
 * who is offline and read at their login, so for a player who is here it is empty, and these write it for them.
 * <ul>
 * <li>{@code debug ledger [player]}: what both ledgers hold for the player.
 * <li>{@code debug ledger anchor_missed [player]}: writes four made-up Station Anchor lines and sends the toasts login would send, now
 * ({@link AnchorMissed#tell}, the same call): two Anchors that ran out and two that ran low, so three toasts one by one (the ones that ran out
 * first) and the count of the rest. The lines stay in the ledger, so the player's next login tells them again; {@code clear} takes them back.
 * <li>{@code debug ledger cores_gone [player]}: writes the places of the Backup Cores on the player's list into {@link CoresGone}, as a black
 * hole would for an offline owner. Nothing is told: at the next login those cores leave the list (the death screen's). {@code clear} takes the
 * places back before then.
 * </ul>
 * While a player is here, nothing else writes either ledger for them, so {@code clear} takes only what these wrote.
 */
public final class LedgerDebug {
    /** How many made-up Anchors {@code anchor_missed} writes: more than {@link AnchorMissed#SHOWN}, so the count of the rest is seen too. */
    public static final int MADE_UP = 5;
    /** The made-up Anchors stand this far below any world, where no block is. */
    private static final int BELOW = -4096;

    private LedgerDebug() {}

    /** The command's node, {@code ledger}, for {@code debug} to hold. */
    public static LiteralArgumentBuilder<CommandSourceStack> node() {
        return Commands.literal("ledger")
                .executes(ctx -> show(ctx.getSource(), ctx.getSource().getPlayerOrException()))
                .then(Commands.argument("player", EntityArgument.player())
                        .executes(ctx -> show(ctx.getSource(), EntityArgument.getPlayer(ctx, "player"))))
                .then(Commands.literal("anchor_missed")
                        .executes(ctx -> anchorMissed(ctx.getSource(), ctx.getSource().getPlayerOrException()))
                        .then(Commands.literal("clear")
                                .executes(ctx -> anchorMissedClear(ctx.getSource(), ctx.getSource().getPlayerOrException())))
                        .then(Commands.argument("player", EntityArgument.player())
                                .executes(ctx -> anchorMissed(ctx.getSource(), EntityArgument.getPlayer(ctx, "player")))
                                .then(Commands.literal("clear")
                                        .executes(ctx -> anchorMissedClear(ctx.getSource(), EntityArgument.getPlayer(ctx, "player"))))))
                .then(Commands.literal("cores_gone")
                        .executes(ctx -> coresGone(ctx.getSource(), ctx.getSource().getPlayerOrException()))
                        .then(Commands.literal("clear")
                                .executes(ctx -> coresGoneClear(ctx.getSource(), ctx.getSource().getPlayerOrException())))
                        .then(Commands.argument("player", EntityArgument.player())
                                .executes(ctx -> coresGone(ctx.getSource(), EntityArgument.getPlayer(ctx, "player")))
                                .then(Commands.literal("clear")
                                        .executes(ctx -> coresGoneClear(ctx.getSource(), EntityArgument.getPlayer(ctx, "player"))))));
    }

    /**
     * The made-up Anchors {@code anchor_missed} writes, in the world of {@code level}: A and C ran out, B and D ran low (12% and 30%), and
     * E's hold was losing to a black hole's pull (at 18%).
     */
    public static List<AnchorMissed.Line> madeUp(net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> level) {
        List<AnchorMissed.Line> lines = new ArrayList<>();
        for (int i = 0; i < MADE_UP - 1; i++) {
            boolean ranOut = i % 2 == 0;
            lines.add(new AnchorMissed.Line(GlobalPos.of(level, new BlockPos(0, BELOW, i)), "Debug Anchor " + (char) ('A' + i), ranOut, ranOut ? 0 : i == 1 ? 12 : 30));
        }
        lines.add(new AnchorMissed.Line(GlobalPos.of(level, new BlockPos(0, BELOW, MADE_UP - 1)), "Debug Anchor " + (char) ('A' + MADE_UP - 1), false, 18, true));
        return lines;
    }

    /** One Anchor line in plain words: its station, and what happened to it. */
    public static String describe(AnchorMissed.Line line) {
        return line.station() + (line.ranOut() ? ": ran out" : line.losing() ? ": losing to a black hole's pull, at " + line.percent() + "%"
                : ": ran low, at " + line.percent() + "%");
    }

    /** One place in plain words: its world, and its block. */
    public static String describe(GlobalPos place) {
        BlockPos pos = place.pos();
        return place.dimension().location() + " " + pos.getX() + " " + pos.getY() + " " + pos.getZ();
    }

    /**
     * What a player is told at login for {@code lines}, in the words of the toasts without their text: how many come one by one (the Anchors
     * that ran out first, then the low ones) and how many are left for the one line that counts them. Empty for no lines.
     */
    public static String told(List<AnchorMissed.Line> lines) {
        if (lines.isEmpty()) {
            return "nothing";
        }
        int one = Math.min(AnchorMissed.SHOWN, lines.size());
        int rest = lines.size() - one;
        return one + (one == 1 ? " toast" : " toasts") + " for the first Anchors" + (rest > 0 ? " and one for the other " + rest : "");
    }

    /** The lines of {@code debug ledger}: what both ledgers hold for {@code name}. */
    public static List<String> readout(String name, List<AnchorMissed.Line> anchors, List<GlobalPos> cores) {
        List<String> out = new ArrayList<>();
        out.add("Ledgers for " + name + " (written for an owner who is away, told at login)");
        out.add("Station Anchors missed: " + anchors.size() + (anchors.isEmpty() ? "" : ", told at login as " + told(anchors)));
        for (AnchorMissed.Line line : anchors) {
            out.add("  " + describe(line) + " (" + describe(line.at()) + ")");
        }
        out.add("Backup Cores gone: " + cores.size() + (cores.isEmpty() ? "" : ", taken off the list at login without a word"));
        for (GlobalPos place : cores) {
            out.add("  " + describe(place));
        }
        return out;
    }

    /** {@code debug ledger [player]}: what both ledgers hold for the player. Returns how many lines the two hold. */
    public static int show(CommandSourceStack source, ServerPlayer player) {
        var server = source.getServer();
        List<AnchorMissed.Line> anchors = AnchorMissed.of(server, player.getUUID());
        List<GlobalPos> cores = CoresGone.of(server, player.getUUID());
        readout(player.getScoreboardName(), anchors, cores).forEach(line -> source.sendSuccess(() -> Component.literal(line), false));
        return anchors.size() + cores.size();
    }

    /** {@code debug ledger anchor_missed [player]}: writes the made-up Anchors and tells them now. Returns how many Anchors the ledger holds. */
    public static int anchorMissed(CommandSourceStack source, ServerPlayer player) {
        var server = source.getServer();
        for (AnchorMissed.Line line : madeUp(player.level().dimension())) {
            AnchorMissed.write(server, player.getUUID(), line);
        }
        List<AnchorMissed.Line> held = AnchorMissed.of(server, player.getUUID());
        int sent = AnchorMissed.tell(player, held);
        source.sendSuccess(() -> Component.literal("Wrote " + MADE_UP + " made-up Anchor lines for " + player.getScoreboardName() + " and sent " + sent
                + " toasts now, as login does (" + told(held) + "). The lines stay: the next login tells them again, or `debug ledger anchor_missed clear` takes them back."), false);
        return held.size();
    }

    /** {@code debug ledger anchor_missed [player] clear}: takes the player's Anchor lines out. Returns how many there were. */
    public static int anchorMissedClear(CommandSourceStack source, ServerPlayer player) {
        int had = AnchorMissed.take(source.getServer(), player.getUUID()).size();
        source.sendSuccess(() -> Component.literal(had == 0 ? player.getScoreboardName() + " has no Anchor lines to take back"
                : "Took " + had + " Anchor lines back; " + player.getScoreboardName() + " is told nothing at login"), false);
        return had;
    }

    /** The places of the Backup Cores on the player's list, the ones that wait for a free slot too. */
    public static List<GlobalPos> listed(ServerPlayer player) {
        BackupCoreList list = BackupCores.list(player);
        List<GlobalPos> places = new ArrayList<>();
        list.cores().forEach(entry -> places.add(entry.pos()));
        list.waiting().forEach(entry -> places.add(entry.pos()));
        return places;
    }

    /** {@code debug ledger cores_gone [player]}: writes the places of the player's listed Backup Cores as gone. Returns how many places it wrote. */
    public static int coresGone(CommandSourceStack source, ServerPlayer player) {
        List<GlobalPos> places = listed(player);
        if (places.isEmpty()) {
            source.sendFailure(Component.literal(player.getScoreboardName() + " has no Backup Core on their list, so there is no place to write down: place one first"));
            return 0;
        }
        places.forEach(place -> CoresGone.write(source.getServer(), player.getUUID(), place));
        source.sendSuccess(() -> Component.literal("Wrote " + places.size() + " Backup Core places down as gone for " + player.getScoreboardName()
                + ": nothing is told, and at the next login those cores leave their list. `debug ledger cores_gone clear` takes the places back before then."), false);
        return places.size();
    }

    /** {@code debug ledger cores_gone [player] clear}: takes the player's gone places out. Returns how many there were. */
    public static int coresGoneClear(CommandSourceStack source, ServerPlayer player) {
        int had = CoresGone.take(source.getServer(), player.getUUID()).size();
        source.sendSuccess(() -> Component.literal(had == 0 ? player.getScoreboardName() + " has no gone Backup Core places to take back"
                : "Took " + had + " places back; " + player.getScoreboardName() + "'s Backup Core list stays as it is at login"), false);
        return had;
    }
}
