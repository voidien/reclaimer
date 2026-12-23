package com.voidreclaimer.body.waker;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * A Waker's last charge, for whoever sees it: the pack's motion is worked out from it ({@link WakerRules#out}).
 *
 * @param from  the game time it began, or -1 for none yet
 * @param until the game time it stopped, or -1 while it charges
 * @param ticks how long all of it takes
 */
public record WakerCharge(long from, long until, int ticks) {
    public static final WakerCharge NONE = new WakerCharge(-1L, -1L, 1);
    public static final StreamCodec<ByteBuf, WakerCharge> STREAM_CODEC = StreamCodec.composite(ByteBufCodecs.VAR_LONG, WakerCharge::from,
            ByteBufCodecs.VAR_LONG, WakerCharge::until, ByteBufCodecs.VAR_INT, WakerCharge::ticks, WakerCharge::new);

    /** Whether it charges now. */
    public boolean charging() {
        return any() && !ended();
    }

    boolean any() {
        return from >= 0L;
    }

    boolean ended() {
        return until >= 0L;
    }
}
