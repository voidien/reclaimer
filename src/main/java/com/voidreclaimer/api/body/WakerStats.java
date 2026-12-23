package com.voidreclaimer.api.body;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * What makes a body section a Waker: held at a wreck with the use key and an empty hand, it wakes that wreck, the {@code waker} component of
 * the Waker pack. Any section item that carries it works the same way, whatever its socket.
 *
 * <p>In the section's model, the bones {@code boom}, {@code fore} and {@code contact} unfold to no turn at all while it charges, {@code coil}
 * turns about y, {@code prong_l} and {@code prong_r} open and {@code spark} shows. A model without those bones is drawn as it is.
 *
 * @param energyPerSecond the body energy it draws while it charges
 * @param seconds         how long a wreck takes to wake
 * @param reach           how near the wreck's nearest block must be, in blocks from the body's middle
 */
public record WakerStats(float energyPerSecond, float seconds, float reach) {
    public static final Codec<WakerStats> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.floatRange(0f, Float.MAX_VALUE).optionalFieldOf("energy_per_second", 0f).forGetter(WakerStats::energyPerSecond),
            Codec.floatRange(0f, 3600f).fieldOf("seconds").forGetter(WakerStats::seconds),
            Codec.floatRange(0f, 64f).fieldOf("reach").forGetter(WakerStats::reach)
    ).apply(instance, WakerStats::new));
    public static final StreamCodec<ByteBuf, WakerStats> STREAM_CODEC = StreamCodec.composite(ByteBufCodecs.FLOAT, WakerStats::energyPerSecond,
            ByteBufCodecs.FLOAT, WakerStats::seconds, ByteBufCodecs.FLOAT, WakerStats::reach, WakerStats::new);
}
