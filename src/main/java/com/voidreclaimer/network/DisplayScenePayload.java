package com.voidreclaimer.network;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.marks.display.DisplayChange;
import io.netty.buffer.ByteBuf;
import java.util.function.Consumer;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Server to client: one change to what the player's computers draw on a display through the {@code display} global ({@code
 * marks/ar/ProgramAr} for the world; docs/design/ui.md, "Display scene API"; the {@code display-core} PR). Sent to the computer's player
 * alone, as each change is made, so a scene of a megabyte is never sent again for one object or a moved layer. The change holds only
 * records that never change: what the scene was as it was made, whatever the server thread draws while netty writes it. Bounded as
 * {@link DisplayChange#STREAM_CODEC} is.
 */
public record DisplayScenePayload(DisplayChange change) implements CustomPacketPayload {
    public static final Type<DisplayScenePayload> TYPE = new Type<>(VoidReclaimer.id("display_scene"));

    public static final StreamCodec<ByteBuf, DisplayScenePayload> STREAM_CODEC =
            DisplayChange.STREAM_CODEC.map(DisplayScenePayload::new, DisplayScenePayload::change);

    /** Client-side receiver, installed by the client entrypoint. Keeps this common class free of client-only references. */
    public static volatile Consumer<DisplayScenePayload> clientHandler = payload -> {};

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handle(DisplayScenePayload payload, IPayloadContext context) {
        clientHandler.accept(payload);
    }
}
