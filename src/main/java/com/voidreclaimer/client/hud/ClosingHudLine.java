package com.voidreclaimer.client.hud;

import com.voidreclaimer.network.ClosingWarningPayload;
import com.voidreclaimer.ship.ClosingMath;
import java.util.List;
import java.util.Locale;
import net.minecraft.network.chat.Component;

/**
 * The collision warning's row in the warning band (crash damage PR 4b, the owner's answer of 2026-12-18; {@link BodyClusterLayer}): while
 * the vessel the player is aboard will hit something it breaks ({@link ClientClosing#current()}), "IMPACT 4.2 s · WILL BREAK" (short
 * "IMPACT 4.2 s", and "HIT 4.2" on the smallest GUI, where the mark and the unit do not both fit), amber with a ▲ from 10 seconds, red with a ■ under {@link ClosingMath#ALARM_SECONDS}, as the alarm sounds. Flying or
 * seated, behind the HUD Link ({@link HudGate}, {@link #LINE}); the alarm is for everyone aboard, Link or not. It never blinks. A body
 * flying by itself with a HUD Link Mk II has the same row from {@link BodyClosing}: "IMPACT 4.2 s · BRAKE", amber, then red when it is now or
 * never.
 */
public final class ClosingHudLine {
    /** The line's key in {@link HudGate#LINES}: it waits for the HUD Link. */
    public static final String LINE = "bottom_left/band_closing";

    private ClosingHudLine() {}

    /** The row's level at {@code seconds} to impact: {@link GForceWarning#CRITICAL} while the alarm sounds, else {@code CAUTION}. */
    static int level(double seconds) {
        return ClosingMath.alarms(seconds) ? GForceWarning.CRITICAL : GForceWarning.CAUTION;
    }

    /** The seconds as the row shows them, with one decimal. */
    static String seconds(double seconds) {
        return String.format(Locale.ROOT, "%.1f", Math.max(0.0, seconds));
    }

    /** The row's forms, longest first, each with its ▲ or ■. */
    static Component[] forms(double seconds) {
        return forms(seconds, level(seconds), false);
    }

    /** The row's forms at {@code level}: a vessel's says the hit will break it, a {@code body}'s to brake. */
    static Component[] forms(double seconds, int level, boolean body) {
        String shown = seconds(seconds);
        return new Component[] {GForceHudLine.marked(level, body ? Component.translatable("hud.void_reclaimer.closing.body", shown)
                        : Component.translatable("hud.void_reclaimer.closing", shown)),
                GForceHudLine.marked(level, Component.translatable("hud.void_reclaimer.closing.short", shown)),
                GForceHudLine.marked(level, Component.translatable("hud.void_reclaimer.closing.tiny", shown))};
    }

    static void piece(int room, List<HudPiece> out) {
        ClosingWarningPayload warning = ClientClosing.current();
        if (!HudGate.shows(LINE)) {
            return;
        }
        if (!warning.warns()) {
            BodyClosing.Warning body = BodyClosing.current();
            if (body != null) {
                int level = body.critical() ? GForceWarning.CRITICAL : GForceWarning.CAUTION;
                out.add(HudPiece.fitted(room, GForceHudLine.colour(level), false, forms(body.seconds(), level, true)));
            }
            return;
        }
        out.add(HudPiece.fitted(room, GForceHudLine.colour(level(warning.seconds())), false, forms(warning.seconds())));
    }
}
