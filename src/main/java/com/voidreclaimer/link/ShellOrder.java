package com.voidreclaimer.link;

import io.netty.buffer.ByteBuf;
import java.util.Locale;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/** What a shell nobody is in does: each is a rule of remote control, not content. */
public enum ShellOrder {
    /** Stays where it is. */
    HOLD,
    /** Keeps near its owner, and goes on doing so. */
    FOLLOW,
    /** Goes to its owner, close enough to join, and holds there. */
    COME_BACK;

    /** A client can send anything: a number out of range is a hold. */
    public static final StreamCodec<ByteBuf, ShellOrder> STREAM_CODEC = ByteBufCodecs.VAR_INT.map(
            index -> index >= 0 && index < values().length ? values()[index] : HOLD, ShellOrder::ordinal);

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** An unknown saved order reads as a hold, so a shell never goes anywhere it wasn't told to. */
    static ShellOrder parse(String id) {
        for (ShellOrder order : values()) {
            if (order.id().equals(id)) {
                return order;
            }
        }
        return HOLD;
    }
}
