package com.voidreclaimer.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.serialization.JsonOps;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.world.level.Level;
import org.junit.jupiter.api.Test;

class BackupCoreWaitingTest {
    private static BackupCoreList.Entry core(int x) {
        return new BackupCoreList.Entry(GlobalPos.of(Level.OVERWORLD, new BlockPos(x, 0, 0)), "Core " + x, 0, Optional.of(new UUID(0L, x)));
    }

    private static BackupCoreList full() {
        return BackupCoreList.EMPTY.with(core(1)).with(core(2)).with(core(3));
    }

    @Test
    void aCoreWaitsInLineOnceAndKeepsItsPlace() {
        BackupCoreList list = full().waiting(core(4)).waiting(core(5)).waiting(core(4));
        assertEquals(List.of(core(4), core(5)), list.waiting());
        assertTrue(list.isWaiting(core(4)));
    }

    @Test
    void aListedCoreIsNotPutInLine() {
        assertEquals(List.of(), full().waiting(core(2)).waiting());
    }

    @Test
    void joiningTheListLeavesTheLineAndRemovingLeavesBoth() {
        BackupCoreList list = full().waiting(core(4)).waiting(core(5)).without(core(1).pos());
        assertFalse(list.isFull());
        list = list.with(core(4));
        assertEquals(List.of(core(5)), list.waiting());
        assertTrue(list.has(core(4)));
        assertEquals(List.of(), list.without(core(5).pos()).waiting());
    }

    @Test
    void theLineIsSavedAndAnOldSaveHasNone() {
        BackupCoreList list = full().waiting(core(4));
        assertEquals(list, BackupCoreList.CODEC.parse(JsonOps.INSTANCE, BackupCoreList.CODEC.encodeStart(JsonOps.INSTANCE, list).getOrThrow()).getOrThrow());
        BackupCoreList old = new BackupCoreList(full().cores(), Optional.empty());
        assertEquals(List.of(), old.waiting());
    }
}
