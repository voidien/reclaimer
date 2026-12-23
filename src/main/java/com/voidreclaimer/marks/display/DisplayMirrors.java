package com.voidreclaimer.marks.display;

import com.voidreclaimer.api.display.DisplayCapabilities;
import com.voidreclaimer.api.display.DisplayComputer;
import com.voidreclaimer.api.display.DisplayTarget;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.function.Function;
import javax.annotation.Nullable;

/**
 * One computer's mirrored layers (docs/design/ui.md, "Display scene API", "Mirroring"; the {@code display-mirror} PR): what the
 * {@code display} global keeps so that {@code display.mirror(layer, { names })} shows a layer of the first display named on each of the
 * others, live, and {@code display.unmirror} ends it. Pure, so a unit test drives it with displays of its own; every method runs on the
 * server thread (the global's calls hand their edits there), and is synchronized for the computer's thread that resets it.
 *
 * <p>The owner's answers (rows {@code n1217m-mirror-*}, 2026-12-17): every later {@code setLayer}, {@code put}, {@code putAll},
 * {@code remove} and {@code removeLayer} of the layer on its own display reaches each mirror; a 3D layer on a 2D display, or the reverse,
 * is a Lua error; the first display owns the layer, and {@code unmirror}, a {@code clear} or the computer stopping end a mirror; a display
 * that refuses the mirror (a limit, its rate) is a Lua error naming it, nothing left half shown (a display that refuses the layer's removal too, its rate, keeps it as its own, which the error says); a look or click on a mirrored object is
 * the display's own event, naming the display looked at; a reboot forgets every mirror ({@link #reset}); a layer not made
 * {@code public = true} never reaches a public display.
 *
 * <p>A target keeps no copy a program can read back, so this keeps one: each layer the program made on each display, its options as given
 * and its objects as given ({@link Kept}), changed only by an edit the display took. A mirror is made from that copy. A display can let a
 * layer go by itself, so each call first asks it whether the layer is still there ({@link LayerHolder}).
 */
public final class DisplayMirrors {
    /** A change through a display's handle to a layer that is another display's mirror: the program changes the layer on its own display. */
    public static final String MIRRORED = "mirrored";
    /** Options that move a layer between frames on its own display: never passed on to a mirror, which is placed by what is given. */
    private static final List<String> OWN_ONLY = List.of("keepPlace", "keepTurn", "keepWorld");

    /** A display a computer reaches, by the name a program gives it. */
    public record Display(String name, DisplayTarget target) {}

    /** What a call gives the program: {@code true}, or {@code false} and why, and maybe a name or an id. */
    public record Answer(List<Object> values) {
        public static final Answer DONE = new Answer(List.of(true));

        static Answer of(@Nullable String why) {
            return why == null ? DONE : new Answer(List.of(false, why));
        }

        static Answer of(@Nullable DisplayTarget.Refusal refused) {
            return refused == null ? DONE : refused.id() == null ? of(refused.why()) : new Answer(List.of(false, refused.why(), refused.id()));
        }

        public boolean done() {
            return values.size() == 1 && Boolean.TRUE.equals(values.getFirst());
        }
    }

    /** A call the program got wrong, or a mirror a display refused: thrown to the program as a Lua error with this message. */
    public static final class Refused extends RuntimeException {
        public Refused(String message) {
            super(message, null, false, false);
        }
    }

    /** A layer as the program made it on a display: its options merged call by call, and its objects by id. */
    private static final class Kept {
        final Map<Object, Object> options = new HashMap<>();
        final SortedMap<String, Map<?, ?>> objects = new TreeMap<>();
    }

    /** A mirrored layer: its own display and the displays it is shown on, by name, in the order they were added. */
    private static final class Mirror {
        final Display owner;
        final Map<String, Display> shownOn = new LinkedHashMap<>();

        Mirror(Display owner) {
            this.owner = owner;
        }
    }

    /** Each display's layers by name, as the program made them there. */
    private final Map<String, Map<String, Kept>> kept = new HashMap<>();
    /** The mirrors, by the owning display's name and the layer's name. */
    private final Map<String, Map<String, Mirror>> mirrors = new HashMap<>();

    /** Forgets every layer and mirror: the computer started or stopped, and its displays let what it drew go (the owner: forgotten at reboot). */
    public synchronized void reset() {
        kept.clear();
        mirrors.clear();
    }

