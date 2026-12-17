package com.voidreclaimer.compat.cc;

import com.voidreclaimer.ship.balance.ShipBalance;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

/**
 * What the Helm's {@code getBalance()} gives a computer (docs/design/ui.md, "The balance view"), as the plain tables Lua gets: no CC and
 * no Sable class here, so the table can be unit tested. Points in the ship's own blocks unless named {@code World}; each point is a table
 * {@code {x, y, z}}, as the Helm's {@code getApproach} gives its {@code point}.
 */
final class BalanceReadings {
    private BalanceReadings() {}

    /**
     * {@code ship} (Sable's id, as the Vessel Sensor gives it), {@code mass}, {@code centre} (the centre of mass in the ship's own blocks),
     * {@code centreWorld} (the same point in the world), {@code offCentreLimit} ({@link ShipBalance#OFF_CENTRE}), {@code thrusters} (one
     * per thruster aboard: {@code pos}, its block; {@code at}, where it pushes from; {@code push}, the unit way it pushes the ship in the
     * ship's own frame; {@code force} now and {@code maxForce} at full; {@code miss}, how far its line passes from the centre;
     * {@code offCentre}) and {@code combined} (one per way some thruster pushes, in {@code Direction}'s order: {@code way}, a face's name;
     * {@code at}, a point the combined line runs through; {@code maxForce}, the full forces summed; {@code miss}; {@code offCentre}, the
     * line the balance view draws red: the ship turns when it pushes that way).
     */
    static Map<String, Object> table(ShipBalance balance) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("ship", balance.ship().toString());
        out.put("mass", balance.mass());
        out.put("centre", xyz(balance.centreLocal()));
        out.put("centreWorld", xyz(balance.centreWorld()));
        out.put("offCentreLimit", ShipBalance.OFF_CENTRE);
        List<Map<String, Object>> thrusters = new ArrayList<>(balance.thrusters().size());
        for (ShipBalance.Thruster thruster : balance.thrusters()) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("pos", xyz(thruster.pos()));
            row.put("at", xyz(thruster.at()));
            row.put("push", xyz(thruster.push()));
            row.put("force", thruster.force());
            row.put("maxForce", thruster.maxForce());
            row.put("miss", thruster.miss());
            row.put("offCentre", thruster.offCentre());
            thrusters.add(row);
        }
        out.put("thrusters", thrusters);
        List<Map<String, Object>> combined = new ArrayList<>();
        for (ShipBalance.Combined line : balance.combined()) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("way", line.way().getSerializedName());
            row.put("at", xyz(line.at()));
            row.put("maxForce", line.maxForce());
            row.put("miss", line.miss());
            row.put("offCentre", line.offCentre());
            combined.add(row);
        }
        out.put("combined", combined);
        return out;
    }

    private static Map<String, Object> xyz(Vec3 at) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("x", at.x);
        out.put("y", at.y);
        out.put("z", at.z);
        return out;
    }

    private static Map<String, Object> xyz(BlockPos pos) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("x", pos.getX());
        out.put("y", pos.getY());
        out.put("z", pos.getZ());
        return out;
    }
}
