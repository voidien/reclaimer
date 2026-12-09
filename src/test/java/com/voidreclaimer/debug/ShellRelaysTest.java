package com.voidreclaimer.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class ShellRelaysTest {
    @Test
    void aShellLeftRelayingSaysItsReach() {
        assertEquals("relays: yes, reach 256 blocks", ShellRelays.line(true, false, false, false, false, 256.0));
    }

    @Test
    void aShellLeftWithoutOneDoesNot() {
        assertEquals("relays: no (left without a Range Module, or without the power for one)", ShellRelays.line(false, false, false, false, false, 256.0));
    }

    @Test
    void aShellInUseGoneWreckedOrMissingDoesNot() {
        assertEquals("relays: no (left wearing a Range Module, but in use: the body relays, if it can)", ShellRelays.line(true, true, false, false, false, 256.0));
        assertEquals("relays: no (left wearing a Range Module, but gone)", ShellRelays.line(true, false, true, false, false, 256.0));
        assertEquals("relays: no (left wearing a Range Module, but wrecked)", ShellRelays.line(true, false, false, true, false, 256.0));
        assertEquals("relays: no (left wearing a Range Module, but missing: a link looked for it and did not find it)",
                ShellRelays.line(true, false, false, false, true, 256.0));
    }
}
