package com.voidreclaimer.network;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.ship.identity.ShipRegistry;
import com.voidreclaimer.ship.identity.VesselBlock;
import com.voidreclaimer.ship.identity.VesselRegister;
import io.netty.buffer.ByteBuf;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Client to server: what a player wrote in the log of the vessel the block at {@code pos} stands for ({@link VesselLogPayload}): its new name
 * ("" takes it away), or its transponder on or off; what was not touched is left out. A client can send anything: the block has to be one of a
 * registered vessel within reach, a name is cleaned and cut ({@link VesselRegister#clean}), and writes share the Control Panel's budget a tick.
 */
public record EditVesselPayload(BlockPos pos, Optional<String> name, Optional<Boolean> transponder) implements CustomPacketPayload {
    public static final Type<EditVesselPayload> TYPE = new Type<>(VoidReclaimer.id("edit_vessel"));
    public static final StreamCodec<ByteBuf, EditVesselPayload> STREAM_CODEC = StreamCodec.composite(BlockPos.STREAM_CODEC, EditVesselPayload::pos,
            ByteBufCodecs.optional(ByteBufCodecs.stringUtf8(4 * VesselRegister.NAME_LENGTH)), EditVesselPayload::name,
            ByteBufCodecs.optional(ByteBufCodecs.BOOL), EditVesselPayload::transponder, EditVesselPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handle(EditVesselPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            receive(player, payload);
        }
    }

    /** Writes {@code payload} for {@code player}. False when nothing was written. Server thread only. */
    public static boolean receive(ServerPlayer player, EditVesselPayload payload) {
        if (!ControlSettingPayload.spend(player)) {
            return false;
        }
        VesselBlock block = VesselBlock.within(player, payload.pos());
        VesselRegister.Entry entry = block == null ? null : block.vesselEntry();
        if (entry == null) {
            player.displayClientMessage(Component.translatable(VesselBlock.NONE), true);
            return false;
        }
        payload.transponder().ifPresent(on -> ShipRegistry.of(player.server).setQuiet(entry, !on));
        payload.name().ifPresent(block::renameVessel);
        return true;
    }
}
