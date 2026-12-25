package com.voidreclaimer.shipcam;

import com.voidreclaimer.VoidReclaimer;
import java.util.Locale;
import javax.annotation.Nullable;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/**
 * What a Wall Screen with no camera shows: a few calm pictures, or nothing. Each is a drawn texture ({@code textures/screen}, made by
 * {@code tools/art/pictures/make_pictures.py}). Saved by {@link #id}. Pure but for its names.
 */
public enum WallPicture {
    ORBITS, WAVES, STARS, DAWN, CHART, OFF;

    /** A picture's own shape: its width over its height. */
    private static final float SHAPE = 96f / 64f;

    /** Its name in a save, a script, the lang file and its texture's file. */
    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** The picture of that name, or null for none: a script's typo, or a save of a version with more of them. */
    @Nullable
    public static WallPicture of(String id) {
        for (WallPicture picture : values()) {
            if (picture.id().equals(id)) {
                return picture;
            }
        }
        return null;
    }

    public WallPicture next() {
        return values()[(ordinal() + 1) % values().length];
    }

    public Component label() {
        return Component.translatable("wall_picture.void_reclaimer." + id());
    }

    /** Its texture; {@link #OFF} has none. */
    public ResourceLocation texture() {
        return VoidReclaimer.id("textures/screen/" + id() + ".png");
    }

    /** The middle of a picture that fills a screen {@code wide} by {@code high} without stretching it: how much of its width and of its height is seen, each 0 to 1. */
    public static float[] seen(int wide, int high) {
        float screen = (float) wide / high;
        return screen < SHAPE ? new float[] {screen / SHAPE, 1f} : new float[] {1f, SHAPE / screen};
    }
}
