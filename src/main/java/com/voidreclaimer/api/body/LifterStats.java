package com.voidreclaimer.api.body;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * What makes a body section a Lifter: arms that lift one block of {@code #void_reclaimer:lifter_can_carry} whole, with all it holds, carry it
 * and set it down again; the {@code lifter} component of the Lifter pack. Any section item that carries it works the same way, whatever its
 * socket. While it carries, the body's tools do not work.
 *
 * <p>In the section's model the block is drawn at the bone {@code load}. A model without that bone shows none.
 *
 * @param carryingPush how much of the body's push is left while it carries, 0 to 1; its brakes and top speed stay whole
 */
public record LifterStats(float carryingPush) {
    public static final Codec<LifterStats> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.floatRange(0f, 1f).optionalFieldOf("carrying_push", 1f).forGetter(LifterStats::carryingPush)
    ).apply(instance, LifterStats::new));
    public static final StreamCodec<ByteBuf, LifterStats> STREAM_CODEC = StreamCodec.composite(ByteBufCodecs.FLOAT, LifterStats::carryingPush, LifterStats::new);
}
