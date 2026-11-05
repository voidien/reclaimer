package com.voidreclaimer.debug.showcase;

import com.voidreclaimer.display.HoloProjectorBlockEntity;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;

/**
 * The showcase's hub: a lit plate west of every row, with how to get about, and a directory of every wing's exhibits made from the
 * catalog as it is built, so it never lists an exhibit that isn't there or misses a new one.
 */
public final class HubExhibit implements Exhibit {
    public static final HubExhibit INSTANCE = new HubExhibit();
    private static final int HALF = 23;
    /** Exhibit ids a directory projector lists under its wing's title. */
    private static final int PER_PROJECTOR = 7;

    private HubExhibit() {}

    @Override
    public String id() {
        return "hub";
    }

    @Override
    public Wing wing() {
        return Wing.HUB;
    }

    @Override
    public int slot() {
        return 0;
    }

    @Override
    public BlockPos slotAnchor(ShowcaseGrid grid) {
        return grid.hub();
    }

    @Override
    public Footprint bounds() {
        return new Footprint(-HALF - 1, -4, -HALF - 1, HALF, 24, HALF);
    }

    @Override
    public List<String> label() {
        return List.of("Void Reclaimer showcase",
                "tour next / tour prev: the next exhibit",
                "tour <exhibit> or tour <wing>",
                "kit: every milestone, full dust, a full Mech",
                "build <exhibit>: build one again",
                "Machines stand idle: scroll their motors up,",
                "and take what they need from their chests");
    }

    @Override
    public void plan(Site site, Plan plan) {
        plan.floor(HALF, HALF);
        plan.then("write the directory", HubExhibit::directory);
    }

    /** One projector per seven exhibits of each wing, in a row across the hub, the wing's title on each. */
    private static void directory(Site site) {
        int x = -HALF + 3;
        for (Wing wing : Wing.values()) {
            if (wing == Wing.HUB) {
                continue;
            }
            List<String> ids = Showcase.byWing(wing).stream().map(Exhibit::id).toList();
            if (ids.isEmpty()) {
                ids = List.of("(nothing yet)");
            }
            for (int first = 0; first < ids.size(); first += PER_PROJECTOR) {
                List<String> lines = new ArrayList<>();
                lines.add(wing.title() + ":");
                lines.addAll(ids.subList(first, Math.min(ids.size(), first + PER_PROJECTOR)));
                HoloProjectorBlockEntity holo = Labels.projector(site, site.at(x, 0, 6));
                holo.setLines(lines);
                holo.setBillboard(true);
                x += 5;
            }
        }
    }
}
