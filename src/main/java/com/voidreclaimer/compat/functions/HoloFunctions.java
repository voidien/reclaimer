package com.voidreclaimer.compat.functions;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.display.HoloDisplay;
import com.voidreclaimer.display.HoloProjectorBlockEntity;
import com.voidreclaimer.registry.ModRegistries;
import dan200.computercraft.api.lua.LuaFunction;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.resources.ResourceLocation;

/**
 * Lua functions of the Holo Projector. Lines count from 1, as Lua does. Writing text
 * switches the projector to text and {@code setSource} to a readout: the last writer wins.
 */
public class HoloFunctions {
    /** Every line, as a list of strings. */
    @LuaFunction(mainThread = true)
    public final List<String> getLines(HoloProjectorBlockEntity holo) {
        return holo.display().texts();
    }

    /** Line {@code n} (from 1); {@code ""} past the last one. */
    @LuaFunction(mainThread = true)
    public final String getLine(HoloProjectorBlockEntity holo, int n) {
        return holo.display().text(n - 1);
    }

    /** {@code setLines({ "a", "b" })}: replaces all the text; long entries wrap on to the next lines. */
    @LuaFunction(mainThread = true)
    public final void setLines(HoloProjectorBlockEntity holo, Map<?, ?> lines) {
        List<String> texts = new ArrayList<>();
        for (int i = 1; lines.containsKey((double) i); i++) {
            texts.add(String.valueOf(lines.get((double) i)));
        }
        holo.setLines(texts);
    }

    @LuaFunction(mainThread = true)
    public final void clear(HoloProjectorBlockEntity holo) {
        holo.clearLines();
    }

    @LuaFunction(mainThread = true)
    public final double getScale(HoloProjectorBlockEntity holo) {
        return holo.display().scale();
    }

    @LuaFunction(mainThread = true)
    public final double getHeight(HoloProjectorBlockEntity holo) {
        return holo.display().height();
    }

    /** Whether the picture turns to face the viewer. */
    @LuaFunction(mainThread = true)
    public final void setBillboard(HoloProjectorBlockEntity holo, boolean billboard) {
        holo.setBillboard(billboard);
    }

    /**
     * What the projector shows now: {@code "text"}, {@code "readout"}, {@code "model"}, {@code "body"}, {@code "globe"},
     * {@code "ship"} or {@code "map"}, or an addon's mode by its whole id ({@code "addon:gauge"}).
     */
    @LuaFunction(mainThread = true)
    public final String getMode(HoloProjectorBlockEntity holo) {
        return holo.display().modeName();
    }

    /** Every mode this projector can show, by the names {@code getMode} gives (ours bare, an addon's by its whole id), sorted. */
    @LuaFunction(mainThread = true)
    public final List<String> getModes(HoloProjectorBlockEntity holo) {
        return ModRegistries.HOLO_MODES.keySet().stream().map(id -> id.getNamespace().equals(VoidReclaimer.MOD_ID) ? id.getPath() : id.toString()).sorted().toList();
    }

    /** Shows a GeckoLib model, turning slowly: {@code "entity/mining_probe"} (a bare id means ours). {@code false} for a malformed id. */
    @LuaFunction(mainThread = true)
    public final boolean setModel(HoloProjectorBlockEntity holo, String model) {
        ResourceLocation id = ResourceLocation.tryParse(model.indexOf(':') >= 0 ? model : VoidReclaimer.MOD_ID + ":" + model);
        if (id == null) {
            return false;
        }
        holo.setModel(id);
        return true;
    }

    /** Shows each viewer their own body. */
    @LuaFunction(mainThread = true)
    public final void setBody(HoloProjectorBlockEntity holo) {
        holo.setBody();
    }

    /** Shows a miniature of the ship the projector stands on, or else the nearest ship. */
    @LuaFunction(mainThread = true)
    public final void setShip(HoloProjectorBlockEntity holo) {
        holo.setShip();
    }

    /** Shows a top-down map of the blocks around the projector, with dust, players and ships. */
    @LuaFunction(mainThread = true)
    public final void setMap(HoloProjectorBlockEntity holo) {
        holo.setMap();
    }

    /** Shows a map of this dimension's relays and what the lit ones reach, zoomed out to show them all. */
    @LuaFunction(mainThread = true)
    public final void setNetworkMap(HoloProjectorBlockEntity holo) {
        holo.setNetworkMap();
    }

    /**
     * Shows a map of what a Vessel Sensor sees: its reach and the vessels in it, those holding others at their Docking Clamps in green. It
     * reads the sensor {@code pin} points at, or else the nearest, and each picture takes one scan's energy from it; unpowered, the reach goes
     * dark and no vessel is drawn. It needs no computer to keep going.
     */
    @LuaFunction(mainThread = true)
    public final void setContactMap(HoloProjectorBlockEntity holo) {
        holo.setContactMap();
    }

    /** The model shown, or nil when it is showing something else. */
    @Nullable
    @LuaFunction(mainThread = true)
    public final String getModel(HoloProjectorBlockEntity holo) {
        return holo.display().shows(HoloDisplay.Mode.MODEL) ? holo.display().subject() : null;
    }

    /** The chosen readout kind's id. */
    @LuaFunction(mainThread = true)
    public final String getSource(HoloProjectorBlockEntity holo) {
        return holo.display().source().toString();
    }

    /** Back to the nearest block of the kind. */
    @LuaFunction(mainThread = true)
    public final void unpin(HoloProjectorBlockEntity holo) {
        holo.unpin();
    }

    /** Every readout kind's id, sorted. */
    @LuaFunction(mainThread = true)
    public final List<String> getSources(HoloProjectorBlockEntity holo) {
        return ModRegistries.HOLO_READOUTS.keySet().stream().map(ResourceLocation::toString).sorted().toList();
    }
}
