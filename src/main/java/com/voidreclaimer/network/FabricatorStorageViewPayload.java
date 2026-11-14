package com.voidreclaimer.network;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.fabricator.FabricatorMenu;
import com.voidreclaimer.fabricator.StorageView;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Server to client: every item the storage touching a Fabricator holds, merged by item and data with its count ({@link StorageView}), for
 * the screen's Storage tab. Sent only while that tab is open ({@link FabricatorStorageActionPayload}), at once and then when it changes. It
 * acts only on the player's open Fabricator menu for that very block, so a late or stray one changes nothing.
 */
public record FabricatorStorageViewPayload(BlockPos pos, StorageView.View view) implements CustomPacketPayload {
    public static final Type<FabricatorStorageViewPayload> TYPE = new Type<>(VoidReclaimer.id("fabricator_storage_view"));
    public static final StreamCodec<RegistryFriendlyByteBuf, FabricatorStorageViewPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, FabricatorStorageViewPayload::pos,
            StorageView.View.STREAM_CODEC, FabricatorStorageViewPayload::view,
            FabricatorStorageViewPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handle(FabricatorStorageViewPayload payload, IPayloadContext context) {
        payload.apply(context.player());
    }

    /** Gives the view to the Fabricator menu the player has open on {@code pos}. Returns whether there was one. */
    public boolean apply(net.minecraft.world.entity.player.Player player) {
        if (!(player.containerMenu instanceof FabricatorMenu menu) || !menu.pos().equals(pos)) {
            return false;
        }
        menu.setView(view);
        return true;
    }
}
