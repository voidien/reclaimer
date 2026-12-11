package com.voidreclaimer.client.hud;

import com.voidreclaimer.client.screen.Kit;
import com.voidreclaimer.earth.PortalLinks;
import com.voidreclaimer.earth.RuinedEarth;
import com.voidreclaimer.registry.ModAttachments;
import java.util.List;
import java.util.Optional;
import java.util.function.ToIntFunction;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * The way home on ruined Earth (UI 6.4c): an edge-pinned marker, the gate's two posts, pointing at the return gate to deep space,
 * with its distance, like the death marker, drawn by {@link MarkLayer}. Shown on the planet once the gate stands, and not within
 * {@value #ARRIVED} blocks of it. The gate comes from the synced {@code portal_links} attachment of the Earth level.
 */
public final class WayHomeLayer implements MarkSource {
    static final double ARRIVED = 16.0;
    /** The accent colour, as the Planetary Grid's Earth marks (the owner's answer of 2026-11-07). */
    static final int COLOR = Kit.ACCENT;
    private static final MarkLayer LAYER = new MarkLayer(new WayHomeLayer());

    private WayHomeLayer() {}

    /** The middle of the return gate's opening, or nothing before it stands. */
    static Optional<Vec3> gateMiddle(PortalLinks links) {
        return links.gate().map(gate -> gate.rect().centerBottom().add(0, gate.height() / 2.0, 0));
    }

    public static void render(GuiGraphics graphics, DeltaTracker deltaTracker) {
        LAYER.render(graphics, deltaTracker);
    }

    /** Only on ruined Earth. */
    @Override
    public boolean shown(Minecraft mc, Player player) {
        return RuinedEarth.is(mc.level);
    }

    @Override
    public List<Mark> marks(Minecraft mc, Player player, Vec3 eyes, Font font) {
        return marksOf(gateMiddle(mc.level.getData(ModAttachments.PORTAL_LINKS)), eyes, font::width);
    }

    /** The gate's mark with its distance, or none before the gate stands or within {@value #ARRIVED} blocks of it. */
    static List<Mark> marksOf(Optional<Vec3> gate, Vec3 eyes, ToIntFunction<Component> width) {
        if (gate.isEmpty() || eyes.distanceTo(gate.get()) <= ARRIVED) {
            return List.of();
        }
        return MarkLayer.nearestFirst(List.of(gate.get()), eyes, 1, at -> at, MarkerShape.GATE, at -> COLOR,
                (at, distance) -> Component.translatable("hud.void_reclaimer.way_home", distance), width);
    }
}
