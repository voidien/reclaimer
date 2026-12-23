package com.voidreclaimer.network;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.fabricator.FabricatorMenu;
import com.voidreclaimer.fabricator.StorageRefusal;
import io.netty.buffer.ByteBuf;
import java.util.function.IntFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.util.ByIdMap;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Server to client: what the player just put into the Storage tab did not all go in, and why, for the screen's line; {@link StorageRefusal#NONE}
 * takes the line away, once a later put went in whole. It acts only on the player's open Fabricator menu for that very block.
 *
 * @param stack one of the item that was left over
 */
public record FabricatorPutRefusedPayload(BlockPos pos, StorageRefusal why, ItemStack stack) implements CustomPacketPayload {
    public static final Type<FabricatorPutRefusedPayload> TYPE = new Type<>(VoidReclaimer.id("fabricator_put_refused"));
    private static final StreamCodec<ByteBuf, StorageRefusal> WHY_CODEC = ByteBufCodecs.idMapper(
            (IntFunction<StorageRefusal>) ByIdMap.continuous(Enum::ordinal, StorageRefusal.values(), ByIdMap.OutOfBoundsStrategy.ZERO), Enum::ordinal);
    public static final StreamCodec<RegistryFriendlyByteBuf, FabricatorPutRefusedPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, FabricatorPutRefusedPayload::pos,
            WHY_CODEC, FabricatorPutRefusedPayload::why,
            ItemStack.OPTIONAL_STREAM_CODEC, FabricatorPutRefusedPayload::stack,
            FabricatorPutRefusedPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handle(FabricatorPutRefusedPayload payload, IPayloadContext context) {
        payload.apply(context.player());
    }

    /** Gives it to the Fabricator menu the player has open on {@code pos}. Returns whether there was one. */
    public boolean apply(Player player) {
        if (!(player.containerMenu instanceof FabricatorMenu menu) || !menu.pos().equals(pos)) {
            return false;
        }
        menu.setRefused(new StorageRefusal.Left(why, stack));
        return true;
    }
}
