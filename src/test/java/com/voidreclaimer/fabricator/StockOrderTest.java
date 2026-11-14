package com.voidreclaimer.fabricator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import com.voidreclaimer.registry.ModCodecs;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** {@link StockOrder}: what a Fabricator saves of its standing orders, and that an order that can't be read is kept as saved (rule 9). */
class StockOrderTest {
    private static final Codec<ModCodecs.Kept<StockOrder>> LIST = ModCodecs.keepingUnread(StockOrder.CODEC, "a Fabricator stock order");

    @Test
    void anOrderRoundTrips() {
        StockOrder order = new StockOrder(ResourceLocation.fromNamespaceAndPath("minecraft", "stick"), 64);
        Tag saved = StockOrder.CODEC.encodeStart(NbtOps.INSTANCE, order).getOrThrow();
        assertEquals(order, StockOrder.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow());
        assertEquals("minecraft:stick", ((CompoundTag) saved).getString("recipe"), "written with its full id");
        assertEquals(64, ((CompoundTag) saved).getInt("keep"));
    }

    @Test
    void aBareRecipeIdIsOurNamespace() {
        StockOrder read = StockOrder.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("{\"recipe\": \"dried_kelp\", \"keep\": 3}")).getOrThrow();
        assertEquals(ResourceLocation.fromNamespaceAndPath("void_reclaimer", "dried_kelp"), read.recipe());
    }

    @Test
    void anOrderOutOfRangeOrWithABrokenIdIsKeptAsSavedAndWrittenBackAfterTheRest() {
        var saved = JsonParser.parseString("""
                [{"recipe": "minecraft:stick", "keep": 8},
                 {"recipe": "minecraft:stick", "keep": 0},
                 {"recipe": "Not An Id!", "keep": 5},
                 {"recipe": "gone_mod:thing", "keep": 2000000},
                 {"keep": 4},
                 {"recipe": "minecraft:chest", "keep": 1}]""");
        ModCodecs.Kept<StockOrder> kept = LIST.parse(JsonOps.INSTANCE, saved).getOrThrow();
        assertEquals(List.of(
                new StockOrder(ResourceLocation.fromNamespaceAndPath("minecraft", "stick"), 8),
                new StockOrder(ResourceLocation.fromNamespaceAndPath("minecraft", "chest"), 1)), kept.read());
        assertEquals(4, kept.unread().size(), "none of the four is dropped");
        ListTag again = (ListTag) LIST.encodeStart(NbtOps.INSTANCE, kept).getOrThrow();
        assertEquals(6, again.size());
        assertEquals("minecraft:stick", again.getCompound(2).getString("recipe"), "the one with keep 0 comes back as it was saved, after the two read");
        assertEquals(0, again.getCompound(2).getInt("keep"));
        assertEquals(kept, LIST.parse(NbtOps.INSTANCE, again).getOrThrow(), "and reads the same again");
    }

    @Test
    void anOrderKeepsOneToTheMostAndNeverNothing() {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath("minecraft", "stick");
        assertEquals(StockOrder.MAX_KEEP, new StockOrder(id, StockOrder.MAX_KEEP).keep());
        assertThrows(IllegalArgumentException.class, () -> new StockOrder(id, 0));
        assertThrows(IllegalArgumentException.class, () -> new StockOrder(id, StockOrder.MAX_KEEP + 1));
    }

    @Test
    void ordersLeaveTheQueuesLastPlaceToAPlayerUnlessItIsTheOnlyOne() {
        assertEquals(7, StockOrders.room(8));
        assertEquals(1, StockOrders.room(2));
        assertEquals(1, StockOrders.room(1), "with one place there is no other to keep");
        assertEquals(8, StockOrders.room(9));
    }

    @Test
    void eachCheckStartsFromTheNextOrderAndWrapsRound() {
        assertEquals(0, StockOrders.first(0, 3));
        assertEquals(1, StockOrders.first(1, 3));
        assertEquals(2, StockOrders.first(2, 3));
        assertEquals(0, StockOrders.first(3, 3));
        assertEquals(1, StockOrders.first(-2, 3), "a negative round still lands inside the list");
        assertEquals(0, StockOrders.first(7, 0), "no orders, no start");
        assertEquals(0, StockOrders.first(Long.MAX_VALUE, 1));
    }
}
