package com.voidreclaimer.hull;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.Direction;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * A carved block a Plate Carver remembers (the owner's answer of 2026-12-22: copy a carved block and stamp it elsewhere): its pieces, the way
 * they faced, and the way the player looked at them. Stamped, it stands to the new look as it stood to that one.
 */
public record CarvePattern(Carving carving, Direction facing, Direction look) {
    /** A level direction; one that is not (nothing we write) is north. */
    private static final Codec<Direction> LEVEL = Direction.CODEC.xmap(way -> way.getAxis().isHorizontal() ? way : Direction.NORTH, way -> way);

    public static final Codec<CarvePattern> CODEC = RecordCodecBuilder.create(in -> in.group(
            Carving.CODEC.fieldOf("carving").forGetter(CarvePattern::carving),
            LEVEL.optionalFieldOf("facing", Direction.NORTH).forGetter(CarvePattern::facing),
            LEVEL.optionalFieldOf("look", Direction.NORTH).forGetter(CarvePattern::look)).apply(in, CarvePattern::new));
    public static final StreamCodec<ByteBuf, CarvePattern> STREAM_CODEC = ByteBufCodecs.fromCodec(CODEC);

    /** The way its pieces face for a player who looks along {@code now}. */
    public Direction facing(Direction now) {
        return Turns.to(now).rotate(Turns.back(look).rotate(facing));
    }
}
