package com.voidreclaimer.blackhole;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.serialization.JsonOps;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** The players who logged out aboard a vessel, and whether a black hole took it while they were away (n1129k-wake-lan-guests), as pure data. */
class CrewAwayTest {
    private static final UUID GUEST = UUID.fromString("00000000-0000-0000-0000-00000000000a");
    private static final UUID OTHER = UUID.fromString("00000000-0000-0000-0000-00000000000b");
    private static final UUID SHIP = UUID.fromString("00000000-0000-0000-0000-0000000000a1");
    private static final UUID BOAT = UUID.fromString("00000000-0000-0000-0000-0000000000a2");
    private static final ResourceKey<Level> SPACE = dimension("void_reclaimer", "deep_space");
    private static final CrewAway.Lost HOLE = new CrewAway.Lost(new Vec3(100.5, 64.5, -200.5), id("void_reclaimer", "medium"), 24.0, 480.0, 900L);
    private static final CrewAway.Lost LATER = new CrewAway.Lost(new Vec3(0.5, 0.5, 0.5), id("void_reclaimer", "small"), 8.0, 160.0, 1200L);

    private static ResourceLocation id(String namespace, String path) {
        return ResourceLocation.fromNamespaceAndPath(namespace, path);
    }

    private static ResourceKey<Level> dimension(String namespace, String path) {
        return ResourceKey.create(Registries.DIMENSION, id(namespace, path));
    }

    private static CrewAway.Aboard on(UUID vessel) {
        return CrewAway.Aboard.at(SPACE, vessel, Optional.of("Test vessel"), 600L);
    }

    @Test
    void aLineAboardIsWrittenAndTakesThePlaceOfAnEarlierOne() {
        CrewAway ledger = CrewAway.EMPTY.with(GUEST, on(BOAT)).with(GUEST, on(SHIP));
        assertEquals(Optional.of(on(SHIP)), ledger.of(GUEST));
        assertSame(ledger, ledger.with(GUEST, on(SHIP)), "the same line again changes nothing");
        assertEquals(Optional.empty(), ledger.of(OTHER));
    }

    @Test
    void aVesselLostMarksThoseAwayAndDropsTheCrewTakenWithIt() {
        CrewAway ledger = CrewAway.EMPTY.with(GUEST, on(SHIP)).with(OTHER, on(SHIP));
        CrewAway lost = ledger.lost(SPACE, SHIP, HOLE, Set.of(OTHER));
        assertEquals(Optional.of(HOLE), lost.of(GUEST).orElseThrow().lost());
        assertEquals(Optional.empty(), lost.of(OTHER), "a crew member taken with the vessel kept a line");
    }

    @Test
    void aVesselLostLeavesEveryoneElseAlone() {
        CrewAway ledger = CrewAway.EMPTY.with(GUEST, on(SHIP)).with(OTHER, on(BOAT));
        CrewAway lost = ledger.lost(SPACE, SHIP, HOLE, Set.of());
        assertEquals(Optional.empty(), lost.of(OTHER).orElseThrow().lost(), "a guest aboard another vessel was marked lost");
        assertSame(ledger, ledger.lost(SPACE, UUID.randomUUID(), HOLE, Set.of(GUEST)), "a vessel no one logged out aboard changes nothing");
        CrewAway elsewhere = CrewAway.EMPTY.with(GUEST, CrewAway.Aboard.at(dimension("void_reclaimer", "ruined_earth"), SHIP, Optional.empty(), 0L));
        assertSame(elsewhere, elsewhere.lost(SPACE, SHIP, HOLE, Set.of()), "the same vessel id in another level is not the same vessel");
    }

    @Test
    void aVesselIsLostOnceToWhatTookItFirst() {
        CrewAway lost = CrewAway.EMPTY.with(GUEST, on(SHIP)).lost(SPACE, SHIP, HOLE, Set.of());
        assertSame(lost, lost.lost(SPACE, SHIP, LATER, Set.of()));
        assertEquals(Optional.of(HOLE), lost.of(GUEST).orElseThrow().lost());
    }

    @Test
    void aVesselRemovedOtherwiseDropsOnlyTheLinesNotLost() {
        CrewAway ledger = CrewAway.EMPTY.with(GUEST, on(SHIP)).with(OTHER, on(BOAT)).lost(SPACE, BOAT, HOLE, Set.of());
        CrewAway removed = ledger.removedOtherwise(SPACE, SHIP);
        assertEquals(Optional.empty(), removed.of(GUEST));
        assertSame(ledger.removedOtherwise(SPACE, BOAT), ledger.removedOtherwise(SPACE, BOAT).removedOtherwise(SPACE, BOAT));
        assertEquals(ledger, ledger.removedOtherwise(SPACE, BOAT), "a line lost already was dropped by another removal of its vessel");
    }

