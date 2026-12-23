package com.voidreclaimer.earth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** The list of what crossed the portal aboard a ship: nothing twice and nothing lost, whatever a crash leaves of the two levels' saves. */
class PortalLedgerTest {
    private static final String SPACE = "void_reclaimer:deep_space";
    private static final String EARTH = "void_reclaimer:ruined_earth";
    private static final UUID ID = new UUID(1, 2);
    private static final Vec3 AT = new Vec3(1.5, 90, -7);

    private static CompoundTag thing(int count) {
        CompoundTag tag = new CompoundTag();
        tag.putInt("count", count);
        return tag;
    }

    private static PortalLedger crossed() {
        PortalLedger ledger = new PortalLedger();
        PortalLedger.Row row = ledger.crosses(ID, 0, SPACE, EARTH, AT, thing(3));
        ledger.seen(row, AT, thing(3));
        return ledger;
    }

    @Test
    void theOldCopyIsOldAndTheNewOneIsNot() {
        PortalLedger ledger = crossed();
        assertTrue(ledger.isOld(ID, 0));
        assertFalse(ledger.isOld(ID, 1));
        assertFalse(ledger.isOld(new UUID(3, 4), 0));
        assertNotNull(ledger.current(ID, 1, EARTH));
        assertNull(ledger.current(ID, 1, SPACE), "the copy that goes is not the one the row is about");
    }

    @Test
    void theWayBackIsANewCrossing() {
        PortalLedger ledger = crossed();
        assertEquals(2, ledger.crosses(ID, 1, EARTH, SPACE, AT, thing(3)).number);
        assertTrue(ledger.isOld(ID, 1));
        // The list may have let the row go since: the thing knows its own number.
        assertEquals(6, new PortalLedger().crosses(ID, 5, EARTH, SPACE, AT, thing(3)).number);
    }

    @Test
    void aRowGoesOnlyAtTheSecondSaveOfBothLevels() {
        PortalLedger ledger = crossed();
        assertFalse(ledger.saved(SPACE));
        assertFalse(ledger.saved(EARTH), "one save may have left its chunk out");
        assertFalse(ledger.saved(SPACE));
        assertTrue(ledger.isOld(ID, 0));
        assertTrue(ledger.saved(EARTH));
        assertTrue(ledger.isEmpty());
        PortalLedger other = crossed();
        both(other);
        assertFalse(other.saved(EARTH), "the level it left may still hold the old copy on the disk");
        assertTrue(other.isOld(ID, 0));
        assertTrue(other.saved(SPACE));
        assertTrue(other.isEmpty());
    }

    /** One save of every level. */
    private static void both(PortalLedger ledger) {
        ledger.saved(SPACE);
        ledger.saved(EARTH);
    }

    @Test
    void aThingTheLevelHasNotTakenIsNotTakenForSaved() {
        PortalLedger ledger = new PortalLedger();
        ledger.crosses(ID, 0, SPACE, EARTH, AT, thing(3));
        both(ledger);
        both(ledger);
        assertEquals(1, ledger.due().size());
    }

    @Test
    void afterACrashTheThingIsLookedForWithAllItHad() {
        PortalLedger read = PortalLedger.load(crossed().save());
        assertEquals(1, read.due().size());
        PortalLedger.Row row = read.due().get(0);
        assertEquals(AT, row.at);
        assertEquals(EARTH, row.to);
        assertEquals(thing(3), row.tag);
        assertTrue(read.isOld(ID, 0));
    }

    @Test
    void whatEndedIsNotMadeAgainButItsOldCopyIsStillDropped() {
        PortalLedger ledger = crossed();
        ledger.ended(ledger.current(ID, 1, EARTH));
        PortalLedger read = PortalLedger.load(ledger.save());
        assertTrue(read.due().isEmpty());
        assertTrue(read.isOld(ID, 0));
    }

    @Test
    void afterACrashTheNumberIsKeptForGood() {
        PortalLedger read = PortalLedger.load(crossed().save());
        read.found(read.due().get(0));
        assertTrue(read.living().isEmpty());
        both(read);
        both(read);
        assertTrue(PortalLedger.load(read.save()).isOld(ID, 0), "an old copy may lie in a chunk no one has loaded yet");
    }

    @Test
    void oneMadeAgainIsKeptWholeUntilBothLevelsAreSaved() {
        PortalLedger read = PortalLedger.load(crossed().save());
        PortalLedger.Row row = read.due().get(0);
        row.number++;
        read.seen(row, AT, thing(3));
        assertEquals(1, PortalLedger.load(read.save()).due().size());
        both(read);
        both(read);
        PortalLedger later = PortalLedger.load(read.save());
        assertTrue(later.due().isEmpty());
        assertTrue(later.isOld(ID, 1), "the one that was taken for lost may turn up");
    }

    @Test
    void aThingTheLevelRefusesIsNotTriedForEver() {
        PortalLedger ledger = new PortalLedger();
        PortalLedger.Row row = ledger.crosses(ID, 0, SPACE, EARTH, AT, thing(3));
        row.tries = PortalLedger.MOST_TRIES;
        assertTrue(ledger.due().isEmpty());
        assertEquals(1, PortalLedger.load(ledger.save()).due().size(), "the next session tries again");
    }

    @Test
    void onlyTheOldestBareNumbersAreLetGo() {
        PortalLedger ledger = new PortalLedger();
        for (int i = 0; i < PortalLedger.MOST_GUARDS + 2; i++) {
            ledger.ended(ledger.crosses(new UUID(9, i), 0, SPACE, EARTH, AT, thing(1)));
        }
        PortalLedger read = PortalLedger.load(PortalLedger.load(ledger.save()).save());
        assertFalse(read.isOld(new UUID(9, 1), 0));
        assertTrue(read.isOld(new UUID(9, 2), 0));
        assertTrue(read.isOld(new UUID(9, PortalLedger.MOST_GUARDS + 1), 0));
    }
}
