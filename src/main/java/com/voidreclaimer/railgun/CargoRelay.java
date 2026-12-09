package com.voidreclaimer.railgun;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.UUID;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.UUIDUtil;

/**
 * A Cargo Relay in orbit, one row of {@link CargoRelays}: launched from a Launch Complex for one Railgun-Catcher link (the owner's
 * answers of 2026-12-07, rows n1207b-relay-count and n1207b-relay-how). It is never part of the Dyson swarm.
 *
 * @param id         fixed at launch, for a computer and the arrival that names the relay
 * @param railgun    the Cargo Railgun that fires through it
 * @param catcher    the Railgun Catcher, in the other world, it passes the crate down to
 * @param launchedAt the game time it was launched
 * @param lifeLeft   game ticks it has left before it fails, {@code railgun.relayLifeTicks} at launch; below 0 ({@link #NEVER_WEARS}) for one launched with a life of 0;
 *                   nothing counts it down yet (the wear comes in a later change)
 */
public record CargoRelay(UUID id, GlobalPos railgun, GlobalPos catcher, long launchedAt, long lifeLeft) {
    /** The life left of a relay that never wears: one launched while {@code railgun.relayLifeTicks} is 0. */
    public static final long NEVER_WEARS = -1L;
    public static final Codec<CargoRelay> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            UUIDUtil.CODEC.fieldOf("id").forGetter(CargoRelay::id),
            GlobalPos.CODEC.fieldOf("railgun").forGetter(CargoRelay::railgun),
            GlobalPos.CODEC.fieldOf("catcher").forGetter(CargoRelay::catcher),
            Codec.LONG.fieldOf("launched_at").forGetter(CargoRelay::launchedAt),
            Codec.LONG.fieldOf("life_left").forGetter(CargoRelay::lifeLeft)
    ).apply(instance, CargoRelay::new));

    /** The life a relay launched now gets, from the config's {@code lifeTicks}: 0 is one that never wears. */
    public static long lifeAtLaunch(long lifeTicks) {
        return lifeTicks <= 0L ? NEVER_WEARS : lifeTicks;
    }

    /** Whether it still works: one that never wears, or one with life left. Nothing counts its life down yet (relay-wear-warning). */
    public boolean live() {
        return lifeLeft > 0L || lifeLeft == NEVER_WEARS;
    }

    /** Whether it links {@code railgun} to {@code catcher}. */
    public boolean links(GlobalPos railgun, GlobalPos catcher) {
        return this.railgun.equals(railgun) && this.catcher.equals(catcher);
    }
}
