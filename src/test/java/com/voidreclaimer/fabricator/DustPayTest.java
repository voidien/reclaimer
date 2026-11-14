package com.voidreclaimer.fabricator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.api.dust.DustSource;
import com.voidreclaimer.api.dust.DustView;
import com.voidreclaimer.dust.DustData;
import com.voidreclaimer.dust.DustKinds;
import com.voidreclaimer.replicator.DustCost;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** Paying a job's dust from the sources a Fabricator reaches ({@link DustPay}), over plain stand-in sources. */
class DustPayTest {
    /** A source holding {@code held}, with room for {@code room} of each kind, that can be made to refuse a real take. */
    private static final class Tank implements DustSource {
        final Map<ResourceLocation, Float> held = new HashMap<>();
        final float room;
        boolean stubborn;

        Tank(float metallic, float silicate, float room) {
            held.put(DustKinds.METALLIC, metallic);
            held.put(DustKinds.SILICATE, silicate);
            this.room = room;
        }

        @Override
        public DustView held() {
            return new DustData(new HashMap<>(held));
        }

        @Override
        public boolean take(Map<ResourceLocation, Float> amounts, boolean simulate) {
            if (!simulate && stubborn) {
                return false;
            }
            for (var want : amounts.entrySet()) {
                if (held.getOrDefault(want.getKey(), 0f) < want.getValue()) {
                    return false;
                }
            }
            if (!simulate) {
                amounts.forEach((kind, amount) -> held.merge(kind, -amount, Float::sum));
            }
            return true;
        }

        @Override
        public boolean give(Map<ResourceLocation, Float> amounts, boolean simulate) {
            for (var put : amounts.entrySet()) {
                if (held.getOrDefault(put.getKey(), 0f) + put.getValue() > room) {
                    return false;
                }
            }
            if (!simulate) {
                amounts.forEach((kind, amount) -> held.merge(kind, amount, Float::sum));
            }
            return true;
        }

        float of(ResourceLocation kind) {
            return held.getOrDefault(kind, 0f);
        }
    }

    @Test
    void oneSourcePaysWhatItHolds() {
        Tank tank = new Tank(30, 20, 100);
        assertNotNull(DustPay.pay(List.of(tank), DustCost.of(12, 8, 0, 0)));
        assertEquals(18f, tank.of(DustKinds.METALLIC));
        assertEquals(12f, tank.of(DustKinds.SILICATE));
    }

    @Test
    void severalSourcesPayTogetherTheFirstEmptiedFirst() {
        Tank first = new Tank(5, 0, 100);
        Tank second = new Tank(20, 9, 100);
        assertNotNull(DustPay.pay(List.of(first, second), DustCost.of(12, 4, 0, 0)));
        assertEquals(0f, first.of(DustKinds.METALLIC), "the first tank is emptied of the kind before the second is asked");
        assertEquals(13f, second.of(DustKinds.METALLIC));
        assertEquals(5f, second.of(DustKinds.SILICATE));
    }

    @Test
    void tooLittleOfOneKindPaysNothingAtAll() {
        Tank tank = new Tank(30, 3, 100);
        assertNull(DustPay.allocate(List.of(tank), DustCost.of(10, 4, 0, 0)));
        assertFalse(DustPay.canPay(List.of(tank), DustCost.of(10, 4, 0, 0)));
        assertNull(DustPay.pay(List.of(tank), DustCost.of(10, 4, 0, 0)));
        assertEquals(30f, tank.of(DustKinds.METALLIC), "the kind it could pay was not taken");
        assertEquals(3f, tank.of(DustKinds.SILICATE));
    }

    @Test
    void aFreeJobPaysWithNoSourceAtAll() {
        assertNotNull(DustPay.pay(List.of(), DustCost.NONE));
        assertTrue(DustPay.canPay(List.of(), DustCost.NONE));
        assertFalse(DustPay.canPay(List.of(), DustCost.of(1, 0, 0, 0)));
    }

    @Test
    void aSourceThatRefusesWhatItPromisedGetsTheOthersBack() {
        Tank honest = new Tank(5, 0, 100);
        Tank stubborn = new Tank(20, 0, 100);
        stubborn.stubborn = true;
        assertNull(DustPay.pay(List.of(honest, stubborn), DustCost.of(12, 0, 0, 0)));
        assertEquals(5f, honest.of(DustKinds.METALLIC), "what the honest tank gave went back");
        assertEquals(20f, stubborn.of(DustKinds.METALLIC));
    }

    @Test
    void aPaymentStoppedAfterwardsIsPutBackToEachTankItCameFrom() {
        Tank first = new Tank(5, 0, 100);
        Tank second = new Tank(20, 0, 100);
        var shares = DustPay.pay(List.of(first, second), DustCost.of(12, 0, 0, 0));
        assertNotNull(shares);
        assertEquals(0f, first.of(DustKinds.METALLIC));
        assertEquals(13f, second.of(DustKinds.METALLIC));
        DustPay.unpay(List.of(first, second), shares);
        assertEquals(5f, first.of(DustKinds.METALLIC));
        assertEquals(20f, second.of(DustKinds.METALLIC));
    }

    @Test
    void theAllocationChangesNothing() {
        Tank tank = new Tank(30, 20, 100);
        var shares = DustPay.allocate(List.of(tank), DustCost.of(12, 8, 0, 0));
        assertNotNull(shares);
        assertEquals(12f, shares.get(0).get(DustKinds.METALLIC));
        assertEquals(30f, tank.of(DustKinds.METALLIC));
    }

    @Test
    void aRefundGoesWholeIntoTheFirstTankWithRoom() {
        Tank full = new Tank(95, 0, 100);
        Tank roomy = new Tank(10, 0, 100);
        assertTrue(DustPay.refund(List.of(full, roomy), DustCost.of(12, 0, 0, 0)));
        assertEquals(95f, full.of(DustKinds.METALLIC), "a tank without room for all of it takes none");
        assertEquals(22f, roomy.of(DustKinds.METALLIC));
        assertFalse(DustPay.refund(List.of(full), DustCost.of(12, 0, 0, 0)), "no tank has room for it");
        assertTrue(DustPay.refund(List.of(), DustCost.NONE));
    }

    @Test
    void aRefundGoesIntoTheFirstTankWhenSeveralHaveRoom() {
        Tank first = new Tank(10, 0, 100);
        Tank second = new Tank(10, 0, 100);
        assertTrue(DustPay.refund(List.of(first, second), DustCost.of(12, 0, 0, 0)));
        assertEquals(22f, first.of(DustKinds.METALLIC), "the first tank with room takes it");
        assertEquals(10f, second.of(DustKinds.METALLIC), "and the others are left alone");
    }
}
