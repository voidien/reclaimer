package com.voidreclaimer.debug;

import com.voidreclaimer.mixin.ChunkMapAccessor;
import com.voidreclaimer.mixin.DistanceManagerAccessor;
import com.voidreclaimer.mixin.TickingTrackerAccessor;
import com.voidreclaimer.ship.Ships;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import javax.annotation.Nullable;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ChunkHolder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.Ticket;
import net.minecraft.util.SortedArraySet;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;

/**
 * {@code /void_reclaimer debug randomtick [pos]} (rows n1201e-random-tick-debug and n1201c-debug-randomtick, from L168): read only, whether
 * the block under the crosshair, or at {@code pos}, random ticks right now, and why or why not, by the tests vanilla 1.21.1's
 * {@code ServerChunkCache.tickChunks} and {@code ServerLevel.tickChunk} make, in their order: the block's state (or its fluid) random ticks,
 * the game rule {@code randomTickSpeed} is above 0, the game's ticks are not frozen, the chunk is in the chunk map's ticking list, a player
 * is near enough (a non-spectator within 128 blocks across of the chunk's middle; for a ship's plot, Sable answers by whether the vessel has a
 * player tracking it) or a ticket forces its ticks (NeoForge's {@code forceTicks}; a plain forced chunk is loaded but not random ticked), and
 * the chunk is in block-ticking range. It names the near players, the vessel's trackers and the tickets that keep the chunk ticking. Every
 * check is read through the game's own methods, so another mod's patch of them (Sable's) is in the answer. Nothing is loaded or changed.
 */
public final class RandomTickReadout {
    private RandomTickReadout() {}

    /** Vanilla's reach for a player near a chunk ({@code ChunkMap.playerIsCloseEnoughForSpawning}: 16,384 = 128 squared, across only). */
    static final double PLAYER_REACH = 128.0;
    /** The blocks of a section, one of which each pick of {@code randomTickSpeed} lands on. */
    static final int SECTION_BLOCKS = 4_096;
    /** A ticket keeps a chunk block ticking while its level, plus its distance in chunks, is at most this ({@code ChunkLevel}). */
    static final int BLOCK_TICKING_LEVEL = 32;
    /** How many of the tickets that keep a chunk ticking are named. */
    static final int TICKETS_SHOWN = 4;

    /**
     * What was read for one block. {@code where} is "in the world" or the ship's plot; {@code ship} is null in the world, else a line on the
     * vessel's trackers. {@code near} names the players within vanilla's reach (or says none is), {@code forcing} the tickets at the chunk
     * that force its ticks, {@code keepers} the tickets that keep it block ticking.
     */
    public record Facts(String block, int x, int y, int z, String where, boolean blockTicks, boolean fluidTicks, boolean sectionTicks, int speed,
            boolean frozen, boolean loaded, boolean ticking, boolean blockTicking, boolean spawningAllowed, boolean playerNear, String near,
            @Nullable String ship, boolean forced, List<String> forcing, List<String> keepers) {}

    /** Whether the block random ticks now: every test of vanilla's loop passes. */
    public static boolean ticks(Facts f) {
        return whyNot(f).isEmpty();
    }

    /** The tests the block fails, in the order the game makes them; empty when it random ticks. */
    public static List<String> whyNot(Facts f) {
        List<String> why = new ArrayList<>();
        if (!f.loaded()) {
            why.add("its chunk is not loaded");
            return why;
        }
        if (!f.blockTicks() && !f.fluidTicks()) {
            why.add("the block does not random tick (neither its state nor its fluid)");
        }
        if (f.speed() <= 0) {
            why.add("the game rule randomTickSpeed is " + f.speed());
        }
        if (f.frozen()) {
            why.add("the game's ticks are frozen (/tick freeze)");
        }
        if (!f.ticking()) {
            why.add("its chunk is loaded but not in the ticking list");
        }
        boolean playerLets = f.spawningAllowed() && f.playerNear();
        if (!playerLets && !f.forced()) {
            why.add((f.playerNear() ? "a player is near but its entities do not tick there" : f.ship() == null
                    ? "no player within " + (int) PLAYER_REACH + " blocks across of the chunk's middle"
                    : "no player tracks the vessel") + ", and no ticket forces its ticks");
        }
        if (!f.blockTicking()) {
            why.add("its chunk is not in block-ticking range (no ticket brings it to level " + BLOCK_TICKING_LEVEL + ")");
        }
        if ((f.blockTicks() || f.fluidTicks()) && !f.sectionTicks()) {
            why.add("its section counts no randomly ticking block, so the game skips it");
        }
        return why;
    }

