package com.voidreclaimer.marks;

import com.voidreclaimer.api.display.DisplayTarget;
import com.voidreclaimer.marks.ar.ArScene;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiPredicate;
import javax.annotation.Nullable;

/**
 * One player's program panels ({@link ProgramPanel}, docs/design/ui.md, "HUD Link"): one panel a computer, stacked in the order the
 * computers first drew, and the limits they share. A panel's lines and gauges are the shown objects of the computer's {@code "hud"}
 * display scene ({@link HudScene}), the only way a program draws here since {@code display-hud-retire}. {@code cc.hudLines} lines and
 * {@code cc.hudGauges} gauges is the total over all of the player's computers, not each one's: a new line past it is refused, a line already
 * there may always change. Each panel keeps the boot of its computer it was drawn in ({@code ComputerBoots}); a draw from a later boot starts
 * the panel afresh, so nothing a computer drew before it rebooted stays. Pure; kept by {@link ProgramHud} on the server thread.
 */
public final class ProgramPanels {
    /** Refusals, as a program reads them. */
    public static final String NO_SUCH_LINE = "no_such_line";
    public static final String NO_SUCH_GAUGE = "no_such_gauge";
    public static final String TOO_MANY_LINES = "too_many_lines";
    public static final String TOO_MANY_GAUGES = "too_many_gauges";

    /** A row or slot another object of the computer's {@code "hud"} scene holds (the {@code display-hud2d} PR). */
    public static final String TAKEN = "taken";

    /** A computer's panel, its {@code "hud"} display scene ({@link HudScene}) and the boot they were drawn in. */
    private record Drawn(long boot, ProgramPanel panel, HudScene scene) {}

    private final Map<Integer, Drawn> byComputer = new LinkedHashMap<>();

    /** The panels, in the order they stack; a computer whose every layer is hidden shows none. */
    public List<ProgramPanel> panels() {
        return byComputer.values().stream().map(Drawn::panel).filter(panel -> !panel.isEmpty()).toList();
    }

    /** Computer {@code computer}'s {@code "hud"} scene, or null when it has none. */
    public @Nullable HudScene scene(int computer) {
        Drawn drawn = byComputer.get(computer);
        return drawn == null ? null : drawn.scene();
    }

    public boolean isEmpty() {
        return byComputer.isEmpty();
    }

    /** Lines shown over all the computers. */
    public int lines() {
        return byComputer.values().stream().mapToInt(drawn -> drawn.panel().lines().size()).sum();
    }

    /** Gauges shown over all the computers. */
    public int gauges() {
        return byComputer.values().stream().mapToInt(drawn -> drawn.panel().gauges().size()).sum();
    }

    /** The ids of the computers with a panel. */
    public List<Integer> computers() {
        return List.copyOf(byComputer.keySet());
    }

    /** Takes computer {@code computer}'s panel away; whether it had one. */
    public boolean clear(int computer) {
        return byComputer.remove(computer) != null;
    }

    /** Takes away every panel whose computer and boot {@code gone} says are gone; whether any went. */
    public boolean dropIf(BiPredicate<Integer, Long> gone) {
        return byComputer.entrySet().removeIf(entry -> gone.test(entry.getKey(), entry.getValue().boot()));
    }

    /** The computer's panel to draw on in boot {@code boot}: its own, retitled, or an empty one when it has none from this boot. */
    private ProgramPanel current(int computer, long boot, String title) {
        Drawn drawn = byComputer.get(computer);
        return drawn == null || drawn.boot() != boot ? ProgramPanel.empty(computer, title) : drawn.panel().titled(title);
    }

    /** The computer's scene to draw on in boot {@code boot}: its own, or a new one when it has none from this boot. */
    private HudScene currentScene(int computer, long boot) {
        Drawn drawn = byComputer.get(computer);
        return drawn == null || drawn.boot() != boot ? new HudScene() : drawn.scene();
    }

