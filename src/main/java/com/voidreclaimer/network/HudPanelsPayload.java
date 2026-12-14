package com.voidreclaimer.network;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.marks.ProgramPanel;
import io.netty.buffer.ByteBuf;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Server to client: every program panel on this player's HUD ({@code marks/ProgramHud}, the {@code hud-link-cc} PR), in the order they
 * stack. Sent to that player alone, at the end of a tick in which any changed; an empty list once the last goes (a computer stopped, the
 * Link came out). Bounded: at most {@link #MOST_PANELS} panels, each as {@link ProgramPanel#STREAM_CODEC} bounds it.
 */
public record HudPanelsPayload(List<ProgramPanel> panels) implements CustomPacketPayload {
    public static final HudPanelsPayload NONE = new HudPanelsPayload(List.of());
    public static final Type<HudPanelsPayload> TYPE = new Type<>(VoidReclaimer.id("hud_panels"));
    /** The most panels sent: one a computer, and a computer shows a line or a gauge at least, so past the most lines and gauges together. */
    public static final int MOST_PANELS = 96;

    public static final StreamCodec<ByteBuf, HudPanelsPayload> STREAM_CODEC = ProgramPanel.STREAM_CODEC.apply(ByteBufCodecs.list(MOST_PANELS))
            .map(HudPanelsPayload::new, payload -> payload.panels.subList(0, Math.min(MOST_PANELS, payload.panels.size())));

    public HudPanelsPayload {
        panels = List.copyOf(panels);
    }

    /** Client-side receiver, installed by the client entrypoint. Keeps this common class free of client-only references. */
    public static volatile Consumer<HudPanelsPayload> clientHandler = payload -> {};

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handle(HudPanelsPayload payload, IPayloadContext context) {
        clientHandler.accept(payload);
    }
}
