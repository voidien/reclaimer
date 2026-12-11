package com.voidreclaimer.client.hud;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.client.screen.Kit;
import com.voidreclaimer.space.OrbitPlot;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * The Orbital Computer's burn hint (docs/design/plans.md, "The Orbital Computer", PR (5); the owner's answer {@code n1211b-orb-help}): a mark
 * on the screen, or at its edge, the way to point the thrust to make the orbit a circle ({@code OrbitPlot.Burn.change}), labelled with the
 * speed to add and how long a burn at the body's thrust takes. Shown while {@link ClientOrbit} reads an orbit that is not a circle already
 * ({@link OrbitalComputerLines#CIRCLE_WITHIN}). Drawn by {@link MarkLayer}.
 */
public final class OrbitBurnLayer implements MarkSource {
    public static final ResourceLocation ID = VoidReclaimer.id("orbit_burn");
    static final int COLOR = Kit.CYAN;
    private static final MarkLayer LAYER = new MarkLayer(new OrbitBurnLayer());

    private OrbitBurnLayer() {}

    public static void render(GuiGraphics graphics, DeltaTracker deltaTracker) {
        LAYER.render(graphics, deltaTracker);
    }

    @Override
    public List<Mark> marks(Minecraft mc, Player player, Vec3 eyes, Font font) {
        ClientOrbit.Reading reading = ClientOrbit.get(player);
        Vec3 way = reading == null ? null : way(reading.readout().burn());
        if (way == null) {
            return List.of();
        }
        Component label = label(reading.readout().burn(), reading.burnTime());
        return List.of(new Mark(eyes.add(way), MarkerShape.BURN, COLOR, label, font.width(label)));
    }

    /** The way to point, a unit vector in world axes, or none while the orbit is a circle already. */
    @Nullable
    static Vec3 way(OrbitPlot.Burn burn) {
        return burn.size() < OrbitalComputerLines.CIRCLE_WITHIN ? null : burn.change().normalize();
    }

    /**
     * "BURN 2.1 b/s, 3 s", or without the time when the body has no thrust to give one or the time is not given ({@code timed} false: a
     * ridden vessel's, {@link ClientOrbit.Reading#burnTime}).
     */
    static Component label(OrbitPlot.Burn burn, boolean timed) {
        String size = OrbitalComputerLines.tenths(burn.size());
        if (!timed || !Double.isFinite(burn.seconds())) {
            return Component.translatable("hud.void_reclaimer.orbit_burn", size);
        }
        return Component.translatable("hud.void_reclaimer.orbit_burn.time", size, OrbitalComputerLines.burnSeconds(burn.seconds()));
    }
}
