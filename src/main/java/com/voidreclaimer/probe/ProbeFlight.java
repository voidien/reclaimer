package com.voidreclaimer.probe;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.world.item.ItemStack;

/**
 * A probe on its way, saved with its level so it needs nothing loaded to fly.
 *
 * @param payload what it carries, and empty once that is out and only the chunk is held
 * @param target  where it was aimed
 * @param owner   who gets any shell it carries
 * @param landsAt the level's game time it arrives
 * @param spot    where its capsule came down, once it has
 * @param until   when the capsule finishes opening, and after that when the chunk goes
 */
public record ProbeFlight(ItemStack payload, BlockPos target, Optional<UUID> owner, long landsAt, Optional<BlockPos> spot, long until) {
    public static final Codec<ProbeFlight> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ItemStack.OPTIONAL_CODEC.fieldOf("payload").forGetter(ProbeFlight::payload),
            BlockPos.CODEC.fieldOf("target").forGetter(ProbeFlight::target),
            UUIDUtil.CODEC.optionalFieldOf("owner").forGetter(ProbeFlight::owner),
            Codec.LONG.fieldOf("lands_at").forGetter(ProbeFlight::landsAt),
            BlockPos.CODEC.optionalFieldOf("spot").forGetter(ProbeFlight::spot),
            Codec.LONG.optionalFieldOf("until", 0L).forGetter(ProbeFlight::until)
    ).apply(instance, ProbeFlight::new));

    /** Whether its payload is out, so only the chunk is left to hold. */
    public boolean delivered() {
        return payload.isEmpty();
    }

    ProbeFlight opening(BlockPos where, long opensAt) {
        return new ProbeFlight(payload, target, owner, landsAt, Optional.of(where), opensAt);
    }

    ProbeFlight emptied(long holdUntil) {
        return new ProbeFlight(ItemStack.EMPTY, target, owner, landsAt, spot, holdUntil);
    }

    ProbeFlight hurried(long now) {
        return new ProbeFlight(payload, target, owner, Math.min(landsAt, now), spot, Math.min(until, now));
    }
}
