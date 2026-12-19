package com.voidreclaimer.compat.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.station.BayShape;
import com.voidreclaimer.station.RepairBayBlockEntity;
import com.voidreclaimer.station.RepairBays;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.GenericPeripheral;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import net.minecraft.core.BlockPos;

/** Lua functions of the Repair Bay (CC: Tweaked generic peripheral). The rest of its work (getWork, start, stop) comes in crash plan PR 10. */
public final class RepairBayPeripheral implements GenericPeripheral {
    @Override
    public String id() {
        return VoidReclaimer.id("repair_bay").toString();
    }

    /**
     * Whether the bay is formed and why not: {@code formed} (boolean); {@code status}: formed, open (a gap in the frame, or no box round
     * the bay), too_small, too_big, unloaded (part of the frame is not loaded: the bay keeps what it was) or on_ship (built aboard a
     * vessel), and once formed holding (the one vessel wholly inside, held still), crowded (two or more inside: none held) or let_go (the
     * one inside was let go, until it leaves); while holding, working (repairing it), short (work is left the bay can't pay for) and done
     * (repaired and let go, until it leaves); {@code minSide} and {@code maxSide}; with a box, {@code size} {x, y, z} and its corners
     * {@code min} and {@code max}; with a gap or a cell not loaded, {@code at} {x, y, z}; holding, {@code vessel}, its name ("" for an
     * unnamed one); short, {@code lack}: {@code {dust = kind}}, {@code {item = id}} or {@code {energy = FE a block}}.
     */
    @LuaFunction(mainThread = true)
    public final Map<String, Object> getStatus(RepairBayBlockEntity bay) {
        Map<String, Object> out = new HashMap<>();
        out.put("formed", bay.isFormed());
        out.put("status", bay.status().name().toLowerCase(Locale.ROOT));
        out.put("minSide", BayShape.MIN_SIDE);
        out.put("maxSide", RepairBays.maxSide());
        BayShape.Box box = bay.box();
        if (box != null) {
            out.put("size", Map.of("x", box.sizeX(), "y", box.sizeY(), "z", box.sizeZ()));
            out.put("min", xyz(box.min()));
            out.put("max", xyz(box.max()));
        }
        if (bay.at() != null) {
            out.put("at", xyz(bay.at()));
        }
        if (bay.held() != null) {
            out.put("vessel", bay.heldName());
        }
        if (bay.status() == RepairBayBlockEntity.Status.SHORT) {
            if (bay.energyShort() > 0) {
                out.put("lack", Map.of("energy", bay.energyShort()));
            } else {
                bay.lack().ifPresent(lack -> out.put("lack", Map.of(lack.dust() ? "dust" : "item", lack.id().toString())));
            }
        }
        return out;
    }

    private static Map<String, Object> xyz(BlockPos pos) {
        return Map.of("x", pos.getX(), "y", pos.getY(), "z", pos.getZ());
    }
}
