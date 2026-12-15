package com.voidreclaimer.marks.ar;

import com.voidreclaimer.marks.display.Displays;
import com.voidreclaimer.marks.display.DisplayChange;
import java.util.function.Consumer;
import java.util.function.Supplier;
import javax.annotation.Nullable;

/**
 * The {@code world} display's changes to one computer's scene (the {@code ar-api} and {@code display-core} PRs), each handing on the
 * {@link DisplayChange} the client is sent when it is done, and nothing when it is refused. {@link ProgramAr} calls these once a call has
 * reached its player and passed the rate; they are kept apart so a unit test can follow a scene and the client's {@link ArMirror} side by
 * side. Each gives null when done, or why not as a program reads it. Layers are the model's groups, objects its shapes. Pure.
 */
public final class ArEdits {
    private ArEdits() {}

    /**
     * Makes the layer {@code name} or changes the fields {@code options} gives ({@link ArScene#setGroup}); a null {@code options} is a
     * reading's refusal, {@code why} ({@link ArScene#BAD_GROUP}), given after the name's own. A layer left in a vessel's frame with no
     * vessel named takes {@code ownVessel}'s, the vessel the computer is on, kept as its id; {@link ProgramAr#NO_VESSEL} when that gives
     * null. Sends the layer's place, never its shapes.
     */
    public static @Nullable String setGroup(ArScene scene, int computer, String name, @Nullable ArGroup.Options options, String why,
            Supplier<String> ownVessel, ArLimits limits, Consumer<DisplayChange> out) {
        String badName = ArScene.badName(name);
        if (badName != null) {
            return badName;
        }
        if (options == null) {
            return why;
        }
        ArGroup old = scene.groups().get(name);
        ArGroup.Options given = options;
        ArGroup next = (old == null ? ArGroup.NEW : old).update(options);
        if (next.frame() == ArGroup.Frame.VESSEL && next.vessel() == null) {
            String own = ownVessel.get();
            if (own == null) {
                return ProgramAr.NO_VESSEL;
            }
            given = options.withVessel(own);
        }
        String refusal = scene.setGroup(name, given, limits);
        if (refusal == null) {
            out.accept(new DisplayChange.Layer(Displays.WORLD_ID, computer, name, scene.groups().get(name)));
        }
        return refusal;
    }

    /** Takes the layer {@code name} away with its shapes ({@link ArScene#removeGroup}). */
    public static @Nullable String removeGroup(ArScene scene, int computer, String name, Consumer<DisplayChange> out) {
        String refusal = scene.removeGroup(name);
        if (refusal == null) {
            out.accept(new DisplayChange.RemoveLayer(Displays.WORLD_ID, computer, name));
        }
        return refusal;
    }

    /**
     * Puts {@code shape} as {@code name} in the layer {@code group} ({@link ArScene#add}); a null shape is a reading's refusal, {@code why}
     * ({@link ArScene#BAD_SHAPE}), given in the scene's own order: the layer, then the name, then {@code why}.
     */
    public static @Nullable String add(ArScene scene, int computer, String group, String name, @Nullable ArShape shape, String why,
            ArLimits limits, Consumer<DisplayChange> out) {
        if (shape == null) {
            String badName = ArScene.badName(name);
            return !scene.groups().containsKey(group) ? ArScene.NO_SUCH_GROUP : badName != null ? badName : why;
        }
        String refusal = scene.add(group, name, shape, limits);
        if (refusal == null) {
            out.accept(new DisplayChange.Put(Displays.WORLD_ID, computer, group, name, shape));
        }
        return refusal;
    }

    /** Takes the shape {@code name} out of the layer {@code group} ({@link ArScene#remove}). */
    public static @Nullable String remove(ArScene scene, int computer, String group, String name, Consumer<DisplayChange> out) {
        String refusal = scene.remove(group, name);
        if (refusal == null) {
            out.accept(new DisplayChange.Remove(Displays.WORLD_ID, computer, group, name));
        }
        return refusal;
    }
}
