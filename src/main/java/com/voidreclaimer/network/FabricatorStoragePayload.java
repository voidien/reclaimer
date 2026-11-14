package com.voidreclaimer.network;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.fabricator.FabricatorMenu;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Server to client: what the containers touching a Fabricator hold ({@link com.voidreclaimer.fabricator.StorageLinks#compact}), for the
 * screen and JEI to count a job's items with, as the server will. Sent while the screen is open, when the list changes. It acts only on
 * the player's open Fabricator menu for that very block, so a late or stray one changes nothing.
 */
public record FabricatorStoragePayload(BlockPos pos, List<ItemStack> stacks) implements CustomPacketPayload {
    public static final Type<FabricatorStoragePayload> TYPE = new Type<>(VoidReclaimer.id("fabricator_storage"));
    public static final StreamCodec<RegistryFriendlyByteBuf, FabricatorStoragePayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, FabricatorStoragePayload::pos,
            ItemStack.OPTIONAL_LIST_STREAM_CODEC, FabricatorStoragePayload::stacks,
            FabricatorStoragePayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handle(FabricatorStoragePayload payload, IPayloadContext context) {
        payload.apply(context.player());
    }

    /** Gives the list to the Fabricator menu the player has open on {@code pos}. Returns whether there was one. */
    public boolean apply(net.minecraft.world.entity.player.Player player) {
        if (!(player.containerMenu instanceof FabricatorMenu menu) || !menu.pos().equals(pos)) {
            return false;
        }
        menu.setStorage(stacks);
        return true;
    }
}
