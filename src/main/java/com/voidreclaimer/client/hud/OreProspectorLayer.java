package com.voidreclaimer.client.hud;

import com.voidreclaimer.ClientConfig;
import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.asteroid.OreProspector;
import com.voidreclaimer.client.input.ModKeyMappings;
import com.voidreclaimer.network.OreProspectorPayload;
import com.voidreclaimer.registry.ModSounds;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/**
 * An Ore Prospector's marks: a dot on or at the edge of the screen for each ore, in its own colour, with its name and how far off it is, and a
 * ping that quickens as the nearest comes closer, or the nearest of the ore picked with its key. An ion storm blinds it, as it does any sensor.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID, value = Dist.CLIENT)
public final class OreProspectorLayer {
    private static final int MARGIN = 24;
    private static final int BOTTOM_MARGIN = 72;
    private static final int LABELLED = 8;
    private static final int LINE = 10;
    /** A map colour is drawn for the map: this much white keeps a dark one readable on black space. */
    private static final float PALER = 0.4f;
    /** Marks arrive once a second: after this the server has stopped sending them. */
    private static final int STALE_TICKS = 60;
    private static final float PING_VOLUME = 0.35f;
    private static final float PING_PITCH_FAR = 0.9f;
    private static final float PING_PITCH_NEAR = 1.5f;
    private static final int FOLLOWING = 0xFF9FE8FF;

    private static List<OreProspector.Mark> marks = List.of();
    private static long heardAt;
    /** The marks nearest first, the nearest few labelled: sorted, coloured and measured once a tick. */
    private static final PerTick<List<EdgeMark>> SHOWN = new PerTick<>();
    private static int pingIn;
    /** The ore the ping follows, or null for the nearest of any kind. It stays picked with none in reach, and the ping waits for one. */
    private static Block followed;

    private OreProspectorLayer() {}

    /** Installed as {@link OreProspectorPayload#clientHandler}. */
    public static void onMarks(OreProspectorPayload payload) {
        marks = payload.marks();
        Minecraft mc = Minecraft.getInstance();
        heardAt = mc.level == null ? 0 : mc.level.getGameTime();
    }

    /** The body checks for itself: once the sensor comes out the server says nothing more. */
    private static boolean showing(Minecraft mc) {
        return mc.level != null && mc.getCameraEntity() instanceof Player player && OreProspector.has(player)
                && mc.level.getGameTime() - heardAt <= STALE_TICKS && WeatherScramble.of(mc.level) <= 0f;
    }

    public static void render(GuiGraphics graphics, DeltaTracker deltaTracker) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || !showing(mc)) {
            return;
        }
        Vec3 eyes = mc.getCameraEntity().getEyePosition();
        List<EdgeMark> shown = SHOWN.get(mc.getCameraEntity(), () -> EdgeMark.nearestFirst(marks, eyes, LABELLED, mark -> Vec3.atCenterOf(mark.at()),
                mark -> FastColor.ARGB32.lerp(PALER, 0xFF000000 | mark.block().defaultMapColor().col, 0xFFFFFFFF),
                (mark, distance) -> Component.translatable("hud.void_reclaimer.ore_prospector", mark.block().getName(), distance), mc.font::width));
        int width = graphics.guiWidth();
        int height = graphics.guiHeight();
        List<int[]> labels = new ArrayList<>();
        for (EdgeMark mark : shown) {
            ScreenProjection.Point point = ScreenProjection.project(mc.gameRenderer.getMainCamera(), mark.at().subtract(eyes).normalize(), mc.options.fov().get(), width, height, MARGIN, BOTTOM_MARGIN);
            point = HudKeepOut.clear(point);
            MarkerShape.ORE.draw(graphics, point.x(), point.y(), mark.colour());
            if (mark.label() != null) {
                int textWidth = mark.labelWidth();
                int x = Mth.clamp(point.x() - textWidth / 2, 2, width - textWidth - 2);
                int step = point.y() > height / 2 ? -LINE : LINE;
                int y = point.y() + (step < 0 ? -12 : 5);
                // Marks that way all land on the same edge: each label goes clear of those drawn already.
                for (int[] taken : labels) {
                    if (x < taken[0] + taken[2] && taken[0] < x + textWidth && Math.abs(y - taken[1]) < LINE) {
                        y = taken[1] + step;
                    }
                }
                y = HudKeepOut.labelY(x, y, textWidth);
                labels.add(new int[] {x, y, textWidth});
                graphics.drawString(mc.font, mark.label(), x, y, mark.colour());
            }
        }
    }

    /** The ore the ping follows, a line in the stack at the top centre ({@link TopCentreLayer}) under the Dust Sensor's. */
    static void piece(Minecraft mc, List<HudPiece> out) {
        if (followed != null && showing(mc)) {
            out.add(HudPiece.centred(Component.translatable("hud.void_reclaimer.ore_prospector.following", followed.getName()), FOLLOWING));
        }
    }

    /** What comes after {@code current} among {@code kinds}: the first after none, and none after the last, or after one no longer there. */
    static <T> T next(List<T> kinds, T current) {
        if (current == null) {
            return kinds.isEmpty() ? null : kinds.get(0);
        }
        int at = kinds.indexOf(current);
        return at < 0 || at == kinds.size() - 1 ? null : kinds.get(at + 1);
    }

    private static List<Block> kindsInReach(Vec3 eyes) {
        return marks.stream().sorted(Comparator.comparingDouble(mark -> mark.at().distToCenterSqr(eyes))).map(OreProspector.Mark::block).toList();
    }

    @SubscribeEvent
    static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        while (ModKeyMappings.PROSPECTOR_ORE.consumeClick()) {
            if (showing(mc)) {
                followed = next(kindsInReach(mc.getCameraEntity().getEyePosition()), followed);
                pingIn = 0;
            }
        }
        if (mc.isPaused() || !ClientConfig.PROSPECTOR_PING.get() || marks.isEmpty() || !showing(mc) || --pingIn > 0) {
            return;
        }
        Vec3 eyes = mc.getCameraEntity().getEyePosition();
        var heard = marks.stream().filter(mark -> followed == null || mark.block() == followed).mapToDouble(mark -> mark.at().distToCenterSqr(eyes)).min();
        if (heard.isEmpty()) {
            return;
        }
        double distance = Math.sqrt(heard.getAsDouble());
        int range = Config.PROSPECTOR_RANGE.get();
        pingIn = OreProspector.pingTicks(distance, range);
        float pitch = Mth.clampedLerp(PING_PITCH_NEAR, PING_PITCH_FAR, (float) (distance / range));
        mc.getSoundManager().play(SimpleSoundInstance.forUI(ModSounds.PROSPECTOR_PING.get(), pitch, PING_VOLUME));
    }
}
