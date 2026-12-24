package com.voidreclaimer.ship.identity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

/** The register of vessels: who gets which number and name, and what outlasts a dock, a portal, a set-down and a save. */
class VesselRegisterTest {
    private static final UUID A = new UUID(1, 1);
    private static final UUID B = new UUID(2, 2);
    private static final UUID C = new UUID(3, 3);

    private static VesselRegister.Entry claim(VesselRegister register, UUID ship, int carried, String name, UUID... about) {
        return register.claim(ship, carried, name, Set.of(about)::contains, 48_000, number -> "Name " + number);
    }

    @Test
    void aNewVesselGetsTheNextNumberAndAName() {
        VesselRegister register = new VesselRegister();
        VesselRegister.Entry first = claim(register, A, 0, "");
        assertEquals("VR-0001", first.registry());
        assertEquals("Name 1", first.name());
        assertEquals(3, first.builtDay());
        assertEquals(2, claim(register, B, 0, "", A).number());
        assertSame(first, claim(register, A, 0, ""));
    }

    @Test
    void aVesselNamedAlreadyKeepsItsName() {
        assertEquals("Mine", claim(new VesselRegister(), A, 0, "Mine").name());
    }

    @Test
    void aVesselFromBeforeTheRegisterStaysUnnamed() {
        VesselRegister register = new VesselRegister();
        register.staysUnnamed(A);
        assertEquals("", claim(register, A, 0, "").name());
        assertEquals("Name 2", claim(register, B, 0, "").name());
    }

    @Test
    void theUnnamedThatAreGoneAreForgottenAndNoEntryIs() {
        VesselRegister register = new VesselRegister();
        register.staysUnnamed(A);
        register.staysUnnamed(B);
        register.claim(C, 0, "Wren", ship -> true, 0, number -> "");
        register.save(new net.minecraft.nbt.CompoundTag());
        register.forgetUnnamed(ship -> true);
        assertFalse(register.changed(), "none is gone, yet it is to be written");
        register.forgetUnnamed(A::equals);
        assertTrue(register.changed() && register.isFromBefore(A) && !register.isFromBefore(B), "only the one that is gone is forgotten");
        assertEquals("Wren", register.of(C).name(), "a vessel set down as blocks keeps its entry");
    }

    @Test
    void aVesselBackUnderAnotherIdKeepsItsNumberNameAndLog() {
        VesselRegister register = new VesselRegister();
        VesselRegister.Entry entry = claim(register, A, 0, "");
        register.moved(entry, 120);
        register.jumped(entry);
        register.crashed(entry);
        register.rename(entry, "Heron");
        VesselRegister.Entry back = claim(register, B, entry.number(), "");
        assertSame(entry, back);
        assertEquals("Heron", back.name());
        assertEquals(120, back.distance());
        assertSame(entry, register.of(B));
        assertEquals(null, register.of(A));
    }

    /** Named by another mod or a command, and docked or through a portal before its Helm looked again. */
    @Test
    void aNameGivenJustBeforeItCameBackIsKept() {
        VesselRegister register = new VesselRegister();
        VesselRegister.Entry entry = claim(register, A, 0, "");
        assertSame(entry, claim(register, B, entry.number(), "Crane"));
        assertEquals("Crane", entry.name());
    }

    @Test
    void aPieceWithASecondHelmGetsANumberOfItsOwn() {
        VesselRegister register = new VesselRegister();
        VesselRegister.Entry whole = claim(register, A, 0, "");
        VesselRegister.Entry piece = claim(register, B, whole.number(), "", A);
        assertNotSame(whole, piece);
        assertEquals(2, piece.number());
        assertSame(whole, register.of(A));
    }

    @Test
    void aNumberTheRegisterLostInACrashIsKept() {
        VesselRegister register = new VesselRegister();
        assertEquals(7, claim(register, A, 7, "Heron").number());
        assertEquals("Heron", register.of(A).name());
        assertEquals(3, claim(register, C, 3, "", A).number());
        assertEquals(8, claim(register, B, 0, "", A).number());
    }