    /** "about once every 68 seconds": the mean wait between random ticks of one block at {@code speed} picks per section a tick. */
    static String howOften(int speed) {
        double seconds = (double) SECTION_BLOCKS / speed / 20.0;
        return seconds >= 10.0 ? String.format(Locale.ROOT, "about once every %.0f seconds", seconds)
                : String.format(Locale.ROOT, "about once every %.2f seconds", seconds);
    }

    /** Whether the block random ticks now: "yes, " and how often, or "no: " and every test it fails. */
    public static String now(Facts f) {
        List<String> why = whyNot(f);
        return why.isEmpty() ? "yes, " + howOften(f.speed()) + " (randomTickSpeed " + f.speed() + " picks a tick among its section's "
                + String.format(Locale.ROOT, "%,d", SECTION_BLOCKS) + " blocks)" : "no: " + String.join("; ", why);
    }

    /**
     * {@code debug blockwear}'s random tick line (the owner's idea n1201g-randomtick-in-wear): weathering wears a block only on its random
     * tick, so a block that never wears says why at once.
     */
    public static String wearLine(Facts f) {
        return "Weathering wears it only on a random tick; random ticks now: " + now(f);
    }

    /** The lines for a block read. */
    public static List<String> lines(Facts f) {
        List<String> lines = new ArrayList<>();
        lines.add(f.block() + " at " + f.x() + " " + f.y() + " " + f.z() + ", " + f.where());
        lines.add("  random ticks now: " + now(f));
        if (!f.loaded()) {
            return lines;
        }
        lines.add("  the block: " + (f.blockTicks() ? "random ticks" : "does not random tick") + ", its fluid: "
                + (f.fluidTicks() ? "random ticks" : "does not") + "; randomTickSpeed " + f.speed() + (f.frozen() ? ", ticks frozen" : ""));
        lines.add("  chunk " + (f.x() >> 4) + " " + (f.z() >> 4) + ": " + (f.ticking() ? "ticking" : "not ticking") + ", "
                + (f.blockTicking() ? "in block-ticking range" : "not in block-ticking range") + ", its entities "
                + (f.spawningAllowed() ? "tick" : "do not tick"));
        lines.add("  a player near: " + (f.playerNear() ? "yes" : "no") + ", " + f.near());
        if (f.ship() != null) {
            lines.add("  aboard: " + f.ship());
        }
        lines.add("  tickets forcing its ticks: " + (f.forcing().isEmpty()
                ? "none (a plain forced chunk, as /forceload makes, is loaded but not random ticked)" : String.join(", ", f.forcing())));
        lines.add("  tickets keeping it ticking: " + (f.keepers().isEmpty() ? "none" : String.join(", ", f.keepers())));
        return lines;
    }

