package com.voidreclaimer.client.hud;

import java.util.Locale;

/**
 * The reach beside the active tool's name and its "out of reach" cue ({@link ModuleHudLayer}; the owner's yes of 2026-11-23, row
 * n1123d-out-of-reach-cue): a tool held on rock past its reach did nothing and said nothing, a Mech's hand reaching 5.5 blocks and the
 * Mining Laser 16. Pure, so a unit test needs no game.
 */
public final class ToolReach {
    private ToolReach() {}

    /** How far ahead the cue looks for a block past the reach: beyond this a held trigger is aimed at nothing in particular. */
    public static final double FAR = 64.0;

    /** A distance in blocks as the HUD writes it: "16" for 16.0, "5.5" for 5.5, "5.3" for 5.25. */
    public static String blocks(double distance) {
        double tenths = Math.round(distance * 10.0) / 10.0;
        return tenths == Math.rint(tenths) ? Long.toString((long) tenths) : String.format(Locale.ROOT, "%.1f", tenths);
    }

    /**
     * Whether "out of reach" shows: the trigger is held with the hand free for the tool, nothing is within reach under the crosshair, and
     * a block stands {@code ahead} blocks along the view, past {@code reach} and within {@link #FAR} ({@code ahead} below 0: none).
     */
    public static boolean outOfReach(boolean trigger, boolean handFree, boolean somethingInReach, double ahead, double reach) {
        return trigger && handFree && !somethingInReach && ahead > reach && ahead <= FAR;
    }

    /**
     * Whether "empty hand" shows in the tool's place: the mining trigger is held while the hand holds an item, so the tool does nothing
     * (the replay of 2026-11-24, finding 12: a Matter Harvester held on rock for 10 s with a Sensor Dome in the chosen slot, and only
     * the dimmed name to say why). Not on the use key: with an item in hand that key uses the item.
     */
    public static boolean handFull(boolean miningTrigger, boolean handFree) {
        return handFull(miningTrigger, false, handFree);
    }

    /**
     * As {@link #handFull(boolean, boolean)}, for a tool that works on its own while chosen ({@code ToolModuleType#worksOnItsOwn}, the Tractor
     * Beam; the owner's answer of 2026-11-25, row n1125b-beam-hand-cue): it has no trigger to hold, so the word stands whenever it is the active tool and
     * the hand is busy.
     */
    public static boolean handFull(boolean miningTrigger, boolean worksOnItsOwn, boolean handFree) {
        return (miningTrigger || worksOnItsOwn) && !handFree;
    }

    /**
     * Whether "grinds ore" shows in the tool's place (the owner's answer of 2026-11-25, row n1125b-ore-ground-word): a tool that digs rock but
     * does not take ore whole (the Harvester, the Drill) is aimed, with the hand free, at asteroid ore, which it grinds to dust: nothing drops.
     * The Mining Laser and any tool that takes ore whole say nothing.
     */
    public static boolean grindsOre(boolean digs, boolean takesOreWhole, boolean handFree, boolean aimedAtOre) {
        return digs && !takesOreWhole && handFree && aimedAtOre;
    }

    /** The distance the cue names, never the reach's own number: a block 16.02 away from a reach of 16 reads "16.1", not "16". */
    public static String aheadBlocks(double ahead, double reach) {
        String said = blocks(ahead);
        return said.equals(blocks(reach)) ? blocks(Math.floor(reach * 10.0) / 10.0 + 0.1) : said;
    }
}
