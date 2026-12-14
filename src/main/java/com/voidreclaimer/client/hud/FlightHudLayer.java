package com.voidreclaimer.client.hud;

import com.voidreclaimer.client.screen.Kit;
import com.voidreclaimer.energy.Energy;
import com.voidreclaimer.flight.AfterburnerState;
import com.voidreclaimer.flight.FlightPhysics;
import com.voidreclaimer.api.body.FlightStats;
import com.voidreclaimer.flight.Handling;
import com.voidreclaimer.flight.ShipFrame;
import com.voidreclaimer.flight.ThrusterFlight;
import com.voidreclaimer.client.input.ModKeyMappings;
import com.voidreclaimer.space.hold.Holds;
import com.voidreclaimer.registry.ModAttachments;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import java.util.List;

/**
 * The flight readout. Drawn here: the nose marker of a big body and the falling warning of a walking Mech. The speed and dampener lines go
 * to the body's cluster at the bottom left ({@link BodyClusterLayer}) while thrusters are active.
 */
public final class FlightHudLayer {
    private static final int COLOR_NORMAL = Kit.TEXT & 0xFFFFFF;
    private static final int COLOR_DIM = Kit.DIM & 0xFFFFFF;
    private static final int COLOR_WARNING = Kit.CRITICAL & 0xFFFFFF;
    /** Degrees between view and nose below which the marker would only sit on the crosshair. */
    private static final double NOSE_SHOWN_FROM = 1.5;
    private static final int NOSE_SIZE = 4;
    private static final int NOSE_MARGIN = 12;
    /** Blocks a tick: a ship going slower than this is not worth a word on the HUD. */
    private static final double SHIP_UNDER_WAY = 0.01;

    private FlightHudLayer() {}

    /**
     * Which status line the flight readout shows, as its lang key under {@code hud.void_reclaimer.}: thrusters offline; no thrusters (a body
     * with no thrust at all, such as a Mech fresh from its torso, before its shins or feet carry a thruster module); in a gravity field
     * ({@code weighed}) with the dampener off, falling, but not while resting on the ground, where it is only off; too heavy to lift;
     * falling fast off the ground; hovering; else the dampener's state. Pure, for the unit test.
     */
    static String statusKey(boolean powered, boolean thrust, boolean weighed, boolean dampener, boolean tooHeavy, boolean onGround, boolean falling) {
        if (!powered) {
            return "thrusters_offline";
        }
        if (!thrust) {
            return "no_thrusters";
        }
        if (weighed && !dampener && !onGround) {
            return "falling";
        }
        if (weighed && tooHeavy) {
            return "too_heavy";
        }
        if (weighed && !onGround && falling) {
            return "falling_fast";
        }
        if (weighed && dampener) {
            return "hover";
        }
        return dampener ? "dampener_on" : "dampener_off";
    }

    /**
     * Whether the standing "THRUSTERS OFF" word shows (the owner's answer of 2026-11-25, row n1125c-space-no-lift): the switch is off on a body
     * that would fly by itself, so not for a spectator, a rider (at a Helm X is another key) or a creative player without creative thrusters.
     * Pure, for the unit test.
     */
    static boolean offWordShown(boolean switchedOff, boolean spectator, boolean passenger, boolean creativeWithoutThrusters) {
        return switchedOff && !spectator && !passenger && !creativeWithoutThrusters;
    }

    /**
     * Whether the standing "LOW POWER" word shows (the owner's answer of 2026-11-25, row n1125b-stranded-dark-side): the body has run out of
     * power, so it has no thrust whatever the switch says, and the cells beside the word are empty. Not for a rider, who has none to lose;
     * a creative or spectator player is never short of power ({@link Energy#canPowerSystems}). Pure, for the unit test.
     */
    static boolean lowPowerWordShown(boolean canPowerSystems, boolean passenger) {
        return !canPowerSystems && !passenger;
    }

