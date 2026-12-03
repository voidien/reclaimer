package com.voidreclaimer.client.hud;

import com.voidreclaimer.client.camera.OrbitCamera;
import com.voidreclaimer.client.input.ModKeyMappings;
import com.voidreclaimer.client.screen.Kit;
import java.util.List;
import net.minecraft.network.chat.Component;

/**
 * A dim "ORBIT: O to stop" at the top of the stack right of the hotbar while the orbit camera is on (i163), so a player who forgot it
 * knows why the mouse swings the camera and doesn't turn the body. At the top, so the lines below keep their places when it comes and
 * goes; just "ORBIT" where the room is short.
 */
public final class OrbitHudLine {
    private static final int COLOR = Kit.DIM & 0xFFFFFF;

    private OrbitHudLine() {}

    static void piece(int room, List<HudPiece> out) {
        if (OrbitCamera.isOn()) {
            Component key = Component.keybind(ModKeyMappings.ORBIT_CAMERA.getName());
            out.add(HudPiece.fitted(room, COLOR, false, Component.translatable("hud.void_reclaimer.orbit", key),
                    Component.translatable("hud.void_reclaimer.orbit.short")));
        }
    }
}
