package com.voidreclaimer.marks.display;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.display.DisplayCapabilities;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import javax.annotation.Nullable;
import net.minecraft.resources.ResourceLocation;

/**
 * The words and rules every display shares (docs/design/ui.md, "Display scene API"; the {@code display-core} PR), apart from the registry
 * ({@link DisplayTargets}) so a unit test reads them with no game. Pure.
 */
public final class Displays {
    /** The {@code world} display's {@code display_target} id: the placer's view of the world through a HUD Link Mk II. */
    public static final ResourceLocation WORLD_ID = VoidReclaimer.id("world");
    /** The {@code hud} display's {@code display_target} id: the computer's panel on its placer's HUD, through any HUD Link. */
    public static final ResourceLocation HUD_ID = VoidReclaimer.id("hud");
    /** A kind of object or a frame the display does not draw: refused, never drawn as something else. */
    public static final String UNSUPPORTED = "unsupported";
    /** {@code display.get} of a name this computer reaches no display by. */
    public static final String NO_DISPLAY = "no_display";

    private Displays() {}

    /** {@link #UNSUPPORTED} for an object whose {@code kind}, given as text, {@code capabilities} does not list; null otherwise. */
    public static @Nullable String unsupportedObject(DisplayCapabilities capabilities, Map<?, ?> object) {
        return object.get("kind") instanceof String kind && !capabilities.kinds().contains(kind) ? UNSUPPORTED : null;
    }

    /** {@link #UNSUPPORTED} for layer options whose {@code frame}, given as text, {@code capabilities} does not list; null otherwise. */
    public static @Nullable String unsupportedLayer(DisplayCapabilities capabilities, @Nullable Map<?, ?> options) {
        return options != null && options.get("frame") instanceof String frame && !capabilities.frames().contains(frame) ? UNSUPPORTED : null;
    }

    /**
     * The names one target gives, its null names left out; null when it threw (an Error too, such as a missing optional class, but not a
     * {@link VirtualMachineError}) or gave a null list, so that target gives none and one broken addon never takes the others' displays away
     * (display-core review).
     */
    public static @Nullable List<String> listed(Supplier<List<String>> names) {
        List<String> given;
        try {
            given = names.get();
        } catch (VirtualMachineError fatal) {
            throw fatal;
        } catch (Throwable broken) {
            return null;
        }
        if (given == null) {
            return null;
        }
        List<String> out = new ArrayList<>();
        for (String name : given) {
            if (name != null) {
                out.add(name);
            }
        }
        return out;
    }
}
