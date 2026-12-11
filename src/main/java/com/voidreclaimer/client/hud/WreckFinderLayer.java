package com.voidreclaimer.client.hud;

import com.voidreclaimer.link.WreckFinder;
import com.voidreclaimer.network.WreckFinderPayload;
import java.util.List;
import java.util.function.ToIntFunction;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;


/**
 * A Wreck Finder's marks: a mark on or at the edge of the screen for each wreck, shell and the home body, with how far off the nearest few
 * are, drawn by {@link MarkLayer}. An ion storm blinds it, as it does any sensor.
 */
public final class WreckFinderLayer implements MarkSource {
    static final int WRECK = 0xFFFFB74D;
    static final int SHELL = 0xFF80DEEA;
    static final int HOME = 0xFFC5E1A5;
    static final int LABELLED = 4;
    /** Marks arrive once a second: after this the body has lost its Finder, or left the level. */
    static final int STALE_TICKS = 60;

    private static List<WreckFinder.Mark> marks = List.of();

    static {
        com.voidreclaimer.client.ClientResets.register("wreck marks", () -> marks.size(), () -> marks = List.of());
    }
    private static long heardAt;
    private static final MarkLayer LAYER = new MarkLayer(new WreckFinderLayer());

    private WreckFinderLayer() {}

    /** Installed as {@link WreckFinderPayload#clientHandler}. */
    public static void onMarks(WreckFinderPayload payload) {
        marks = payload.marks();
        Minecraft mc = Minecraft.getInstance();
        heardAt = mc.level == null ? 0 : mc.level.getGameTime();
    }

    public static void render(GuiGraphics graphics, DeltaTracker deltaTracker) {
        LAYER.render(graphics, deltaTracker);
    }

    /** With a Finder, heard from lately, and no ion storm. */
    @Override
    public boolean shown(Minecraft mc, Player player) {
        return WreckFinder.has(player) && mc.level.getGameTime() - heardAt <= STALE_TICKS && WeatherScramble.of(mc.level) <= 0f;
    }

    @Override
    public List<Mark> marks(Minecraft mc, Player player, Vec3 eyes, Font font) {
        return marksOf(marks, eyes, font::width);
    }

    /** {@code found} as marks, nearest first, each in its kind's colour, the nearest {@link #LABELLED} labelled with their kind and distance. */
    static List<Mark> marksOf(List<WreckFinder.Mark> found, Vec3 eyes, ToIntFunction<Component> width) {
        return MarkLayer.nearestFirst(found, eyes, LABELLED, WreckFinder.Mark::at, MarkerShape.WRECK,
                mark -> mark.home() ? HOME : mark.wreck() ? WRECK : SHELL,
                (mark, distance) -> Component.translatable(mark.home() ? "hud.void_reclaimer.wreck_finder.home"
                        : mark.wreck() ? "hud.void_reclaimer.wreck_finder.wreck" : "hud.void_reclaimer.wreck_finder.shell", distance),
                width);
    }
}
