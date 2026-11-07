package com.voidreclaimer.replicator;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.voidreclaimer.api.milestone.Milestone;
import com.voidreclaimer.registry.ModCodecs;
import com.voidreclaimer.registry.ModTriggers;
import java.util.Optional;
import net.minecraft.advancements.Criterion;
import net.minecraft.advancements.critereon.ContextAwarePredicate;
import net.minecraft.advancements.critereon.EntityPredicate;
import net.minecraft.advancements.critereon.SimpleCriterionTrigger;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/**
 * The advancement trigger {@code void_reclaimer:milestone} (docs/design/extension-points.md): met when the player reaches the milestone
 * its {@code milestone} names (a bare name is ours), or any milestone when it names none. An advancement can mirror a milestone with it,
 * a datapack's own milestones included. {@link MilestoneAdvancements} fires it on reaching one and catches up the ones reached before.
 */
public final class MilestoneTrigger extends SimpleCriterionTrigger<MilestoneTrigger.Instance> {
    @Override
    public Codec<Instance> codec() {
        return Instance.CODEC;
    }

    public void trigger(ServerPlayer player, ResourceKey<Milestone> milestone) {
        trigger(player, instance -> instance.matches(milestone.location()));
    }

    public record Instance(Optional<ContextAwarePredicate> player, Optional<ResourceLocation> milestone)
            implements SimpleCriterionTrigger.SimpleInstance {
        public static final Codec<Instance> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                EntityPredicate.ADVANCEMENT_CODEC.optionalFieldOf("player").forGetter(Instance::player),
                ModCodecs.ID.optionalFieldOf("milestone").forGetter(Instance::milestone)
        ).apply(instance, Instance::new));

        public boolean matches(ResourceLocation reached) {
            return milestone.map(reached::equals).orElse(true);
        }
    }

    /** A criterion met by reaching {@code milestone}. */
    public static Criterion<Instance> reached(ResourceKey<Milestone> milestone) {
        return ModTriggers.MILESTONE.get().createCriterion(new Instance(Optional.empty(), Optional.of(milestone.location())));
    }
}
