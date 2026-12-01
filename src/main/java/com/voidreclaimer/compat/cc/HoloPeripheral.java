package com.voidreclaimer.compat.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.display.HoloDisplay;
import com.voidreclaimer.display.HoloProjectorBlockEntity;
import com.voidreclaimer.display.HoloText;
import com.voidreclaimer.registry.ModRegistries;
import dan200.computercraft.api.lua.IArguments;
import dan200.computercraft.api.lua.LuaException;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.lua.MethodResult;
import dan200.computercraft.api.peripheral.GenericPeripheral;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.core.Vec3i;
import net.minecraft.resources.ResourceLocation;

/**
 * Lua functions of the Holo Projector (CC: Tweaked generic peripheral). Lines count from 1, as Lua does. Writing text
 * switches the projector to text and {@code setSource} to a readout: the last writer wins.
 */
public final class HoloPeripheral implements GenericPeripheral {
    /** The longest subject {@code setMode} hands an addon's mode, in characters: it is saved with the block and sent to every client. */
    public static final int MAX_SUBJECT = 256;

    @Override
    public String id() {
        return VoidReclaimer.id("holo_projector").toString();
    }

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

    /** {@code setLine(n, text[, color])}: writes one line; {@code true}, or {@code false} and why. Text is cut at the line length. */
    @LuaFunction(mainThread = true)
    public final MethodResult setLine(HoloProjectorBlockEntity holo, IArguments args) throws LuaException {
        int n = args.getInt(0);
        String text = args.getString(1);
        int color = args.get(2) == null ? HoloDisplay.NO_COLOR : color(args.get(2));
        return holo.setLine(n - 1, text, color) ? MethodResult.of(true) : MethodResult.of(false, "no_such_line");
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

    /** The colour of lines that have none of their own: 0xRRGGBB, {@code "#RRGGBB"} or a dye name. */
    @LuaFunction(mainThread = true)
    public final void setColor(HoloProjectorBlockEntity holo, IArguments args) throws LuaException {
        holo.setColor(color(args.get(0)));
    }

    @LuaFunction(mainThread = true)
    public final double getScale(HoloProjectorBlockEntity holo) {
        return holo.display().scale();
    }

    /** Size of the picture, 0.25 to 4 (held to that range). Not a number ({@code 0/0}) is refused, as the Helm refuses it. */
    @LuaFunction(mainThread = true)
    public final void setScale(HoloProjectorBlockEntity holo, double scale) throws LuaException {
        holo.setScale((float) number(scale));
    }

    @LuaFunction(mainThread = true)
    public final double getHeight(HoloProjectorBlockEntity holo) {
        return holo.display().height();
    }

    /** Blocks above the projector, 0 to 4 (held to that range). Not a number ({@code 0/0}) is refused, as the Helm refuses it. */
    @LuaFunction(mainThread = true)
    public final void setHeight(HoloProjectorBlockEntity holo, double height) throws LuaException {
        holo.setHeight((float) number(height));
    }

    /**
     * The number as given, or CC's own error for not a number: the range only holds a real number, and a NaN would be saved, synced and
     * leave the picture nowhere to be drawn.
     */
    private static double number(double value) throws LuaException {
        if (Double.isNaN(value)) {
            throw new LuaException("bad argument #1 (number expected, got nan)");
        }
        return value;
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

    /**
     * {@code setMode(mode[, subject])}: shows a registered mode from now on, as {@code setSource} chooses a readout (a bare id means
     * ours); the subject is the mode's own setting, handed to an addon's mode as it is. A built-in mode is set up as its own function
     * sets it: {@code "model"} needs a model id, {@code "globe"} a globe's name, {@code "map"} takes {@code "network"}, {@code "contacts"} or nothing,
     * and the others no subject. {@code true}, or {@code false} and why: {@code "unknown_mode"}, {@code "bad_subject"},
     * {@code "unknown_globe"}.
     */
    @LuaFunction(mainThread = true)
    public final MethodResult setMode(HoloProjectorBlockEntity holo, String mode, Optional<String> subject) {
        ResourceLocation id = ResourceLocation.tryParse(mode.indexOf(':') >= 0 ? mode : VoidReclaimer.MOD_ID + ":" + mode);
        if (id == null || !ModRegistries.HOLO_MODES.containsKey(id)) {
            return MethodResult.of(false, "unknown_mode");
        }
        String what = subject.orElse("");
        if (what.length() > MAX_SUBJECT) {
            return MethodResult.of(false, "bad_subject");
        }
        if (id.equals(HoloDisplay.Mode.MODEL)) {
            return !what.isEmpty() && setModel(holo, what) ? MethodResult.of(true) : MethodResult.of(false, "bad_subject");
        }
        if (id.equals(HoloDisplay.Mode.GLOBE)) {
            return setGlobe(holo, what);
        }
        if (id.equals(HoloDisplay.Mode.MAP)) {
            if (what.equals(HoloDisplay.NETWORK)) {
                holo.setNetworkMap();
            } else if (what.equals(HoloDisplay.CONTACTS)) {
                holo.setContactMap();
            } else if (what.isEmpty()) {
                holo.setMap();
            } else {
                return MethodResult.of(false, "bad_subject");
            }
            return MethodResult.of(true);
        }
        // Our other modes have no subject; an addon's reads its own.
        holo.show(id, id.getNamespace().equals(VoidReclaimer.MOD_ID) ? "" : what);
        return MethodResult.of(true);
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

    /** Shows a globe with its live progress: {@code "dyson"} or {@code "earth"}. {@code true}, or {@code false} and why. */
    @LuaFunction(mainThread = true)
    public final MethodResult setGlobe(HoloProjectorBlockEntity holo, String globe) {
        return holo.setGlobe(globe) ? MethodResult.of(true) : MethodResult.of(false, "unknown_globe");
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

    /** Shows a readout from now on; see {@code getSources()}. {@code true}, or {@code false} and why. */
    @LuaFunction(mainThread = true)
    public final MethodResult setSource(HoloProjectorBlockEntity holo, String source) {
        ResourceLocation id = ResourceLocation.tryParse(source.indexOf(':') >= 0 ? source : VoidReclaimer.MOD_ID + ":" + source);
        if (id == null || !ModRegistries.HOLO_READOUTS.containsKey(id)) {
            return MethodResult.of(false, "unknown_source");
        }
        holo.setSource(id);
        return MethodResult.of(true);
    }

    /**
     * Pins the readout to the block at this offset from the projector ({@code x, y, z}): a kind that reads the nearest such
     * block reads that one only, and shows nothing while it is not there; {@code device} reads it in place of the projector's
     * neighbours; a contact map reads the Vessel Sensor there. Kept through every change of readout until {@code unpin()}. {@code true}, or {@code false, "out_of_reach"} for
     * the projector itself or a block further than the readout range.
     */
    @LuaFunction(mainThread = true)
    public final MethodResult pin(HoloProjectorBlockEntity holo, int x, int y, int z) {
        return holo.pinTo(new Vec3i(x, y, z)) ? MethodResult.of(true) : MethodResult.of(false, "out_of_reach");
    }

    /** Back to the nearest block of the kind. */
    @LuaFunction(mainThread = true)
    public final void unpin(HoloProjectorBlockEntity holo) {
        holo.unpin();
    }

    /** {@code x, y, z}: the offset the readout is pinned to, or nil for none. */
    @LuaFunction(mainThread = true)
    public final MethodResult getPin(HoloProjectorBlockEntity holo) {
        Vec3i pin = holo.pin();
        return pin == null ? MethodResult.of() : MethodResult.of(pin.getX(), pin.getY(), pin.getZ());
    }

    /** Every readout kind's id, sorted. */
    @LuaFunction(mainThread = true)
    public final List<String> getSources(HoloProjectorBlockEntity holo) {
        return ModRegistries.HOLO_READOUTS.keySet().stream().map(ResourceLocation::toString).sorted().toList();
    }

    /** {@code lines, chars}: how much text fits. */
    @LuaFunction(mainThread = true)
    public final MethodResult getSize(HoloProjectorBlockEntity holo) {
        return MethodResult.of(HoloDisplay.MAX_LINES, HoloDisplay.MAX_CHARS);
    }

    private static int color(Object value) throws LuaException {
        Integer color = HoloText.color(value);
        if (color == null) {
            throw new LuaException("Expected a colour: 0xRRGGBB, \"#RRGGBB\" or a dye name");
        }
        return color;
    }
}
