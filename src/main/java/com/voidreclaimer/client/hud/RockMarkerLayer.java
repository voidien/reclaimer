package com.voidreclaimer.client.hud;

import com.voidreclaimer.helper.WatchMarks;
import com.voidreclaimer.weather.DebrisRock;
import com.voidreclaimer.weather.StormScanner;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * A small mark towards a debris rock, on the screen's edge when it is out of view: with a Storm Scanner, each rock in the air nearby; and,
 * scanner or not, each rock on course for a pad one of the player's own watch drones watches from (the watch drone, PR 4, 2026-11-19), as
 * far as the client sees the drone. Drawn by {@link MarkLayer}, outlined and with no label; an ion storm blinds it.
 */
public final class RockMarkerLayer implements MarkSource {
    static final int COLOR = 0xFFFFC080;
    /** A rock starts this far off, so nothing is further when it matters. */
    private static final double REACH = 48.0;
    private static final MarkLayer LAYER = new MarkLayer(new RockMarkerLayer());

    private RockMarkerLayer() {}

    public static void render(GuiGraphics graphics, DeltaTracker deltaTracker) {
        LAYER.render(graphics, deltaTracker);
    }

    @Override
    public boolean shown(Minecraft mc, Player player) {
        return WeatherScramble.of(mc.level) <= 0f;
    }

    @Override
    public List<Mark> marks(Minecraft mc, Player player, Vec3 eyes, Font font) {
        return marksOf(marked(mc.level, player, StormScanner.has(player)));
    }

    /** Each rock as its mark: the rock's shape in its colour, outlined so it reads against the rock itself, with no label. */
    static List<Mark> marksOf(List<Vec3> rocks) {
        List<Mark> out = new ArrayList<>(rocks.size());
        for (Vec3 rock : rocks) {
            out.add(new Mark(rock, MarkerShape.ROCK, COLOR, null, 0, MarkerShape.OUTLINE));
        }
        return out;
    }

    /** Where the rocks to mark are: near the body with a Storm Scanner, and on course for the pads the player's watch drones watch from. */
    static List<Vec3> marked(Level level, Player player, boolean scanner) {
        Set<DebrisRock> rocks = new LinkedHashSet<>();
        if (scanner) {
            rocks.addAll(level.getEntitiesOfClass(DebrisRock.class, player.getBoundingBox().inflate(REACH)));
        }
        rocks.addAll(WatchMarks.onCourse(level, player));
        return rocks.stream().map(Entity::position).toList();
    }
}
