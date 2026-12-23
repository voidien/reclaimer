package com.voidreclaimer.client.hud;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.body.FlightStats;
import com.voidreclaimer.space.hold.Holds;
import com.voidreclaimer.ship.Prograde;
import com.voidreclaimer.flight.ShipFrame;
import java.util.List;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;

/**
 * The HUD Link Mk II's drift marks (docs/design/ui.md, "HUD Link Mk II: navigation"): while the body flies by itself, where it drifts (the
 * prograde ring) and, straight opposite, the way to thrust to stop (the crossed ring). Against the same thing as the speed line: the
 * vessel whose frame holds the body, else the world. At a Helm the vessel's own mark shows instead ({@link ProgradeLayer}). Off the screen
 * a mark waits at the edge, dim, so one of the two is mostly there. Nothing under {@link Prograde#SHOWN_FROM}.
 */
public final class DriftLayer implements MarkSource {
    public static final ResourceLocation ID = VoidReclaimer.id("drift");

    private static final MarkLayer LAYER = new MarkLayer(new DriftLayer());

    DriftLayer() {}

    public static void render(GuiGraphics graphics, DeltaTracker deltaTracker) {
        LAYER.render(graphics, deltaTracker);
    }

    @Override
    public boolean shown(Minecraft mc, Player player) {
        return player == mc.player && showsFor(mc);
    }

    /** Whether the local player's drift shows now, as marks and as the line in the world ({@code client/render/DriftLineRenderer}). */
    public static boolean showsFor(Minecraft mc) {
        Player player = mc.player;
        return player != null && shown(HudGate.drawsAr(), mc.getDebugOverlay().showDebugScreen(),
                carried(player), drift(player).length());
    }

    /** Whether something else than the body's own flying moves {@code player}: a seat, the ground, a hold; or it is a spectator's. */
    static boolean carried(Player player) {
        return player.isPassenger() || player.isSpectator() || player.onGround() || Holds.isHeld(player);
    }

    /** Whether the marks show: a Link that draws AR, no debug screen over them, a body not {@code carried} or standing, fast enough to point. */
    static boolean shown(boolean drawsAr, boolean debugScreen, boolean carried, double blocksPerSecond) {
        return drawsAr && !debugScreen && !carried && blocksPerSecond >= Prograde.SHOWN_FROM;
    }

    /** The body's drift in blocks a second, against the vessel that frames it or the world: the speed line's, with its way. */
    public static Vec3 drift(Player player) {
        return drift(player.getDeltaMovement(), ShipFrame.speed(player));
    }

    /** The drift in blocks a second of a body going {@code perTick} in a frame going {@code framePerTick}, both blocks a tick. */
    static Vec3 drift(Vec3 perTick, Vec3 framePerTick) {
        return perTick.subtract(framePerTick).scale(FlightStats.TICKS_PER_SECOND);
    }

    @Override
    public List<Mark> marks(Minecraft mc, Player player, Vec3 eyes, Font font) {
        return marks(eyes, drift(player));
    }

    /** The two marks seen from {@code eyes} for a body drifting {@code drift}: where it goes, then the way to thrust to stop. */
    static List<Mark> marks(Vec3 eyes, Vec3 drift) {
        Vector3d way = new Vector3d(drift.x, drift.y, drift.z);
        return List.of(ProgradeLayer.mark(eyes, way, true), ProgradeLayer.mark(eyes, way, false));
    }

    /** Drawn where they point, over whatever is there, as the vessel's mark is. */
    @Override
    public boolean apart() {
        return false;
    }
}