    /** The display {@code name} shows {@code layer} as a mirror of another display's: its owner, or null. */
    synchronized @Nullable Display ownerOf(String name, String layer) {
        for (Map<String, Mirror> byLayer : mirrors.values()) {
            Mirror mirror = byLayer.get(layer);
            if (mirror != null && mirror.shownOn.containsKey(name)) {
                return mirror.owner;
            }
        }
        return null;
    }

    /** The names {@code layer} of the display {@code owner} is mirrored on, in the order they were added; empty for none. */
    public synchronized List<String> mirroredOn(String owner, String layer) {
        Mirror mirror = mirrors.getOrDefault(owner, Map.of()).get(layer);
        return mirror == null ? List.of() : List.copyOf(mirror.shownOn.keySet());
    }

    // ---- The program's calls on a display's handle ----

    /** {@code setLayer} on {@code display}: {@code own} is the display's own edit, made on the computer's thread. */
    public synchronized Answer setLayer(DisplayComputer computer, Display display, String layer, @Nullable Map<?, ?> options,
            DisplayTarget.Edit own) {
        forgetGone(computer, display, layer);
        if (ownerOf(display.name(), layer) != null) {
            return Answer.of(MIRRORED);
        }
        String why = own.apply();
        if (why != null) {
            return Answer.of(why);
        }
        Kept made = layer(display.name(), layer);
        if (options != null) {
            options.forEach((key, value) -> {
                if (!OWN_ONLY.contains(key)) {
                    made.options.put(key, value);
                }
            });
        }
        follow(computer, display, layer, shown -> {
            String privacy = privacy(made, shown);
            return privacy != null ? privacy
                    : shown.target().setLayer(computer, shown.name(), layer, forMirror(options, shown.target().capabilities())).apply();
        });
        return Answer.DONE;
    }

    /** {@code put} on {@code display}. */
    public synchronized Answer put(DisplayComputer computer, Display display, String layer, String id, Map<?, ?> object, DisplayTarget.Edit own) {
        forgetGone(computer, display, layer);
        if (ownerOf(display.name(), layer) != null) {
            return Answer.of(MIRRORED);
        }
        String why = own.apply();
        if (why != null) {
            return Answer.of(why);
        }
        layer(display.name(), layer).objects.put(id, object);
        follow(computer, display, layer, shown -> unsupported(shown, object) ? Displays.UNSUPPORTED
                : shown.target().put(computer, shown.name(), layer, id, object).apply());
        return Answer.DONE;
    }

    /** {@code putAll} on {@code display}: its objects in id order. */
    public synchronized Answer putAll(DisplayComputer computer, Display display, String layer, SortedMap<String, Map<?, ?>> objects,
            DisplayTarget.Batch own) {
        forgetGone(computer, display, layer);
        if (ownerOf(display.name(), layer) != null) {
            return Answer.of(MIRRORED);
        }
        DisplayTarget.Refusal refused = own.apply();
        if (refused != null) {
            return Answer.of(refused);
        }
        layer(display.name(), layer).objects.putAll(objects);
        follow(computer, display, layer, shown -> batch(computer, shown, layer, objects));
        return Answer.DONE;
    }

    /** {@code remove} on {@code display}. */
    public synchronized Answer remove(DisplayComputer computer, Display display, String layer, String id, DisplayTarget.Edit own) {
        forgetGone(computer, display, layer);
        if (ownerOf(display.name(), layer) != null) {
            return Answer.of(MIRRORED);
        }
        String why = own.apply();
        if (why != null) {
            return Answer.of(why);
        }
        Kept made = kept.getOrDefault(display.name(), Map.of()).get(layer);
        if (made != null) {
            made.objects.remove(id);
        }
        follow(computer, display, layer, shown -> shown.target().remove(computer, shown.name(), layer, id).apply());
        return Answer.DONE;
    }

    /**
     * {@code removeLayer} on {@code display}: on its own display it goes from every mirror too, which ends them; on a mirror it ends that
     * one mirror.
     */
    public synchronized Answer removeLayer(DisplayComputer computer, Display display, String layer, DisplayTarget.Edit own) {
        forgetGone(computer, display, layer);
        Display owner = ownerOf(display.name(), layer);
        String why = own.apply();
        if (why != null) {
            return Answer.of(why);
        }
        if (owner != null) {
            end(owner.name(), layer, display.name());
            return Answer.DONE;
        }
        letGo(computer, display.name(), layer);
        return Answer.DONE;
    }

