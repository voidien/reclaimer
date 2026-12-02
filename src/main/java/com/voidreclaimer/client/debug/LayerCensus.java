package com.voidreclaimer.client.debug;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.debug.FrameCost;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;

/**
 * {@code /vrphoto layers}: every HUD layer the game draws, ours, vanilla's and other mods', in the order drawn, with whether something
 * hid it (the client config's {@code hud.hiddenLayers}, or any mod that cancels it). The ids are the ones {@code hiddenLayers} takes, and
 * the list is a quick way to find which layer draws something odd. It watches one frame of the HUD when asked and nothing otherwise.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID, value = Dist.CLIENT)
public final class LayerCensus {
    /** A layer as one frame showed it: its id and whether its drawing was cancelled. */
    public record Seen(String id, boolean hidden) {}

    private static boolean asked;
    private static final List<Seen> FRAME = new ArrayList<>();

    private LayerCensus() {}

    /** Lists the layers of the next HUD frame in chat and the log. With the HUD off (F1) no frame comes and nothing is said until it is back. */
    public static void ask() {
        asked = true;
        FRAME.clear();
    }

    /** Last of all and cancelled ones too, so it sees what every other listener decided. */
    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
    static void onLayer(RenderGuiLayerEvent.Pre event) {
        long started = FrameCost.start();
        layer(event);
        FrameCost.end(FrameCost.LAYER_CENSUS_BEFORE_LAYER, started);
    }

    private static void layer(RenderGuiLayerEvent.Pre event) {
        if (asked) {
            FRAME.add(new Seen(event.getName().toString(), event.isCanceled()));
        }
    }

    @SubscribeEvent
    static void onFrameEnd(RenderGuiEvent.Post event) {
        long started = FrameCost.start();
        frameEnd(event);
        FrameCost.end(FrameCost.LAYER_CENSUS_END, started);
    }

    private static void frameEnd(RenderGuiEvent.Post event) {
        if (!asked) {
            return;
        }
        asked = false;
        Minecraft mc = Minecraft.getInstance();
        for (String line : lines(FRAME)) {
            mc.gui.getChat().addMessage(Component.literal(line));
            VoidReclaimer.LOGGER.info("[layers] {}", line);
        }
        FRAME.clear();
    }

    /** A heading with the counts, then each layer numbered in the order drawn, a hidden one said as such. */
    public static List<String> lines(List<Seen> frame) {
        List<String> out = new ArrayList<>();
        long hidden = frame.stream().filter(Seen::hidden).count();
        out.add(frame.size() + (frame.size() == 1 ? " HUD layer, " : " HUD layers, ") + hidden + " hidden");
        for (int i = 0; i < frame.size(); i++) {
            Seen seen = frame.get(i);
            out.add((i + 1) + ": " + seen.id() + (seen.hidden() ? " (hidden)" : ""));
        }
        return out;
    }
}
