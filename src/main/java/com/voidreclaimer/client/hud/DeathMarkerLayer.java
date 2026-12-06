package com.voidreclaimer.client.hud;

import com.voidreclaimer.core.DeathMarker;
import com.voidreclaimer.registry.ModAttachments;
import java.util.List;
import java.util.Optional;
import net.minecraft.client.DeltaTracker;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.GlobalPos;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** Screen-edge marker pointing to where the AI last died, and to the wreck it left there, or to the black hole that took it, drawn by {@link MarkLayer}. */
public final class DeathMarkerLayer implements MarkSource {
    static final int COLOR = 0xFFFF8A80;
    private static final MarkLayer LAYER = new MarkLayer(new DeathMarkerLayer());

    private DeathMarkerLayer() {}

    /**
     * The marker's label: a wreck's for an ordinary death, or named for what took the body ({@code
     * hud.void_reclaimer.death_marker.<namespace>.<path>} of its cause, such as a black hole's), a plain loss when the lang has no line for it
     * (a cause from a mod since gone).
     */
    static Component label(Optional<ResourceLocation> cause, Object distance) {
        if (cause.isEmpty()) {
            return Component.translatable("hud.void_reclaimer.death_marker", distance);
        }
        String key = Util.makeDescriptionId("hud.void_reclaimer.death_marker", cause.get());
        return Component.translatable(Language.getInstance().has(key) ? key : "hud.void_reclaimer.death_marker.lost", distance);
    }

    public static void render(GuiGraphics graphics, DeltaTracker deltaTracker) {
        LAYER.render(graphics, deltaTracker);
    }

    /** Where the body was lost and the label, or nothing while it is in another level or close. */
    @Override
    public List<Mark> marks(Minecraft mc, Player player, Vec3 eyes, Font font) {
        DeathMarker marker = player.getData(ModAttachments.DEATH_MARKER);
        Optional<GlobalPos> pos = marker.pos();
        if (pos.isEmpty() || pos.get().dimension() != player.level().dimension()
                || DeathMarker.arrived(eyes, Vec3.atCenterOf(pos.get().pos()), marker.arrive())) {
            return List.of();
        }
        return MarkLayer.nearestFirst(List.of(Vec3.atCenterOf(pos.get().pos())), eyes, 1, at -> at, MarkerShape.DEATH, at -> COLOR,
                (at, distance) -> label(marker.cause(), distance), font::width);
    }
}
