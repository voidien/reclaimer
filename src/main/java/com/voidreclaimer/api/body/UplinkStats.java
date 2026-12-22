package com.voidreclaimer.api.body;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * What makes a body section a short-range Uplink: the {@code uplink} component of the Crew pack. A body wearing one opens the list of its
 * shells and drones with the Uplink key and runs one of them from where it stands, as with an Uplink Module
 * ({@code #void_reclaimer:uplink_modules}), but only within {@link #range} blocks: no Relay, Range Module, station or Dyson tier carries it
 * further. Any section item that carries it works the same way, whatever its socket. A body with a working Uplink Module too uses the module.
 *
 * <p>In the section's model, the bone {@code lid} is the dark shutter of its lamp (out while no body is in reach) and {@code ring} its
 * aerial, which turns while a link runs. They move wherever the section is drawn with a model of its own: not in the core's socket, nor in
 * one that is part of a one-model body (the Diver's arms). A model without those bones is drawn as it is.
 *
 * @param range how far a link reaches, in blocks from where the body was left
 */
public record UplinkStats(double range) {
    /** The furthest a pack may name: past it a number is a slip, and the world ends before it. */
    public static final double MOST = 60_000_000.0;
    public static final Codec<UplinkStats> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.doubleRange(0.0, MOST).fieldOf("range").forGetter(UplinkStats::range)
    ).apply(instance, UplinkStats::new));
    public static final StreamCodec<ByteBuf, UplinkStats> STREAM_CODEC = StreamCodec.composite(ByteBufCodecs.DOUBLE, UplinkStats::range, UplinkStats::new);
}
