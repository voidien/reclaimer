package com.voidreclaimer.dust;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

class DustTransferTest {
    private static final ResourceLocation METALLIC = ResourceLocation.fromNamespaceAndPath("void_reclaimer", "metallic");
    private static final ResourceLocation ICE = ResourceLocation.fromNamespaceAndPath("void_reclaimer", "ice");
    private static final ResourceLocation GONE = ResourceLocation.fromNamespaceAndPath("gone_mod", "glitter");

    @Test
    void whatFitsIsTheLesserOfWhatIsHeldAndTheRoomLeft() {
        DustData body = new DustData(Map.of(METALLIC, 150f, ICE, 40f, GONE, 5f));
        DustData tank = new DustData(Map.of(METALLIC, 900f));
        Map<ResourceLocation, Float> moved = DustTransfer.whatFits(body, tank, 1000f);
        assertEquals(Map.of(METALLIC, 100f, ICE, 40f, GONE, 5f), moved, "a kind from a gone mod moves too: it is kept, never dropped");
        assertTrue(DustTransfer.whatFits(body, new DustData(Map.of(METALLIC, 1000f, ICE, 1200f, GONE, 1000f)), 1000f).isEmpty(),
                "a store full of every kind, or past full, takes nothing");
        assertTrue(DustTransfer.whatFits(DustData.EMPTY, tank, 1000f).isEmpty(), "nothing held, nothing moves");
    }

    @Test
    void aTakeIsCoveredOnlyWhenEveryKindIs() {
        DustData held = new DustData(Map.of(METALLIC, 10f, ICE, 2f));
        assertTrue(DustTransfer.covers(held, Map.of(METALLIC, 10f, ICE, 2f)));
        assertTrue(DustTransfer.covers(held, Map.of(METALLIC, 10.00005f)), "a float's last digit is no shortfall");
        assertFalse(DustTransfer.covers(held, Map.of(METALLIC, 6f, ICE, 3f)), "short of one kind");
        assertFalse(DustTransfer.covers(held, Map.of(GONE, 1f)), "a kind it holds none of");
        assertEquals(new DustData(Map.of(METALLIC, 4f, ICE, 2f)), DustTransfer.minus(held, Map.of(METALLIC, 6f)));
        assertEquals(new DustData(Map.of(ICE, 2f)), DustTransfer.minus(held, Map.of(METALLIC, 10.00005f)), "never below none");
    }

    @Test
    void aGiveFitsOnlyWithinTheCapacityOfEveryKind() {
        DustData held = new DustData(Map.of(METALLIC, 990f, ICE, 1500f));
        assertTrue(DustTransfer.fits(held, Map.of(METALLIC, 10f), 1000f));
        assertFalse(DustTransfer.fits(held, Map.of(METALLIC, 11f), 1000f));
        assertTrue(DustTransfer.fits(held, Map.of(METALLIC, 5f, ICE, 0f), 1000f), "a kind past full but given none is not in the way");
        assertFalse(DustTransfer.fits(held, Map.of(ICE, 1f), 1000f));
        assertEquals(new DustData(Map.of(METALLIC, 1000f, ICE, 1500f)), DustTransfer.plus(held, Map.of(METALLIC, 10.00005f), 1000f),
                "never above the capacity, and a kind it gave none of stays as it was");
    }

    @Test
    void onlyRealAmountsAreValid() {
        assertTrue(DustTransfer.valid(Map.of(METALLIC, 0f, ICE, 3f)));
        assertFalse(DustTransfer.valid(Map.of(METALLIC, -1f)));
        assertFalse(DustTransfer.valid(Map.of(METALLIC, Float.NaN)));
        assertFalse(DustTransfer.valid(Map.of(METALLIC, Float.POSITIVE_INFINITY)));
        Map<ResourceLocation, Float> withNull = new HashMap<>();
        withNull.put(METALLIC, null);
        assertFalse(DustTransfer.valid(withNull));
        Map<ResourceLocation, Float> noKind = new HashMap<>();
        noKind.put(null, 1f);
        assertFalse(DustTransfer.valid(noKind));
        assertFalse(DustTransfer.valid(null));
    }

    @Test
    void anEndlessOrMissingAmountIsNeverHeld() {
        Map<ResourceLocation, Float> odd = new HashMap<>();
        odd.put(METALLIC, Float.POSITIVE_INFINITY);
        odd.put(ICE, Float.NaN);
        odd.put(GONE, 4f);
        // A hand-edited tag or a /give of 1e39 reads as infinite: kept, it would make a tank an endless source.
        assertEquals(Map.of(GONE, 4f), new DustData(odd).amounts());
    }

    @Test
    void anAmountIsShownWholeOrToATenthRoundedDown() {
        assertEquals("100", DustTransfer.shown(100f));
        assertEquals("12.5", DustTransfer.shown(12.5f));
        assertEquals("0.3", DustTransfer.shown(0.39f));
        assertEquals("0", DustTransfer.shown(0.04f));
        assertEquals("7", DustTransfer.shown(6.99999f), "a float a hair under a whole number reads whole");
    }
}
