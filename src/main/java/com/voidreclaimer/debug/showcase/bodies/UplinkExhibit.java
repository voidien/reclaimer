package com.voidreclaimer.debug.showcase.bodies;

import com.voidreclaimer.debug.showcase.Footprint;
import com.voidreclaimer.debug.showcase.Plan;
import com.voidreclaimer.debug.showcase.Site;
import com.voidreclaimer.debug.showcase.Supplies;
import com.voidreclaimer.registry.ModBlocks;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;

/**
 * The Uplink Seat as its Ponder scene shows it, a seat and a lit Relay, and a line of dark Relays on along the row: sit in the seat to
 * become any of this wing's shells, which stand within its reach.
 */
final class UplinkExhibit extends BodiesExhibit {
    private static final BlockPos RIG = new BlockPos(-2, -1, -2);
    /** Where the rig's seat and relay stand, from its corner. */
    static final BlockPos SEAT = RIG.offset(1, 1, 3);
    private static final BlockPos RIG_RELAY = RIG.offset(4, 1, 0);
    private static final int LINE_Z = 7;
    private static final int[] LINE_X = {-12, -6, 0, 6, 12};

    UplinkExhibit() {
        super("uplink", 6);
    }

    @Override
    public Footprint bounds() {
        return new Footprint(-16, -2, -12, 15, 8, 11);
    }

    @Override
    public List<String> label() {
        return List.of("Uplink Seat: right-click it, pick a shell and",
                "become it. This wing's shells are yours if",
                "you built the showcase. H (Leave Shell) wakes",
                "you in your own body, waiting in the seat.",
                "Relays carry the signal: a seat reaches 1024",
                "blocks, a relay 2048. They need Forge Energy:",
                "set a creative energy block next to one.");
    }

    @Override
    public List<ItemStack> supplies(ServerLevel level) {
        return List.of(Supplies.creativeEnergy(4));
    }

    @Override
    public void plan(Site site, Plan plan) {
        plan.floor(14, 10);
        plan.rig("uplink_seat", RIG);
        for (int x : LINE_X) {
            plan.block(x, 0, LINE_Z, ModBlocks.RELAY.get().defaultBlockState());
        }
    }

    @Override
    public List<String> check(Site site) {
        List<String> problems = new ArrayList<>();
        expect(site, SEAT, ModBlocks.UPLINK_SEAT, "Uplink Seat", problems);
        expect(site, RIG_RELAY, ModBlocks.RELAY, "rig relay", problems);
        for (int x : LINE_X) {
            expect(site, new BlockPos(x, 0, LINE_Z), ModBlocks.RELAY, "relay of the line", problems);
        }
        return problems;
    }
}
