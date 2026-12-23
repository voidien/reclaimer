package com.voidreclaimer.debug;

import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.voidreclaimer.Config;
import com.voidreclaimer.blackhole.BlackHoles;
import com.voidreclaimer.blackhole.CrewAway;
import com.voidreclaimer.core.BackupCoreList;
import com.voidreclaimer.core.BackupCores;
import com.voidreclaimer.core.CoresGone;
import com.voidreclaimer.station.AnchorMissed;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.GameProfileCache;
import net.minecraft.world.phys.Vec3;

/**
 * {@code /void_reclaimer debug ledger [player]} and its two writers (the owner's idea {@code t1119e-ledger-debug}): the two ledgers that tell a
 * player what happened while they were away, which a look in a client could not reach without a second account. A ledger is filled for an owner
 * who is offline and read at their login, so for a player who is here it is empty, and these write it for them.
 * <ul>
 * <li>{@code debug ledger [player]}, {@code debug ledger away <name>}: what both ledgers hold for the player; the second for one who is away,
 * by a name the server has seen or by id.
 * <li>{@code debug ledger anchor_missed [player]}: writes four made-up Station Anchor lines and sends the toasts login would send, now
 * ({@link AnchorMissed#tell}, the same call): two Anchors that ran out and two that ran low, so three toasts one by one (the ones that ran out
 * first) and the count of the rest. The lines stay in the ledger, so the player's next login tells them again; {@code clear} takes them back.
 * <li>{@code debug ledger cores_gone [player]}: writes the places of the Backup Cores on the player's list into {@link CoresGone}, as a black
 * hole would for an offline owner. Nothing is told: at the next login those cores leave the list (the death screen's). {@code clear} takes the
 * places back before then.
 * <li>{@code debug ledger crew_away [player]}: writes the player's line in the LAN guests' ledger ({@link CrewAway}, black holes Phase 5) as
 * one logged out aboard a vessel a black hole then took: a made-up vessel, and the nearest black hole's numbers. At the next login the player
 * is taken as if aboard, as the real path does. {@code clear} takes the line back before then.
 * <li>{@code debug ledger crew_away why [player]}: read-only, what a logout of the player now would write in that ledger and why (aboard,
 * hovering in a ship's frame within the margin, or not), the line it holds now, and whether they are armed ({@link CrewAway#logoutNow}).
 * </ul>
 * While a player is here, nothing else writes these ledgers for them, so {@code clear} takes only what these wrote (a logout aboard a vessel
 * writes a line of the guests' ledger, which a later {@code crew_away} replaces).
 */
public final class LedgerDebug {
    /** How many made-up Anchors {@code anchor_missed} writes: more than {@link AnchorMissed#SHOWN}, so the count of the rest is seen too. */
    public static final int MADE_UP = 5;
    /** The made-up vessel {@code crew_away} writes a line aboard: no vessel has it, so it is never loaded at the login. */
    public static final UUID MADE_UP_VESSEL = new UUID(0xDEB0_6L, 0x1ED6_E5L);
    /** The name {@code crew_away}'s line gives its made-up vessel. */
    public static final String MADE_UP_VESSEL_NAME = "Debug vessel";
    /** The made-up Anchors stand this far below any world, where no block is. */
    private static final int BELOW = -4096;

    private LedgerDebug() {}

