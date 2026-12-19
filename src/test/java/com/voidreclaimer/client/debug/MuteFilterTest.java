package com.voidreclaimer.client.debug;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.network.protocol.common.ServerboundKeepAlivePacket;
import net.minecraft.network.protocol.game.ServerboundChatCommandPacket;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerInputPacket;
import net.minecraft.network.protocol.game.ServerboundSwingPacket;
import net.minecraft.world.InteractionHand;
import org.junit.jupiter.api.Test;

class MuteFilterTest {
    @Test
    void aMutedClientKeepsItsConnectionAndCommandsButSendsNoMovesOrInput() {
        assertTrue(MuteFilter.passes(new ServerboundKeepAlivePacket(42L)));
        assertTrue(MuteFilter.passes(new ServerboundChatCommandPacket("vrclient mute off")));
        assertFalse(MuteFilter.passes(new ServerboundMovePlayerPacket.Pos(1, 2, 3, false)));
        assertFalse(MuteFilter.passes(new ServerboundMovePlayerPacket.StatusOnly(true)));
        assertFalse(MuteFilter.passes(new ServerboundPlayerInputPacket(0f, 1f, false, false)));
        assertFalse(MuteFilter.passes(new ServerboundSwingPacket(InteractionHand.MAIN_HAND)));
    }
}
