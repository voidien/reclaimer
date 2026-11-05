package com.voidreclaimer.debug.showcase.bodies;

import com.voidreclaimer.debug.showcase.Footprint;
import com.voidreclaimer.debug.showcase.Plan;
import com.voidreclaimer.debug.showcase.Site;
import com.voidreclaimer.debug.showcase.Supplies;
import com.voidreclaimer.helper.HelperDrone;
import com.voidreclaimer.helper.HelperLinks;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModItems;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The Charging Pad as its Ponder scene shows it, two Helper Drones parked over it with no job, and what a job needs: a chest of stone to
 * ferry from, an empty one to ferry to, and a strip of asteroid rock to mine with a chest beside it. A visitor gives the drones their jobs
 * as a survival player does, with the drone in hand.
 */
final class HelperDronesExhibit extends BodiesExhibit {
    private static final BlockPos RIG = new BlockPos(-2, -1, -2);
    private static final BlockPos PAD = RIG.offset(2, 1, 2);
    private static final BlockPos SOURCE = new BlockPos(-9, 0, -3);
    private static final BlockPos DESTINATION = new BlockPos(9, 0, -3);
    private static final BlockPos MINE_CHEST = new BlockPos(-9, 0, 5);
    private static final BlockPos ROCK = new BlockPos(3, 0, 5);
    private static final int ROCK_LENGTH = 6;
    private static final int STONE_STACKS = 6;
    private static final List<Vec3> PARKED = List.of(new Vec3(-1.0, 2.0, 0.5), new Vec3(2.0, 2.0, 0.5));

    HelperDronesExhibit() {
        super("helper_drones", 12);
    }

    @Override
    public Footprint bounds() {
        return new Footprint(-14, -2, -12, 13, 10, 11);
    }

    @Override
    public boolean needsEntities() {
        return true;
    }

    @Override
    public List<String> label() {
        return List.of("Helper Drones fly items for you. To give one",
                "a job, sneak-click it with an empty hand to",
                "pick it up. Sneak-use it on the stone chest",
                "(source), then the empty one (destination),",
                "or on the rock (mine) and then its chest.",
                "Use it to let it go to work. The Charging Pad",
                "charges drones near it on Forge Energy: set",
                "the chest's creative energy block by it.");
    }

    @Override
    public List<ItemStack> supplies(ServerLevel level) {
        return List.of(Supplies.creativeEnergy(1), new ItemStack(ModItems.HELPER_DRONE.get(), 2));
    }

    @Override
    public void plan(Site site, Plan plan) {
        plan.floor(12, 10);
        plan.rig("charging_pad", RIG);
        for (BlockPos chest : List.of(SOURCE, DESTINATION, MINE_CHEST)) {
            plan.block(chest, Blocks.CHEST.defaultBlockState());
        }
        for (int i = 0; i < ROCK_LENGTH; i++) {
            plan.block(ROCK.offset(i, 0, 0), ModBlocks.ASTEROID_SILICATE.get().defaultBlockState());
        }
        plan.then("fill the source chest", at -> {
            Container source = (Container) at.level().getBlockEntity(at.at(SOURCE));
            for (int slot = 0; slot < STONE_STACKS; slot++) {
                source.setItem(slot, new ItemStack(Items.STONE, 64));
            }
        });
        for (Vec3 parked : PARKED) {
            plan.spawn("a parked helper drone", at -> HelperDrone.spawn(at.level(), Vec3.atLowerCornerOf(at.anchor()).add(parked), HelperLinks.EMPTY, at.owner()));
        }
    }

    @Override
    public List<String> check(Site site) {
        List<String> problems = new ArrayList<>();
        expect(site, PAD, ModBlocks.CHARGING_PAD, "Charging Pad", problems);
        for (int i = 0; i < ROCK_LENGTH; i++) {
            expect(site, ROCK.offset(i, 0, 0), ModBlocks.ASTEROID_SILICATE, "asteroid rock", problems);
        }
        for (BlockPos chest : List.of(DESTINATION, MINE_CHEST)) {
            if (!(site.level().getBlockEntity(site.at(chest)) instanceof Container)) {
                problems.add("no chest at " + site.at(chest).toShortString());
            }
        }
        if (!(site.level().getBlockEntity(site.at(SOURCE)) instanceof Container source) || source.countItem(Items.STONE) != 64 * STONE_STACKS) {
            problems.add("no source chest with " + 64 * STONE_STACKS + " stone at " + site.at(SOURCE).toShortString());
        }
        List<HelperDrone> drones = site.level().getEntitiesOfClass(HelperDrone.class, AABB.of(site.bounds()).inflate(1));
        if (drones.size() != PARKED.size()) {
            problems.add(drones.size() + " helper drones in the room, not " + PARKED.size());
        }
        for (HelperDrone drone : drones) {
            if (!drone.links().equals(HelperLinks.EMPTY)) {
                problems.add("a parked drone has a job already: " + drone.links());
            }
        }
        return problems;
    }
}
