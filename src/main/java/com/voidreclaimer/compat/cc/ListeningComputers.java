package com.voidreclaimer.compat.cc;

import dan200.computercraft.api.peripheral.IComputerAccess;
import dan200.computercraft.api.peripheral.NotAttachedException;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/**
 * The computers that asked to be told of a block's events, by the block's place. Our peripherals are CC generic sources, which CC never
 * tells of an attach or a detach, so a script asks: the block's {@code listen()} puts its computer here and {@code stopListening()}
 * takes it off. A computer that was shut down, moved or cut off is found when the next event is queued to it (CC throws
 * {@link NotAttachedException}) and dropped then. Lua functions run on CC's threads and events on the server's, so the map and its sets
 * are concurrent ones. Emptied when the server stops; never saved, so a script calls {@code listen()} again each time it starts.
 */
public final class ListeningComputers {
    private static final Map<GlobalPos, Set<IComputerAccess>> LISTENERS = new ConcurrentHashMap<>();

    private ListeningComputers() {}

    /** Puts {@code computer} on the block's list; false if it was on it already. */
    public static boolean listen(Level level, BlockPos pos, IComputerAccess computer) {
        boolean[] added = {false};
        LISTENERS.compute(GlobalPos.of(level.dimension(), pos.immutable()), (place, set) -> {
            Set<IComputerAccess> into = set == null ? ConcurrentHashMap.newKeySet() : set;
            added[0] = into.add(computer);
            return into;
        });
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

    /** How many computers are listening to the block at {@code pos}, counting any not yet found gone. */
    public static int count(Level level, BlockPos pos) {
        Set<IComputerAccess> set = LISTENERS.get(GlobalPos.of(level.dimension(), pos.immutable()));
        return set == null ? 0 : set.size();
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        LISTENERS.clear();
    }
}
