package com.voidreclaimer.api.discovery;

import com.mojang.serialization.MapCodec;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

/**
 * A kind of thing that can happen in deep space, in the code registry {@code void_reclaimer:discovery_type} ({@code notice} built in; a
 * comet, a rogue wreck or a rock shower come later). It holds the codec of an entry's own fields: a {@link Discovery} file names its
 * {@code type} and gives that type's fields beside the shared ones.
 *
 * @param codec reads and writes the type's own fields of an entry
 */
public record DiscoveryType(MapCodec<? extends Settings> codec) {
    /**
     * An entry's own fields, and what a run of it does. Every method runs on the server; the defaults do nothing, so a type overrides only
     * what it needs. A run's lasting state goes in the {@link CompoundTag} {@link #start} returns: it is saved with the run, and the
     * methods after it may change it in place.
     */
    public interface Settings {
        /** The type these settings belong to, which writes them back out. */
        DiscoveryType type();

        /** Where a run happens, given a place near a player who may see it (or where a command ran). That place by default. */
        default Vec3 spot(ServerLevel level, Vec3 near, RandomSource random) {
            return near;
        }

        /** A run has started (no listener cancelled it). Returns the state to keep with it; {@code run} still holds an empty one. */
        default CompoundTag start(ServerLevel level, DiscoveryRun run, Discovery entry, RandomSource random) {
            return new CompoundTag();
        }

        /**
         * Where the run is now, for the HUD's mark and line ({@code discovery/DiscoverySky}), asked once a second while it is under way:
         * its spot by default; a type whose run moves, such as a comet, says where it has got to.
         */
        default Vec3 where(ServerLevel level, DiscoveryRun run, Discovery entry) {
            return run.spot();
        }

        /** Once a second while the run is under way, after its start and before its end. */
        default void second(ServerLevel level, DiscoveryRun run, Discovery entry) {}

        /** The run has ended, at its end tick or by command. */
        default void end(ServerLevel level, DiscoveryRun run, Discovery entry) {}
    }
}
