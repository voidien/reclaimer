package com.voidreclaimer.gametest;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GameTestHoldersTest {
    private static final String OURS = "com.voidreclaimer.gametest.cc.CCPeripheralGameTests";
    private static final String CC = "dan200/computercraft/api/peripheral/IComputerAccess";

    @Test
    void aClassOfOursThatNeedsComputerCraftIsLeftOutOnlyWithoutIt() {
        assertTrue(GameTestHolders.skips(OURS, CC, false), "CC absent");
        assertTrue(GameTestHolders.skips(OURS, CC.replace('/', '.'), false), "the name with dots");
        assertFalse(GameTestHolders.skips(OURS, CC, true), "with CC loaded a missing CC class is a real fault");
    }

    @Test
    void aClassAtTheRootOrInAnyAreaFolderIsOurs() {
        // The GameTests sit in area folders since gametest-move-cc (2026-12-04): the CC ones in gametest/cc/.
        assertTrue(GameTestHolders.skips("com.voidreclaimer.gametest.RootGameTests", CC, false), "a class at the root");
        assertTrue(GameTestHolders.skips("com.voidreclaimer.gametest.ships.held.DeepGameTests", CC, false), "a class two folders down");
        assertFalse(GameTestHolders.skips("com.voidreclaimer.gametestx.cc.Other", CC, false), "a package that only starts alike");
    }

    @Test
    void anyOtherMissingClassStaysFatal() {
        assertFalse(GameTestHolders.skips(OURS, "com/simibubi/create/Create", false), "another mod's class");
        assertFalse(GameTestHolders.skips(OURS, null, false), "no class named");
        assertFalse(GameTestHolders.skips("com.example.addon.AddonGameTests", CC, false), "another mod's holder");
        assertFalse(GameTestHolders.skips("com.voidreclaimer.gametestx.Other", CC, false), "a package that only starts alike");
    }
}
