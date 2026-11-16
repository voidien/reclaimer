package com.voidreclaimer.network;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.fabricator.FabricatorMenu;
import com.voidreclaimer.fabricator.FabricatorRules;
import com.voidreclaimer.fabricator.StockOrder;
import com.voidreclaimer.fabricator.StockOrders;
import io.netty.buffer.ByteBuf;
import java.util.List;
import java.util.function.IntFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.util.ByIdMap;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Server to client: the standing orders a Fabricator holds, in the order given, each with how it stands (what is held, and what is in the
 * way when it is short: {@link StockOrders.Standing}, what a computer's {@code getStock} says), and how many more orders it keeps that
 * can't be read, for the screen's list of orders. Sent as {@link FabricatorPatternsPayload} is, and for the same reason: not part of the
 * block's updates; the screen's menu sends this when the screen opens, when the orders change, and when how they stand has changed (what
 * the storage holds moves, so that is looked at about once a second). It acts only on the player's open Fabricator menu for that very
 * block, so a late or stray one changes nothing.
 *
 * @param unread how many saved orders the server keeps that can't be read; they count against the most orders, so a screen can say why it
 *               is full with fewer than that many shown
 */
public record FabricatorOrdersPayload(BlockPos pos, List<StockOrders.Standing> orders, int unread) implements CustomPacketPayload {
    public static final Type<FabricatorOrdersPayload> TYPE = new Type<>(VoidReclaimer.id("fabricator_orders"));
    private static final StreamCodec<ByteBuf, StockOrders.State> STATE_CODEC = ByteBufCodecs.idMapper(
            (IntFunction<StockOrders.State>) ByIdMap.continuous(Enum::ordinal, StockOrders.State.values(), ByIdMap.OutOfBoundsStrategy.ZERO), Enum::ordinal);
    private static final StreamCodec<ByteBuf, FabricatorRules.Result> RESULT_CODEC = ByteBufCodecs.idMapper(
            (IntFunction<FabricatorRules.Result>) ByIdMap.continuous(Enum::ordinal, FabricatorRules.Result.values(), ByIdMap.OutOfBoundsStrategy.ZERO), Enum::ordinal);
    /** One order on the wire: its recipe's id and how many it keeps (a number out of range is refused by {@link StockOrder} when it is read), then how it stands. */
    private static final StreamCodec<RegistryFriendlyByteBuf, StockOrders.Standing> ORDER_CODEC = StreamCodec.composite(
            net.minecraft.resources.ResourceLocation.STREAM_CODEC, standing -> standing.order().recipe(),
            ByteBufCodecs.VAR_INT, standing -> standing.order().keep(),
            ByteBufCodecs.VAR_INT, StockOrders.Standing::held,
            STATE_CODEC, StockOrders.Standing::state,
            RESULT_CODEC, StockOrders.Standing::result,
            (recipe, keep, held, state, result) -> new StockOrders.Standing(new StockOrder(recipe, keep), Math.max(0, held), state, result));
    public static final StreamCodec<RegistryFriendlyByteBuf, FabricatorOrdersPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, FabricatorOrdersPayload::pos,
            ORDER_CODEC.apply(ByteBufCodecs.list()), FabricatorOrdersPayload::orders,
            ByteBufCodecs.VAR_INT, FabricatorOrdersPayload::unread,
            FabricatorOrdersPayload::new);

    public FabricatorOrdersPayload {
        orders = List.copyOf(orders);
        unread = Math.max(0, unread);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handle(FabricatorOrdersPayload payload, IPayloadContext context) {
        payload.apply(context.player());
    }

    /** Gives the orders to the Fabricator menu the player has open on {@code pos}. Returns whether there was one. */
    public boolean apply(net.minecraft.world.entity.player.Player player) {
        if (!(player.containerMenu instanceof FabricatorMenu menu) || !menu.pos().equals(pos)) {
            return false;
        }
        menu.setOrders(orders, unread);
        return true;
    }
}
