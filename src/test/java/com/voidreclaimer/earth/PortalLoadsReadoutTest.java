package com.voidreclaimer.earth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.debug.PortalLoadsReadout;
import java.util.List;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** What {@code debug portal loads} says of a {@link PortalLedger} from a crossing to its last save, and after a restart. */
class PortalLoadsReadoutTest {
    private static final UUID ID = UUID.fromString("0a1b2c3d-0000-0000-0000-000000000001");
    private static final String SPACE = "test:space", EARTH = "test:earth";

    private static PortalLedger crossed() {
        CompoundTag item = new CompoundTag();
        item.putString("id", "minecraft:cobblestone");
        item.putInt("count", 7);
        CompoundTag tag = new CompoundTag();
        tag.putString("id", "minecraft:item");
        tag.put("Item", item);
        PortalLedger ledger = new PortalLedger();
        PortalLedger.Row row = ledger.crosses(ID, 0, SPACE, EARTH, new Vec3(1, 2, 3), tag);
        ledger.seen(row, new Vec3(10.4, 20, -30), tag);
        return ledger;
    }

    private static List<String> lines(PortalLedger ledger) {
        return PortalLoadsReadout.lines(ledger.entries());
    }

    @Test
    void itNamesTheThingAndTheSavesItWaitsFor() {
        PortalLedger ledger = crossed();
        assertEquals(List.of("1 crossed and written down, 0 kept as a number only",
                "  0a1b2c3d-0000-0000-0000-000000000001 crossing 1: minecraft:item (7 minecraft:cobblestone), last noted at 10 20 -30, from test:space to test:earth; "
                        + "waits for 2 more saves of test:space and 2 more saves of test:earth"), lines(ledger));
        ledger.saved(SPACE);
        assertTrue(lines(ledger).get(1).endsWith("; waits for 1 more save of test:space and 2 more saves of test:earth"), lines(ledger).get(1));
        ledger.saved(SPACE);
        ledger.saved(EARTH);
        assertTrue(lines(ledger).get(1).endsWith("; waits for 1 more save of test:earth"), lines(ledger).get(1));
        ledger.saved(EARTH);
        assertEquals(1, lines(ledger).size());
        assertTrue(lines(ledger).getFirst().startsWith("Nothing is written down"), lines(ledger).getFirst());
    }

    @Test
    void oneThatEndedStillWaits() {
        PortalLedger ledger = crossed();
        ledger.ended(ledger.current(ID, 1, EARTH));
        assertEquals("  0a1b2c3d-0000-0000-0000-000000000001 crossing 1: ended since (picked up, killed or gone on), from test:space to test:earth; "
                + "waits for 2 more saves of test:space and 2 more saves of test:earth", lines(ledger).get(1));
    }

    @Test
    void afterARestartItIsLookedForAndThenOnlyANumber() {
        PortalLedger ledger = PortalLedger.load(crossed().save());
        assertTrue(lines(ledger).get(1).contains(", not found again yet (made 0 times), from test:space"), lines(ledger).get(1));
        assertTrue(lines(ledger).get(1).endsWith("2 more saves of test:earth once it is found"), lines(ledger).get(1));
        ledger.found(ledger.due().getFirst());
        assertEquals(List.of("0 crossed and written down, 1 kept as a number only",
                "  0a1b2c3d-0000-0000-0000-000000000001 crossing 1: a number only, from before the last start: it waits for no save and stays, to drop any old copy a chunk still holds"), lines(ledger));
    }

    /** What is read is a copy: nothing the reader does to it reaches the list that is saved. */
    @Test
    void readingItChangesNothing() {
        PortalLedger ledger = crossed();
        CompoundTag before = ledger.save().copy();
        ledger.entries().getFirst().tag().putString("id", "minecraft:pig");
        lines(ledger);
        assertEquals(before, ledger.save());
    }
}
