package com.voidreclaimer.client.hud;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.ToIntFunction;
import javax.annotation.Nullable;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;

/**
 * A mark on the screen or at its edge, worked out once a tick for the frames to share ({@link PerTick}): where it is, its colour, and its
 * label and the label's width, or no label. The frames only project it with the camera as it turns and draw it.
 */
record EdgeMark(Vec3 at, int colour, @Nullable Component label, int labelWidth) {
    /**
     * {@code marks} nearest {@code eyes} first, each where {@code at} puts it, the nearest {@code labelled} with a label from {@code label}
     * given the mark and how far off it is in whole blocks, measured by {@code width}.
     */
    static <T> List<EdgeMark> nearestFirst(List<T> marks, Vec3 eyes, int labelled, Function<T, Vec3> at, ToIntFunction<T> colour,
                                           BiFunction<T, Long, Component> label, ToIntFunction<Component> width) {
        List<T> sorted = new ArrayList<>(marks);
        sorted.sort(Comparator.comparingDouble(mark -> at.apply(mark).distanceToSqr(eyes)));
        List<EdgeMark> out = new ArrayList<>(sorted.size());
        for (int i = 0; i < sorted.size(); i++) {
            T mark = sorted.get(i);
            Vec3 where = at.apply(mark);
            Component text = i < labelled ? label.apply(mark, Math.round(where.distanceTo(eyes))) : null;
            out.add(new EdgeMark(where, colour.applyAsInt(mark), text, text == null ? 0 : width.applyAsInt(text)));
        }
        return out;
    }
}