    /** The command's node, {@code ledger}, for {@code debug} to hold. */
    public static LiteralArgumentBuilder<CommandSourceStack> node() {
        return Commands.literal("ledger")
                .executes(ctx -> show(ctx.getSource(), ctx.getSource().getPlayerOrException()))
                .then(Commands.argument("player", EntityArgument.player())
                        .executes(ctx -> show(ctx.getSource(), EntityArgument.getPlayer(ctx, "player"))))
                .then(Commands.literal("away").then(Commands.argument("name", StringArgumentType.word())
                        .executes(ctx -> away(ctx.getSource(), StringArgumentType.getString(ctx, "name")))))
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
                                        .executes(ctx -> coresGoneClear(ctx.getSource(), EntityArgument.getPlayer(ctx, "player"))))))
                .then(Commands.literal("crew_away")
                        .executes(ctx -> crewAway(ctx.getSource(), ctx.getSource().getPlayerOrException()))
                        .then(Commands.literal("why")
                                .executes(ctx -> crewAwayWhy(ctx.getSource(), ctx.getSource().getPlayerOrException()))
                                .then(Commands.argument("player", EntityArgument.player())
                                        .executes(ctx -> crewAwayWhy(ctx.getSource(), EntityArgument.getPlayer(ctx, "player")))))
                        .then(Commands.literal("clear")
                                .executes(ctx -> crewAwayClear(ctx.getSource(), ctx.getSource().getPlayerOrException())))
                        .then(Commands.argument("player", EntityArgument.player())
                                .executes(ctx -> crewAway(ctx.getSource(), EntityArgument.getPlayer(ctx, "player")))
                                .then(Commands.literal("clear")
                                        .executes(ctx -> crewAwayClear(ctx.getSource(), EntityArgument.getPlayer(ctx, "player"))))));
    }

    /** {@code crew_away why}: what a logout of {@code player} now would write, one line each; the count of lines. */
    private static int crewAwayWhy(CommandSourceStack source, ServerPlayer player) {
        List<String> lines = CrewAway.logoutNow(player);
        source.sendSuccess(() -> Component.literal(player.getGameProfile().getName() + ": " + String.join("\n", lines)), false);
        return lines.size();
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

    /** A line of the guests' ledger in plain words: the vessel, where, and what took it if a black hole did. */
    public static String describe(CrewAway.Aboard line) {
        String vessel = line.name().map(name -> "\"" + name + "\" (" + line.vessel() + ")").orElse(line.vessel().toString());
        return "aboard " + vessel + " in " + line.level().location() + ", logged out at game time " + line.loggedOut()
                + line.lost().map(lost -> String.format(java.util.Locale.ROOT, "; taken by the %s at %.0f %.0f %.0f at game time %d, so the next login takes them",
                        lost.kind(), lost.centre().x, lost.centre().y, lost.centre().z, lost.at())).orElse("; not lost");
    }

    /** The lines of {@code debug ledger}: what the ledgers hold for {@code name}, and whether they are armed (back, their vessel not loaded yet). */
    public static List<String> readout(String name, List<AnchorMissed.Line> anchors, List<GlobalPos> cores, Optional<CrewAway.Aboard> crew, boolean armed) {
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
        out.add("Vessel left aboard: " + crew.map(LedgerDebug::describe).orElse("none") + (armed ? " (armed: back, the vessel not loaded yet)" : ""));
        return out;
    }

    /** {@code debug ledger [player]}: what the ledgers hold for {@code player}. Returns how many lines they hold. */
    public static int show(CommandSourceStack source, ServerPlayer player) {
        return show(source, player.getUUID(), player.getScoreboardName());
    }

    /** {@code debug ledger away <name>}: the player by an id, or by a name the server has seen. */
    private static int away(CommandSourceStack source, String said) {
        Optional<GameProfile> who;
        try {
            who = Optional.of(new GameProfile(UUID.fromString(said), said));
        } catch (IllegalArgumentException notAnId) {
            GameProfileCache seen = source.getServer().getProfileCache(); // none on the GameTest server
            who = seen == null ? Optional.empty() : seen.get(said);
        }
        if (who.isEmpty()) {
            source.sendFailure(Component.literal("The server has seen no player called " + said));
            return 0;
        }
        return show(source, who.get().getId(), who.get().getName());
    }

    /** {@code debug ledger away <name>}: only while they are away do the ledgers hold what the world wrote. Returns how many lines they hold. */
    public static int show(CommandSourceStack source, UUID player, String name) {
        var server = source.getServer();
        List<AnchorMissed.Line> anchors = AnchorMissed.of(server, player);
        List<GlobalPos> cores = CoresGone.of(server, player);
        Optional<CrewAway.Aboard> crew = CrewAway.of(server, player);
        var seat = com.voidreclaimer.link.SeatsAway.of(server, player);
        List<String> lines = new ArrayList<>(readout(name + (server.getPlayerList().getPlayer(player) == null ? ", who is away" : ""), anchors, cores, crew, CrewAway.armed(player)));
        lines.add("Uplink Seat linked from at logout: " + com.voidreclaimer.link.SeatsAway.describe(seat));
        var bodies = com.voidreclaimer.link.BodiesAway.of(server, player);
        lines.add("Parked bodies seen while away: " + com.voidreclaimer.link.BodiesAway.describe(bodies));
        lines.forEach(line -> source.sendSuccess(() -> Component.literal(line), false));
        return anchors.size() + cores.size() + (crew.isPresent() ? 1 : 0) + (seat.isPresent() ? 1 : 0) + bodies.size();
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

    /** The black hole a {@code crew_away} line names: the nearest to {@code player} within three regions, else the nearest to spawn. */
    public static BlackHoles.Hole holeFor(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        BlackHoles.Hole hole = BlackHoles.nearest(level, player.position(), 3);
        return hole != null ? hole
                : BlackHoles.nearest(level, new Vec3(Config.SPAWN_X.get() + 0.5, Config.SPAWN_Y.get(), Config.SPAWN_Z.get() + 0.5), 3);
    }

    /**
     * {@code debug ledger crew_away [player]}: writes the player's line as one logged out aboard a made-up vessel that the nearest black hole
     * took, so the next login takes them. Returns 1, or 0 when there is no black hole near them or spawn.
     */
    public static int crewAway(CommandSourceStack source, ServerPlayer player) {
        BlackHoles.Hole hole = holeFor(player);
        if (hole == null) {
            source.sendFailure(Component.literal("No black hole within three regions of " + player.getScoreboardName() + " or of spawn, so there is none to name"));
            return 0;
        }
        var server = source.getServer();
        long now = server.overworld().getGameTime();
        CrewAway.write(server, player.getUUID(), new CrewAway.Aboard(player.level().dimension(), MADE_UP_VESSEL, Optional.of(MADE_UP_VESSEL_NAME), now,
                Optional.of(CrewAway.Lost.of(hole, now))));
        source.sendSuccess(() -> Component.literal(String.format(java.util.Locale.ROOT,
                "Wrote %s down as logged out aboard a made-up vessel the %s at %.0f %.0f %.0f took. At the next login they are taken as if aboard: "
                        + "the body is lost and they wake at a Backup Core. `debug ledger crew_away clear` takes the line back before then.",
                player.getScoreboardName(), hole.kindId(), hole.centre().x, hole.centre().y, hole.centre().z)), false);
        return 1;
    }

    /** {@code debug ledger crew_away [player] clear}: takes the player's line of the guests' ledger out. Returns 1 if there was one. */
    public static int crewAwayClear(CommandSourceStack source, ServerPlayer player) {
        boolean had = CrewAway.take(source.getServer(), player.getUUID()).isPresent();
        source.sendSuccess(() -> Component.literal(had ? "Took " + player.getScoreboardName() + "'s line back: the next login takes no one"
                : player.getScoreboardName() + " has no line in the guests' ledger to take back"), false);
        return had ? 1 : 0;
    }
}