    /**
     * The word that says thrust is gone and what brings it back, the warning band's lowest row: red, in its three forms. A body held by a rock
     * or a vessel has no speed line, which is how the replay's Mech spent sixteen minutes on a rock's night side with nothing to say why.
     */
    private static HudPiece lowPowerPiece(int room) {
        return HudPiece.fitted(room, COLOR_WARNING, false, Component.translatable("hud.void_reclaimer.low_power"),
                Component.translatable("hud.void_reclaimer.low_power.mid"), Component.translatable("hud.void_reclaimer.low_power.short"));
    }

    /**
     * The word the warning band shows while the thrusters are off, with the key that turns them on, in capitals like the rest
     * of the line; dim for a body held on purpose (a Mech on its boots keeps them off), red otherwise, since Space then does not lift it.
     */
    private static HudPiece offPiece(Player player, int room) {
        String key = ModKeyMappings.TOGGLE_THRUSTERS.getTranslatedKeyMessage().getString().toUpperCase(java.util.Locale.ROOT);
        return HudPiece.fitted(room, Holds.isHeld(player) ? COLOR_DIM : COLOR_WARNING, false,
                Component.translatable("hud.void_reclaimer.thrusters_off", key), Component.translatable("hud.void_reclaimer.thrusters_off.mid", key),
                Component.translatable("hud.void_reclaimer.thrusters_off.short"));
    }

    /** Where a big body's nose points while it catches up with the view: that is where thrust goes, and the crosshair is not. */
    private static void renderNose(GuiGraphics graphics, Minecraft mc, Player player, float partialTick) {
        com.voidreclaimer.body.BodyHeading heading = com.voidreclaimer.body.BodyTurning.at(player, partialTick);
        if (heading == null || Math.hypot(net.minecraft.util.Mth.wrapDegrees(player.getYRot() - heading.yaw()), player.getXRot() - heading.pitch()) < NOSE_SHOWN_FROM) {
            return;
        }
        var nose = com.voidreclaimer.body.BodyBoxes.turn(heading.yaw(), heading.pitch()).transform(new org.joml.Vector3d(0.0, 0.0, -1.0));
        var point = com.voidreclaimer.client.hud.ScreenProjection.project(mc.gameRenderer.getMainCamera(), new net.minecraft.world.phys.Vec3(nose.x, nose.y, nose.z),
                HudFov.current(), graphics.guiWidth(), graphics.guiHeight(), NOSE_MARGIN, NOSE_MARGIN);
        int color = 0xFF000000 | COLOR_NORMAL;
        graphics.fill(point.x() - NOSE_SIZE, point.y() - NOSE_SIZE, point.x() + NOSE_SIZE + 1, point.y() - NOSE_SIZE + 1, color);
        graphics.fill(point.x() - NOSE_SIZE, point.y() + NOSE_SIZE, point.x() + NOSE_SIZE + 1, point.y() + NOSE_SIZE + 1, color);
        graphics.fill(point.x() - NOSE_SIZE, point.y() - NOSE_SIZE, point.x() - NOSE_SIZE + 1, point.y() + NOSE_SIZE, color);
        graphics.fill(point.x() + NOSE_SIZE, point.y() - NOSE_SIZE, point.x() + NOSE_SIZE + 1, point.y() + NOSE_SIZE, color);
    }

    /** The speed, and what it is measured from when that is a ship under way. */
    private static Component speedLine(double speed, Player player) {
        String shown = String.format("%.1f", speed);
        var ship = ShipFrame.speed(player).lengthSqr() < SHIP_UNDER_WAY * SHIP_UNDER_WAY ? null : ShipFrame.ship(player);
        if (ship == null) {
            return Component.translatable("hud.void_reclaimer.speed", shown);
        }
        String name = ship.getName();
        return name == null || name.isBlank() ? Component.translatable("hud.void_reclaimer.speed_to_ship", shown)
                : Component.translatable("hud.void_reclaimer.speed_to", shown, name);
    }

