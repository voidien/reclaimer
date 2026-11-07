package com.voidreclaimer.debug.showcase.earth;

import com.voidreclaimer.debug.showcase.Exhibit;
import com.voidreclaimer.debug.showcase.Footprint;
import com.voidreclaimer.debug.showcase.Placed;
import com.voidreclaimer.debug.showcase.Plan;
import com.voidreclaimer.debug.showcase.Site;
import com.voidreclaimer.debug.showcase.Wing;
import com.voidreclaimer.earth.PortalLinks;
import com.voidreclaimer.earth.PortalShape;
import com.voidreclaimer.earth.PortalTravel;
import com.voidreclaimer.earth.RuinedEarth;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModItems;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;

/**
 * The way down: an Atmospheric Portal frame in deep space, built as a player builds one and left unlit, with an igniter in its chest. Its
 * build makes sure Earth has its return gate ({@link PortalTravel#ensureGate}) and points the way back from Earth here, as a trip through it
 * would.
 */
final class EarthGateExhibit implements Exhibit {
    static final int WIDTH = PortalTravel.MIN_GATE_WIDTH;
    static final int HEIGHT = PortalTravel.MIN_GATE_HEIGHT;
    /** The interior's bottom-left block: the frame's bottom row stands on the floor, its width along x. */
    static final BlockPos INTERIOR = new BlockPos(-WIDTH / 2, 1, 0);

    @Override
    public String id() {
        return "earth_gate";
    }

    @Override
    public Wing wing() {
        return Wing.EARTH;
    }

    @Override
    public int slot() {
        return 0;
    }

    @Override
    public Footprint bounds() {
        return new Footprint(-12, -2, -12, 11, HEIGHT + 4, 12);
    }

    @Override
    public List<String> label() {
        return List.of("Atmospheric Portal: the way down to Earth",
                "Light it: use the Portal Igniter from the",
                "chest on its frame",
                "A Shuttle or smaller body goes through; a Frigate",
                "or a Titan is too big and stays in orbit",
                "You come out high over the far side of the",
                "planet, above the debris belt: fly down. The",
                "gate in its middle brings you back here");
    }

    @Override
    public List<ItemStack> supplies(ServerLevel level) {
        return List.of(new ItemStack(ModItems.PORTAL_IGNITER.get(), 2));
    }

    /** The frame's blocks from the anchor: a ring round the interior, its corners left out as the portal allows. */
    static List<BlockPos> frame() {
        List<BlockPos> cells = new ArrayList<>();
        for (int across = -1; across <= WIDTH; across++) {
            for (int up = -1; up <= HEIGHT; up++) {
                boolean interior = across >= 0 && across < WIDTH && up >= 0 && up < HEIGHT;
                boolean corner = (across == -1 || across == WIDTH) && (up == -1 || up == HEIGHT);
                if (!interior && !corner) {
                    cells.add(INTERIOR.east(across).above(up));
                }
            }
        }
        return cells;
    }

    static PortalShape.Rect rect(Site site) {
        return new PortalShape.Rect(site.at(INTERIOR), Direction.Axis.X, WIDTH, HEIGHT);
    }

    @Override
    public void plan(Site site, Plan plan) {
        plan.floor(10, 10);
        plan.blocks(frame().stream().map(cell -> new Placed(cell, ModBlocks.PORTAL_FRAME.get().defaultBlockState())).toList());
        plan.then("raise the gate on Earth and point it here", at -> {
            ServerLevel earth = at.level().getServer().getLevel(RuinedEarth.DIMENSION);
            if (earth == null) {
                throw new IllegalStateException("there is no ruined_earth level");
            }
            PortalTravel.ensureGate(earth, WIDTH, HEIGHT);
            // As a trip through it from in front would: the way back comes out here, on the side facing the label.
            PortalLinks links = earth.getData(ModAttachments.PORTAL_LINKS);
            earth.setData(ModAttachments.PORTAL_LINKS, links.withExit(new PortalLinks.Exit(at.level().dimension(), rect(at).centerBottom(), Direction.NORTH)));
        });
    }

    @Override
    public List<String> check(Site site) {
        List<String> problems = new ArrayList<>();
        for (BlockPos cell : frame()) {
            if (!site.level().getBlockState(site.at(cell)).is(ModBlocks.PORTAL_FRAME.get())) {
                problems.add("no frame block at " + site.at(cell).toShortString());
                break;
            }
        }
        rect(site).forEach(pos -> {
            if (!site.level().getBlockState(pos).isAir() && problems.stream().noneMatch(p -> p.startsWith("the portal"))) {
                problems.add("the portal is not left unlit and empty: " + site.level().getBlockState(pos) + " at " + pos.toShortString());
            }
        });
        ServerLevel earth = site.level().getServer().getLevel(RuinedEarth.DIMENSION);
        PortalLinks links = earth == null ? PortalLinks.NONE : earth.getData(ModAttachments.PORTAL_LINKS);
        if (links.gate().isEmpty()) {
            problems.add("Earth has no return gate");
        }
        if (links.exit().filter(exit -> exit.dimension() == site.level().dimension() && exit.base().equals(rect(site).centerBottom())).isEmpty()) {
            problems.add("the way back from Earth does not lead here: " + links.exit());
        }
        return problems;
    }
}