    /** Reads the block at {@code pos} as it is now. A chunk that is not loaded is said so and never loaded. */
    public static Facts read(ServerLevel level, BlockPos pos) {
        String where = SectionReadout.where(level, pos);
        ChunkPos chunkPos = new ChunkPos(pos);
        long chunk = chunkPos.toLong();
        int speed = level.getGameRules().getInt(GameRules.RULE_RANDOMTICKING);
        boolean frozen = level.isDebug() || !level.tickRateManager().runsNormally();
        LevelChunk loaded = level.getChunkSource().getChunkNow(chunkPos.x, chunkPos.z);
        if (loaded == null) {
            return new Facts("(not loaded)", pos.getX(), pos.getY(), pos.getZ(), where, false, false, false, speed, frozen, false, false, false,
                    false, false, "", null, false, List.of(), List.of());
        }
        BlockState state = loaded.getBlockState(pos);
        boolean sectionTicks = !level.isOutsideBuildHeight(pos)
                && loaded.getSection(loaded.getSectionIndexFromSectionY(SectionPos.blockToSectionCoord(pos.getY()))).isRandomlyTicking();
        var chunkMap = level.getChunkSource().chunkMap;
        boolean ticking = false;
        for (ChunkHolder holder : ((ChunkMapAccessor) chunkMap).void_reclaimer$chunks()) {
            if (holder.getPos().toLong() == chunk) {
                ticking = holder.getTickingChunk() != null;
                break;
            }
        }
        var distances = chunkMap.getDistanceManager();
        var ship = Ships.shipAt(level, pos);
        return new Facts(BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString(), pos.getX(), pos.getY(), pos.getZ(), where,
                state.isRandomlyTicking(), state.getFluidState().isRandomlyTicking(), sectionTicks, speed, frozen, true, ticking,
                level.shouldTickBlocksAt(chunk), level.isNaturalSpawningAllowed(chunkPos),
                ((ChunkMapAccessor) chunkMap).void_reclaimer$anyPlayerCloseEnoughForSpawning(chunkPos),
                ship == null ? near(level, chunkPos) : "Sable's answer for a vessel's plot, by its trackers (below)",
                ship == null ? null : aboard(level, ship), distances.shouldForceTicks(chunk), forcing(level, chunk), keepers(level, chunkPos));
    }

    /** The players within vanilla's reach of the chunk's middle, nearest first, or the nearest one beyond it. */
    static String near(ServerLevel level, ChunkPos chunk) {
        double midX = chunk.getMiddleBlockX(), midZ = chunk.getMiddleBlockZ();
        List<ServerPlayer> players = new ArrayList<>(level.players().stream().filter(p -> !p.isSpectator()).toList());
        if (players.isEmpty()) {
            return "no player in this level who is not a spectator";
        }
        players.sort(Comparator.comparingDouble(p -> Math.hypot(p.getX() - midX, p.getZ() - midZ)));
        List<String> within = new ArrayList<>();
        for (ServerPlayer player : players) {
            double across = Math.hypot(player.getX() - midX, player.getZ() - midZ);
            if (across < PLAYER_REACH) {
                within.add(player.getGameProfile().getName() + " " + Math.round(across) + " blocks across");
            }
        }
        if (!within.isEmpty()) {
            return "within " + (int) PLAYER_REACH + " blocks across of the chunk's middle: " + String.join(", ", within);
        }
        ServerPlayer nearest = players.get(0);
        return "none within " + (int) PLAYER_REACH + " blocks across of the chunk's middle (nearest: " + nearest.getGameProfile().getName() + ", "
                + Math.round(Math.hypot(nearest.getX() - midX, nearest.getZ() - midZ)) + " blocks across)";
    }

    /** The vessel's trackers, by name, and Sable's tracking range: Sable answers "a player near" for a plot's chunk by them. */
    static String aboard(ServerLevel level, dev.ryanhcode.sable.sublevel.ServerSubLevel ship) {
        List<String> names = new ArrayList<>();
        for (var id : ship.getTrackingPlayers()) {
            ServerPlayer player = level.getServer().getPlayerList().getPlayer(id);
            names.add(player == null ? id.toString().substring(0, 8) : player.getGameProfile().getName());
        }
        String range;
        try {
            range = String.format(Locale.ROOT, "%.0f", dev.ryanhcode.sable.SableConfig.SUB_LEVEL_TRACKING_RANGE.get());
        } catch (RuntimeException notLoaded) {
            range = "?";
        }
        return names.size() + (names.size() == 1 ? " player tracks" : " players track") + " the vessel" + (names.isEmpty() ? "" : " (" + String.join(", ", names) + ")")
                + ", within Sable's sub_level_tracking_range of " + range + " blocks; Sable answers \"a player near\" for its plot by them";
    }

