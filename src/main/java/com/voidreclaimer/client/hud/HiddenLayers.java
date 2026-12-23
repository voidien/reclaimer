package com.voidreclaimer.client.hud;

import com.voidreclaimer.ClientConfig;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.debug.FrameCost;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import com.voidreclaimer.client.input.ClientPilotController;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;

/**
 * Hides the HUD layers named in the client config ({@code hud.hiddenLayers}, docs/design/ui.md, "Hiding a layer"): any layer by id, ours or
 * vanilla's, by cancelling NeoForge's {@link RenderGuiLayerEvent.Pre}. The list is read again only when the config changes. Create's goggles readout is
 * hidden while the player pilots, whatever the list says, unless {@code hud.gogglesAtHelm} is on ({@link #hiddenAtTheHelm}), and the
 * marks of things in the world and the boot lines while the death screen is up ({@link #hiddenOnTheDeathScreen}). A hidden stacking slot notes that it
 * showed nothing, so the chat and the pinned objective don't keep making room for it.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID, value = Dist.CLIENT)
public final class HiddenLayers {
    private static List<? extends String> read;
    private static Set<ResourceLocation> hidden = Set.of();

    private HiddenLayers() {}

    @SubscribeEvent
    static void onLayer(RenderGuiLayerEvent.Pre event) {
        long started = FrameCost.start();
        layer(event);
        FrameCost.end(FrameCost.HIDDEN_LAYERS_BEFORE_LAYER, started);
    }

    private static void layer(RenderGuiLayerEvent.Pre event) {
        if (hiddenOnTheDeathScreen(event.getName(), Minecraft.getInstance().screen instanceof DeathScreen)) {
            event.setCanceled(true);
            return;
        }
        if (hiddenAtTheHelm(event.getName(), Minecraft.getInstance().player instanceof LocalPlayer player && ClientPilotController.isPiloting(player),
                ClientConfig.GOGGLES_AT_HELM.get())) {
            event.setCanceled(true);
            return;
        }
        if (!hides(event.getName())) {
            return;
        }
        event.setCanceled(true);
        GuiGraphics graphics = event.getGuiGraphics();
        if (event.getName().equals(RightOfHotbarLayer.ID)) {
            RightOfHotbarLayer.clear(graphics.guiHeight());
        } else if (event.getName().equals(BodyClusterLayer.ID)) {
            BodyClusterLayer.clear(graphics.guiHeight());
        } else if (event.getName().equals(PinnedObjectiveLayer.ID)) {
            PinnedObjectiveLayer.clear();
        } else if (event.getName().equals(TopCentreLayer.ID)) {
            TopCentreLayer.start(graphics.guiWidth());
        }
    }

    /**
     * Create's panel for the block looked at through goggles ({@code create:goggle_info}). It draws beside the crosshair, where a pilot
     * has the speed and exit rows.
     */
    static final ResourceLocation GOGGLE_INFO = ResourceLocation.fromNamespaceAndPath("create", "goggle_info");

    /**
     * Whether {@code hud.hiddenLayers} names {@code id}, the HUD mode or the world marks' step ({@link HudModes}) hides it, or it waits for
     * the HUD Link ({@link HudGate#waits}): a piece drawn inside another layer (the dust meter in the body's cluster) asks.
     */
    public static boolean hides(ResourceLocation id) {
        return hidden().contains(id) || HudGate.waits(id) || HudModes.current().hides(id) || HudModes.worldMarks().hides(id);
    }

    /**
     * Whether {@code layer} gives way while the player sits at a Helm: the goggles' block readout, which drew over the pilot's rows
     * whenever the pilot looked at a thruster. The Helm's own facts are on the pilot HUD; getting up brings the readout back, and
     * so does the client option {@code hud.gogglesAtHelm} ({@code shownAtTheHelm}), for a pilot who would rather read the blocks.
     */
    static boolean hiddenAtTheHelm(ResourceLocation layer, boolean piloting, boolean shownAtTheHelm) {
        return piloting && !shownAtTheHelm && GOGGLE_INFO.equals(layer);
    }

    /**
     * The HUD's marks of things in the world, each drawn where its thing is on the screen. The death screen is see-through, as
     * vanilla's is, and they showed through it: a black hole's label sat under the AI's line. The death screen's words are the one
     * thing to read then, and the marks are back the moment the body respawns (the owner, 2026-11-15). A new mark layer goes here too
     * ({@code HiddenLayersTest} checks every marker layer registered over the boss bars).
     */
    static final Set<ResourceLocation> MARKS = Set.of(VoidReclaimer.id("rock_markers"), VoidReclaimer.id("wreck_finder"),
            VoidReclaimer.id("black_hole_marks"), VoidReclaimer.id("discovery_marks"), VoidReclaimer.id("gravimeter"), VoidReclaimer.id("relic_scanner"),
            VoidReclaimer.id("ore_prospector"), VoidReclaimer.id("death_marker"), VoidReclaimer.id("way_home"),
            VoidReclaimer.id("station_markers"), ContactLayer.ID, TargetLeadLayer.ID, PinnedBlockSource.ID, DebugMarkers.ID, VoidReclaimer.id("dust_sensor"),
            OrbitBurnLayer.ID);

    /**
     * The "Systems online" boot lines ({@link BootLayer}): "SYSTEMS ONLINE" and the frame's name showed through the death screen and
     * sat over its "Signal lost" line, so they give way to it as the marks do ({@code n1115d-death-boot-lines}, 2026-11-16).
     */
    static final ResourceLocation BOOT = VoidReclaimer.id("boot");

    /** Whether {@code layer} gives way to the death screen: the marks and the boot lines do, the meters and the rest of the HUD stay. */
    static boolean hiddenOnTheDeathScreen(ResourceLocation layer, boolean deathScreen) {
        return deathScreen && (MARKS.contains(layer) || BOOT.equals(layer));
    }

    private static Set<ResourceLocation> hidden() {
        List<? extends String> now = ClientConfig.HIDDEN_LAYERS.get();
        if (now != read) {
            read = now;
            hidden = parse(now);
        }
        return hidden;
    }

    /** The layer ids in {@code names}: a bare name is ours, and one that is no id is left out. */
    static Set<ResourceLocation> parse(List<? extends String> names) {
        Set<ResourceLocation> ids = new HashSet<>();
        for (String name : names) {
            String trimmed = name.trim();
            ResourceLocation id = trimmed.contains(":") ? ResourceLocation.tryParse(trimmed) : ResourceLocation.tryBuild(VoidReclaimer.MOD_ID, trimmed);
            if (id != null && !trimmed.isEmpty()) {
                ids.add(id);
            }
        }
        return Set.copyOf(ids);
    }
}
