package com.voidreclaimer.network;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.station.PagedChestMenu;
import com.voidreclaimer.station.StationHeart;
import com.voidreclaimer.station.StationShares;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Client to server: puts a player on the list of those shown a station's HUD marker ({@code on}) or takes them off, from the "Shared
 * with" panel of a Station Core's or Station Anchor's screen ({@link StationShares}). It acts only for the station's builder or an
 * operator, not a spectator, whose open menu is that very station's; a player is added only while online (the panel offers no other).
 */
public record StationSharePayload(BlockPos pos, UUID player, boolean on) implements CustomPacketPayload {
    public static final Type<StationSharePayload> TYPE = new Type<>(VoidReclaimer.id("station_share"));
    public static final StreamCodec<RegistryFriendlyByteBuf, StationSharePayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, StationSharePayload::pos,
            UUIDUtil.STREAM_CODEC, StationSharePayload::player,
            ByteBufCodecs.BOOL, StationSharePayload::on,
            StationSharePayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handle(StationSharePayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            payload.apply(player);
        }
    }

    /** Does it, for a player who may edit the list and really has that station's screen open. Returns whether the list changed. */
    public boolean apply(ServerPlayer player) {
        if (!(player.containerMenu instanceof PagedChestMenu menu) || !menu.pos().equals(pos) || !menu.stillValid(player)
                || !(menu.host() instanceof StationHeart heart) || !StationShares.mayEdit(player, heart.owner())
                || on && !StationShares.mayAdd(player.server, this.player) || !heart.share(this.player, on)) {
            return false;
        }
        // Every player's markers follow at the station list's next refresh, within a second (Stations.REFRESH_TICKS).
        return true;
    }
}
