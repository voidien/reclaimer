package com.voidreclaimer.link;

import com.voidreclaimer.VoidReclaimer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * A link to a shell that may be somewhere nothing is loaded. The player's list says where the shell was last seen, so its chunks
 * load first and the move is asked for when the shell turns up. Nothing changes before that: a shell that is not there, or a chunk
 * that will not load, ends the wait and nothing else.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class ShellReach {
    /** Long enough for a busy server to load nine chunks, short enough that the player is not left looking at nothing. */
    private static final int LIMIT_TICKS = 200;
    /** Ends by itself, so a wait that is dropped leaves nothing loaded. */
    private static final TicketType<ChunkPos> REACH = TicketType.create("void_reclaimer_reach", Comparator.comparingLong(ChunkPos::toLong), 40);
    /** Three chunks by three: a shell can sit on a chunk's edge, and the list only knows where it was at the last save. */
    private static final int RADIUS = 1;

    /**
     * @param order what to do with the shell when it turns up, instead of linking
     * @param hop   whether to hop to it from the shell the player is in ({@link Links#hop}), instead of linking
     */
    private record Waiting(UUID player, UUID shell, @Nullable UUID seat, ResourceKey<Level> dimension, ChunkPos chunk, long until, Consumer<Links.Result> then,
                           @Nullable Consumer<BodyHost> order, boolean hop) {}

    /** At most one for each player. Lives on the server thread. */
    private static final List<Waiting> WAITING = new ArrayList<>();

    private ShellReach() {}

    static void request(ServerPlayer player, UUID shell, Consumer<Links.Result> then) {
        request(player, shell, null, LIMIT_TICKS, then);
    }

    static void request(ServerPlayer player, UUID shell, UUID seat, Consumer<Links.Result> then) {
        request(player, shell, seat, LIMIT_TICKS, then);
    }

    /** Finds {@code shell} for an order: nothing happens to it but {@code order}. {@code then} hears only what stopped it. */
    static void requestOrder(ServerPlayer player, UUID shell, Consumer<BodyHost> order, Consumer<Links.Result> then) {
        request(player, shell, null, LIMIT_TICKS, then, order);
    }

    /**
     * Finds {@code shell} for a hop from the shell the player is in. What can be told before any chunk loads is refused here, the signal
     * read from the seat the link came from; {@link Links#hop} asks it all again when the shell turns up.
     */
    static void requestHop(ServerPlayer player, UUID shell, Consumer<Links.Result> then) {
        if (Links.state(player).link().flatMap(LinkState.Link::reach).isPresent()) {
            BodyUplink.noteLoaded(player);
        }
        LinkState state = Links.state(player);
        Optional<LinkState.Link> link = state.link();
        Optional<LinkState.KnownShell> known = state.known(shell).filter(entry -> !entry.gone() && !entry.wrecked());
        if (link.isEmpty()) {
            then.accept(Links.Result.NOT_LINKED);
        } else if (link.get().shell().equals(shell)) {
            then.accept(Links.Result.SAME_SHELL);
        } else if (!Links.mayHop(player.server, link.get())) {
            then.accept(Links.Result.NOT_AT_STATION);
        } else if (known.isEmpty()) {
            then.accept(Links.Result.NOT_A_SHELL);
        } else if (waiting(player)) {
            then.accept(Links.Result.WAITING);
        } else if (!Signal.read(player.server, link.get().from(), link.get().reach(), known.get().at(), Signal.Shielding.NONE).reachable()) {
            then.accept(Links.Result.OUT_OF_RANGE);
        } else {
            add(player, shell, null, known.get().at(), LIMIT_TICKS, then, null, true);
        }
    }

    /** {@link #request} with a limit of a test's choosing. */
    public static void request(ServerPlayer player, UUID shell, int limitTicks, Consumer<Links.Result> then) {
        request(player, shell, null, limitTicks, then);
    }

    private static void request(ServerPlayer player, UUID shell, @Nullable UUID seat, int limitTicks, Consumer<Links.Result> then) {
        request(player, shell, seat, limitTicks, then, null);
    }

    private static void request(ServerPlayer player, UUID shell, @Nullable UUID seat, int limitTicks, Consumer<Links.Result> then, @Nullable Consumer<BodyHost> order) {
        LinkState state = Links.state(player);
        Optional<LinkState.KnownShell> known = state.known(shell).filter(entry -> !entry.gone() && !entry.wrecked());
        if (state.linked()) {
            then.accept(Links.Result.ALREADY_LINKED);
        } else if (known.isEmpty()) {
            then.accept(Links.Result.NOT_A_SHELL);
        } else if (waiting(player)) {
            then.accept(Links.Result.WAITING);
        } else if (seat != null && !BodyUplink.reaches(player, seat, known.get().at())) {
            then.accept(Links.Result.OUT_OF_RANGE);
        } else {
            add(player, shell, seat, known.get().at(), limitTicks, then, order, false);
        }
    }

    private static boolean waiting(ServerPlayer player) {
        return WAITING.stream().anyMatch(waiting -> waiting.player().equals(player.getUUID()));
    }

    /** Whether a shell is being looked for so that {@code player} can link into it; an order for a shell is no link. */
    static boolean linking(ServerPlayer player) {
        return WAITING.stream().anyMatch(waiting -> waiting.player().equals(player.getUUID()) && waiting.order() == null);
    }

    private static void add(ServerPlayer player, UUID shell, @Nullable UUID seat, LinkState.Place at, int limitTicks, Consumer<Links.Result> then,
                            @Nullable Consumer<BodyHost> order, boolean hop) {
        ChunkPos chunk = new ChunkPos(BlockPos.containing(at.position()));
        WAITING.add(new Waiting(player.getUUID(), shell, seat, at.dimension(), chunk, player.server.getTickCount() + (long) limitTicks, then, order, hop));
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        // A copy: a listener that hears the end of a wait may ask for another.
        for (Waiting waiting : List.copyOf(WAITING)) {
            step(event.getServer(), waiting);
        }
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        WAITING.clear();
    }

    private static void step(MinecraftServer server, Waiting waiting) {
        ServerPlayer player = server.getPlayerList().getPlayer(waiting.player());
        ServerLevel level = server.getLevel(waiting.dimension());
        if (player == null) {
            end(waiting, Links.Result.PLAYER_GONE);
        } else if (level == null) {
            end(waiting, Links.Result.CANNOT_REACH);
        } else if (level.getEntity(waiting.shell()) instanceof BodyHost shell && !Links.stale(shell)) {
            WAITING.remove(waiting);
            if (waiting.order() != null) {
                waiting.order().accept(shell);
            } else if (waiting.hop()) {
                Links.requestHop(player, shell, waiting.then());
            } else {
                Links.requestLink(player, shell, waiting.seat(), waiting.then());
            }
        } else if (level.getEntity(waiting.shell()) instanceof com.voidreclaimer.helper.HelperDrone drone && !DroneRows.stale(drone)) {
            // A drone takes a link or a hop, and no order: orders are a shell's.
            if (waiting.order() != null) {
                end(waiting, Links.Result.NOT_A_SHELL);
            } else {
                WAITING.remove(waiting);
                if (waiting.hop()) {
                    Links.requestHop(player, drone, waiting.then());
                } else {
                    Links.requestLink(player, drone, waiting.seat(), waiting.then());
                }
            }
        } else if (read(level, waiting.chunk())) {
            Links.noteMissing(player, waiting.shell());
            end(waiting, Links.Result.NOT_FOUND);
        } else if (server.getTickCount() >= waiting.until()) {
            end(waiting, Links.Result.TIMED_OUT);
        } else {
            hold(level, waiting.chunk());
        }
    }

    private static void end(Waiting waiting, Links.Result result) {
        WAITING.remove(waiting);
        waiting.then().accept(result);
    }

    /** Asks for the chunks round {@code middle}, for a moment. */
    static void hold(ServerLevel level, ChunkPos middle) {
        level.getChunkSource().addRegionTicket(REACH, middle, RADIUS, middle);
    }

    /** Whether the entities of the chunks round {@code middle} have loaded. */
    static boolean read(ServerLevel level, ChunkPos middle) {
        for (int x = -RADIUS; x <= RADIUS; x++) {
            for (int z = -RADIUS; z <= RADIUS; z++) {
                if (!level.areEntitiesLoaded(ChunkPos.asLong(middle.x + x, middle.z + z))) {
                    return false;
                }
            }
        }
        return true;
    }
}
