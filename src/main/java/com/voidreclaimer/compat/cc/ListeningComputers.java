package com.voidreclaimer.compat.cc;

import dan200.computercraft.api.peripheral.IComputerAccess;
import dan200.computercraft.api.peripheral.NotAttachedException;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/**
 * The computers that asked to be told of a block's events, by the block's place. Our peripherals are CC generic sources, which CC never
 * tells of an attach or a detach, so a script asks: the block's {@code listen()} puts its computer here and {@code stopListening()}
 * takes it off. A computer that was shut down, moved or cut off is found when the next event is queued to it (CC throws
 * {@link NotAttachedException}) and dropped then. Lua functions run on CC's threads and events on the server's, so the map and its sets
 * are concurrent ones. An event may also wait a short while for a listener to come ({@link #hold}). A place's listeners are forgotten
 * when its chunk unloads ({@link #forget}): CC detaches the block from every computer then, wired modems' included, and hands a new
 * attachment when it comes back, so the old ones could only wait to be found gone. Emptied when the server stops; never saved, so a
 * script calls {@code listen()} again each time it starts and each time its block's chunk loads again.
 */
public final class ListeningComputers {
    private static final Map<GlobalPos, Set<IComputerAccess>> LISTENERS = new ConcurrentHashMap<>();

    /** An event kept for a place nobody listens to yet, until the game time {@code until}. */
    private record Held(String event, Object[] values, long until) {}

    private static final Map<GlobalPos, List<Held>> HELD = new ConcurrentHashMap<>();

    private ListeningComputers() {}

    /**
     * Queues {@code event} on the computers listening to the block at {@code pos} as {@link #queue} does; with none there, keeps it
     * for {@code ticks} ticks and gives it to the first computer that calls {@code listen()} for that place in time. For an event
     * about a block that has just moved, whose computer moved with it and has to start again: a docked vessel's Helm. Returns how
     * many computers it went to at once.
     */
    public static int hold(Level level, BlockPos pos, int ticks, String event, Object... values) {
        long now = level.getGameTime();
        HELD.values().removeIf(list -> list.stream().allMatch(held -> held.until() < now));
        int sent = queue(level, pos, event, values);
        if (sent == 0) {
            HELD.computeIfAbsent(GlobalPos.of(level.dimension(), pos.immutable()), place -> new CopyOnWriteArrayList<>()).add(new Held(event, values.clone(), now + ticks));
        }
        return sent;
    }

    /** How many events are kept for the block at {@code pos}, counting any whose time is up and not yet thrown out. */
    public static int held(Level level, BlockPos pos) {
        List<Held> list = HELD.get(GlobalPos.of(level.dimension(), pos.immutable()));
        return list == null ? 0 : list.size();
    }

    /** Whether an event called {@code event} is kept for the block at {@code pos} and not out of time ({@link #hold}). */
    public static boolean holds(Level level, BlockPos pos, String event) {
        List<Held> list = HELD.get(GlobalPos.of(level.dimension(), pos.immutable()));
        long now = level.getGameTime();
        return list != null && list.stream().anyMatch(held -> held.event().equals(event) && held.until() >= now);
    }

    /**
     * Queues {@code event} on that one computer, as {@link #queue} does for the computers listening to a block: the event's name, then
     * the name it knows the block by, then {@code values}. False if it is no longer attached.
     */
    public static boolean tell(IComputerAccess computer, String event, Object... values) {
        try {
            Object[] arguments = new Object[values.length + 1];
            arguments[0] = computer.getAttachmentName();
            System.arraycopy(values, 0, arguments, 1, values.length);
            computer.queueEvent(event, arguments);
            return true;
        } catch (NotAttachedException gone) {
            return false;
        }
    }

    /** Puts {@code computer} on the block's list; false if it was on it already. It is handed what was kept for the place ({@link #hold}). */
    public static boolean listen(Level level, BlockPos pos, IComputerAccess computer) {
        boolean[] added = {false};
        LISTENERS.compute(GlobalPos.of(level.dimension(), pos.immutable()), (place, set) -> {
            Set<IComputerAccess> into = set == null ? ConcurrentHashMap.newKeySet() : set;
            added[0] = into.add(computer);
            return into;
        });
        List<Held> kept = HELD.remove(GlobalPos.of(level.dimension(), pos.immutable()));
        if (kept != null) {
            long now = level.getGameTime();
            for (Held held : kept) {
                if (held.until() >= now) {
                    queue(level, pos, held.event(), held.values());
                }
            }
        }
        return added[0];
    }

    /** {@link #listen(Level, BlockPos, IComputerAccess)} for a block entity: what a source's {@code listen()} answers. */
    public static boolean listen(BlockEntity block, IComputerAccess computer) {
        return block.getLevel() != null && listen(block.getLevel(), block.getBlockPos(), computer);
    }

    /** {@link #stop(Level, BlockPos, IComputerAccess)} for a block entity: what a source's {@code stopListening()} answers. */
    public static boolean stop(BlockEntity block, IComputerAccess computer) {
        return block.getLevel() != null && stop(block.getLevel(), block.getBlockPos(), computer);
    }

