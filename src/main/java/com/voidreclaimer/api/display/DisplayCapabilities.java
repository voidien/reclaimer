package com.voidreclaimer.api.display;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * What a kind of display can draw, as a program reads it with a handle's {@code getCapabilities()} (docs/CC_PERIPHERALS.md, "The display
 * API"): a program asks this instead of naming the display's kind, and a {@code put} of a kind, or a {@code setLayer} in a frame, that is
 * not listed here is refused {@code unsupported} before the target sees it, never drawn as something else.
 *
 * @param dimensions 2 or 3
 * @param kinds      the kinds of object it draws, by the {@code kind} a program writes ({@code "box"}, {@code "text"}, ...)
 * @param frames     the frames a layer can be in ({@code "world"}, {@code "body"}, ...)
 * @param units      what its coordinates are in ({@code "blocks"}; a 2D display's {@code "cells"}, {@code "pixels"} or {@code "0..1"})
 * @param events     the events it sends a program; empty for none
 * @param isPublic   whether others than the computer's player see it (a monitor, a projector), or only that player (the HUD, the world)
 */
public record DisplayCapabilities(int dimensions, List<String> kinds, List<String> frames, List<String> units, List<String> events,
        boolean isPublic) {
    public DisplayCapabilities {
        if (dimensions != 2 && dimensions != 3) {
            throw new IllegalArgumentException("a display of " + dimensions + " dimensions");
        }
        kinds = List.copyOf(kinds);
        frames = List.copyOf(frames);
        units = List.copyOf(units);
        events = List.copyOf(events);
    }

    /** As a program reads it: {@code dimensions}, {@code kinds}, {@code frames}, {@code units}, {@code events} and {@code public}. */
    public Map<String, Object> table() {
        Map<String, Object> table = new LinkedHashMap<>();
        table.put("dimensions", dimensions);
        table.put("kinds", kinds);
        table.put("frames", frames);
        table.put("units", units);
        table.put("events", events);
        table.put("public", isPublic);
        return table;
    }
}
