package com.voidreclaimer.network;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.station.PagedChestMenu;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Server to client: who a station's marker is shared with, by name, for the "Shared with" panel of its Core's or Anchor's screen
 * ({@link com.voidreclaimer.station.StationShares}). The screen's menu sends it when the screen opens and again when the list changes,
 * and only to a player who may edit the list (its builder or an operator); a player who may not gets an empty one with {@code mayEdit}
 * false, and sees no panel. It acts only on the player's open station menu for that very block, so a late or stray one changes nothing.
 *
 * @param builder the station's builder, never offered as a player to share with
 * @param shared  the players on the list, in the order they were added, each by the name the server knows them by
 */
public record StationSharesPayload(BlockPos pos, boolean mayEdit, Optional<UUID> builder, List<Named> shared) implements CustomPacketPayload {
    /** The most players one carries: a list made longer by a computer shows its first this many. */
    public static final int MOST = 256;

    /** A player on the list and their name ({@code StationShares.name}: their id when the server has never seen them). */
    public record Named(UUID id, String name) {
        public static final StreamCodec<RegistryFriendlyByteBuf, Named> STREAM_CODEC = StreamCodec.composite(
                UUIDUtil.STREAM_CODEC, Named::id,
                ByteBufCodecs.stringUtf8(64), Named::name,
                Named::new);
    }

    public static final Type<StationSharesPayload> TYPE = new Type<>(VoidReclaimer.id("station_shares"));
    public static final StreamCodec<RegistryFriendlyByteBuf, StationSharesPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, StationSharesPayload::pos,
            ByteBufCodecs.BOOL, StationSharesPayload::mayEdit,
            UUIDUtil.STREAM_CODEC.apply(ByteBufCodecs::optional), StationSharesPayload::builder,
            Named.STREAM_CODEC.apply(ByteBufCodecs.list(MOST)), StationSharesPayload::shared,
            StationSharesPayload::new);

    public StationSharesPayload {
        shared = List.copyOf(shared.size() > MOST ? shared.subList(0, MOST) : shared);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handle(StationSharesPayload payload, IPayloadContext context) {
        payload.apply(context.player());
    }

    /** Gives the list to the station menu the player has open on {@code pos}. Returns whether there was one. */
    public boolean apply(net.minecraft.world.entity.player.Player player) {
        if (!(player.containerMenu instanceof PagedChestMenu menu) || !menu.pos().equals(pos)) {
            return false;
        }
        menu.setShares(this);
        return true;
    }
}
