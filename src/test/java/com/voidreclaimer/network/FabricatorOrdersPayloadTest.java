package com.voidreclaimer.network;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.voidreclaimer.fabricator.FabricatorRules;
import com.voidreclaimer.fabricator.StockOrder;
import com.voidreclaimer.fabricator.StockOrders;
import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** {@link FabricatorOrdersPayload} and the order actions: what a Fabricator's screen is sent of its standing orders survives the wire. */
class FabricatorOrdersPayloadTest {
    private static final BlockPos AT = new BlockPos(-3, 70, 12);
    private static final ResourceLocation STICK = ResourceLocation.withDefaultNamespace("stick");
    private static final ResourceLocation PLATE = ResourceLocation.fromNamespaceAndPath("void_reclaimer", "fabricator/plate");

    private static StockOrders.Standing stocked(ResourceLocation recipe, int keep, int held) {
        return new StockOrders.Standing(new StockOrder(recipe, keep), held, StockOrders.State.STOCKED, FabricatorRules.Result.QUEUED);
    }

    private static FabricatorOrdersPayload roundTrip(FabricatorOrdersPayload payload) {
        var buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
        FabricatorOrdersPayload.STREAM_CODEC.encode(buf, payload);
        FabricatorOrdersPayload back = FabricatorOrdersPayload.STREAM_CODEC.decode(buf);
        assertEquals(0, buf.readableBytes(), "bytes left over");
        return back;
    }

    @Test
    void theOrdersInOrderWithTheirAmountsAndHowTheyStandSurviveTheWire() {
        var payload = new FabricatorOrdersPayload(AT, List.of(
                stocked(STICK, 64, 70),
                new StockOrders.Standing(new StockOrder(PLATE, 1), 0, StockOrders.State.SHORT, FabricatorRules.Result.MISSING_ITEMS),
                new StockOrders.Standing(new StockOrder(ResourceLocation.withDefaultNamespace("bowl"), StockOrder.MAX_KEEP), 3, StockOrders.State.MAKING,
                        FabricatorRules.Result.QUEUED)), 5);
        assertEquals(payload, roundTrip(payload));
    }

    @Test
    void everyStateAndEveryReasonSurviveTheWire() {
        List<StockOrders.Standing> all = new ArrayList<>();
        for (StockOrders.State state : StockOrders.State.values()) {
            for (FabricatorRules.Result result : FabricatorRules.Result.values()) {
                all.add(new StockOrders.Standing(new StockOrder(STICK, 4), 2, state, result));
            }
        }
        var payload = new FabricatorOrdersPayload(AT, all, 0);
        assertEquals(payload, roundTrip(payload));
    }

    @Test
    void noOrdersAndNoneUnreadSurviveToo() {
        var payload = new FabricatorOrdersPayload(AT, List.of(), 0);
        assertEquals(payload, roundTrip(payload));
    }

    @Test
    void asManyAsTheMostTheConfigAllowsSurvive() {
        List<StockOrders.Standing> many = new ArrayList<>();
        for (int i = 0; i < 256; i++) {
            many.add(stocked(ResourceLocation.fromNamespaceAndPath("void_reclaimer", "recipe/number_" + i), i + 1, i * 1000));
        }
        var payload = new FabricatorOrdersPayload(AT, many, 3);
        assertEquals(payload, roundTrip(payload));
    }

    @Test
    void aLargeCountIsHeldWhole() {
        var payload = new FabricatorOrdersPayload(AT, List.of(stocked(STICK, StockOrder.MAX_KEEP, Integer.MAX_VALUE)), 0);
        assertEquals(Integer.MAX_VALUE, roundTrip(payload).orders().get(0).held());
    }

    @Test
    void anUnreadCountBelowNoneIsNone() {
        assertEquals(0, new FabricatorOrdersPayload(AT, List.of(), -4).unread());
        assertEquals(0, roundTrip(new FabricatorOrdersPayload(AT, List.of(), -4)).unread());
    }

    @Test
    void theListIsACopyThatLaterChangesToTheSourceDoNotReach() {
        List<StockOrders.Standing> source = new ArrayList<>(List.of(stocked(STICK, 4, 4)));
        var payload = new FabricatorOrdersPayload(AT, source, 0);
        source.add(stocked(PLATE, 2, 2));
        assertEquals(List.of(stocked(STICK, 4, 4)), payload.orders());
        assertNotSame(source, payload.orders());
    }

    @Test
    void anAmountOutOfRangeOnTheWireIsRefusedNotTaken() {
        // Hand-built bytes: the server can't make one with StockOrder, but a stray packet could say anything.
        var buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
        BlockPos.STREAM_CODEC.encode(buf, AT);
        buf.writeVarInt(1);
        ResourceLocation.STREAM_CODEC.encode(buf, STICK);
        buf.writeVarInt(0);
        buf.writeVarInt(0);
        buf.writeVarInt(0);
        buf.writeVarInt(0);
        buf.writeVarInt(0);
        assertThrows(IllegalArgumentException.class, () -> FabricatorOrdersPayload.STREAM_CODEC.decode(buf));
    }

    @Test
    void aCountBelowNoneOnTheWireIsNone() {
        var buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
        BlockPos.STREAM_CODEC.encode(buf, AT);
        buf.writeVarInt(1);
        ResourceLocation.STREAM_CODEC.encode(buf, STICK);
        buf.writeVarInt(5);
        buf.writeVarInt(-7);
        buf.writeVarInt(0);
        buf.writeVarInt(0);
        buf.writeVarInt(0);
        assertEquals(0, FabricatorOrdersPayload.STREAM_CODEC.decode(buf).orders().get(0).held());
    }

    @Test
    void theOrderActionsComeAfterTheOldOnesSoTheirNumbersDidNotMove() {
        // The action codec is by ordinal: a new action goes last, or an old client and server would disagree about what a number means.
        var actions = FabricatorActionPayload.Action.values();
        assertEquals(FabricatorActionPayload.Action.QUEUE_TREE.ordinal() + 1, FabricatorActionPayload.Action.SET_STOCK.ordinal());
        assertEquals(FabricatorActionPayload.Action.SET_STOCK.ordinal() + 1, FabricatorActionPayload.Action.CLEAR_STOCK.ordinal());
        assertEquals(actions.length - 1, FabricatorActionPayload.Action.CLEAR_STOCK.ordinal());
    }

    @Test
    void anOrderActionSurvivesTheWire() {
        for (var payload : List.of(FabricatorActionPayload.setStock(AT, STICK, 24), FabricatorActionPayload.clearStock(AT, PLATE))) {
            var buf = Unpooled.buffer();
            FabricatorActionPayload.STREAM_CODEC.encode(buf, payload);
            assertEquals(payload, FabricatorActionPayload.STREAM_CODEC.decode(buf));
            assertEquals(0, buf.readableBytes());
        }
    }
}
