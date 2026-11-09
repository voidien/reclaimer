package com.voidreclaimer.ship.motion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ShipSpeedsTest {
    private static final ShipSpeeds.Speeds ORBIT = new ShipSpeeds.Speeds(-22.46, 0, 10.15, 0, 0.1, 0, 100, 200, 300);

    @Test
    void aShipThatStaysIsNeverGivenItsSpeedsBack() {
        ShipSpeeds speeds = new ShipSpeeds();
        UUID ship = UUID.randomUUID();
        speeds.seen(ship, ORBIT);
        speeds.endStep(Set.of(ship));
        assertTrue(speeds.arrived(ship).isEmpty(), "a ship there all along was given its speeds again");
    }

    @Test
    void aShipThatComesBackGetsItsLastSpeeds() {
        ShipSpeeds speeds = new ShipSpeeds();
        UUID ship = UUID.randomUUID();
        speeds.seen(ship, ORBIT);
        speeds.endStep(Set.of(ship));
        speeds.endStep(Set.of());
        speeds.endStep(Set.of());
        assertEquals(ORBIT, speeds.arrived(ship).orElseThrow());
    }

    @Test
    void anUnknownShipGetsNothing() {
        ShipSpeeds speeds = new ShipSpeeds();
        assertTrue(speeds.arrived(UUID.randomUUID()).isEmpty());
    }

    @Test
    void afterALoadEveryRememberedShipHasComeBack() {
        ShipSpeeds speeds = new ShipSpeeds();
        UUID ship = UUID.randomUUID();
        speeds.seen(ship, ORBIT);
        speeds.endStep(Set.of(ship));
        ShipSpeeds loaded = ShipSpeeds.load(speeds.save());
        assertEquals(ORBIT, loaded.arrived(ship).orElseThrow(), "the speeds were not saved, or the load did not count as coming back");
    }

    @Test
    void theOldestSeenGoesPastTheLimit() {
        ShipSpeeds speeds = new ShipSpeeds();
        UUID first = UUID.randomUUID();
        UUID second = UUID.randomUUID();
        speeds.seen(first, ORBIT);
        speeds.seen(second, ORBIT);
        speeds.seen(first, ORBIT);
        for (int i = 0; i < ShipSpeeds.MOST - 1; i++) {
            speeds.seen(UUID.randomUUID(), ORBIT);
        }
        assertEquals(ShipSpeeds.MOST, speeds.size());
        assertFalse(speeds.arrived(second).isPresent(), "the ship seen longest ago was kept");
        assertTrue(speeds.arrived(first).isPresent(), "a ship seen again was dropped");
    }

    @Test
    void aSaveKeepsTheOrderAndSkipsWhatItCantRead() {
        ShipSpeeds speeds = new ShipSpeeds();
        UUID a = UUID.randomUUID();
        UUID b = UUID.randomUUID();
        speeds.seen(a, ORBIT);
        speeds.seen(b, new ShipSpeeds.Speeds(1, 2, 3, 4, 5, 6, 7, 8, 9));
        var saved = speeds.save();
        saved.getList("ships", 10).add(new net.minecraft.nbt.CompoundTag());
        ShipSpeeds loaded = ShipSpeeds.load(saved);
        assertEquals(2, loaded.size(), "a row with no ship was read");
        var order = loaded.ships();
        assertEquals(a, order.next());
        assertEquals(b, order.next());
        assertEquals(new ShipSpeeds.Speeds(1, 2, 3, 4, 5, 6, 7, 8, 9), loaded.arrived(b).orElseThrow());
    }

    @Test
    void speedsThatAreNotNumbersAreNotLoaded() {
        ShipSpeeds speeds = new ShipSpeeds();
        UUID ship = UUID.randomUUID();
        speeds.seen(ship, new ShipSpeeds.Speeds(Double.NaN, 0, 0, 0, 0, 0, 0, 0, 0));
        assertEquals(0, ShipSpeeds.load(speeds.save()).size());
    }

    @Test
    void aShipComesBackOnlyOnceAStep() {
        ShipSpeeds speeds = new ShipSpeeds();
        UUID ship = UUID.randomUUID();
        speeds.seen(ship, ORBIT);
        speeds.endStep(Set.of());
        assertTrue(speeds.arrived(ship).isPresent());
        assertTrue(speeds.arrived(ship).isEmpty(), "asked again in the same step, it was given its speeds twice");
    }

    @Test
    void aShipRemovedForGoodIsForgotten() {
        ShipSpeeds speeds = new ShipSpeeds();
        UUID ship = UUID.randomUUID();
        UUID other = UUID.randomUUID();
        speeds.seen(ship, ORBIT);
        speeds.seen(other, ORBIT);
        speeds.endStep(Set.of(ship, other));
        speeds.forget(ship);
        assertTrue(speeds.remembered(ship).isEmpty(), "a removed ship kept its speeds");
        assertEquals(1, speeds.size());
        speeds.endStep(Set.of());
        assertTrue(speeds.arrived(ship).isEmpty(), "a removed ship was given speeds back");
        assertTrue(speeds.arrived(other).isPresent(), "forgetting one ship dropped another");
        assertEquals(1, ShipSpeeds.load(speeds.save()).size(), "a removed ship's speeds were saved");
    }

    @Test
    void speedsFitOnlyWhereTheyWereTaken() {
        assertTrue(ShipSpeeds.samePlace(ORBIT, 100.3, 200, 300));
        assertFalse(ShipSpeeds.samePlace(ORBIT, 101, 200, 300), "speeds taken a block away still fit");
        assertFalse(ShipSpeeds.samePlace(ORBIT, 100, 200, 260), "speeds from an older place fit");
    }

    @Test
    void aRowSavedWithoutAPlaceIsNotRead() {
        var tag = new net.minecraft.nbt.CompoundTag();
        var list = new net.minecraft.nbt.ListTag();
        var row = new net.minecraft.nbt.CompoundTag();
        row.putUUID("ship", UUID.randomUUID());
        row.putDouble("vx", 3);
        list.add(row);
        tag.put("ships", list);
        assertEquals(0, ShipSpeeds.load(tag).size());
    }
}
