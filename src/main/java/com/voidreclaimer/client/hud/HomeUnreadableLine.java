package com.voidreclaimer.client.hud;

import com.voidreclaimer.client.screen.Kit;
import com.voidreclaimer.registry.ModAttachments;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/**
 * The alert at the top of the stack at the top centre while the main body waiting in the link can't be read (the owner's answer on
 * row n1121b-lost-unreadable-home, 2026-12-03): "MAIN BODY CAN'T BE READ: NO WAKE UNTIL IT IS MENDED", amber. A body lost then goes
 * on in a new starter shell instead of home, and a wake is refused, so the player knows why and what it waits for. The server works
 * it out ({@code link.HomeReadout}); it shows only while linked.
 */
public final class HomeUnreadableLine {
    private HomeUnreadableLine() {}

    static void piece(Minecraft mc, int room, List<HudPiece> out) {
        if (mc.player != null && mc.player.getData(ModAttachments.HOME_UNREADABLE)
                && mc.player.getData(ModAttachments.HOME_DUST_CAPACITY) >= 0f) {
            out.add(HudPiece.centredIn(room, Component.translatable("hud.void_reclaimer.home_unreadable"), Kit.CAUTION));
        }
    }
}
