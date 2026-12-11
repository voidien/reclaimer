package com.voidreclaimer.client.hud;

import com.voidreclaimer.Config;
import com.voidreclaimer.client.input.ClientTetherController;
import com.voidreclaimer.client.screen.Kit;
import com.voidreclaimer.tether.Tether;
import com.voidreclaimer.tether.TetherData;
import com.voidreclaimer.tether.TetherPhysics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import java.util.List;

/**
 * The tether's row in the warning band over the body's cluster at the bottom left ({@link BodyClusterLayer}; right of the hotbar until the
 * UI redo's band, 2026-12-11), flying or seated: its length, ▲ amber once taut ({@link #marked}), the recall hold, or the recall under way.
 * On a small GUI it shows a short form ("▲ 15/16 b", "RCL 40 b"), so it keeps one row there.
 */
public final class TetherHudLayer {
    private static final int COLOR_NORMAL = Kit.TEXT & 0xFFFFFF;
    private static final int COLOR_TAUT = Kit.CAUTION & 0xFFFFFF;
    /** The leash counts as taut from this fraction of its length. */
    private static final double TAUT_FRACTION = 0.9;

    private TetherHudLayer() {}

    static void piece(Player player, int room, List<HudPiece> out) {
        Vec3 anchor = Tether.anchorPoint(player);
        if (anchor == null) {
            return;
        }
        TetherData data = Tether.data(player);
        double distance = player.getBoundingBox().getCenter().distanceTo(anchor);
        Component[] forms;
        boolean taut = false;
        int hold = ClientTetherController.holdTicks();
        if (data.recalling()) {
            long far = Math.round(distance);
            forms = new Component[] {Component.translatable("hud.void_reclaimer.tether.recalling", far),
                    Component.translatable("hud.void_reclaimer.tether.recalling.short", far)};
        } else if (hold > 0) {
            boolean teleport = TetherPhysics.usesTeleport(distance, Config.RECALL_PULL_RANGE.get());
            int needed = teleport ? Tether.TELEPORT_HOLD_TICKS : Tether.PULL_HOLD_TICKS;
            int percent = Math.min(100, hold * 100 / needed);
            // Each key in full, so TranslationKeysTest sees it.
            forms = teleport ? new Component[] {Component.translatable("hud.void_reclaimer.tether.hold_teleport", percent),
                    Component.translatable("hud.void_reclaimer.tether.hold_teleport.short", percent)}
                    : new Component[] {Component.translatable("hud.void_reclaimer.tether.hold_recall", percent),
                    Component.translatable("hud.void_reclaimer.tether.hold_recall.short", percent)};
        } else if (data.clipped()) {
            double length = Config.TETHER_LENGTH.get();
            long far = Math.round(distance);
            long most = Math.round(length);
            forms = new Component[] {Component.translatable("hud.void_reclaimer.tether.length", far, most),
                    Component.translatable("hud.void_reclaimer.tether.length.short", far, most),
                    Component.translatable("hud.void_reclaimer.tether.length.tiny", far, most)};
            taut = taut(distance, length);
        } else {
            return;
        }
        boolean marked = taut;
        out.add(HudPiece.fitted(room, taut ? COLOR_TAUT : COLOR_NORMAL, false,
                java.util.Arrays.stream(forms).map(form -> marked(marked, form)).toArray(Component[]::new)));
    }

    /** The row's words, with the style guide's ▲ before them once the leash is taut, so the warning reads without its colour. */
    static Component marked(boolean taut, Component text) {
        return taut ? Component.literal("▲ ").append(text) : text;
    }

    /** Whether a clipped leash {@code distance} blocks out of {@code length} counts as taut: from {@link #TAUT_FRACTION} of it. */
    static boolean taut(double distance, double length) {
        return distance >= length * TAUT_FRACTION;
    }
}