    /**
     * {@code clear} on {@code display}: everything the computer drew there goes; its own layers leave every mirror, and each mirror shown
     * on it ends.
     */
    public synchronized Answer clear(DisplayComputer computer, Display display, DisplayTarget.Edit own) {
        String why = own.apply();
        if (why != null) {
            return Answer.of(why);
        }
        Map<String, Kept> was = kept.remove(display.name());
        Map<String, Mirror> owned = mirrors.remove(display.name());
        if (owned != null) {
            owned.forEach((layer, mirror) -> mirror.shownOn.values().forEach(shown -> takeOff(computer, shown, layer, was == null ? null : was.get(layer))));
        }
        for (String owner : List.copyOf(mirrors.keySet())) {
            for (String layer : List.copyOf(mirrors.get(owner).keySet())) {
                end(owner, layer, display.name());
            }
        }
        return Answer.DONE;
    }

    // ---- display.mirror and display.unmirror ----

    /**
     * {@code display.mirror(layer, { names })}: the layer of {@code displays}' first, shown live on each of the others. A display already
     * showing it is left as it is. A program's mistake, a display of the other dimensions, a private layer and a public display, or a display
     * that refuses the layer (a kind it lacks, a limit, its rate) is {@link Refused}, naming the display, and none of the new mirrors is
     * kept. A layer its own display does not have is {@code false, "no_such_layer"}.
     */
    public synchronized Answer mirror(DisplayComputer computer, String layer, List<Display> displays) {
        if (displays.size() < 2) {
            throw new Refused("display.mirror needs the layer's own display and at least one more");
        }
        Display owner = displays.getFirst();
        displays.forEach(display -> forgetGone(computer, display, layer));
        Display ownedBy = ownerOf(owner.name(), layer);
        if (ownedBy != null) {
            throw new Refused("layer '" + layer + "' on display '" + owner.name() + "' is a mirror of display '" + ownedBy.name() + "'");
        }
        Kept made = kept.getOrDefault(owner.name(), Map.of()).get(layer);
        if (made == null) {
            return Answer.of(NO_SUCH_LAYER);
        }
        Mirror mirror = mirrors.get(owner.name()) == null ? null : mirrors.get(owner.name()).get(layer);
        DisplayCapabilities own = owner.target().capabilities();
        List<Display> added = new ArrayList<>();
        Set<String> named = new LinkedHashSet<>();
        for (Display shown : displays.subList(1, displays.size())) {
            if (shown.name().equals(owner.name()) || !named.add(shown.name()) || mirror != null && mirror.shownOn.containsKey(shown.name())) {
                continue;
            }
            DisplayCapabilities its = shown.target().capabilities();
            if (its.dimensions() != own.dimensions()) {
                throw new Refused("layer '" + layer + "' is " + own.dimensions() + "D and display '" + shown.name() + "' is " + its.dimensions() + "D");
            }
            if (privacy(made, shown) != null) {
                throw new Refused("layer '" + layer + "' is private and display '" + shown.name() + "' is public");
            }
            if (kept.getOrDefault(shown.name(), Map.of()).containsKey(layer) || ownerOf(shown.name(), layer) != null) {
                throw new Refused("display '" + shown.name() + "' already has a layer '" + layer + "'");
            }
            added.add(shown);
        }
        List<Display> shownNow = new ArrayList<>();
        for (Display shown : added) {
            String why = shown.target().setLayer(computer, shown.name(), layer, forMirror(made.options, shown.target().capabilities())).apply();
            if (why == null) {
                shownNow.add(shown);
                if (!made.objects.isEmpty()) {
                    why = batch(computer, shown, layer, made.objects);
                }
            }
            if (why != null) {
                List<String> stayed = new ArrayList<>();
                for (Display back : shownNow) {
                    if (takeOff(computer, back, layer, made) != null) {
                        stayed.add(back.name());
                    }
                }
                throw new Refused("display '" + shown.name() + "' refused layer '" + layer + "': " + why + keptAsOwn(stayed));
            }
        }
        if (!added.isEmpty()) {
            Mirror showing = mirrors.computeIfAbsent(owner.name(), key -> new HashMap<>()).computeIfAbsent(layer, key -> new Mirror(owner));
            added.forEach(shown -> showing.shownOn.put(shown.name(), shown));
        }
        return Answer.DONE;
    }

