package com.voidreclaimer.api.discovery;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.voidreclaimer.registry.ModCodecs;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/**
 * One run of a {@link Discovery} under way in a level, as the level saves it.
 *
 * @param entry     the entry's id in {@code void_reclaimer:discovery}; a run whose entry no pack has any more is kept as saved, untouched
 * @param startTick the level's game time it started at
 * @param endTick   the game time it ends at
 * @param spot      where it happens
 * @param seed      the run's own seed, for anything it makes that must come out the same each time
 * @param state     the type's own state ({@link DiscoveryType.Settings#start}), changed in place
 */
public record DiscoveryRun(ResourceLocation entry, long startTick, long endTick, Vec3 spot, long seed, CompoundTag state) {
    public static final Codec<DiscoveryRun> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ModCodecs.ID.fieldOf("entry").forGetter(DiscoveryRun::entry),
            Codec.LONG.fieldOf("start_tick").forGetter(DiscoveryRun::startTick),
            Codec.LONG.fieldOf("end_tick").forGetter(DiscoveryRun::endTick),
            Vec3.CODEC.fieldOf("spot").forGetter(DiscoveryRun::spot),
            Codec.LONG.fieldOf("seed").forGetter(DiscoveryRun::seed),
            CompoundTag.CODEC.optionalFieldOf("state", new CompoundTag()).forGetter(DiscoveryRun::state)
    ).apply(instance, DiscoveryRun::new));

    /** This run with {@code now} as its state. */
    public DiscoveryRun withState(CompoundTag now) {
        return new DiscoveryRun(entry, startTick, endTick, spot, seed, now);
    }
}
