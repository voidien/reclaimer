package com.voidreclaimer.debug.showcase.bodies;

import com.voidreclaimer.debug.showcase.Footprint;
import com.voidreclaimer.debug.showcase.Labels;
import com.voidreclaimer.debug.showcase.Plan;
import com.voidreclaimer.debug.showcase.Site;
import com.voidreclaimer.debug.showcase.Supplies;
import com.voidreclaimer.display.HoloDisplay;
import com.voidreclaimer.display.HoloProjectorBlockEntity;
import com.voidreclaimer.registry.ModBlocks;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;

/**
 * The Relay as its Ponder scene shows it, a seat and a dark Relay, and a Holo Projector showing the level's relay network, this wing's
 * other relays among them: light the relay and its reach shows on the map.
 */
final class RelayNetworkExhibit extends BodiesExhibit {
    private static final BlockPos RIG = new BlockPos(-2, -1, -2);
    private static final BlockPos SEAT = RIG.offset(0, 1, 4);
    private static final BlockPos RELAY = RIG.offset(3, 1, 1);
    private static final BlockPos MAP = new BlockPos(7, 1, 0);

    RelayNetworkExhibit() {
        super("relay_network", 7);
    }

    @Override
    public Footprint bounds() {
        return new Footprint(-12, -2, -10, 11, 10, 9);
    }

    @Override
    public List<String> label() {
        return List.of("Relay: carries a shell's signal 2048 blocks,",
                "on 20 Forge Energy a tick. Dark without it:",
                "set a creative energy block next to it.",
                "Chain relays past a seat's 1024 blocks; each",
                "Dyson tier adds range to every one.",
                "The Holo Projector maps this level's relays,",
                "lit or dark, and what the lit ones reach.",
                "Right-click a relay to read it.");
    }

    @Override
    public List<ItemStack> supplies(ServerLevel level) {
        return List.of(Supplies.creativeEnergy(2));
    }

    @Override
    public void plan(Site site, Plan plan) {
        plan.floor(10, 8);
        plan.rig("relay", RIG);
        plan.block(MAP.below(), pale());
        plan.then("show the relay network", at -> {
            HoloProjectorBlockEntity holo = Labels.projector(at, at.at(MAP));
            holo.setNetworkMap();
            holo.setScale(2f);
        });
    }

    @Override
    public List<String> check(Site site) {
        List<String> problems = new ArrayList<>();
        expect(site, SEAT, ModBlocks.UPLINK_SEAT, "Uplink Seat", problems);
        expect(site, RELAY, ModBlocks.RELAY, "Relay", problems);
        if (!(site.level().getBlockEntity(site.at(MAP)) instanceof HoloProjectorBlockEntity holo)
                || holo.display().mode() != HoloDisplay.Mode.MAP || !HoloDisplay.NETWORK.equals(holo.display().subject())) {
            problems.add("no Holo Projector showing the relay network at " + site.at(MAP).toShortString());
        }
        return problems;
    }
}
