package com.voidreclaimer.probe;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;

/**
 * A probe on its way, saved with its level so it needs nothing loaded to fly.
 *
 * @param id      fixed when it is fired and given to any shell it carries, so that landing twice after a crash can't make two
 * @param payload what it carries, and empty once that is out and only the chunk is held
 * @param unread  a payload that can't be read, such as an item from a mod that has gone, kept as it was saved: the flight waits where it
 *                is, holding nothing, until its mod is back and the payload reads again (extensibility rule 9)
 * @param target  where it was aimed
 * @param owner   who gets any shell it carries
 * @param landsAt the level's game time it arrives
 * @param spot    where its capsule came down, once it has
 * @param until   when the capsule finishes opening, and after that when the chunk goes
 */
public record ProbeFlight(UUID id, ItemStack payload, Optional<CompoundTag> unread, BlockPos target, Optional<UUID> owner, long landsAt, Optional<BlockPos> spot, long until) {
    public static final Codec<ProbeFlight> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            UUIDUtil.CODEC.fieldOf("id").forGetter(ProbeFlight::id),
            // Read as an item if it can be, else kept as saved: a payload from a gone mod used to read as empty, so the flight
            // thought it had landed and dropped it.
            Codec.either(ItemStack.OPTIONAL_CODEC, CompoundTag.CODEC).lenientOptionalFieldOf("payload").forGetter(ProbeFlight::saved),
            BlockPos.CODEC.fieldOf("target").forGetter(ProbeFlight::target),
            UUIDUtil.CODEC.optionalFieldOf("owner").forGetter(ProbeFlight::owner),
            Codec.LONG.fieldOf("lands_at").forGetter(ProbeFlight::landsAt),
            BlockPos.CODEC.optionalFieldOf("spot").forGetter(ProbeFlight::spot),
            Codec.LONG.optionalFieldOf("until", 0L).forGetter(ProbeFlight::until)
    ).apply(instance, (id, payload, target, owner, landsAt, spot, until) -> new ProbeFlight(id,
            payload.flatMap(either -> either.left()).orElse(ItemStack.EMPTY), payload.flatMap(either -> either.right()), target, owner, landsAt, spot, until)));

    public ProbeFlight {
        unread = unread.map(CompoundTag::copy);
    }

    /** A flight whose payload reads. */
    public ProbeFlight(UUID id, ItemStack payload, BlockPos target, Optional<UUID> owner, long landsAt, Optional<BlockPos> spot, long until) {
        this(id, payload, Optional.empty(), target, owner, landsAt, spot, until);
    }

    private Optional<Either<ItemStack, CompoundTag>> saved() {
        if (unread.isPresent()) {
            return Optional.of(Either.right(unread.get()));
        }
        return payload.isEmpty() ? Optional.empty() : Optional.of(Either.left(payload));
    }

    /** Whether its payload is out, so only the chunk is left to hold. */
    public boolean delivered() {
        return payload.isEmpty() && unread.isEmpty();
    }

    /** Whether it waits on a payload that can't be read. */
    public boolean waitsUnread() {
        return unread.isPresent();
    }

    ProbeFlight opening(BlockPos where, long opensAt) {
        return new ProbeFlight(id, payload, unread, target, owner, landsAt, Optional.of(where), opensAt);
    }

    ProbeFlight emptied(long holdUntil) {
        return new ProbeFlight(id, ItemStack.EMPTY, Optional.empty(), target, owner, landsAt, spot, holdUntil);
    }

    ProbeFlight hurried(long now) {
        return new ProbeFlight(id, payload, unread, target, owner, Math.min(landsAt, now), spot, Math.min(until, now));
    }
}
