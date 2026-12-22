package com.voidreclaimer.api.body;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * What makes a body section a Runner: a bot in a cradle that flies items between the body and the linked storage of one Fabricator, the
 * {@code runner} component of the Runner Pack. Any section item that carries it works the same way, whatever its socket. It flies as fast
 * and as far as a Helper Drone does ({@code helper.speed}, {@code helper.ownerRange}).
 *
 * <p>In the section's model, the bone {@code bot} (with its children {@code fan_l}, {@code fan_r} and {@code crate}) is hidden while the
 * bot is out and drawn where it flies, and {@code crate} shows only while it carries something. A model without those bones is drawn whole.
 *
 * @param tripEnergy the body energy a trip there and back takes, paid as it leaves
 */
public record RunnerStats(float tripEnergy) {
    public static final Codec<RunnerStats> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.floatRange(0f, Float.MAX_VALUE).optionalFieldOf("trip_energy", 0f).forGetter(RunnerStats::tripEnergy)
    ).apply(instance, RunnerStats::new));
    public static final StreamCodec<ByteBuf, RunnerStats> STREAM_CODEC = StreamCodec.composite(ByteBufCodecs.FLOAT, RunnerStats::tripEnergy, RunnerStats::new);
}