    /** What the computer drew in an earlier boot, which a draw now replaces: counted out of the totals. */
    private ProgramPanel stale(int computer, long boot) {
        Drawn drawn = byComputer.get(computer);
        return drawn == null || drawn.boot() == boot ? ProgramPanel.empty(computer, "") : drawn.panel();
    }

    private void store(int computer, long boot, ProgramPanel panel, HudScene scene) {
        if (panel.isEmpty() && scene.isEmpty()) {
            byComputer.remove(computer);
        } else {
            byComputer.put(computer, new Drawn(boot, panel, scene));
        }
    }

    // The "hud" display (display-hud2d): a scene of layers whose shown objects are this panel's lines and gauges; every limit is over all
    // of the player's computers. A row or slot is one object's at most (TAKEN), so a hidden layer's objects are never on the panel.

    /**
     * Makes the layer {@code layer} of computer {@code computer}'s scene, or shows or hides it ({@code shown} null: as it is; a new layer is
     * shown). Hiding takes its lines and gauges off the panel and keeps them; showing puts them back, refused whole when they would pass
     * {@code mostLines} or {@code mostGauges} over the player's computers. A new layer past {@code mostLayers} is refused.
     */
    public @Nullable String setLayer(int computer, long boot, String title, String layer, @Nullable Boolean shown, int mostLayers,
            int mostLines, int mostGauges) {
        ProgramPanel panel = current(computer, boot, title);
        HudScene scene = currentScene(computer, boot);
        HudScene.Layer found = scene.layer(layer);
        if (found == null) {
            if (scene.layerCount() >= mostLayers) {
                return ArScene.TOO_MANY_GROUPS;
            }
            scene.add(layer, shown == null || shown);
            store(computer, boot, panel, scene);
            return null;
        }
        if (shown != null && shown != found.shown) {
            if (shown) {
                int newGauges = (int) found.objects.values().stream().filter(HudScene.Item::gauge).count();
                int newLines = (int) found.objects.values().stream().filter(item -> !item.gauge() && !item.feed()).count();
                ProgramPanel old = stale(computer, boot);
                if (newLines > 0 && lines() - old.lines().size() + newLines > mostLines) {
                    return TOO_MANY_LINES;
                }
                if (newGauges > 0 && gauges() - old.gauges().size() + newGauges > mostGauges) {
                    return TOO_MANY_GAUGES;
                }
                for (HudScene.Item item : found.objects.values()) {
                    panel = drawn(panel, item);
                }
            } else {
                for (HudScene.Item item : found.objects.values()) {
                    panel = erased(panel, item);
                }
            }
            found.shown = shown;
        }
        store(computer, boot, panel, scene);
        return null;
    }

    /**
     * Puts {@code item} in the layer {@code layer} as {@code id}, or in place of the one of that id, and on the panel when the layer is shown.
     * Refused: {@code no_such_layer}, {@link #TAKEN} for a row or slot another object holds, {@link #TOO_MANY_LINES} or
     * {@link #TOO_MANY_GAUGES} for a new one past the player's computers' {@code mostLines} or {@code mostGauges}.
     */
    public @Nullable String putObject(int computer, long boot, String title, String layer, String id, HudScene.Item item, int mostLines,
            int mostGauges) {
        ProgramPanel panel = current(computer, boot, title);
        HudScene scene = currentScene(computer, boot);
        HudScene.Layer into = scene.layer(layer);
        if (into == null) {
            return ArScene.NO_SUCH_GROUP;
        }
        if (scene.takenByOther(item, layer, id)) {
            return TAKEN;
        }
        if (into.shown) {
            HudScene.Item old = into.objects.get(id);
            ProgramPanel without = old == null ? panel : erased(panel, old);
            ProgramPanel stale = stale(computer, boot);
            if (item.feed()) {
                // One picture a panel, held by one object (TAKEN above): it counts toward no row or gauge.
            } else if (item.gauge()) {
                if (!without.hasGauge(item.index())
                        && gauges() - stale.gauges().size() - panel.gauges().size() + without.gauges().size() >= mostGauges) {
                    return TOO_MANY_GAUGES;
                }
            } else if (!without.hasLine(item.index())
                    && lines() - stale.lines().size() - panel.lines().size() + without.lines().size() >= mostLines) {
                return TOO_MANY_LINES;
            }
            panel = drawn(without, item);
        }
        into.objects.put(id, item);
        store(computer, boot, panel, scene);
        return null;
    }