    public static void render(GuiGraphics graphics, DeltaTracker deltaTracker) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || !(mc.getCameraEntity() instanceof Player player)) {
            return;
        }
        if (!ThrusterFlight.isActive(player)) {
            // A walking Mech's fall warning has a layer of its own, FallingLayer.
            return;
        }
        renderNose(graphics, mc, player, deltaTracker.getGameTimeDeltaPartialTick(true));
    }

    /**
     * Which standing word the warning band shows for a body not flying under its own thrust, as its lang key under
     * {@code hud.void_reclaimer.}: "low_power" with no power ({@link #lowPowerWordShown}), else "thrusters_off" with the switch off
     * ({@link #offWordShown}), else none ({@code null}); none at all while the thrusters are active, whose readout says it in the body's
     * cluster ("THRUSTERS OFFLINE"). Pure, for the unit test.
     */
    static String bandWordKey(boolean active, boolean canPowerSystems, boolean passenger, boolean switchedOff, boolean spectator,
            boolean creativeWithoutThrusters) {
        if (active) {
            return null;
        }
        if (lowPowerWordShown(canPowerSystems, passenger)) {
            return "low_power";
        }
        return offWordShown(switchedOff, spectator, passenger, creativeWithoutThrusters) ? "thrusters_off" : null;
    }

    /**
     * The warning band's row for the flight (the UI redo, {@code band-low-power}, 2026-12-11; it stood in the body's cluster, in the
     * speed line's place, before): "LOW POWER" or "THRUSTERS OFF" ({@link #bandWordKey}), or nothing. A line wider than {@code room} shows
     * its short form.
     */
    static void bandPieces(Player player, int room, List<HudPiece> out) {
        String key = bandWordKey(ThrusterFlight.isActive(player), Energy.canPowerSystems(player), player.isPassenger(),
                ThrusterFlight.switchedOff(player), player.isSpectator(),
                player.isCreative() && !player.getData(ModAttachments.FLIGHT_SETTINGS).creativeThrusters());
        if ("low_power".equals(key)) {
            out.add(lowPowerPiece(room));
        } else if ("thrusters_off".equals(key)) {
            out.add(offPiece(player, room));
        }
    }

    /**
     * The readout's lines for the body's cluster, lowest first: the dampener or a warning, the speed, and the afterburner while it is warm;
     * nothing while the thrusters are off (the warning band says why, {@link #bandPieces}). A line wider than {@code room} shows its short
     * form, or wraps.
     */
    /**
     * The frame the dampener's line names: deep space's or the world's ("NO VESSEL") without a vessel's frame, else the vessel's name in capitals, or a
     * fallback word for a vessel with no name, and another for a loose rock (a towed one or a piece). Pure.
     */
    static Component frameWord(boolean vessel, @javax.annotation.Nullable String name) {
        if (!vessel) {
            return Component.translatable("hud.void_reclaimer.dampener_frame.space");
        }
        if (!com.voidreclaimer.flight.DampenerPick.pickable(name)) {
            // A loose rock the body is framed by on its own (Sable counts it on one): a plain word, not the rock's id.
            return Component.translatable("hud.void_reclaimer.dampener_frame.rock");
        }
        return name == null || name.isBlank() ? Component.translatable("hud.void_reclaimer.dampener_frame.vessel")
                : Component.literal(name.toUpperCase(java.util.Locale.ROOT));
    }

    static void pieces(Player player, int room, List<HudPiece> out) {
        if (!ThrusterFlight.isActive(player)) {
            return;
        }
        double weight = ThrusterFlight.weight(player);
        double acceleration = Handling.of(player).acceleration();
        String statusLine = statusKey(Energy.canPowerSystems(player), acceleration > 0.0, weight > 0.0,
                player.getData(ModAttachments.FLIGHT_SETTINGS).dampener(), weight > 0.0 && acceleration < weight, player.onGround(),
                FlightPhysics.falling(player.getDeltaMovement().y));
        Component status;
        Component shortStatus = null;
        int color = COLOR_WARNING;
        // Each key in full, so TranslationKeysTest sees it.
        switch (statusLine) {
            case "thrusters_offline" -> {
                status = Component.translatable("hud.void_reclaimer.thrusters_offline");
                shortStatus = Component.translatable("hud.void_reclaimer.thrusters_offline.short");
            }
            case "no_thrusters" -> {
                status = Component.translatable("hud.void_reclaimer.no_thrusters");
                shortStatus = Component.translatable("hud.void_reclaimer.no_thrusters.short");
            }
            case "falling" -> {
                status = Component.translatable("hud.void_reclaimer.falling");
                shortStatus = Component.translatable("hud.void_reclaimer.falling.short");
            }
            case "too_heavy" -> status = Component.translatable("hud.void_reclaimer.too_heavy");
            case "falling_fast" -> status = Component.translatable("hud.void_reclaimer.falling_fast");
            case "hover" -> {
                status = Component.translatable("hud.void_reclaimer.hover");
                color = COLOR_NORMAL;
            }
            case "dampener_on" -> {
                // The frame the dampener holds the body in: the vessel's (picked with Ctrl+Z or last boarded) or deep space's.
                dev.ryanhcode.sable.sublevel.SubLevel frame = ShipFrame.ship(player);
                status = Component.translatable("hud.void_reclaimer.dampener_frame", frameWord(frame != null, frame == null ? null : frame.getName()));
                shortStatus = Component.translatable("hud.void_reclaimer.dampener_on.short");
                color = COLOR_NORMAL;
            }
            default -> {
                status = Component.translatable("hud.void_reclaimer.dampener_off");
                shortStatus = Component.translatable("hud.void_reclaimer.dampener_off.short");
                color = COLOR_DIM;
            }
        }
        // Before the HUD Link only a warning shows (HudGate): no power, no thrusters, falling or too heavy; the readouts wait.
        boolean readouts = HudGate.shows(HudGate.FLIGHT_LINES);
        if (readouts || HudGate.shows(HudGate.FLIGHT_WARNING) && color == COLOR_WARNING) {
            out.add(shortStatus == null ? HudPiece.fitted(room, color, false, status) : HudPiece.fitted(room, color, false, status, shortStatus));
        }
        if (!readouts) {
            return;
        }

        double speed = player.getDeltaMovement().subtract(ShipFrame.speed(player)).length() * FlightStats.TICKS_PER_SECOND;
        out.add(HudPiece.fitted(room, COLOR_NORMAL, false, speedLine(speed, player)));

        // Above the speed, while the speed limit near vessels holds the body (n1213a-q-interior-speed): the speed it stops at.
        if (com.voidreclaimer.flight.InteriorSpeedLimit.holding(player)) {
            String limit = String.format(java.util.Locale.ROOT, "%.1f", com.voidreclaimer.Config.INTERIOR_SPEED_LIMIT.get());
            out.add(HudPiece.fitted(room, COLOR_NORMAL, false, Component.translatable("hud.void_reclaimer.speed_limit", limit),
                    Component.translatable("hud.void_reclaimer.speed_limit.short", limit)));
        }

        // Above the speed: how much burn is left, or how far it has to cool.
        AfterburnerState burner = player.getData(ModAttachments.AFTERBURNER);
        if (burner.heat() > 0f) {
            int percent = Math.round(burner.heat() * 100f);
            String key = burner.overheated() ? "hud.void_reclaimer.afterburner_cooling" : "hud.void_reclaimer.afterburner";
            int shown = burner.overheated() ? percent : 100 - percent;
            out.add(HudPiece.fitted(room, burner.overheated() ? COLOR_WARNING : COLOR_NORMAL, false, Component.translatable(key, shown),
                    Component.translatable(key + ".short", shown)));
        }
    }
}
