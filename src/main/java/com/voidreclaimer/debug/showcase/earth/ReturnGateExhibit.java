package com.voidreclaimer.debug.showcase.earth;

import com.voidreclaimer.debug.TestScenes;
import com.voidreclaimer.debug.showcase.Exhibit;
import com.voidreclaimer.debug.showcase.Footprint;
import com.voidreclaimer.debug.showcase.Plan;
import com.voidreclaimer.debug.showcase.ShowcaseGrid;
import com.voidreclaimer.debug.showcase.Site;
import com.voidreclaimer.debug.showcase.Wing;
import com.voidreclaimer.earth.PortalLinks;
import com.voidreclaimer.earth.PortalTravel;
import com.voidreclaimer.earth.RuinedEarth;
import com.voidreclaimer.earth.RuinedTerrain;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModBlocks;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;

/**
 * Earth's return gate, the one every Atmospheric Portal leads to, with a label beside it. The gate is the game's own ({@link
 * PortalTravel#ensureGate}), so this exhibit builds nothing over it: its room is a strip of ground south of the gate, where a body coming
 * in from the landing side sees it.
 */
final class ReturnGateExhibit implements Exhibit {
    /** The label's spot: this far south of the gate's plane, in line with its middle. */
    private static final int SOUTH_OF_GATE = 6;

    @Override
    public String id() {
        return "earth_return_gate";
    }

    @Override
    public Wing wing() {
        return Wing.EARTH;
    }

    @Override
    public int slot() {
        return 1;
    }

    @Override
    public ResourceKey<Level> dimension() {
        return RuinedEarth.DIMENSION;
    }

    /** A strip from two blocks west of the label to past the chests, one block down to level the ground: it never reaches the gate. */
    @Override
    public Footprint bounds() {
        return new Footprint(-5, -1, -2, 9, 4, 2);
    }

    @Override
    public BlockPos slotAnchor(ShowcaseGrid grid) {
        return new BlockPos(0, RuinedTerrain.BASE_Y + 1, PortalTravel.GATE_Z + SOUTH_OF_GATE);
    }

    @Override
    public BlockPos anchor(ServerLevel level, BlockPos slotAnchor) {
        return slotAnchor.atY(EarthGround.surface(level, slotAnchor.getX(), slotAnchor.getZ()) + 1);
    }

    @Override
    public List<String> label() {
        return List.of("Earth's return gate: the way home",
                "Every Atmospheric Portal leads to this gate,",
                "and it leads back to the portal you came by",
                "The Spire stands in sector 9, the village in 10:",
                "a Planetary Grid shows the sectors",
                "Earth has gravity: mind the fall");
    }

    @Override
    public void plan(Site site, Plan plan) {
        EarthGround.regrow(plan, site, EarthGround.levelled(site, site.anchor().getY() - 1, new BlockPos(-5, 0, -2), new BlockPos(9, 0, 2)));
        plan.then("make sure the gate stands", at -> PortalTravel.ensureGate(at.level(), PortalTravel.MIN_GATE_WIDTH, PortalTravel.MIN_GATE_HEIGHT));
    }

    @Override
    public TestScenes.View view(Site site) {
        return EarthGround.standing(site, 0, 8, 180f, -5f);
    }

    @Override
    public List<String> check(Site site) {
        List<String> problems = new ArrayList<>(EarthGround.problems(site));
        PortalLinks links = site.level().getData(ModAttachments.PORTAL_LINKS);
        if (links.gate().isEmpty()) {
            problems.add("Earth has no return gate");
        } else {
            PortalLinks.Gate gate = links.gate().get();
            BlockPos middle = gate.bottomLeft().above(gate.height() / 2).east(gate.width() / 2);
            if (!site.level().getBlockState(middle).is(ModBlocks.ATMOSPHERIC_PORTAL.get())) {
                problems.add("the return gate is not lit at " + middle.toShortString());
            }
            if (site.bounds().intersects(gate.bottomLeft().getX() - 1, gate.bottomLeft().getZ(), gate.bottomLeft().getX() + gate.width(), gate.bottomLeft().getZ())) {
                problems.add("the label's room reaches the gate");
            }
        }
        return problems;
    }
}
