package com.voidreclaimer.hull;

import javax.annotation.Nullable;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.DyeColor;

/**
 * What the paint on one face shows, whether on a sheet of its own ({@link MarkingBlockEntity}) or in the side of a plate
 * ({@link StenciledPlateBlockEntity}): a marking, its dye, and its place in a landing circle. A marking saved under a name no datapack has now is
 * kept as it was saved, its place in a circle too, and looks like a line.
 *
 * @param unknown the name it was saved under when that is none there is
 */
public record Paint(Marking marking, @Nullable String unknown, DyeColor color, MarkRing ring) {
    private static final String MARKING = "marking";
    private static final String COLOR = "color";
    private static final String WIDE = "ring_wide";
    private static final String ACROSS = "ring_across";
    private static final String DOWN = "ring_down";

    /** {@code marking} as it goes on: in its own colour, a circle by itself. */
    public static Paint of(Marking marking) {
        return new Paint(marking, null, marking.plain(), MarkRing.ALONE);
    }

    /** Its place in its landing circle: alone for a marking that makes none, as one no datapack has now does, though its place is kept. */
    @Override
    public MarkRing ring() {
        return marking.circle() ? ring : MarkRing.ALONE;
    }

    /** The name it is saved under. */
    public String savedName() {
        return unknown == null ? marking.name() : unknown;
    }

    /** With {@code to} painted over it, in the colour it had, or that marking's own if it was never dyed. */
    public Paint showing(Marking to) {
        return new Paint(to, null, colorAs(to), MarkRing.ALONE);
    }

    /** The colour it has once it shows {@code to}: the one it was dyed, or that marking's own. */
    DyeColor colorAs(Marking to) {
        return color == marking.plain() || !marking.dyed() ? to.plain() : color;
    }

    public Paint dyed(DyeColor to) {
        return new Paint(marking, unknown, to, ring);
    }

    public Paint in(MarkRing to) {
        return new Paint(marking, unknown, color, to);
    }

    public void save(CompoundTag tag) {
        tag.putString(MARKING, savedName());
        tag.putString(COLOR, color.getName());
        if (ring.wide() > 1) {
            tag.putInt(WIDE, ring.wide());
            tag.putInt(ACROSS, ring.across());
            tag.putInt(DOWN, ring.down());
        }
    }

    public static Paint load(CompoundTag tag, HolderLookup.Provider registries) {
        String name = tag.getString(MARKING);
        Marking known = Marking.of(registries, name);
        Marking marking = known == null ? Marking.plainLine(registries) : known;
        String unknown = known == null && !name.isEmpty() ? name : null;
        return new Paint(marking, unknown, DyeColor.byName(tag.getString(COLOR), marking.plain()),
                known == null || marking.circle() ? MarkRing.of(tag.getInt(WIDE), tag.getInt(ACROSS), tag.getInt(DOWN)) : MarkRing.ALONE);
    }
}