    @Test
    void theLogoutRuleKeepsALostLineAndOneStillWaiting() {
        Optional<CrewAway.Aboard> lost = CrewAway.EMPTY.with(GUEST, on(SHIP)).lost(SPACE, SHIP, HOLE, Set.of()).of(GUEST);
        assertTrue(CrewAway.keepAtLogout(lost, false));
        assertTrue(CrewAway.keepAtLogout(Optional.of(on(SHIP)), true));
        assertFalse(CrewAway.keepAtLogout(Optional.of(on(SHIP)), false));
        assertFalse(CrewAway.keepAtLogout(Optional.empty(), true));
    }

    @Test
    void takingOneGuestsLineLeavesTheOthers() {
        CrewAway ledger = CrewAway.EMPTY.with(GUEST, on(SHIP)).with(OTHER, on(SHIP));
        CrewAway rest = ledger.without(GUEST);
        assertEquals(Optional.empty(), rest.of(GUEST));
        assertTrue(rest.of(OTHER).isPresent());
        assertSame(CrewAway.EMPTY, CrewAway.EMPTY.without(GUEST));
    }

    @Test
    void theLedgerIsSavedAndReadBack() {
        CrewAway ledger = CrewAway.EMPTY.with(GUEST, on(SHIP)).with(OTHER, CrewAway.Aboard.at(SPACE, BOAT, Optional.empty(), 0L))
                .lost(SPACE, SHIP, HOLE, Set.of());
        var json = CrewAway.CODEC.encodeStart(JsonOps.INSTANCE, ledger).getOrThrow();
        assertEquals(ledger, CrewAway.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow());
        CompoundTag nbt = (CompoundTag) CrewAway.CODEC.encodeStart(NbtOps.INSTANCE, ledger).getOrThrow();
        assertEquals(ledger, CrewAway.CODEC.parse(NbtOps.INSTANCE, nbt).getOrThrow());
        assertFalse(nbt.getCompound(OTHER.toString()).contains("lost"), "a line not lost wrote a lost field: " + nbt);
        assertFalse(nbt.getCompound(OTHER.toString()).contains("name"), "a line with no name wrote one: " + nbt);
        assertEquals(CrewAway.EMPTY, CrewAway.CODEC.parse(NbtOps.INSTANCE, new CompoundTag()).getOrThrow());
    }

    /**
     * A kind or a level from a mod or datapack that has gone is kept as its id (extensibility rule 9): the numbers the take needs are in
     * the line, and a bare kind id is ours.
     */
    @Test
    void aGoneKindOrLevelIsKeptAsItsId() {
        ResourceKey<Level> gone = dimension("gone_mod", "far_space");
        CrewAway.Lost odd = new CrewAway.Lost(Vec3.ZERO, id("gone_mod", "huge"), 90.0, 900.0, 5L);
        CrewAway ledger = CrewAway.EMPTY.with(GUEST, CrewAway.Aboard.at(gone, SHIP, Optional.empty(), 1L)).lost(gone, SHIP, odd, Set.of());
        CompoundTag nbt = (CompoundTag) CrewAway.CODEC.encodeStart(NbtOps.INSTANCE, ledger).getOrThrow();
        assertEquals(ledger, CrewAway.CODEC.parse(NbtOps.INSTANCE, nbt).getOrThrow());
        nbt.getCompound(GUEST.toString()).getCompound("lost").putString("kind", "medium");
        assertEquals(id("void_reclaimer", "medium"), CrewAway.CODEC.parse(NbtOps.INSTANCE, nbt).getOrThrow().of(GUEST).orElseThrow().lost().orElseThrow().kind());
    }

    /** A line's place in its vessel is saved and read back, and kept when the vessel is marked lost (rejoin-hull-place). */
    @Test
    void aLinesPlaceInItsVesselIsSavedAndKeptWhenLost() {
        var place = new com.voidreclaimer.ship.motion.RejoinPlace.Place(new Vec3(4.25, 66.0, -3.5), new Vec3(0.6, -0.8, 0.0));
        CrewAway ledger = CrewAway.EMPTY.with(GUEST, CrewAway.Aboard.at(SPACE, SHIP, Optional.empty(), 7L, Optional.of(place)));
        CompoundTag nbt = (CompoundTag) CrewAway.CODEC.encodeStart(NbtOps.INSTANCE, ledger).getOrThrow();
        assertEquals(ledger, CrewAway.CODEC.parse(NbtOps.INSTANCE, nbt).getOrThrow());
        assertEquals(Optional.of(place), ledger.lost(SPACE, SHIP, HOLE, Set.of()).of(GUEST).orElseThrow().place());
    }

