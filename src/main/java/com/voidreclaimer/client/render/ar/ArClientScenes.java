package com.voidreclaimer.client.render.ar;

import com.voidreclaimer.marks.display.Displays;
import com.voidreclaimer.client.ClientResets;
import com.voidreclaimer.marks.ar.ArMirror;
import com.voidreclaimer.network.DisplayScenePayload;

/**
 * What this client's player's computers draw in the world through the HUD Link Mk II (docs/design/ui.md, "Display scene API"; the
 * {@code ar-api} and {@code display-core} PRs): the server's changes to the {@code world} display ({@link DisplayScenePayload}) applied in
 * order to one {@link ArMirror}. Nothing draws it yet: that is the {@code ar-render} PR's {@code ArRenderer}. Emptied as the player leaves
 * the world. Client main thread only.
 */
public final class ArClientScenes {
    private static final ArMirror MIRROR = new ArMirror(Displays.WORLD_ID);

    static {
        // Layers, not shapes: a layer with no shapes is held too. Sent by the server (a startup program draws as the player joins), so
        // not a leak straight after joining.
        ClientResets.registerSent("ar groups", () -> MIRROR.computers().values().stream().mapToInt(java.util.Map::size).sum(), () -> null, MIRROR::clear);
    }

    private ArClientScenes() {}

    /** Installed as {@link DisplayScenePayload#clientHandler}: a change to another display is let be. */
    public static void onChange(DisplayScenePayload payload) {
        MIRROR.apply(payload.change());
    }

    /** What the client holds now: for the renderer, {@code /vrclient} and a test. */
    public static ArMirror mirror() {
        return MIRROR;
    }
}
