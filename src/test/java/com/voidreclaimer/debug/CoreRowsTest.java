package com.voidreclaimer.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.voidreclaimer.core.BackupCoreList;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.world.level.Level;
import org.junit.jupiter.api.Test;

class CoreRowsTest {
    private static final UUID PLAYER = new UUID(0, 1);
    private static final UUID CORE = new UUID(0, 2);
    private static final UUID OTHER = new UUID(0, 3);
    private static final BackupCoreList.Entry ROW = new BackupCoreList.Entry(GlobalPos.of(Level.OVERWORLD, new BlockPos(1, 2, 3)), "Home", 2, Optional.of(CORE));

    @Test
    void aRowWhoseCoreIsAsListedMatches() {
        assertEquals("really: matches the core there", CoreRows.verdict(ROW, PLAYER, CoreRows.Found.core(CORE, PLAYER, 2, "Home")));
    }

    @Test
    void aPlaceThatCannotBeReadSaysSo() {
        assertEquals("really: no such dimension on this server", CoreRows.verdict(ROW, PLAYER, CoreRows.Found.NO_LEVEL));
        assertEquals("really: not loaded, nothing to compare", CoreRows.verdict(ROW, PLAYER, CoreRows.Found.NOT_LOADED));
        assertEquals("really: NO Backup Core at that place", CoreRows.verdict(ROW, PLAYER, CoreRows.Found.NO_CORE));
    }

    @Test
    void eachDifferenceIsNamed() {
        assertEquals("really: DIFFERS: another core is there (id " + OTHER + ")", CoreRows.verdict(ROW, PLAYER, CoreRows.Found.core(OTHER, PLAYER, 2, "Home")));
        assertEquals("really: DIFFERS: the core is owned by " + OTHER, CoreRows.verdict(ROW, PLAYER, CoreRows.Found.core(CORE, OTHER, 2, "Home")));
        assertEquals("really: DIFFERS: the core has no owner", CoreRows.verdict(ROW, PLAYER, CoreRows.Found.core(CORE, null, 2, "Home")));
        assertEquals("really: DIFFERS: the core has 0 charges; the core is named \"Spare\"", CoreRows.verdict(ROW, PLAYER, CoreRows.Found.core(CORE, PLAYER, 0, "Spare")));
    }

    /** A row from before cores had ids names none: the core's own is shown, to tell a moved core from another. */
    @Test
    void aRowWithNoIdSaysTheCoresOwn() {
        BackupCoreList.Entry old = new BackupCoreList.Entry(ROW.pos(), "Home", 2);
        assertEquals("really: DIFFERS: the row has no id, the core's is " + CORE, CoreRows.verdict(old, PLAYER, CoreRows.Found.core(CORE, PLAYER, 2, "Home")));
    }
}
