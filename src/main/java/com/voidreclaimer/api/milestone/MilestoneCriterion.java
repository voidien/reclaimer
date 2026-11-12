package com.voidreclaimer.api.milestone;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.voidreclaimer.registry.ModCodecs;
import com.voidreclaimer.registry.ModRegistries;
import java.util.List;
import java.util.function.Function;

/**
 * When a {@link Milestone} is reached. In JSON a criterion is an object with a {@code type} naming an entry of the
 * code registry {@code void_reclaimer:milestone_criterion_type} (a bare name is ours), plus that type's fields. Addons register the
 * {@link MapCodec} of their own criterion records there.
 */
public interface MilestoneCriterion {
    Codec<MilestoneCriterion> CODEC = Codec.lazyInitialized(() ->
            ModCodecs.byName(ModRegistries.MILESTONE_CRITERION_TYPES).dispatch(MilestoneCriterion::codec, Function.identity()));

    /** Whether the player state meets the criterion. Must not have side effects. */
    boolean isReached(MilestoneContext context);

    /**
     * The criteria this one is put together from, none for a plain one. A criterion that combines others (as the built-in
     * {@code all_of} does, or an addon's own {@code any_of}) returns them, so that what a milestone asks for is seen however deep it
     * lies: the items it wants held are tracked, and the blocks it wants placed are counted.
     */
    default List<MilestoneCriterion> children() {
        return List.of();
    }

    /** The codec registered for this criterion's type. */
    MapCodec<? extends MilestoneCriterion> codec();
}
