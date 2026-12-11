package com.voidreclaimer.client.hud;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.client.input.ModKeyMappings;
import com.voidreclaimer.debug.FrameCost;
import com.voidreclaimer.network.RelicScanPayload;
import com.voidreclaimer.relic.RelicScanner;
import java.util.List;
import java.util.Locale;
import java.util.function.ToIntFunction;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * What a Relic Scanner's last ping found: a mark on or at the edge of the screen for the nearest wreck of each size, until the next ping
 * can be sent, drawn by {@link MarkLayer}.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID, value = Dist.CLIENT)
public final class RelicScannerLayer implements MarkSource {
    static final int COLOUR = 0xFFFFC36B;
    private static final int TICKS_PER_SECOND = 20;

    private static List<RelicScanner.Mark> marks = List.of();

    static {
        com.voidreclaimer.client.ClientResets.register("relic marks", () -> marks.size(), () -> marks = List.of());
    }
    private static long heardAt;
    private static final MarkLayer LAYER = new MarkLayer(new RelicScannerLayer());

    private RelicScannerLayer() {}

    /** Installed as {@link RelicScanPayload.Result#clientHandler}. */
    public static void onResult(RelicScanPayload.Result result) {
        marks = result.marks();
        Minecraft mc = Minecraft.getInstance();
        heardAt = mc.level == null ? 0 : mc.level.getGameTime();
    }

    /** The last ping's marks while they still show (a scanner or the Mind's Eye, within the cooldown, no ion storm), else none. */
    static List<RelicScanner.Mark> shownMarks(Minecraft mc) {
        if (mc.options.hideGui || mc.level == null || marks.isEmpty() || !(mc.getCameraEntity() instanceof Player player) || !(RelicScanner.has(player) || com.voidreclaimer.relic.MindsEye.has(player))
                || mc.level.getGameTime() - heardAt > Config.RELIC_SCAN_COOLDOWN.get() * TICKS_PER_SECOND || WeatherScramble.of(mc.level) > 0f) {
            return List.of();
        }
        return marks;
    }

    public static void render(GuiGraphics graphics, DeltaTracker deltaTracker) {
        LAYER.render(graphics, deltaTracker);
    }

    @Override
    public boolean shown(Minecraft mc, Player player) {
        return !shownMarks(mc).isEmpty();
    }

    @Override
    public List<Mark> marks(Minecraft mc, Player player, Vec3 eyes, Font font) {
        return marksOf(marks, eyes, font::width);
    }

    /** {@code found} as marks, nearest first, every one labelled with its wreck's size and distance. */
    static List<Mark> marksOf(List<RelicScanner.Mark> found, Vec3 eyes, ToIntFunction<Component> width) {
        return MarkLayer.nearestFirst(found, eyes, found.size(), mark -> Vec3.atCenterOf(mark.at()), MarkerShape.RELIC, mark -> COLOUR,
                (mark, distance) -> Component.translatable("hud.void_reclaimer.relic_scanner",
                        Component.translatable("hud.void_reclaimer.relic_scanner." + size(mark)), distance), width);
    }

    /** The wreck's size as its lang key ends, the largest for a size this version doesn't know. */
    static String size(RelicScanner.Mark mark) {
        return RelicScanner.Size.values()[Mth.clamp(mark.size(), 0, RelicScanner.Size.values().length - 1)].name().toLowerCase(Locale.ROOT);
    }

    @SubscribeEvent
    static void onClientTick(ClientTickEvent.Post event) {
        long started = FrameCost.start();
        clientTick(event);
        FrameCost.end(FrameCost.RELIC_SCANNER_TICK, started);
    }

    private static void clientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        while (ModKeyMappings.RELIC_SCAN.consumeClick()) {
            if (mc.player != null && mc.screen == null && RelicScanner.has(mc.player)) {
                PacketDistributor.sendToServer(new RelicScanPayload());
            }
        }
    }
}
