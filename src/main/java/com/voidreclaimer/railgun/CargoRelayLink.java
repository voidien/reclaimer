package com.voidreclaimer.railgun;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.Optional;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * The two ends a Cargo Relay is for, as its item noted them (the {@code void_reclaimer:cargo_relay_link} component): the Cargo Railgun
 * that fires through it and the Railgun Catcher it passes the crate down to. A block aboard a vessel is in the vessel's own coordinates,
 * as a Sensor Card keeps a Catcher.
 */
public record CargoRelayLink(Optional<GlobalPos> railgun, Optional<GlobalPos> catcher) {
    public static final CargoRelayLink NONE = new CargoRelayLink(Optional.empty(), Optional.empty());
    public static final Codec<CargoRelayLink> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            GlobalPos.CODEC.optionalFieldOf("railgun").forGetter(CargoRelayLink::railgun),
            GlobalPos.CODEC.optionalFieldOf("catcher").forGetter(CargoRelayLink::catcher)
    ).apply(instance, CargoRelayLink::new));
    public static final StreamCodec<ByteBuf, CargoRelayLink> STREAM_CODEC = ByteBufCodecs.fromCodec(CODEC);

    public CargoRelayLink withRailgun(GlobalPos at) {
        return new CargoRelayLink(Optional.of(at), catcher);
    }

    public CargoRelayLink withCatcher(GlobalPos at) {
        return new CargoRelayLink(railgun, Optional.of(at));
    }

    /** Whether both ends are noted and in two worlds: a relay carries cargo between worlds, so only then will a Launch Complex take it. */
    public boolean ready() {
        return railgun.isPresent() && catcher.isPresent() && !railgun.get().dimension().equals(catcher.get().dimension());
    }

    /** Whether both ends are noted but in one world, which a relay is no use for. */
    public boolean oneWorld() {
        return railgun.isPresent() && catcher.isPresent() && railgun.get().dimension().equals(catcher.get().dimension());
    }
}