    /** The tickets at the chunk that force its ticks (made with {@code forceTicks}). */
    static List<String> forcing(ServerLevel level, long chunk) {
        SortedArraySet<Ticket<?>> tickets = ((DistanceManagerAccessor) level.getChunkSource().chunkMap.getDistanceManager()).void_reclaimer$tickets().get(chunk);
        List<String> forcing = new ArrayList<>();
        if (tickets != null) {
            for (Ticket<?> ticket : tickets) {
                if (ticket.isForceTicks()) {
                    forcing.add(ticket.getType() + " (level " + ticket.getTicketLevel() + ")");
                }
            }
        }
        return forcing;
    }

    /**
     * The tickets of the ticking tracker that bring the chunk to block-ticking level (a ticket's level plus its distance in chunks, at most
     * {@link #BLOCK_TICKING_LEVEL}), strongest first, the first {@link #TICKETS_SHOWN} named.
     */
    static List<String> keepers(ServerLevel level, ChunkPos chunk) {
        var tracker = ((DistanceManagerAccessor) level.getChunkSource().chunkMap.getDistanceManager()).void_reclaimer$tickingTicketsTracker();
        record Keeper(String name, int level) {}
        List<Keeper> found = new ArrayList<>();
        for (var entry : ((TickingTrackerAccessor) tracker).void_reclaimer$tickets().long2ObjectEntrySet()) {
            ChunkPos at = new ChunkPos(entry.getLongKey());
            int away = Math.max(Math.abs(at.x - chunk.x), Math.abs(at.z - chunk.z));
            for (Ticket<?> ticket : entry.getValue()) {
                int reached = ticket.getTicketLevel() + away;
                if (reached <= BLOCK_TICKING_LEVEL) {
                    found.add(new Keeper(keeper(ticket.getType().toString(), ticket.getTicketLevel(), away, ticket.isForceTicks()), reached));
                }
            }
        }
        found.sort(Comparator.comparingInt(Keeper::level));
        List<String> named = new ArrayList<>();
        for (int i = 0; i < Math.min(TICKETS_SHOWN, found.size()); i++) {
            named.add(found.get(i).name());
        }
        if (found.size() > TICKETS_SHOWN) {
            named.add("and " + (found.size() - TICKETS_SHOWN) + " more");
        }
        return named;
    }

    /** "forced (level 31, at this chunk)", "player (level 28, 2 chunks away, forces ticks)". */
    static String keeper(String type, int ticketLevel, int away, boolean forceTicks) {
        return type + " (level " + ticketLevel + ", " + (away == 0 ? "at this chunk" : away == 1 ? "1 chunk away" : away + " chunks away")
                + (forceTicks ? ", forces ticks" : "") + ")";
    }

    /** {@code debug randomtick <pos>}. */
    public static int command(CommandSourceStack source, BlockPos pos) {
        lines(read(source.getLevel(), pos)).forEach(line -> source.sendSuccess(() -> Component.literal(line), false));
        return 1;
    }

    /** {@code debug randomtick}: the block under the crosshair ({@link DebugReadout#target}, which finds a ship's block in its plot). */
    public static int looked(CommandSourceStack source) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        var player = source.getPlayerOrException();
        var target = DebugReadout.target(source.getLevel(), player.getEyePosition(), player.getLookAngle());
        if (target.pos() == null) {
            source.sendFailure(Component.literal("Look at a block (within " + (int) DebugReadout.REACH + " blocks), or give a position: you look at "
                    + (target.entity() != null ? target.entity().getName().getString() : "nothing")));
            return 0;
        }
        return command(source, target.pos());
    }
}
