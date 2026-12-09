package com.voidreclaimer.railgun;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.phys.Vec3;

/**
 * A crate on its way, saved with its level. Its stacks stay as saved tags, so one from a mod that has gone isn't lost with the rest.
 *
 * @param id      fixed as it leaves and given to any crate it becomes, so that arriving twice after a crash can't make two
 * @param owner   whoever linked the railgun: a crate that isn't caught is theirs to fetch
 * @param knocked where a storm knocked it off course, if one did
 * @param relay   the Cargo Relay it goes through, for a Catcher in the other world; such a flight is kept with the Catcher's level from
 *                the start, so it arrives, settles and survives a restart there as any other does, and no storm knocks it (its line lies
 *                in two worlds)
 * @param doneAt  the game time it arrived, or 0 on its way. Left out of the saved copy on purpose: a flight read back from the disk arrives again,
 *                because whether what it delivered reached the disk can't be known. A Catcher remembers the id, so that can't double a catch.
 */
public record RailgunFlight(UUID id, List<CompoundTag> stacks, SensorLink link, Optional<UUID> owner, Vec3 from, long leftAt, long landsAt, Optional<Vec3> knocked, Optional<UUID> relay, long doneAt) {
    public static final Codec<RailgunFlight> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            UUIDUtil.CODEC.fieldOf("id").forGetter(RailgunFlight::id),
            CompoundTag.CODEC.listOf().fieldOf("stacks").forGetter(RailgunFlight::stacks),
            SensorLink.CODEC.fieldOf("link").forGetter(RailgunFlight::link),
            UUIDUtil.CODEC.optionalFieldOf("owner").forGetter(RailgunFlight::owner),
            Vec3.CODEC.fieldOf("from").forGetter(RailgunFlight::from),
            Codec.LONG.fieldOf("left_at").forGetter(RailgunFlight::leftAt),
            Codec.LONG.fieldOf("lands_at").forGetter(RailgunFlight::landsAt),
            Vec3.CODEC.optionalFieldOf("knocked").forGetter(RailgunFlight::knocked),
            UUIDUtil.CODEC.optionalFieldOf("relay").forGetter(RailgunFlight::relay)
    ).apply(instance, (id, stacks, link, owner, from, leftAt, landsAt, knocked, relay) -> new RailgunFlight(id, stacks, link, owner, from, leftAt, landsAt, knocked, relay, 0L)));

    public RailgunFlight {
        stacks = List.copyOf(stacks);
    }

    /** One in its own world, through no relay. */
    public RailgunFlight(UUID id, List<CompoundTag> stacks, SensorLink link, Optional<UUID> owner, Vec3 from, long leftAt, long landsAt, Optional<Vec3> knocked, long doneAt) {
        this(id, stacks, link, owner, from, leftAt, landsAt, knocked, Optional.empty(), doneAt);
    }

    /** Whether it has arrived. */
    public boolean done() {
        return doneAt > 0L;
    }

    RailgunFlight finished(long now) {
        return new RailgunFlight(id, stacks, link, owner, from, leftAt, landsAt, knocked, relay, Math.max(1L, now));
    }

    RailgunFlight hurried(long now) {
        return new RailgunFlight(id, stacks, link, owner, from, leftAt, Math.min(landsAt, now), knocked, relay, doneAt);
    }

    RailgunFlight knockedAt(Vec3 place) {
        return new RailgunFlight(id, stacks, link, owner, from, leftAt, landsAt, Optional.of(place), relay, doneAt);
    }

    /** Where it is on its line at {@code now}. */
    public Vec3 placeAt(long now) {
        return RailgunMath.along(from, link.place(), landsAt <= leftAt ? 1.0 : (double) (now - leftAt) / (landsAt - leftAt));
    }
}
