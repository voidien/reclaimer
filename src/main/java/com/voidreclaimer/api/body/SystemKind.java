package com.voidreclaimer.api.body;

import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import java.util.function.IntFunction;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.ByIdMap;
import net.minecraft.util.StringRepresentable;

/**
 * What came online in a player's body, the two things the HUD's boot plays for and the Codex's Journal logs (docs/design/ui.md, "Systems
 * online"): a frame of a size class, or a sensor. {@link com.voidreclaimer.api.event.SystemOnlineEvent} names one. A fixed set
 * (docs/design/extension-points.md, "Fixed sets"). Saved by name ({@code frame}, {@code sensor}) and sent by order, so neither may change.
 */
public enum SystemKind implements StringRepresentable {
    FRAME("frame"),
    SENSOR("sensor");

    public static final Codec<SystemKind> CODEC = StringRepresentable.fromEnum(SystemKind::values);
    private static final IntFunction<SystemKind> BY_ID = ByIdMap.continuous(Enum::ordinal, values(), ByIdMap.OutOfBoundsStrategy.ZERO);
    public static final StreamCodec<ByteBuf, SystemKind> STREAM_CODEC = ByteBufCodecs.idMapper(BY_ID, Enum::ordinal);

    private final String name;

    SystemKind(String name) {
        this.name = name;
    }

    @Override
    public String getSerializedName() {
        return name;
    }
}
