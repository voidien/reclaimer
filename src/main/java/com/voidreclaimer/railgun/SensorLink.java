package com.voidreclaimer.railgun;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.phys.Vec3;

/**
 * A Catcher as a Sensor Card read it.
 *
 * @param catcher the block, which on a ship is in the ship's own coordinates
 * @param place   where it was in the world then: its chunk is seldom loaded from the far end
 */
public record SensorLink(GlobalPos catcher, Vec3 place) {
    public static final Codec<SensorLink> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            GlobalPos.CODEC.fieldOf("catcher").forGetter(SensorLink::catcher),
            Vec3.CODEC.fieldOf("place").forGetter(SensorLink::place)
    ).apply(instance, SensorLink::new));
    public static final StreamCodec<ByteBuf, SensorLink> STREAM_CODEC = ByteBufCodecs.fromCodec(CODEC);
}
