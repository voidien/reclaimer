package com.voidreclaimer.compat.cc;

import com.voidreclaimer.Config;
import com.voidreclaimer.api.dust.DustSource;
import com.voidreclaimer.api.dust.DustSources;
import com.voidreclaimer.dust.DustField;
import com.voidreclaimer.ship.Ships;
import dan200.computercraft.api.turtle.AbstractTurtleUpgrade;
import dan200.computercraft.api.turtle.ITurtleAccess;
import dan200.computercraft.api.turtle.TurtleCommandResult;
import dan200.computercraft.api.turtle.TurtleSide;
import dan200.computercraft.api.turtle.TurtleUpgradeType;
import dan200.computercraft.api.turtle.TurtleVerb;
import dan200.computercraft.api.upgrades.UpgradeType;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * The Dust Collecting Turtle (CC track, item 3): a turtle that carries the Cloud Collector module scoops the dust cloud it sits in. Its tool is
 * used by {@code turtle.attack()} (up and down too): the cloud's dust at the turtle's place, its density times
 * {@link Config#DUST_COLLECTOR_TURTLE_SCOOP}, goes into the Dust Tank the turtle faces (the block capability {@link DustSources#BLOCK}, the one a
 * Fabricator draws from), and the scoop burns {@link Config#DUST_COLLECTOR_TURTLE_FUEL} of the turtle's fuel. A turtle has no dust of its own to
 * hold it, and a tank beside it is the store a factory wants. {@code turtle.dig()} does nothing with it, so a pickaxe on the other side still digs.
 * The module item is listed in the datapack entry {@code computercraft/turtle_upgrade/dust_collector.json}; its type is registered with CC's own
 * registry of turtle upgrade types ({@link CCCompat#registerUpgradeTypes}).
 */
public final class DustCollectorTurtleUpgrade extends AbstractTurtleUpgrade {
    public static final UpgradeType<DustCollectorTurtleUpgrade> TYPE = UpgradeType.simpleWithCustomItem(DustCollectorTurtleUpgrade::new);

    DustCollectorTurtleUpgrade(ItemStack stack) {
        super(TurtleUpgradeType.TOOL, "upgrade.void_reclaimer.dust_collector.adjective", stack);
    }

    @Override
    public UpgradeType<DustCollectorTurtleUpgrade> getType() {
        return TYPE;
    }

    @Override
    public TurtleCommandResult useTool(ITurtleAccess turtle, TurtleSide side, TurtleVerb verb, Direction direction) {
        return verb == TurtleVerb.ATTACK ? scoop(turtle, direction) : TurtleCommandResult.failure();
    }

    /**
     * One scoop of the cloud at the turtle into the Dust Tank {@code direction} of it. A failure says why: not in a cloud, no tank there, a
     * tank with no room for it (a tank takes the whole scoop or none of it), or a turtle short of fuel; a failed scoop costs nothing.
     */
    static TurtleCommandResult scoop(ITurtleAccess turtle, Direction direction) {
        if (!(turtle.getLevel() instanceof ServerLevel level)) {
            return TurtleCommandResult.failure();
        }
        Vec3 at = Ships.worldCentre(level, turtle.getPosition());
        DustField field = at == null ? null : DustField.of(level);
        DustField.Sample sample = field == null ? DustField.Sample.NONE : field.sample(at);
        if (!sample.inCloud()) {
            return TurtleCommandResult.failure("Not in a dust cloud");
        }
        BlockPos tankAt = turtle.getPosition().relative(direction);
        DustSource tank = level.getCapability(DustSources.BLOCK, tankAt, direction.getOpposite());
        if (tank == null) {
            return TurtleCommandResult.failure("No Dust Tank there");
        }
        float amount = (float) (sample.density() * Config.DUST_COLLECTOR_TURTLE_SCOOP.get());
        if (amount <= 0f) {
            return TurtleCommandResult.failure("Nothing to scoop here");
        }
        int fuel = turtle.isFuelNeeded() ? Config.DUST_COLLECTOR_TURTLE_FUEL.get() : 0;
        if (fuel > 0 && turtle.getFuelLevel() < fuel) {
            return TurtleCommandResult.failure("Out of fuel");
        }
        Map<ResourceLocation, Float> scooped = Map.of(sample.cloud().kind(), amount);
        if (!tank.give(scooped, false)) {
            return TurtleCommandResult.failure("The tank has no room for it");
        }
        if (fuel > 0) {
            turtle.consumeFuel(fuel);
        }
        return TurtleCommandResult.success();
    }
}
