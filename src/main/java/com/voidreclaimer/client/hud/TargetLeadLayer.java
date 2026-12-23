package com.voidreclaimer.client.hud;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.body.FlightStats;
import com.voidreclaimer.client.input.ClientPilotController;
import com.voidreclaimer.client.screen.Kit;
import com.voidreclaimer.flight.Handling;
import com.voidreclaimer.flight.ShipFrame;
import com.voidreclaimer.ship.Prograde;
import java.util.List;
import java.util.Locale;
import javax.annotation.Nullable;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;

/**
 * The lead marker (docs/design/ui.md, "HUD Link Mk II: navigation"): four corners where to bring the prograde ring to meet the target
 * contact ({@link ContactTarget}) at the speed you have, with the time that takes ({@link Lead}). For a body flying by itself against what
 * its drift is against ({@link DriftLayer}), and for the pilot at a Helm the vessel's way ({@link ProgradeLayer}). None while you hardly
 * move or the target can't be met.
 */
public final class TargetLeadLayer implements MarkSource {
    public static final ResourceLocation ID = VoidReclaimer.id("lead");

    private static final MarkLayer LAYER = new MarkLayer(new TargetLeadLayer());

    private TargetLeadLayer() {}

    public static void render(GuiGraphics graphics, DeltaTracker deltaTracker) {
        LAYER.render(graphics, deltaTracker);
    }

    /**
     * How the player steers themselves now: the way they go in blocks a second, against something going {@code frame} in the world, and the
     * push they have in blocks a second squared (0 when not known).
     */
    record Steering(Vec3 way, Vec3 frame, double push) {}

    /** How the local player steers, or null while something else carries them: a seat that is no Helm, a hold, the ground. */
    @Nullable
    static Steering steering(Minecraft mc, Player player) {
        if (mc.player != player) {
            return null;
        }
        Vector3d ship = ProgradeLayer.way(mc, mc.player, ClientPilotController.readout(), 1.0f);
        if (ship != null) {
            return new Steering(new Vec3(ship.x, ship.y, ship.z), Vec3.ZERO, ClientPilotController.readout().acceleration());
        }
        if (DriftLayer.carried(player)) {
            return null;
        }
        return new Steering(DriftLayer.drift(player), ShipFrame.speed(player).scale(FlightStats.TICKS_PER_SECOND),
                Handling.of(player).acceleration() * FlightStats.TICKS_PER_SECOND * FlightStats.TICKS_PER_SECOND);
    }

    @Override
    public boolean shown(Minecraft mc, Player player) {
        return player == mc.player && HudGate.drawsAr() && !mc.getDebugOverlay().showDebugScreen();
    }

    @Override
    public List<Mark> marks(Minecraft mc, Player player, Vec3 eyes, Font font) {
        ContactLayer.Seen target = ContactTarget.in(ContactLayer.seen(mc, player, eyes));
        Steering steering = target == null ? null : steering(mc, player);
        if (steering == null || steering.way().length() < Prograde.SHOWN_FROM) {
            return List.of();
        }
        Lead lead = Lead.of(target.at().subtract(eyes), target.velocity().subtract(steering.frame()), steering.way().length(), target.room(player));
        if (lead == null) {
            return List.of();
        }
        Component label = Component.translatable("hud.void_reclaimer.target.lead", String.format(Locale.ROOT, "%.0f", Math.ceil(lead.seconds())));
        return List.of(new Mark(eyes.add(lead.way()), MarkerShape.LEAD, Kit.TEXT, label, font.width(label), Mark.NO_OUTLINE, Kit.DIM));
    }

    /** Drawn where it points, over whatever is there: on a target that keeps still it stands round the target's own mark. */
    @Override
    public boolean apart() {
        return false;
    }
}
