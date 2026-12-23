package com.voidreclaimer.ship.motion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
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

    /**
     * A ship away last step, with a row, waits to come back until the step hands its speeds back; one there all along, one that has
     * come back and one with no row never wait (crew-login-behind: a guest's arm stays while their vessel waits to wake).
     */
    @Test
    void aShipBackWithARowWaitsToArriveUntilItsSpeedsAreHandedBack() {
        ShipSpeeds speeds = new ShipSpeeds();
        UUID ship = UUID.randomUUID();
        speeds.seen(ship, ORBIT);
        speeds.endStep(Set.of(ship));
        assertFalse(speeds.waitsToArrive(ship), "a ship there all along waits to arrive");
        speeds.endStep(Set.of());
        assertTrue(speeds.waitsToArrive(ship), "a ship away last step with a row does not wait to arrive");
        speeds.arrived(ship);
        assertFalse(speeds.waitsToArrive(ship), "a ship whose speeds were handed back still waits to arrive");
        assertFalse(speeds.waitsToArrive(UUID.randomUUID()), "a ship with no row waits to arrive");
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

    private static final ShipSpeeds.Look HULL = new ShipSpeeds.Look(24, false);

    @Test
    void aShipPutAwayIsStoredWhereItWasLastSeenWithItsLook() {
        ShipSpeeds speeds = new ShipSpeeds();
        UUID ship = UUID.randomUUID();
        UUID station = UUID.randomUUID();
        speeds.seen(ship, ORBIT);
        speeds.looked(ship, HULL);
        speeds.seen(station, ORBIT, true);
        var there = speeds.stored(100, 200, 310, 10, id -> false);
        assertEquals(Set.of(new ShipSpeeds.Stored(ship, 100, 200, 300, HULL), new ShipSpeeds.Stored(station, 100, 200, 300, ShipSpeeds.Look.UNKNOWN)), Set.copyOf(there));
        assertEquals(2, there.size());
        assertEquals(List.of(), speeds.stored(100, 200, 310.5, 10, id -> false), "past the reach");
        assertEquals(List.of(station), speeds.stored(100, 200, 310, 10, ship::equals).stream().map(ShipSpeeds.Stored::ship).toList(), "a loaded ship was listed as put away");
    }

    @Test
    void askingForTheStoredShipsLeavesTheOrderTheyGoIn() {
        ShipSpeeds speeds = new ShipSpeeds();
        UUID first = UUID.randomUUID();
        UUID second = UUID.randomUUID();
        speeds.seen(first, ORBIT);
        speeds.seen(second, ORBIT);
        speeds.stored(100, 200, 300, 10, second::equals);
        assertEquals(first, speeds.ships().next(), "asking counted as seeing the ship");
    }

    @Test
    void aLookIsSavedAndARowSavedBeforeLooksWereKeptStillLoads() {
        ShipSpeeds speeds = new ShipSpeeds();
        UUID rock = UUID.randomUUID();
        UUID old = UUID.randomUUID();
        speeds.seen(rock, ORBIT, true);
        speeds.looked(rock, new ShipSpeeds.Look(7.5f, true));
        speeds.seen(old, ORBIT);
        ShipSpeeds loaded = ShipSpeeds.load(speeds.save());
        assertEquals(Set.of(new ShipSpeeds.Stored(rock, 100, 200, 300, new ShipSpeeds.Look(7.5f, true)), new ShipSpeeds.Stored(old, 100, 200, 300, ShipSpeeds.Look.UNKNOWN)),
                Set.copyOf(loaded.stored(100, 200, 300, 1, id -> false)));
        assertFalse(loaded.hasLook(old));
    }

    @Test
    void aLookGoesWithItsRow() {
        ShipSpeeds speeds = new ShipSpeeds();
        UUID gone = UUID.randomUUID();
        UUID removed = UUID.randomUUID();
        speeds.looked(gone, HULL);
        assertFalse(speeds.hasLook(gone), "a ship with no row was given a look");
        speeds.seen(gone, ORBIT);
        speeds.looked(gone, HULL);
        speeds.seen(removed, ORBIT);
        speeds.looked(removed, HULL);
        speeds.forget(removed);
        assertFalse(speeds.hasLook(removed), "a removed ship kept its look");
        assertTrue(speeds.hasLook(gone));
        for (int i = 0; i < ShipSpeeds.MOST; i++) {
            speeds.seen(UUID.randomUUID(), ORBIT);
        }
        assertFalse(speeds.hasLook(gone), "a ship gone for room kept its look");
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
    void wakesAwayAreCountedAndTheLastFewKept() {
        ShipSpeeds speeds = new ShipSpeeds();
        assertEquals(0, speeds.misses());
        assertTrue(speeds.recentMisses().isEmpty());
        UUID first = new UUID(7, 1);
        speeds.missed(first, 2.0);
        assertEquals(1, speeds.misses(), "a wake away was not counted once");
        assertEquals(List.of(new ShipSpeeds.Miss(first, 2.0)), speeds.recentMisses());
        for (int i = 2; i <= ShipSpeeds.RECENT_MISSES + 1; i++) {
            speeds.missed(new UUID(7, i), i);
        }
        assertEquals(ShipSpeeds.RECENT_MISSES + 1, speeds.misses());
        assertEquals(ShipSpeeds.RECENT_MISSES, speeds.recentMisses().size(), "more than the last few were kept");
        assertEquals(new UUID(7, ShipSpeeds.RECENT_MISSES + 1), speeds.recentMisses().get(0).ship(), "the latest is not first");
        assertFalse(speeds.recentMisses().stream().anyMatch(miss -> miss.ship().equals(first)), "the oldest was kept past the last few");
        // One that misses again moves to the front, and is kept once.
        UUID again = new UUID(7, 3);
        speeds.missed(again, 9.0);
        assertEquals(new ShipSpeeds.Miss(again, 9.0), speeds.recentMisses().get(0));
        assertEquals(1, speeds.recentMisses().stream().filter(miss -> miss.ship().equals(again)).count(), "a ship that missed twice is listed twice");
        assertEquals(ShipSpeeds.RECENT_MISSES + 2, speeds.misses());
        // Never saved.
        assertEquals(0, ShipSpeeds.load(speeds.save()).misses(), "the count was saved");
        assertEquals(2.0, ShipSpeeds.distance(ORBIT, 100, 202, 300), 1e-9);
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

    @Test
    void aPinnedStationsRowOutlastsFiveThousandNewerShips() {
        ShipSpeeds speeds = new ShipSpeeds();
        UUID station = UUID.randomUUID();
        speeds.seen(station, ORBIT, true);
        for (int i = 0; i < 5000; i++) {
            speeds.seen(UUID.randomUUID(), ORBIT);
        }
        assertEquals(ORBIT, speeds.remembered(station).orElseThrow(), "the station's row went for room");
        assertTrue(speeds.isPinned(station));
        assertEquals(ShipSpeeds.MOST + 1, speeds.size(), "the cap counts the pinned row, or no longer holds for the others");
        assertEquals(1, speeds.pinnedSize());
    }

    @Test
    void aRowSeenUnpinnedThenPinnedIsKeptOnceWithItsNewSpeeds() {
        ShipSpeeds speeds = new ShipSpeeds();
        UUID station = UUID.randomUUID();
        ShipSpeeds.Speeds later = new ShipSpeeds.Speeds(1, 2, 3, 0, 0, 0, 4, 5, 6);
        speeds.seen(station, ORBIT, false);
        speeds.seen(station, later, true);
        assertEquals(1, speeds.size(), "a row pinned after it was seen unpinned is kept twice");
        assertEquals(1, speeds.pinnedSize());
        ShipSpeeds loaded = ShipSpeeds.load(speeds.save());
        assertEquals(1, loaded.size(), "a row pinned after it was seen unpinned is saved twice");
        assertEquals(later, loaded.remembered(station).orElseThrow());
    }

    @Test
    void aPinIsSavedAndARowSavedWithoutOneIsNotPinned() {
        ShipSpeeds speeds = new ShipSpeeds();
        UUID station = UUID.randomUUID();
        UUID ship = UUID.randomUUID();
        speeds.seen(station, ORBIT, true);
        speeds.seen(ship, ORBIT);
        ShipSpeeds loaded = ShipSpeeds.load(speeds.save());
        assertTrue(loaded.isPinned(station), "the pin was not saved");
        assertFalse(loaded.isPinned(ship), "a ship's row came back pinned");
        assertEquals(ORBIT, loaded.arrived(station).orElseThrow());
        assertEquals(ORBIT, loaded.arrived(ship).orElseThrow());
        // A save from before pins: no "pinned" key on its rows.
        net.minecraft.nbt.CompoundTag old = speeds.save();
        for (net.minecraft.nbt.Tag row : old.getList("ships", net.minecraft.nbt.Tag.TAG_COMPOUND)) {
            ((net.minecraft.nbt.CompoundTag) row).remove("pinned");
        }
        ShipSpeeds before = ShipSpeeds.load(old);
        assertFalse(before.isPinned(station), "a row saved before pins came back pinned");
        assertEquals(ORBIT, before.remembered(station).orElseThrow(), "a row saved before pins was dropped");
    }

    @Test
    void aTimeStampIsSavedAndARowSavedWithoutOneHasNoneNotTickZero() {
        ShipSpeeds speeds = new ShipSpeeds();
        UUID stamped = UUID.randomUUID();
        UUID plain = UUID.randomUUID();
        ShipSpeeds.Speeds at = new ShipSpeeds.Speeds(1, 2, 3, 0, 0, 0.1, 100, 64, -200, 123_456L);
        speeds.seen(stamped, at);
        speeds.seen(plain, ORBIT);
        net.minecraft.nbt.CompoundTag saved = speeds.save();
        ShipSpeeds loaded = ShipSpeeds.load(saved);
        assertEquals(at, loaded.remembered(stamped).orElseThrow(), "the stamp did not come back");
        assertEquals(ShipSpeeds.NO_STAMP, loaded.remembered(plain).orElseThrow().tick(), "a row with no stamp came back with one");
        for (net.minecraft.nbt.Tag row : saved.getList("ships", net.minecraft.nbt.Tag.TAG_COMPOUND)) {
            net.minecraft.nbt.CompoundTag one = (net.minecraft.nbt.CompoundTag) row;
            assertEquals(one.getUUID("ship").equals(stamped), one.contains("tick"), "only a stamped row saves a stamp, never a 0 for none");
        }
        // A save from before stamps, and one with a stamp of the wrong kind: no stamp, so no catch-up, not the world's whole age.
        net.minecraft.nbt.CompoundTag old = speeds.save();
        for (net.minecraft.nbt.Tag row : old.getList("ships", net.minecraft.nbt.Tag.TAG_COMPOUND)) {
            ((net.minecraft.nbt.CompoundTag) row).remove("tick");
        }
        assertEquals(ShipSpeeds.NO_STAMP, ShipSpeeds.load(old).remembered(stamped).orElseThrow().tick(), "a row saved before stamps has one");
        net.minecraft.nbt.CompoundTag odd = speeds.save();
        for (net.minecraft.nbt.Tag row : odd.getList("ships", net.minecraft.nbt.Tag.TAG_COMPOUND)) {
            ((net.minecraft.nbt.CompoundTag) row).putString("tick", "soon");
        }
        assertEquals(ShipSpeeds.NO_STAMP, ShipSpeeds.load(odd).remembered(stamped).orElseThrow().tick(), "a stamp that is not a number was read");
    }

    @Test
    void debugOrbitSaysTheSpeedAndHowLongAgoItsRowWasTakenOrThatItHasNoStamp() {
        assertEquals("none", ShipSpeeds.comesBackWith(java.util.Optional.empty(), 100L));
        ShipSpeeds.Speeds row = new ShipSpeeds.Speeds(3, 0, 4, 0, 0, 0, 0, 0, 0, 1_000L);
        assertEquals("5.00 b/s, taken 0 ticks ago", ShipSpeeds.comesBackWith(java.util.Optional.of(row), 1_000L));
        assertEquals("5.00 b/s, taken 1 tick ago", ShipSpeeds.comesBackWith(java.util.Optional.of(row), 1_001L));
        assertEquals("5.00 b/s, taken 1200 ticks ago", ShipSpeeds.comesBackWith(java.util.Optional.of(row), 2_200L));
        assertEquals("5.00 b/s, no time stamp", ShipSpeeds.comesBackWith(java.util.Optional.of(new ShipSpeeds.Speeds(3, 0, 4, 0, 0, 0, 0, 0, 0)), 2_200L),
                "a row with no stamp says so, and never a huge number of ticks");
    }

    @Test
    void timeAwayCountsWholeTicksBeforeTheOneAboutToRunAndNoneWithoutAStamp() {
        ShipSpeeds.Speeds row = new ShipSpeeds.Speeds(0, 0, 0, 0, 0, 0, 0, 0, 0, 1_000L);
        assertEquals(0, ShipSpeeds.awayTicks(row, 1_001L), "seen last tick: not away");
        assertEquals(0, ShipSpeeds.awayTicks(row, 1_000L), "seen this tick: not away");
        assertEquals(0, ShipSpeeds.awayTicks(row, 990L), "a clock behind the stamp counts as none away, not as negative");
        assertEquals(199, ShipSpeeds.awayTicks(row, 1_200L), "away from tick 1,001 to 1,199, then 1,200 runs");
        assertEquals(-1, ShipSpeeds.awayTicks(ORBIT, 1_200L), "no stamp: never away");
        assertEquals(-1, ShipSpeeds.awayTicks(new ShipSpeeds.Speeds(0, 0, 0, 0, 0, 0, 0, 0, 0, ShipSpeeds.NO_STAMP), Long.MAX_VALUE),
                "no stamp is checked before any subtraction");
    }

    @Test
    void aShipThatHadATicketStaysPinnedAfterItAndThroughASaveUntilRemovedForGood() {
        ShipSpeeds speeds = new ShipSpeeds();
        UUID ship = UUID.randomUUID();
        UUID later = UUID.randomUUID();
        speeds.seen(ship, ORBIT);
        assertFalse(speeds.isPinned(ship));
        speeds.keepPinned(ship);
        assertTrue(speeds.isPinned(ship), "a ship given a ticket is not pinned at once");
        speeds.seen(ship, ORBIT);
        assertTrue(speeds.isPinned(ship), "seen again with its ticket gone, a ship that had one went back to the evictable rows");
        speeds.keepPinned(later);
        speeds.seen(later, ORBIT);
        assertTrue(speeds.isPinned(later), "a ship given a ticket before its first row is not pinned when the row comes");
        ShipSpeeds loaded = ShipSpeeds.load(speeds.save());
        assertTrue(loaded.isKeptPinned(ship) && loaded.isPinned(ship), "kept pinned was not saved");
        loaded.seen(ship, ORBIT);
        assertTrue(loaded.isPinned(ship), "after a load, a ship that had a ticket went back to the evictable rows");
        loaded.forget(ship);
        assertFalse(loaded.isKeptPinned(ship), "a ship removed for good is still kept");
        // A save from before: no "kept" key, so a pinned row seen unpinned is evictable again, as it was.
        net.minecraft.nbt.CompoundTag old = speeds.save();
        for (net.minecraft.nbt.Tag row : old.getList("ships", net.minecraft.nbt.Tag.TAG_COMPOUND)) {
            ((net.minecraft.nbt.CompoundTag) row).remove("kept");
        }
        ShipSpeeds before = ShipSpeeds.load(old);
        assertFalse(before.isKeptPinned(ship), "a row saved before kept pins came back kept");
        before.seen(ship, ORBIT);
        assertFalse(before.isPinned(ship), "a row saved before kept pins stayed pinned when seen unpinned");
    }

    @Test
    void aRowSeenUnpinnedCanGoForRoomAgain() {
        ShipSpeeds speeds = new ShipSpeeds();
        UUID station = UUID.randomUUID();
        speeds.seen(station, ORBIT, true);
        speeds.seen(station, ORBIT, false);
        assertFalse(speeds.isPinned(station));
        assertEquals(1, speeds.size(), "a ship's row is kept twice");
        for (int i = 0; i < ShipSpeeds.MOST; i++) {
            speeds.seen(UUID.randomUUID(), ORBIT);
        }
        assertTrue(speeds.remembered(station).isEmpty(), "an unpinned row never went for room");
    }

    @Test
    void aPinnedRowIsForgottenWhenItsShipIsRemoved() {
        ShipSpeeds speeds = new ShipSpeeds();
        UUID station = UUID.randomUUID();
        speeds.seen(station, ORBIT, true);
        speeds.forget(station);
        assertTrue(speeds.remembered(station).isEmpty(), "a removed station's pinned row was kept");
        assertEquals(0, speeds.size());
    }

    @Test
    void theReadoutCountsEachKindOfRowAndNamesTheKeptOnesNotLoadedWithoutReorderingThem() {
        ShipSpeeds speeds = new ShipSpeeds();
        UUID old = new UUID(0, 1);
        UUID newer = new UUID(0, 2);
        UUID station = new UUID(0, 3);
        UUID relay = new UUID(0, 4);
        java.util.Map<UUID, String> names = java.util.Map.of(old, "old", newer, "newer", station, "station", relay, "relay");
        speeds.seen(old, ORBIT);
        speeds.seen(newer, new ShipSpeeds.Speeds(3, 4, 0, 0, 0, 0, 1, 2, 3, 90));
        speeds.seen(station, ORBIT, true);
        speeds.seen(relay, ORBIT);
        speeds.keepPinned(relay);
        // The relay's ship has gone (its ticket with it); the others are there.
        speeds.endStep(Set.of(old, newer, station));
        List<String> lines = speeds.readout(100, names::get, 40);
        assertEquals("Remembered speeds: 4 rows; 2 evictable (past 4096, the one seen longest ago goes), 2 pinned: 1 a station's, 1 for good after a chunk"
                + " ticket; 3 of their ships loaded now", lines.get(0));
        assertEquals("Kept for good with no loaded ship: 1: relay", lines.get(1));
        assertEquals(List.of("old: evictable, loaded, at 100 200 300, comes back with 24.65 b/s, no time stamp",
                "newer: evictable, loaded, at 1 2 3, comes back with 5.00 b/s, taken 10 ticks ago",
                "station: pinned (a station's), loaded, at 100 200 300, comes back with 24.65 b/s, no time stamp",
                "relay: pinned for good (it had a chunk ticket), not loaded, at 100 200 300, comes back with 24.65 b/s, no time stamp"), lines.subList(2, 6));
        // Read again, the order (the next to go for room first) is as it was; asking for a row is what counts as seeing it.
        assertEquals(lines, speeds.readout(100, names::get, 40));
        speeds.remembered(old);
        assertTrue(speeds.readout(100, names::get, 40).get(2).startsWith("newer: "), "asking for a row did not count as seeing it");
        // Past the most it shows, the rest are counted.
        assertEquals("and 3 more rows", speeds.readout(100, names::get, 1).get(3));
    }
}