    /**
     * {@code display.unmirror(layer[, { names }])}: ends the mirrors of {@code layer} shown on the displays named (null: on every display),
     * taking the layer off each. {@code true}, or {@code false}, why and the display that kept it: the mirror ends all the same and the layer
     * stays there as that display's own. Nothing mirrored there is {@code true}.
     */
    public synchronized Answer unmirror(DisplayComputer computer, String layer, @Nullable Set<String> names) {
        Answer answer = Answer.DONE;
        for (String owner : List.copyOf(mirrors.keySet())) {
            Mirror mirror = mirrors.get(owner).get(layer);
            if (mirror == null) {
                continue;
            }
            for (Display shown : List.copyOf(mirror.shownOn.values())) {
                if (names != null && !names.contains(shown.name())) {
                    continue;
                }
                end(owner, layer, shown.name());
                String why = takeOff(computer, shown, layer, kept.getOrDefault(owner, Map.of()).get(layer));
                if (why != null) {
                    if (answer.done()) {
                        answer = new Answer(List.of(false, why, shown.name()));
                    }
                }
            }
        }
        return answer;
    }

    /** {@code display.mirror}'s answer for a layer its own display does not have. */
    public static final String NO_SUCH_LAYER = "no_such_layer";

    // ---- The rules, apart ----

    /** The options a mirror on a display of {@code capabilities} is given: no frame move, and no frame or vessel it does not take. */
    static @Nullable Map<?, ?> forMirror(@Nullable Map<?, ?> options, DisplayCapabilities capabilities) {
        if (options == null) {
            return null;
        }
        Map<Object, Object> out = new HashMap<>(options);
        OWN_ONLY.forEach(out::remove);
        if (out.get("frame") instanceof String frame && !capabilities.frames().contains(frame)) {
            out.remove("frame");
            out.remove("vessel");
        }
        return out;
    }

    /** {@code "private"} when the layer, not made {@code public = true}, would reach the public display {@code shown}; null otherwise. */
    private static @Nullable String privacy(Kept made, Display shown) {
        return shown.target().capabilities().isPublic() && !Boolean.TRUE.equals(made.options.get("public")) ? PRIVATE : null;
    }

    /** The word a mirror refused for privacy gives: the Holo Projector's own. */
    public static final String PRIVATE = "private";

    private static boolean unsupported(Display shown, Map<?, ?> object) {
        return Displays.unsupportedObject(shown.target().capabilities(), object) != null;
    }

    /** A batch of objects on a mirror: why it was refused (and which id), or null. */
    private static @Nullable String batch(DisplayComputer computer, Display shown, String layer, SortedMap<String, Map<?, ?>> objects) {
        String unsupported = Displays.firstUnsupported(shown.target().capabilities(), objects);
        if (unsupported != null) {
            return Displays.UNSUPPORTED + " (object '" + unsupported + "')";
        }
        if (objects.size() > shown.target().mostInBatch()) {
            return Displays.TOO_MANY_OBJECTS;
        }
        DisplayTarget.Refusal refused = shown.target().putAll(computer, shown.name(), layer, objects).apply();
        return refused == null ? null : refused.id() == null ? refused.why() : refused.why() + " (object '" + refused.id() + "')";
    }

    private Kept layer(String display, String layer) {
        return kept.computeIfAbsent(display, key -> new HashMap<>()).computeIfAbsent(layer, key -> new Kept());
    }

    private static boolean holds(DisplayComputer computer, Display display, String layer) {
        return !(display.target() instanceof LayerHolder holder) || holder.holds(computer, display.name(), layer);
    }

    /**
     * Forgets {@code layer} of {@code display}, or of the display it mirrors, once its own display let it go by itself ({@link LayerHolder}):
     * the copy here is of a layer nobody sees, and its {@code public = true} must not reach the next layer of that name. Its mirrors end with
     * it, as they do when the program removes it. A mirror {@code display} let go of ends too, so mirroring there again shows the layer whole.
     */
    private void forgetGone(DisplayComputer computer, Display display, String layer) {
        Display owner = ownerOf(display.name(), layer);
        if (owner != null && !holds(computer, display, layer)) {
            end(owner.name(), layer, display.name());
        }
        Display own = owner == null ? display : owner;
        if (kept.getOrDefault(own.name(), Map.of()).containsKey(layer) && !holds(computer, own, layer)) {
            letGo(computer, own.name(), layer);
        }
    }

