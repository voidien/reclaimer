package com.voidreclaimer.network;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.probe.ProbeLauncherBlockEntity;
import com.voidreclaimer.probe.ProbeMenu;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Client to server: aims the Probe Launcher whose screen a player has open. */
public record ProbeAimPayload(BlockPos launcher, BlockPos target) implements CustomPacketPayload {
    public static final Type<ProbeAimPayload> TYPE = new Type<>(VoidReclaimer.id("probe_aim"));
    public static final StreamCodec<ByteBuf, ProbeAimPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, ProbeAimPayload::launcher,
            BlockPos.STREAM_CODEC, ProbeAimPayload::target,
            ProbeAimPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handle(ProbeAimPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            payload.aim(player);
        }
    }

    /** Aims it, for a player who really has that launcher's screen open. */
    public void aim(ServerPlayer player) {
        if (!player.isSpectator() && player.containerMenu instanceof ProbeMenu menu && menu.pos().equals(launcher) && menu.stillValid(player)
                && player.level().getBlockEntity(launcher) instanceof ProbeLauncherBlockEntity found) {
            found.setTarget(target);
        }
    }
}
