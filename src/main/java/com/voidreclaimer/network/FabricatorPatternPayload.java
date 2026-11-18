package com.voidreclaimer.network;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.fabricator.FabricatorBlockEntity;
import com.voidreclaimer.fabricator.FabricatorMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Client to server: lays a ghost item in a Fabricator's pattern grid, or empties a cell ({@code slot} -1 empties them all). A ghost is
 * no item: nothing is taken from the player. It acts only for a player, not a spectator, whose open menu is that very Fabricator's.
 */
public record FabricatorPatternPayload(BlockPos pos, int slot, ItemStack ghost) implements CustomPacketPayload {
    public static final Type<FabricatorPatternPayload> TYPE = new Type<>(VoidReclaimer.id("fabricator_pattern"));
    public static final StreamCodec<RegistryFriendlyByteBuf, FabricatorPatternPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, FabricatorPatternPayload::pos,
            ByteBufCodecs.VAR_INT, FabricatorPatternPayload::slot,
            ItemStack.OPTIONAL_STREAM_CODEC, FabricatorPatternPayload::ghost,
            FabricatorPatternPayload::new);

    public static FabricatorPatternPayload clearAll(BlockPos pos) {
        return new FabricatorPatternPayload(pos, -1, ItemStack.EMPTY);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handle(FabricatorPatternPayload payload, IPayloadContext context) {
        // A screen opened from afar is told of the change at once, not at the next look a second on.
        if (context.player() instanceof ServerPlayer player && payload.apply(player) && player.containerMenu instanceof FabricatorMenu menu) {
            menu.refreshFar();
        }
    }

    /** Does it, for a player who really has that Fabricator's screen open. Returns whether it did. */
    public boolean apply(ServerPlayer player) {
        if (player.isSpectator() || !(player.containerMenu instanceof FabricatorMenu menu) || !menu.pos().equals(pos) || !menu.stillValid(player)
                || !(menu.block() instanceof FabricatorBlockEntity fabricator)
                || slot < -1 || slot >= FabricatorBlockEntity.PATTERN_SLOTS) {
            return false;
        }
        fabricator.setPattern(slot, ghost);
        return true;
    }
}
