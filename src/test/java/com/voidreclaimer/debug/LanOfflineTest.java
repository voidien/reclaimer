package com.voidreclaimer.debug;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class LanOfflineTest {
    @Test
    void a_client_world_with_the_property_skips_the_account_check() {
        assertTrue(LanOffline.applies(false, true));
    }

    @Test
    void without_the_property_a_lan_game_checks_accounts_as_vanilla_does() {
        assertFalse(LanOffline.applies(false, false));
    }

    @Test
    void a_dedicated_server_is_never_touched_even_with_the_property() {
        assertFalse(LanOffline.applies(true, true));
    }
}