    /** A line saved before a field was added reads, with that field's default. */
    @Test
    void aLineWithoutItsLaterFieldsReads() {
        CompoundTag line = new CompoundTag();
        line.putString("level", "void_reclaimer:deep_space");
        line.putString("vessel", SHIP.toString());
        CompoundTag nbt = new CompoundTag();
        nbt.put(GUEST.toString(), line);
        assertEquals(Optional.of(new CrewAway.Aboard(SPACE, SHIP, Optional.empty(), 0L, Optional.empty(), Optional.empty())),
                CrewAway.CODEC.parse(NbtOps.INSTANCE, nbt).getOrThrow().of(GUEST));
    }

    /**
     * The ledger is an attachment on the overworld: one that fails to read comes back empty and the next save writes it over, so a
     * player who is not a UUID or a line that is not a line costs that line alone. Read through NBT, as the game saves it.
     */
    @Test
    void oneBadLineCostsThatLineAndNotTheLedger() {
        CrewAway good = CrewAway.EMPTY.with(GUEST, on(SHIP)).lost(SPACE, SHIP, HOLE, Set.of()).with(OTHER, on(BOAT));
        CompoundTag nbt = (CompoundTag) CrewAway.CODEC.encodeStart(NbtOps.INSTANCE, good).getOrThrow();
        nbt.put("not-a-uuid", nbt.get(GUEST.toString()).copy());
        CompoundTag broken = new CompoundTag();
        broken.putString("level", "void_reclaimer:deep_space");
        nbt.put(UUID.randomUUID().toString(), broken);
        assertEquals(good, CrewAway.CODEC.parse(NbtOps.INSTANCE, nbt).getOrThrow());
    }

    @Test
    void theLedgerKeepsACopyOfWhatItWasGiven() {
        var lines = new java.util.HashMap<>(Map.of(GUEST, on(SHIP)));
        CrewAway ledger = new CrewAway(lines);
        lines.put(OTHER, on(BOAT));
        assertEquals(Optional.empty(), ledger.of(OTHER));
    }

    /**
     * A body flying in its ship's frame counts as aboard at a logout only within {@link CrewAway#HOVER_MARGIN} of its box, and never while
     * held to something else (carry-hovering-guest): a guest hovering 1.9 blocks off a deck counts, one 10 blocks off does not.
     */
    @Test
    void aBodyHoveringJustOffItsFramesShipCountsAsAboardAndOneFurtherOrHeldElsewhereDoesNot() {
        assertTrue(CrewAway.hovers(0.0, false), "a body inside its frame's box does not count");
        assertTrue(CrewAway.hovers(1.9, false), "a body hovering 1.9 blocks off the deck, as in the LAN look, does not count");
        assertTrue(CrewAway.hovers(CrewAway.HOVER_MARGIN, false), "a body at the margin does not count");
        assertFalse(CrewAway.hovers(CrewAway.HOVER_MARGIN + 0.01, false), "a body just past the margin counts");
        assertFalse(CrewAway.hovers(10.0, false), "a body 10 blocks off counts");
        assertFalse(CrewAway.hovers(1.0, true), "a body held to something else counts");
    }

    /**
     * A logout judges a hovering body by its client's last report only when that report moved it with the same frame and the server has
     * it where the report put it (rejoin-disarm): a body at rest, one in another frame or none, and one moved since by a teleport or a
     * carry are judged where the server has them.
     */
    @Test
    void aLogoutReadsTheClientsLastReportOnlyWhileItStillHoldsForTheSameMovingFrame() {
        UUID deck = UUID.randomUUID();
        Vec3 at = new Vec3(10.5, 64.0, -3.25);
        assertTrue(CrewAway.byLastReport(deck, true, at, deck, at), "the last report of a body flying with its deck was not read");
        assertTrue(CrewAway.byLastReport(deck, true, at, deck, at.add(0.0005, 0, 0)), "a thousandth of a block's rounding lost the last report");
        assertFalse(CrewAway.byLastReport(deck, false, at, deck, at), "the last report of a body at rest was read");
        assertFalse(CrewAway.byLastReport(UUID.randomUUID(), true, at, deck, at), "a report in another frame was read for this one");
        assertFalse(CrewAway.byLastReport(null, true, at, deck, at), "a report in no frame was read for this one");
        assertFalse(CrewAway.byLastReport(deck, true, at, deck, at.add(0, 0.01, 0)), "a report the server has moved the body from since was read");
    }

