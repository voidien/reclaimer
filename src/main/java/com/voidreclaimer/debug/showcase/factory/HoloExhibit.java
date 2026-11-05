package com.voidreclaimer.debug.showcase.factory;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.debug.showcase.Placed;
import com.voidreclaimer.debug.showcase.Plan;
import com.voidreclaimer.debug.showcase.Site;
import com.voidreclaimer.display.HoloDisplay;
import com.voidreclaimer.display.HoloGlobes;
import com.voidreclaimer.display.HoloProjectorBlockEntity;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;

/**
 * Three Holo Projectors: the Ponder rig's, reading the Electrolyzer beside it, one showing text and one the Dyson Sphere's globe. Places
 * are from the rig's corner.
 */
final class HoloExhibit extends FactoryExhibit {
    private static final BlockPos READOUT = new BlockPos(2, 1, 2);
    private static final BlockPos TEXT = new BlockPos(-4, 0, 2);
    private static final BlockPos GLOBE = new BlockPos(8, 0, 2);
    static final List<String> TEXT_LINES = List.of("A Holo Projector shows", "up to eight lines of text,", "set by hand or by a computer");

    HoloExhibit() {
        super("holo_projector", 7);
    }

    @Override
    public List<String> label() {
        return List.of(
                "Holo Projector: text, readouts and globes",
                "The middle one reads the Electrolyzer beside",
                "it; one beside it shows text, the other the",
                "Dyson Sphere's globe.",
                "Sneak-use one to cycle what it reads.",
                "They need no power.");
    }

    @Override
    List<Placed> layout(Site site) {
        List<Placed> blocks = new ArrayList<>(RigParts.of(site, "holo_projector", CORNER));
        blocks.add(RigExhibit.projector(CORNER.offset(TEXT)));
        blocks.add(RigExhibit.projector(CORNER.offset(GLOBE)));
        return blocks;
    }

    @Override
    void finish(Site site, Plan plan) {
        RigExhibit.readout(site, plan, READOUT, "electrolyzer");
        plan.then("set its text and globe", here -> {
            if (here.level().getBlockEntity(here.at(CORNER.offset(TEXT))) instanceof HoloProjectorBlockEntity text) {
                text.setLines(TEXT_LINES);
                text.setBillboard(true);
            }
            if (here.level().getBlockEntity(here.at(CORNER.offset(GLOBE))) instanceof HoloProjectorBlockEntity globe) {
                globe.setGlobe(HoloGlobes.DYSON);
            }
        });
    }

    @Override
    List<String> problems(Site site) {
        List<String> problems = new ArrayList<>();
        HoloDisplay readout = display(site, READOUT);
        if (readout == null || readout.mode() != HoloDisplay.Mode.READOUT || !readout.source().equals(VoidReclaimer.id("electrolyzer"))) {
            problems.add("the rig's projector does not read the Electrolyzer: " + (readout == null ? "none" : readout.source()));
        }
        HoloDisplay text = display(site, TEXT);
        if (text == null || !text.texts().equals(TEXT_LINES)) {
            problems.add("the text projector shows " + (text == null ? "nothing" : text.texts()));
        }
        HoloDisplay globe = display(site, GLOBE);
        if (globe == null || globe.mode() != HoloDisplay.Mode.GLOBE) {
            problems.add("the globe projector shows " + (globe == null ? "nothing" : globe.mode()));
        }
        return problems;
    }

    private static HoloDisplay display(Site site, BlockPos at) {
        return site.level().getBlockEntity(site.at(CORNER.offset(at))) instanceof HoloProjectorBlockEntity holo ? holo.display() : null;
    }
}
