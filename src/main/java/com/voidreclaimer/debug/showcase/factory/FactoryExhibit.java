package com.voidreclaimer.debug.showcase.factory;

import com.voidreclaimer.debug.showcase.Exhibit;
import com.voidreclaimer.debug.showcase.Footprint;
import com.voidreclaimer.debug.showcase.Placed;
import com.voidreclaimer.debug.showcase.Plan;
import com.voidreclaimer.debug.showcase.Site;
import com.voidreclaimer.debug.showcase.Wing;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;

/**
 * A factory exhibit: a machine laid out on a lit floor, idle, its creative motors stopped. Its blocks come from {@link #layout}, which
 * the check reads again, so the GameTest finds every block of it where it should be.
 */
abstract class FactoryExhibit implements Exhibit {
    /** A machine's room: the rig in the middle, the label and chest in front, eight blocks clear round it. */
    static final Footprint ROOM = new Footprint(-12, -2, -12, 11, 12, 12);
    /** Where a 5 x 5 rig's lowest corner goes: its plate in the middle of the floor. */
    static final BlockPos CORNER = new BlockPos(-2, 0, -2);

    private final String id;
    private final int slot;

    FactoryExhibit(String id, int slot) {
        this.id = id;
        this.slot = slot;
    }

    @Override
    public final String id() {
        return id;
    }

    @Override
    public final Wing wing() {
        return Wing.FACTORY;
    }

    @Override
    public final int slot() {
        return slot;
    }

    @Override
    public Footprint bounds() {
        return ROOM;
    }

    /**
     * Its blocks, from the anchor, put down in one tick in this order with neighbour updates so machines connect, as a structure block
     * places a rig: a belt breaks where a segment goes down beside a neighbour that isn't a belt yet, which the queue's chunk by chunk
     * order does where the belt crosses a chunk's edge, and every slot's anchor is on one.
     */
    abstract List<Placed> layout(Site site);

    /** What it sets once its blocks are down: projectors, block entities. */
    void finish(Site site, Plan plan) {}

    /** What else is wrong with it, beyond a block missing. */
    List<String> problems(Site site) {
        return List.of();
    }

    @Override
    public void plan(Site site, Plan plan) {
        Footprint room = bounds();
        plan.floor(Math.min(-room.minX(), room.maxX()), Math.min(-room.minZ(), room.maxZ()));
        List<Placed> blocks = layout(site);
        plan.then("place its " + blocks.size() + " blocks", at -> blocks.forEach(placed -> at.level().setBlock(at.at(placed.at()), placed.state(), Block.UPDATE_ALL)));
        finish(site, plan);
        plan.then("stop its motors", at -> Plan.stopMotors(at, new BlockPos(room.minX(), room.minY(), room.minZ()),
                new BlockPos(room.maxX(), room.maxY(), room.maxZ())));
    }

    @Override
    public List<String> check(Site site) {
        List<String> problems = new ArrayList<>(RigParts.missing(site, layout(site)));
        problems.addAll(problems(site));
        return problems;
    }
}
