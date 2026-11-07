package com.voidreclaimer.client.hud;

import com.voidreclaimer.ClientConfig;
import com.voidreclaimer.VoidReclaimer;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;

/**
 * Hides the HUD layers named in the client config ({@code hud.hiddenLayers}, docs/design/ui.md, "Hiding a layer"): any layer by id, ours or
 * vanilla's, by cancelling NeoForge's {@link RenderGuiLayerEvent.Pre}. The list is read again only when the config changes. A hidden
 * stacking slot notes that it showed nothing, so the chat and the pinned objective don't keep making room for it.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID, value = Dist.CLIENT)
public final class HiddenLayers {
    private static List<? extends String> read;
    private static Set<ResourceLocation> hidden = Set.of();

    private HiddenLayers() {}

    @SubscribeEvent
    static void onLayer(RenderGuiLayerEvent.Pre event) {
        if (!hidden().contains(event.getName())) {
            return;
        }
        event.setCanceled(true);
        GuiGraphics graphics = event.getGuiGraphics();
        if (event.getName().equals(RightOfHotbarLayer.ID)) {
            RightOfHotbarLayer.clear(graphics.guiHeight());
        } else if (event.getName().equals(TopCentreLayer.ID)) {
            TopCentreLayer.start(graphics.guiWidth());
        }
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