    /** One object of a {@code putAll}: its id and its placed item, or null and why it was refused before it reached the scene. */
    public record Entry(String id, @Nullable HudScene.Item item, @Nullable String why) {}

    /**
     * {@code putAll} (the {@code display-putall} PR): puts each of {@code objects}, in their order, as {@link #putObject} puts one. When one
     * is refused (or one throws), the computer's panel and scene are put back as they were and the answer is its refusal with its id: nothing changes.
     */
    public @Nullable DisplayTarget.Refusal putObjects(int computer, long boot, String title, String layer, List<Entry> objects, int mostLines,
            int mostGauges) {
        Drawn before = byComputer.get(computer);
        Drawn saved = before == null ? null : new Drawn(before.boot(), before.panel(), before.scene().copy());
        boolean done = false;
        try {
            for (Entry entry : objects) {
                String why = entry.item() == null ? (entry.why() == null ? ArScene.BAD_SHAPE : entry.why())
                        : putObject(computer, boot, title, layer, entry.id(), entry.item(), mostLines, mostGauges);
                if (why != null) {
                    return new DisplayTarget.Refusal(why, entry.id());
                }
            }
            done = true;
            return null;
        } finally {
            // A refusal, or a throw mid-batch: the panel and scene go back as they were.
            if (!done) {
                if (saved == null) {
                    byComputer.remove(computer);
                } else {
                    byComputer.put(computer, saved);
                }
            }
        }
    }

    /** Takes the object {@code id} out of the layer {@code layer}, and off the panel: {@code no_such_layer}, {@code no_such_object}. */
    public @Nullable String removeObject(int computer, long boot, String title, String layer, String id) {
        ProgramPanel panel = current(computer, boot, title);
        HudScene scene = currentScene(computer, boot);
        HudScene.Layer from = scene.layer(layer);
        if (from == null) {
            return ArScene.NO_SUCH_GROUP;
        }
        HudScene.Item old = from.objects.remove(id);
        if (old == null) {
            return ArScene.NO_SUCH_SHAPE;
        }
        store(computer, boot, from.shown ? erased(panel, old) : panel, scene);
        return null;
    }

    /** Takes the layer {@code layer} away with its objects: {@code no_such_layer}. */
    public @Nullable String removeLayer(int computer, long boot, String title, String layer) {
        ProgramPanel panel = current(computer, boot, title);
        HudScene scene = currentScene(computer, boot);
        HudScene.Layer gone = scene.layer(layer);
        if (gone == null) {
            return ArScene.NO_SUCH_GROUP;
        }
        if (gone.shown) {
            for (HudScene.Item item : gone.objects.values()) {
                panel = erased(panel, item);
            }
        }
        scene.removeLayer(layer);
        store(computer, boot, panel, scene);
        return null;
    }

    private static ProgramPanel drawn(ProgramPanel panel, HudScene.Item item) {
        return switch (item) {
            case HudScene.Text text -> panel.withLine(text.index(), text.line());
            case HudScene.Bar bar -> panel.withGauge(bar.index(), bar.bar());
            case HudScene.Feed feed -> panel.withFeed(feed.camera());
        };
    }

    private static ProgramPanel erased(ProgramPanel panel, HudScene.Item item) {
        if (item.feed()) {
            return panel.withFeed(ProgramPanel.NO_FEED);
        }
        return item.gauge() ? panel.withGauge(item.index(), null) : panel.withLine(item.index(), null);
    }
}