    @Test
    void aBodyAboardTakesItsReportedPlaceOnlyStandingFree() {
        assertTrue(CrewAway.placeByReport(true, false, false), "a guest standing free on the deck did not take their client's last reported place");
        assertFalse(CrewAway.placeByReport(false, false, false), "a guest with no report that counts took one");
        assertFalse(CrewAway.placeByReport(true, true, false), "a seated guest took the report over their seat");
        assertFalse(CrewAway.placeByReport(true, false, true), "a held guest took the report over their hold");
    }

    @Test
    void aReportThatCountsNamesTheFrameTheServerDropped() {
        UUID deck = UUID.randomUUID();
        Vec3 at = new Vec3(10.5, 64.0, -3.25);
        assertEquals(deck, CrewAway.reportedFrame(deck, true, at, at), "the frame a counting report named was not found");
        assertNull(CrewAway.reportedFrame(deck, false, at, at), "a report of a body at rest named its frame");
        assertNull(CrewAway.reportedFrame(null, true, at, at), "a report in no frame named one");
        assertNull(CrewAway.reportedFrame(deck, true, at, at.add(0, 0.01, 0)), "a report the server has moved the body from since named its frame");
    }

    @Test
    void theLogoutVerdictSaysAboardHoveringOrWhyNot() {
        assertEquals("A logout now writes them down aboard Deck: seated, standing, tracked or held on it", CrewAway.logoutVerdict("Deck", null, 0, false));
        assertEquals("A logout now writes no vessel: not aboard one, and flying in no ship's frame", CrewAway.logoutVerdict(null, null, 0, false));
        assertEquals("A logout now writes them down aboard Deck: hovering in its frame 1.9 blocks off its box (the margin is 3)",
                CrewAway.logoutVerdict(null, "Deck", 1.9, false));
        assertEquals("A logout now writes them down aboard Deck: hovering in its frame 3.0 blocks off its box (the margin is 3)",
                CrewAway.logoutVerdict(null, "Deck", 3.0, false));
        assertEquals("A logout now writes no vessel: flying in Deck's frame 3.1 blocks off its box, past the margin of 3",
                CrewAway.logoutVerdict(null, "Deck", 3.1, false));
        assertEquals("A logout now writes no vessel: flying in Deck's frame 1.0 blocks off its box, but held to something else",
                CrewAway.logoutVerdict(null, "Deck", 1.0, true));
    }

    @Test
    void aLineKeptForACrashIsOneOfAPlayerHereNeitherArmedNorLost() {
        CrewAway.Aboard line = CrewAway.Aboard.at(net.minecraft.world.level.Level.OVERWORLD, UUID.randomUUID(), Optional.empty(), 0);
        assertTrue(CrewAway.keptForACrash(line, true, false), "a line of a player here, written at a save, was not known for one");
        assertFalse(CrewAway.keptForACrash(line, false, false), "the line of a player away was dropped as their vessel was lost");
        assertFalse(CrewAway.keptForACrash(line, true, true), "the line an armed player came back with was dropped");
        CrewAway.Lost lost = new CrewAway.Lost(Vec3.ZERO, com.voidreclaimer.VoidReclaimer.id("stellar"), 1, 2, 3);
        assertFalse(CrewAway.keptForACrash(line.lostTo(lost), true, false), "a lost line, about to take its player, was dropped");
    }

    @Test
    void oneFirstBackIsPutBackOnlyOnALoadedVesselThatHasNotCarriedThem() {
        UUID vessel = UUID.randomUUID();
        var place = Optional.of(new com.voidreclaimer.ship.motion.RejoinPlace.Place(new Vec3(1, 2, 3), new Vec3(0, 0, 1)));
        CrewAway.Aboard hovering = CrewAway.Aboard.at(net.minecraft.world.level.Level.OVERWORLD, vessel, Optional.empty(), 0, place);
        assertTrue(CrewAway.putsBack(hovering, true, false, null), "a passenger whose vessel loaded after them was not put back");
        assertTrue(CrewAway.putsBack(hovering, true, false, UUID.randomUUID()), "another vessel's carry stood for this one's");
        assertFalse(CrewAway.putsBack(hovering, false, false, null), "a passenger was put back on a vessel that never loaded");
        assertFalse(CrewAway.putsBack(hovering, true, true, null), "one aboard by themselves was put back");
        assertFalse(CrewAway.putsBack(hovering, true, false, vessel), "one the catch-up carried was put back a second time");
        assertFalse(CrewAway.putsBack(CrewAway.Aboard.at(net.minecraft.world.level.Level.OVERWORLD, vessel, Optional.empty(), 0), true, false, null),
                "a seated or held one was put back");
    }
}
