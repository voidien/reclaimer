package com.voidreclaimer.compat.cc;

import com.voidreclaimer.Config;
import com.voidreclaimer.asteroid.OreProspector;
import com.voidreclaimer.ship.Ships;
import dan200.computercraft.api.lua.LuaException;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.IPeripheral;
import dan200.computercraft.api.turtle.AbstractTurtleUpgrade;
import dan200.computercraft.api.turtle.ITurtleAccess;
import dan200.computercraft.api.turtle.TurtleSide;
import dan200.computercraft.api.turtle.TurtleUpgradeType;
import dan200.computercraft.api.upgrades.UpgradeType;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;

/**
 * The Ore Prospector as a turtle upgrade (CC track, item 3): a turtle that carries the module gets a peripheral on that side whose
 * {@code scan()} gives what the module marks for a body, the nearest block of each ore in reach through any rock. The upgrade is the existing
 * module item, listed in the datapack entry {@code computercraft/turtle_upgrade/ore_prospector.json}; its type is registered with CC's own
 * registry of turtle upgrade types ({@link CCCompat#registerUpgradeTypes}). A turtle has no energy meter, so a scan burns the turtle's fuel
 * instead ({@link Config#PROSPECTOR_TURTLE_FUEL}, the owner's answer "a cooldown or fuel cost"), as the Drilling Turtle's dig does.
 */
public final class ProspectorTurtleUpgrade extends AbstractTurtleUpgrade {
    public static final UpgradeType<ProspectorTurtleUpgrade> TYPE = UpgradeType.simpleWithCustomItem(ProspectorTurtleUpgrade::new);

    ProspectorTurtleUpgrade(ItemStack stack) {
        super(TurtleUpgradeType.PERIPHERAL, "upgrade.void_reclaimer.ore_prospector.adjective", stack);
    }

    @Override
    public UpgradeType<ProspectorTurtleUpgrade> getType() {
        return TYPE;
    }

    @Nullable
    @Override
    public IPeripheral createPeripheral(ITurtleAccess turtle, TurtleSide side) {
        return new Peripheral(turtle);
    }

    /** The peripheral a turtle with the upgrade has on its side. */
    public static final class Peripheral implements IPeripheral {
        private final ITurtleAccess turtle;

        Peripheral(ITurtleAccess turtle) {
            this.turtle = turtle;
        }

        @Override
        public String getType() {
            return "void_reclaimer:ore_prospector";
        }

        @Override
        public boolean equals(@Nullable IPeripheral other) {
            return other instanceof Peripheral peripheral && peripheral.turtle == turtle;
        }

        /**
         * The nearest block of each ore within {@link #getRange()} of the turtle, nearest first: {@code x}, {@code y}, {@code z} (blocks from
         * the turtle, x east, y up, z south), {@code block} (the ore's id) and {@code distance}. It reads the real blocks, so a vein that has
         * been mined is gone from it, and only chunks that are loaded. On a vessel it is from the vessel's place in the world; a turtle in a
         * vessel's plot with no vessel reads nothing. Each scan burns {@link #getScanFuel()} of the turtle's fuel, even one that finds nothing;
         * a turtle with less gets the error "Out of fuel" and no scan.
         */
        @LuaFunction(mainThread = true)
        public final List<Map<String, Object>> scan() throws LuaException {
            if (!(turtle.getLevel() instanceof ServerLevel level)) {
                return List.of();
            }
            BlockPos at = turtle.getPosition();
            Vec3 from = Ships.worldCentre(level, at);
            if (from == null) {
                return List.of();
            }
            int fuel = getScanFuel();
            if (fuel > 0) {
                if (turtle.getFuelLevel() < fuel) {
                    throw new LuaException("Out of fuel");
                }
                turtle.consumeFuel(fuel);
            }
            List<ProspectorReadings.Seen> seen = OreProspector.scan(level, from, getRange()).stream()
                    .map(mark -> new ProspectorReadings.Seen(mark.at(), BuiltInRegistries.BLOCK.getKey(mark.block()))).toList();
            return ProspectorReadings.marks(seen, BlockPos.containing(from), from);
        }

        /** How far {@link #scan()} reaches, in blocks. */
        @LuaFunction
        public final int getRange() {
            return Config.PROSPECTOR_RANGE.get();
        }

        /** What one {@link #scan()} burns of the turtle's fuel: 0 when the turtle needs no fuel (CC's {@code need_fuel} off, or a creative turtle). */
        @LuaFunction
        public final int getScanFuel() {
            return turtle.isFuelNeeded() ? Config.PROSPECTOR_TURTLE_FUEL.get() : 0;
        }

        /**
         * Which compass way the turtle faces, in the world's axes the marks of {@link #scan()} are in: {@code "north"}, {@code "east"},
         * {@code "south"} or {@code "west"} (north is −z, east +x), or nil when it does not face along one. On a vessel it is the way the
         * turtle faces in the world, from the vessel's turn, so it is nil on a vessel turned off any of the four ways. It burns no fuel, but it
         * reads the vessel's live state, so it runs on the server's thread as {@link #scan()} does: each call waits for the server's tick.
         */
        @LuaFunction(mainThread = true) @Nullable
        public final String getFacing() {
            Direction facing = turtle.getDirection();
            Vector3d way = new Vector3d(facing.getStepX(), facing.getStepY(), facing.getStepZ());
            if (turtle.getLevel() instanceof ServerLevel level) {
                ServerSubLevel ship = Ships.shipAt(level, turtle.getPosition());
                if (ship != null) {
                    Ships.orientation(ship).transform(way);
                }
            }
            return ProspectorReadings.compass(way.x, way.y, way.z);
        }
    }
}