    /** Takes {@code computer} off the block's list; false if it was not on it. */
    public static boolean stop(Level level, BlockPos pos, IComputerAccess computer) {
        boolean[] removed = {false};
        LISTENERS.computeIfPresent(GlobalPos.of(level.dimension(), pos.immutable()), (place, set) -> {
            removed[0] = set.remove(computer);
            return set.isEmpty() ? null : set;
        });
        return removed[0];
    }

    /**
     * Queues {@code event} on every computer listening to the block at {@code pos}: each gets the event's name, then the name it knows
     * the block by (a side, or a wired modem's name for it), then {@code values}. Returns how many it went to. A computer no longer
     * attached is dropped from the list.
     */
    public static int queue(Level level, BlockPos pos, String event, Object... values) {
        int[] sent = {0};
        LISTENERS.computeIfPresent(GlobalPos.of(level.dimension(), pos.immutable()), (place, set) -> {
            set.removeIf(computer -> {
                try {
                    Object[] arguments = new Object[values.length + 1];
                    arguments[0] = computer.getAttachmentName();
                    System.arraycopy(values, 0, arguments, 1, values.length);
                    computer.queueEvent(event, arguments);
                    sent[0]++;
                    return false;
                } catch (NotAttachedException gone) {
                    return true;
                }
            });
            return set.isEmpty() ? null : set;
        });
        return sent[0];
    }

    /**
     * {@link #queue} for every listened-to block of {@code level} that {@code which} picks: an event that belongs to no one block, such
     * as a sector restored, which every Spire on the planet is told. Returns how many computers it went to.
     */
    public static int queueWhere(Level level, Predicate<BlockPos> which, String event, Object... values) {
        int sent = 0;
        for (GlobalPos place : LISTENERS.keySet()) {
            if (place.dimension().equals(level.dimension()) && which.test(place.pos())) {
                sent += queue(level, place.pos(), event, values);
            }
        }
        return sent;
    }

    /** The listened-to blocks of {@code level}, counting any whose computers are not yet found gone. */
    public static List<BlockPos> places(Level level) {
        List<BlockPos> out = new java.util.ArrayList<>();
        for (GlobalPos place : LISTENERS.keySet()) {
            if (place.dimension().equals(level.dimension())) {
                out.add(place.pos());
            }
        }
        return out;
    }

    /** How many computers are listening to the block at {@code pos}, counting any not yet found gone. */
    public static int count(Level level, BlockPos pos) {
        Set<IComputerAccess> set = LISTENERS.get(GlobalPos.of(level.dimension(), pos.immutable()));
        return set == null ? 0 : set.size();
    }

    /**
     * For {@code debug listeners}, read only: the computers listening to the block at {@code pos}, each by its id and what it is
     * attached by (a side for a computer beside the block, the peripheral's name on the network for one on a wired modem), one cut
     * off and not yet found gone told so; then the events kept for the place ({@link #hold}) and how long each has left. It drops
     * nothing: a gone computer or a lapsed event is only thrown out by the next event, as in play.
     */
    public static List<String> debugLines(Level level, BlockPos pos) {
        GlobalPos place = GlobalPos.of(level.dimension(), pos.immutable());
        List<String> lines = new java.util.ArrayList<>();
        Set<IComputerAccess> set = LISTENERS.getOrDefault(place, Set.of());
        lines.add(set.size() + (set.size() == 1 ? " computer listens" : " computers listen") + " to " + pos.toShortString() + " in " + level.dimension().location());
        for (IComputerAccess computer : set) {
            String by;
            try {
                by = computer.getAttachmentName();
            } catch (NotAttachedException e) {
                by = null;
            }
            lines.add("  computer #" + computer.getID() + (by == null ? ": cut off, dropped at the next event" : ", attached as " + by));
        }
        List<Held> held = HELD.getOrDefault(place, List.of());
        long now = level.getGameTime();
        lines.add(held.size() + (held.size() == 1 ? " event kept" : " events kept") + " for the first computer to listen here");
        for (Held event : held) {
            long left = event.until() - now;
            lines.add("  " + event.event() + (left >= 0 ? ": " + left + " ticks left" : ": out of time " + -left + " ticks ago, thrown out at the next hold"));
        }
        return lines;
    }

    /**
     * Forgets the listeners of every place in chunk {@code chunkX}, {@code chunkZ} of {@code dimension}, and returns how many places
     * it dropped. What is kept for a place ({@link #hold}) stays, as it runs out on its own.
     */
    public static int forget(ResourceKey<Level> dimension, int chunkX, int chunkZ) {
        int[] dropped = {0};
        LISTENERS.keySet().removeIf(place -> {
            BlockPos pos = place.pos();
            boolean in = place.dimension().equals(dimension) && pos.getX() >> 4 == chunkX && pos.getZ() >> 4 == chunkZ;
            if (in) {
                dropped[0]++;
            }
            return in;
        });
        return dropped[0];
    }

    /** A chunk unloading forgets the listeners of its places ({@link #forget}). */
    @SubscribeEvent
    static void onChunkUnload(ChunkEvent.Unload event) {
        if (LISTENERS.isEmpty() || !(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        ChunkPos chunk = event.getChunk().getPos();
        forget(level.dimension(), chunk.x, chunk.z);
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        LISTENERS.clear();
        HELD.clear();
    }
}
