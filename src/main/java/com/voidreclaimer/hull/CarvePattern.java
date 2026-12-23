package com.voidreclaimer.hull;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.Direction;
import net.minecraft.network.codec.StreamCodec;

/**
 * A carved block a Plate Carver remembers (the owner's answer of 2026-12-22: copy a carved block and stamp it elsewhere): its pieces, the way
 * they faced, and the way the player looked at them. Stamped, it stands to the new look as it stood to that one.
 */
public record CarvePattern(Carving carving, Direction facing, Direction look) {
    public static final Codec<CarvePattern> CODEC = RecordCodecBuilder.create(in -> in.group(
            Carving.CODEC.fieldOf("carving").forGetter(CarvePattern::carving),
            Direction.CODEC.optionalFieldOf("facing", Direction.NORTH).forGetter(CarvePattern::facing),
            Direction.CODEC.optionalFieldOf("look", Direction.NORTH).forGetter(CarvePattern::look)).apply(in, CarvePattern::new));
    public static final StreamCodec<ByteBuf, CarvePattern> STREAM_CODEC = StreamCodec.composite(Carving.STREAM_CODEC, CarvePattern::carving,
            Direction.STREAM_CODEC, CarvePattern::facing, Direction.STREAM_CODEC, CarvePattern::look, CarvePattern::new);

    /** A direction that is not level (nothing we write) is north. */
    public CarvePattern {
        facing = level(facing);
        look = level(look);
    }

    private static Direction level(Direction way) {
        return way.getAxis().isHorizontal() ? way : Direction.NORTH;
    }

    /** The way its pieces face for a player who looks along {@code now}. */
    public Direction facing(Direction now) {
        return Turns.to(now).rotate(Turns.back(look).rotate(facing));
    }
}
