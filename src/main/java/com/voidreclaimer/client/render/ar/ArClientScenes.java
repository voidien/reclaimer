package com.voidreclaimer.client.render.ar;

import com.voidreclaimer.marks.display.Displays;
import com.voidreclaimer.client.ClientResets;
import com.voidreclaimer.marks.ar.ArMirror;
import com.voidreclaimer.marks.display.DisplayChange;
import com.voidreclaimer.network.DisplayScenePayload;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;

/**
 * What this client's player's computers draw in the world through the HUD Link Mk II (docs/design/ui.md, "Display scene API"; the
 * {@code ar-api} and {@code display-core} PRs): the server's changes to the {@code world} display ({@link DisplayScenePayload}) applied in
 * order to one {@link ArMirror}, drawn by {@link ArRenderer} (the {@code ar-render} PR). Emptied as the player leaves
 * the world. Client main thread only.
 */
public final class ArClientScenes {
    private static final ArMirror MIRROR = new ArMirror(Displays.WORLD_ID);
    /** The game time of each computer's last change to the world display, for {@code /vrclient ar}. */
    private static final Map<Integer, Long> CHANGED = new HashMap<>();

    static {
        // Layers, not shapes: a layer with no shapes is held too. Sent by the server (a startup program draws as the player joins), so
        // not a leak straight after joining.
        ClientResets.registerSent("ar groups", () -> MIRROR.computers().values().stream().mapToInt(Map::size).sum(), () -> null, () -> {
            MIRROR.clear();
            CHANGED.clear();
        });
    }

    private ArClientScenes() {}

    /** Installed as {@link DisplayScenePayload#clientHandler}: a change to another display is let be. */
    public static void onChange(DisplayScenePayload payload) {
        DisplayChange change = payload.change();
        MIRROR.apply(change);
        ClientLevel level = Minecraft.getInstance().level;
        if (change.display().equals(Displays.WORLD_ID) && level != null) {
            if (change instanceof DisplayChange.ClearAll) {
                CHANGED.clear();
            } else {
                CHANGED.put(computer(change), level.getGameTime());
            }
        }
    }

    private static int computer(DisplayChange change) {
        return switch (change) {
            case DisplayChange.Layer layer -> layer.computer();
            case DisplayChange.RemoveLayer remove -> remove.computer();
            case DisplayChange.Put put -> put.computer();
            case DisplayChange.Remove remove -> remove.computer();
            case DisplayChange.Clear clear -> clear.computer();
            case DisplayChange.ClearAll all -> -1;
        };
    }

    /** The game time of each computer's last change to the world display, as this client heard it: for {@code /vrclient ar}. */
    public static Map<Integer, Long> changed() {
        return Collections.unmodifiableMap(CHANGED);
    }

    /** What the client holds now: for the renderer, {@code /vrclient} and a test. */
    public static ArMirror mirror() {
        return MIRROR;
    }
}
