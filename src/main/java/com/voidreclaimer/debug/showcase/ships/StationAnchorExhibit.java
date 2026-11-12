package com.voidreclaimer.debug.showcase.ships;

import com.voidreclaimer.debug.showcase.Exhibit;
import com.voidreclaimer.debug.showcase.Footprint;
import com.voidreclaimer.debug.showcase.Placed;
import com.voidreclaimer.debug.showcase.Plan;
import com.voidreclaimer.debug.showcase.Site;
import com.voidreclaimer.debug.showcase.Supplies;
import com.voidreclaimer.debug.showcase.Wing;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.station.AnchorRules;
import com.voidreclaimer.station.StationAnchorBlockEntity;
import com.voidreclaimer.station.StationAssembly;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;

/**
 * The Station Anchor (A1 and A2, 2026-11-06 to 11-12): a 5 x 5 iron deck with a Station Anchor on its middle, assembled through the
 * Anchor's own assembly code into a small station. Built uncharged, so it drifts when pushed: one Creative Energy block set beside
 * the Anchor fills its reserve and it holds the station still. Its screen shows the reserve, the hold switch and the chest that grows
 * with the station.
 */
public final class StationAnchorExhibit implements Exhibit {
    static final BlockPos DECK = new BlockPos(0, 5, 0);
    static final BlockPos ANCHOR = DECK.above();
    static final int HALF = 2;

    @Override
    public String id() {
        return "station_anchor";
    }

    @Override
    public Wing wing() {
        return Wing.SHIPS;
    }

    @Override
    public int slot() {
        return 8;
    }

    @Override
    public Footprint bounds() {
        return new Footprint(-8, -3, -8, 7, 12, 7);
    }

    @Override
    public boolean needsSable() {
        return true;
    }

    @Override
    public List<String> label() {
        return List.of("Station Anchor: a small station's heart",
                "Assembled, with an empty reserve: push it",
                "and it drifts. Set the Creative Energy",
                "block beside the Anchor: it holds still,",
                "and a hit costs charge, not position.",
                "Its screen: the reserve, what it uses, the",
                "hold switch, and a chest that grows with",
                "the station. It warns you when it runs low.");
    }

    @Override
    public List<ItemStack> supplies(ServerLevel level) {
        return List.of(Supplies.creativeEnergy(1), Supplies.of("create:goggles", 1), new ItemStack(Blocks.IRON_BLOCK, 64));
    }

    @Override
    public void plan(Site site, Plan plan) {
        plan.floor(6, 6);
        plan.blocks(layout());
        plan.then("assemble the Anchor's station", StationAnchorExhibit::assemble);
    }

    static List<Placed> layout() {
        List<Placed> blocks = new ArrayList<>();
        for (int x = -HALF; x <= HALF; x++) {
            for (int z = -HALF; z <= HALF; z++) {
                blocks.add(new Placed(DECK.offset(x, 0, z), Blocks.IRON_BLOCK.defaultBlockState()));
            }
        }
        blocks.add(new Placed(ANCHOR, ModBlocks.STATION_ANCHOR.get().defaultBlockState()));
        return blocks;
    }

    private static void assemble(Site site) {
        if (!(site.level().getBlockEntity(site.at(ANCHOR)) instanceof StationAnchorBlockEntity anchor)) {
            throw new IllegalStateException("no Station Anchor at " + site.at(ANCHOR));
        }
        anchor.setStationName(site.shipName(0));
        anchor.setOwner(site.owner());
        StationAssembly.Result result = StationAssembly.assemble(anchor);
        if (result != StationAssembly.Result.ASSEMBLED) {
            throw new IllegalStateException("the Anchor's station did not assemble: " + result);
        }
    }

    @Override
    public List<String> check(Site site) {
        List<String> problems = new ArrayList<>();
        var station = ShipRigs.one(site, 0, problems);
        if (station == null) {
            return problems;
        }
        for (StationAnchorBlockEntity anchor : ShipRigs.expect(site, station, StationAnchorBlockEntity.class, 1, "Station Anchors", problems)) {
            if (anchor.ship() == null) {
                problems.add("the Station Anchor is not on its station");
            }
            if (anchor.storedEnergy() > 0) {
                problems.add("the Station Anchor holds " + anchor.storedEnergy() + " FE: built uncharged");
            }
            if (anchor.state() != AnchorRules.EMPTY) {
                problems.add("the Station Anchor's state is " + anchor.state() + ", not an empty reserve with its switch on");
            }
            ShipRigs.at(site, anchor, ANCHOR, problems);
        }
        return problems;
    }
}