    @Test
    void aSaveKeepsItAll() {
        VesselRegister register = new VesselRegister();
        VesselRegister.Entry entry = claim(register, A, 0, "Heron");
        register.moved(entry, 12.5);
        register.moved(entry, Double.NaN);
        register.moved(entry, -4);
        register.jumped(entry);
        register.crashed(entry);
        register.setQuiet(entry, true);
        claim(register, B, 0, "", A);
        register.staysUnnamed(C);
        assertTrue(register.changed());
        CompoundTag saved = register.save(new CompoundTag());
        assertFalse(register.changed());
        VesselRegister read = VesselRegister.load(saved);
        VesselRegister.Entry back = read.of(A);
        assertEquals("Heron", back.name());
        assertEquals(12.5, back.distance());
        assertEquals(1, back.jumps());
        assertEquals(1, back.crashes());
        assertEquals(48_000, back.built());
        assertTrue(back.quiet());
        assertFalse(read.of(B).quiet());
        assertEquals("", claim(read, C, 0, "", A, B).name());
        assertEquals(3, read.of(C).number());
    }

    @Test
    void aSaveThatCannotBeReadWholeIsReadAsFarAsItGoes() {
        CompoundTag bad = new CompoundTag();
        bad.putString("vessels", "nonsense");
        bad.putInt("next", -5);
        assertEquals(1, claim(VesselRegister.load(bad), A, 0, "").number());
    }

    /** The next number is past every one read, in whatever order they lie and whatever the save says is next. */
    @Test
    void aNumberReadIsNeverGivenAgain() {
        CompoundTag saved = new CompoundTag();
        net.minecraft.nbt.ListTag vessels = new net.minecraft.nbt.ListTag();
        for (int number : new int[] {9, 2}) {
            CompoundTag row = new CompoundTag();
            row.putInt("number", number);
            vessels.add(row);
        }
        saved.put("vessels", vessels);
        saved.putInt("next", 1);
        assertEquals(10, claim(VesselRegister.load(saved), A, 0, "").number());
    }

    @Test
    void aTransponderGivesOnlyANameThatIsOn() {
        VesselRegister register = new VesselRegister();
        VesselRegister.Entry entry = claim(register, A, 0, "Heron");
        assertTrue(register.takeCallsChanged());
        assertFalse(register.takeCallsChanged(), "said once");
        assertEquals(java.util.Map.of(A, "Heron"), register.calls());
        register.setQuiet(entry, true);
        assertTrue(register.takeCallsChanged());
        assertEquals(java.util.Map.of(), register.calls());
        register.setQuiet(entry, false);
        register.takeCallsChanged();
        register.rename(entry, "Wren");
        assertTrue(register.takeCallsChanged());
        assertEquals("Wren", register.calls().get(A));
        register.rename(entry, "");
        assertEquals(java.util.Map.of(), register.calls(), "one with no name gives none");
        register.takeCallsChanged();
        register.moved(entry, 5);
        assertFalse(register.takeCallsChanged(), "a flight alone sends nothing");
    }

    @Test
    void aNameIsCleaned() {
        assertEquals("aHeron 2", VesselRegister.clean("  \u00a7aHeron\n 2\t "));
        assertEquals(VesselRegister.NAME_LENGTH, VesselRegister.clean("x".repeat(500)).length());
        assertEquals("", VesselRegister.clean(null));
        // What marks a loose rock as one is no vessel's name, however it is put.
        assertEquals("towed_rock", VesselRegister.clean(" void_reclaimer:void_reclaimer: void_reclaimer:towed_rock"));
        assertEquals("towed_rock", VesselRegister.clean("void_\u00a7reclaimer:towed_rock"));
    }

    @Test
    void namesAreNotGivenTwice() {
        List<String> words = List.of("Magpie", "Heron", "Wren");
        Set<String> given = new java.util.HashSet<>();
        for (int number = 1; number <= 7; number++) {
            assertTrue(given.add(VesselNames.pick(number, words, given::contains)));
        }
        assertTrue(given.containsAll(List.of("Magpie", "Heron", "Wren", "Magpie 2", "Heron 2", "Wren 2")));
        assertTrue(given.stream().anyMatch(name -> name.endsWith(" 3")));
        assertEquals("", VesselNames.pick(1, List.of(), given::contains));
    }
}
