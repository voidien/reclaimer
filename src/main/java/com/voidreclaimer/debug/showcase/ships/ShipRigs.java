package com.voidreclaimer.debug.showcase.ships;

import com.simibubi.create.content.kinetics.motor.CreativeMotorBlockEntity;
import com.voidreclaimer.debug.PonderStructures;
import com.voidreclaimer.debug.showcase.Placed;
import com.voidreclaimer.debug.showcase.Site;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.station.StationAssembly;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * What the ships wing's exhibits share: Ponder rigs placed off their base plate and turned, and the checks a built ship needs, since an
 * assembled ship's blocks live in its plot, where the framework's own checks of the room don't look.
 */
final class ShipRigs {
    /** How far a ship may be from where it was built, in blocks: a ship at rest in deep space stays put. */
    private static final double STILL = 1.5;

    private ShipRigs() {}

    /**
     * The blocks of Ponder structure {@code name} that {@code keep} keeps (by their place in the structure), turned by {@code turn} about
     * {@code centre} and moved so that {@code centre} lands on {@code at}.
     */
    static List<Placed> parts(Site site, String name, BlockPos centre, BlockPos at, Rotation turn, Predicate<BlockPos> keep) {
        List<Placed> out = new ArrayList<>();
        for (PonderStructures.Part part : PonderStructures.load(site.level(), name)) {
            if (keep.test(part.at())) {
                out.add(new Placed(at.offset(part.at().subtract(centre).rotate(turn)), part.state().rotate(turn)));
            }
        }
        return out;
    }

    /** Everything above a structure's base plate. */
    static boolean abovePlate(BlockPos at) {
        return at.getY() >= 1;
    }

    /** The live ships named {@code name}. */
    static List<ServerSubLevel> named(ServerLevel level, String name) {
        List<ServerSubLevel> out = new ArrayList<>();
        SubLevelContainer container = SubLevelContainer.getContainer(level);
        if (container == null) {
            return out;
        }
        for (Object any : container.getAllSubLevels()) {
            if (any instanceof ServerSubLevel ship && !ship.isRemoved() && name.equals(ship.getName())) {
                out.add(ship);
            }
        }
        return out;
    }

    /** The exhibit's {@code n}th ship, if there is exactly one by its name; otherwise says what is wrong. */
    @Nullable
    static ServerSubLevel one(Site site, int n, List<String> problems) {
        String name = site.shipName(n);
        List<ServerSubLevel> ships = named(site.level(), name);
        if (ships.size() != 1) {
            problems.add(ships.size() + " ships named '" + name + "', not one");
            return null;
        }
        return ships.get(0);
    }

    /** The block entities of {@code type} aboard {@code ship}. */
    static <T> List<T> aboard(ServerLevel level, ServerSubLevel ship, Class<T> type) {
        List<T> out = new ArrayList<>();
        for (BlockPos pos : Ships.blocksOf(level, ship)) {
            BlockEntity entity = level.getBlockEntity(pos);
            if (type.isInstance(entity)) {
                out.add(type.cast(entity));
            }
        }
        return out;
    }

    /** Where the blocks aboard {@code ship} that {@code test} picks are, in its plot: plain blocks too. */
    static List<BlockPos> blocksAboard(ServerLevel level, ServerSubLevel ship, Predicate<BlockState> test) {
        List<BlockPos> out = new ArrayList<>();
        for (BlockPos pos : StationAssembly.blocksOf(level, ship)) {
            if (test.test(level.getBlockState(pos))) {
                out.add(pos);
            }
        }
        return out;
    }

    /**
     * Says which blocks aboard {@code ship} it was not built of, and which of {@code built} it lacks (the first few of each). Its plot is laid
     * over the exhibit by {@code key}, the place of a block there is one of.
     */
    static void builtOf(ServerLevel level, ServerSubLevel ship, List<Placed> built, BlockPos key, List<String> problems) {
        Map<BlockPos, BlockState> missing = new LinkedHashMap<>();
        built.forEach(placed -> missing.put(placed.at(), placed.state()));
        List<BlockPos> there = blocksAboard(level, ship, state -> !state.isAir());
        List<BlockPos> keys = there.stream().filter(pos -> level.getBlockState(pos).is(missing.get(key).getBlock())).toList();
        if (keys.size() != 1) {
            problems.add(ship.getName() + " has " + keys.size() + " of " + missing.get(key).getBlock() + ", not the one it is measured by");
            return;
        }
        BlockPos origin = keys.get(0).subtract(key);
        List<String> extra = new ArrayList<>();
        for (BlockPos pos : there) {
            BlockPos at = pos.subtract(origin);
            BlockState state = level.getBlockState(pos);
            BlockState wanted = missing.get(at);
            if (wanted != null && state.is(wanted.getBlock())) {
                missing.remove(at);
            } else {
                extra.add(state.getBlock() + " at " + at.toShortString());
            }
        }
        if (!extra.isEmpty()) {
            problems.add(ship.getName() + " has " + extra.size() + " blocks it was not built of: " + extra.subList(0, Math.min(6, extra.size())));
        }
        if (!missing.isEmpty()) {
            problems.add(ship.getName() + " lacks " + missing.size() + " of its blocks: "
                    + missing.entrySet().stream().limit(6).map(each -> each.getValue().getBlock() + " at " + each.getKey().toShortString()).toList());
        }
    }

    /** Says so if {@code ship} has not {@code count} block entities of {@code type} aboard; returns those it has. */
    static <T> List<T> expect(Site site, ServerSubLevel ship, Class<T> type, int count, String what, List<String> problems) {
        List<T> found = aboard(site.level(), ship, type);
        if (found.size() != count) {
            problems.add(ship.getName() + " has " + found.size() + " " + what + " aboard, not " + count);
        }
        return found;
    }

    /** Says so if any creative motor aboard {@code ship} turns: the framework checks only the room's own blocks. */
    static void motorsStopped(Site site, ServerSubLevel ship, List<String> problems) {
        for (CreativeMotorBlockEntity motor : aboard(site.level(), ship, CreativeMotorBlockEntity.class)) {
            if (motor.generatedSpeed.getValue() != 0) {
                problems.add("a creative motor aboard " + ship.getName() + " runs at " + motor.generatedSpeed.getValue() + " RPM: built idle");
            }
        }
    }

    /** Says so if {@code entity}, aboard a ship, is not where the exhibit built it ({@code rel} from the anchor). */
    static void at(Site site, BlockEntity entity, BlockPos rel, List<String> problems) {
        at(site, entity.getBlockPos(), rel, problems);
    }

    /** Says so if the block at {@code plot}, aboard a ship, is not where the exhibit built it ({@code rel} from the anchor). */
    static void at(Site site, BlockPos plot, BlockPos rel, List<String> problems) {
        Vec3 world = Ships.worldCentre(site.level(), plot);
        Vec3 wanted = Vec3.atCenterOf(site.at(rel));
        if (world == null || world.distanceTo(wanted) > STILL) {
            problems.add(site.level().getBlockState(plot).getBlock().getName().getString() + " is at " + world + ", not by " + wanted);
        }
    }
}
