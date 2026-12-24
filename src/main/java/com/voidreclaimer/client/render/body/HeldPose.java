package com.voidreclaimer.client.render.body;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import javax.annotation.Nullable;

/**
 * One moment of one animation that every body is held at for a picture ({@code /vrphoto pose walk 25}): a pose's key and how far through its
 * loop. A rig with no such animation falls back as it does in play ({@link BodyLook#fallbacks}).
 *
 * @param key   a pose key of the rigs: a {@link BodyLook.Pose}'s, {@link BodyLook#SEATED} or {@link BodyLook#MODULE_WORK}
 * @param share how far through the animation, from 0 to under 1
 */
public record HeldPose(String key, double share) {
    /** What the command calls the tool animation. */
    static final String SWING = "swing";
    /** The end of a loop is its start again, and GeckoLib starts it over there, so the last moment held is just before it. */
    private static final double LAST = 0.999;

    /** The pose of a word of the command at {@code percent} of its animation, or null for a word that names none. */
    @Nullable
    public static HeldPose of(String word, double percent) {
        if (!names().contains(word)) {
            return null;
        }
        return new HeldPose(word.equals(SWING) ? BodyLook.MODULE_WORK : word, Math.max(0.0, Math.min(LAST, percent / 100.0)));
    }

    /** The words the command takes. */
    public static List<String> names() {
        List<String> names = new ArrayList<>(List.of("walk", "run", SWING, BodyLook.SEATED));
        for (BodyLook.Pose pose : BodyLook.Pose.values()) {
            if (!names.contains(pose.animation())) {
                names.add(pose.animation());
            }
        }
        return names;
    }

    /** The pose keys the main animation looks for: a rig that swings on a layer stands idle below it. */
    List<String> mainKeys(boolean swingIsALayer) {
        return key.equals(BodyLook.MODULE_WORK) && swingIsALayer ? BodyLook.fallbacks(BodyLook.Pose.IDLE) : layerKeys();
    }

    /** The pose keys a layer looks for. */
    List<String> layerKeys() {
        for (BodyLook.Pose pose : BodyLook.Pose.values()) {
            if (pose.animation().equals(key)) {
                return BodyLook.fallbacks(pose);
            }
        }
        return List.of(key, BodyLook.Pose.IDLE.animation());
    }

    /** The tick of an animation {@code length} ticks long that is held. */
    double tick(double length) {
        return share * length;
    }

    @Override
    public String toString() {
        return String.format(Locale.ROOT, "%s at %.0f%%", key.equals(BodyLook.MODULE_WORK) ? SWING : key, share * 100.0);
    }
}
