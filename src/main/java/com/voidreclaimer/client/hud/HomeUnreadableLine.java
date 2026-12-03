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
 *
 * <p>One row, never wrapped, and it takes the place of the ore the Ore Prospector follows while it shows ({@link TopCentreLayer}):
 * the stack at its tallest has no room for another row at 320 x 240 (HudSlotsTest). Too wide for the room, it says only "MAIN BODY
 * CAN'T BE READ", and is cut past that.
 */
public final class HomeUnreadableLine {
    private HomeUnreadableLine() {}

    /** Whether the alert shows: the ore line gives it its place. */
    static boolean shown(Minecraft mc) {
        return mc.player != null && mc.player.getData(ModAttachments.HOME_UNREADABLE) && mc.player.getData(ModAttachments.HOME_DUST_CAPACITY) >= 0f;
    }

    static void piece(Minecraft mc, int room, List<HudPiece> out) {
        if (shown(mc)) {
            Component full = Component.translatable("hud.void_reclaimer.home_unreadable");
            Component shortForm = Component.translatable("hud.void_reclaimer.home_unreadable.short");
            out.add(HudPiece.centred(mc.font.width(full) <= room ? full : shortForm, Kit.CAUTION));
        }
    }
}
