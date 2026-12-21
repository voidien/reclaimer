package com.voidreclaimer.replicator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.dust.DustData;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

class TankSharesTest {
    private static final ResourceLocation METALLIC = ResourceLocation.fromNamespaceAndPath("void_reclaimer", "metallic");
    private static final ResourceLocation ICE = ResourceLocation.fromNamespaceAndPath("void_reclaimer", "ice");

    @Test
    void theBodyPaysFirstThenTheStoresInOrder() {
        DustData body = new DustData(Map.of(METALLIC, 3f, ICE, 10f));
        List<DustData> stores = List.of(new DustData(Map.of(METALLIC, 4f)), new DustData(Map.of(METALLIC, 10f)));
        TankShares.Split split = TankShares.split(new DustCost(Map.of(METALLIC, 9f, ICE, 2f)), body, stores);
        assertEquals(0f, split.body().get(METALLIC));
        assertEquals(8f, split.body().get(ICE));
        assertEquals(Map.of(METALLIC, 4f), split.stores().get(0));
        assertEquals(Map.of(METALLIC, 2f), split.stores().get(1));
    }

    @Test
    void aStoreTheBodyCoversPaysNothing() {
        TankShares.Split split = TankShares.split(new DustCost(Map.of(METALLIC, 2f)), new DustData(Map.of(METALLIC, 5f)),
                List.of(new DustData(Map.of(METALLIC, 5f))));
        assertEquals(3f, split.body().get(METALLIC));
        assertTrue(split.stores().get(0).isEmpty());
    }

    @Test
    void thePoolIsTheBodyAndEveryStore() {
        DustData pool = TankShares.pooled(new DustData(Map.of(METALLIC, 1f)), List.of(new DustData(Map.of(METALLIC, 2f, ICE, 3f)), DustData.EMPTY));
        assertEquals(3f, pool.get(METALLIC));
        assertEquals(3f, pool.get(ICE));
        assertTrue(new DustCost(Map.of(METALLIC, 3f, ICE, 3f)).canAfford(pool));
    }
}