    /** Forgets {@code owner}'s {@code layer}, gone from that display, and takes it off every display that mirrors it. */
    private void letGo(DisplayComputer computer, String owner, String layer) {
        Map<String, Kept> layers = kept.get(owner);
        Kept was = layers == null ? null : layers.remove(layer);
        Mirror mirror = mirrors.getOrDefault(owner, Map.of()).get(layer);
        if (mirror != null) {
            for (Display shown : List.copyOf(mirror.shownOn.values())) {
                end(owner, layer, shown.name());
                takeOff(computer, shown, layer, was);
            }
        }
    }

    /**
     * Passes a change the owner took on to each display {@code layer} of {@code owner} is mirrored on. A display that refuses it no longer
     * shows the layer: the mirror ends, the layer is taken off it, and the change is {@link Refused}, naming it, after every other mirror
     * had it.
     */
    private void follow(DisplayComputer computer, Display owner, String layer, Function<Display, String> change) {
        Mirror mirror = mirrors.getOrDefault(owner.name(), Map.of()).get(layer);
        if (mirror == null) {
            return;
        }
        String refused = null;
        Kept made = kept.getOrDefault(owner.name(), Map.of()).get(layer);
        for (Display shown : List.copyOf(mirror.shownOn.values())) {
            String why = holds(computer, shown, layer) ? change.apply(shown) : NO_SUCH_LAYER;
            if (why != null) {
                end(owner.name(), layer, shown.name());
                boolean stays = takeOff(computer, shown, layer, made) != null;
                if (refused == null) {
                    refused = "display '" + shown.name() + "' refused layer '" + layer + "' (" + why + "), so it no longer mirrors it"
                            + (stays ? keptAsOwn(List.of(shown.name())) : "");
                }
            }
        }
        if (refused != null) {
            throw new Refused(refused);
        }
    }

    /**
     * Takes {@code layer} off {@code shown}, which no longer mirrors it: null once it went, else why the display refused (its rate counts a
     * removal too). A layer that stays is the display's own from then on, recorded as the program last made it ({@code as}), so a later
     * mirror onto that display is refused as one already there and the program's own edits there reach it; never left shown and unknown.
     * A display that has no such layer let it go by itself: nothing stays.
     */
    private @Nullable String takeOff(DisplayComputer computer, Display shown, String layer, @Nullable Kept as) {
        String why = shown.target().removeLayer(computer, shown.name(), layer).apply();
        if (NO_SUCH_LAYER.equals(why)) {
            return null;
        }
        if (why != null) {
            Kept copy = layer(shown.name(), layer);
            if (as != null) {
                copy.options.putAll(as.options);
                copy.objects.putAll(as.objects);
            }
        }
        return why;
    }

    /** What a refusal's message adds for the displays that refused to give the layer back: it stays on them as their own. */
    private static String keptAsOwn(List<String> displays) {
        return displays.isEmpty() ? "" : "; it stays on " + displays.stream().map(name -> "'" + name + "'").collect(java.util.stream.Collectors.joining(", "))
                + " as that display's own (its removal was refused)";
    }

    /** Ends the mirror of {@code owner}'s {@code layer} on {@code shown}; the layer there is left to the caller. */
    private void end(String owner, String layer, String shown) {
        Map<String, Mirror> byLayer = mirrors.get(owner);
        Mirror mirror = byLayer == null ? null : byLayer.get(layer);
        if (mirror == null) {
            return;
        }
        mirror.shownOn.remove(shown);
        if (mirror.shownOn.isEmpty()) {
            byLayer.remove(layer);
            if (byLayer.isEmpty()) {
                mirrors.remove(owner);
            }
        }
    }

    /** {@code names} as a list of display names in order, or null when it is not a list of text (keys 1 to n). */
    public static @Nullable List<String> names(Map<?, ?> names) {
        List<String> out = new ArrayList<>();
        for (int i = 1; i <= names.size(); i++) {
            if (!(names.get((double) i) instanceof String name)) {
                return null;
            }
            out.add(name);
        }
        return out;
    }
}
