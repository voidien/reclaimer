package com.voidreclaimer.api.hull;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.DyeColor;

/**
 * What a Marking can show, painted on the side of a block (the owner's answer n1225h-marks-set, 2026-12-25: "Make it a datapack list"). Entries live in
 * the synced datapack registry {@code void_reclaimer:marking}; the entry's id is what a painted marking is saved as and what a turtle's program names.
 * Drawn as if it lay on a floor with its top to the north.
 *
 * @param group   the part of the marking wheel it is in
 * @param order   its place there (ties sort by id)
 * @param name    its name; {@code marking.<ns>.<path>} without one
 * @param texture a 16 x 16 block texture, {@code <ns>:block/marking/<path>} without one; a {@code circle}'s has one for each width, with {@code _1} to
 *                {@code _9} after it, 16 pixels a block
 * @param line    the family of line it is, which joins only its own; "" for what is no line
 * @param arms    the sides its line runs out of, a bit each clockwise from {@link #NORTH}; in data a list of sides
 * @param flips   whether a mirror turns it round; letters and signs stay readable
 * @param dyed    whether a dye colours it: its texture is then in greys
 * @param color   its colour until it is dyed
 * @param circle  whether those laid in a square make one big one
 */
public record MarkingDesign(MarkingGroup group, int order, Optional<Component> name, Optional<ResourceLocation> texture, String line, int arms, boolean flips,
                            boolean dyed, DyeColor color, boolean circle) {
    /** The sides of a marking as it lies on a floor, clockwise from its top: a bit each. */
    public static final int NORTH = 1;
    public static final int EAST = 2;
    public static final int SOUTH = 4;
    public static final int WEST = 8;

    private static final List<Direction> SIDES = List.of(Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST);

    private static final Codec<Integer> ARMS = Direction.CODEC.listOf().xmap(sides -> {
        int arms = 0;
        for (Direction side : sides) {
            // Up and down are no side of a floor's marking.
            arms |= SIDES.contains(side) ? 1 << SIDES.indexOf(side) : 0;
        }
        return arms;
    }, arms -> {
        List<Direction> sides = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            if ((arms & 1 << i) != 0) {
                sides.add(SIDES.get(i));
            }
        }
        return sides;
    });

    public static final Codec<MarkingDesign> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            MarkingGroup.CODEC.fieldOf("group").forGetter(MarkingDesign::group),
            Codec.INT.optionalFieldOf("order", 100).forGetter(MarkingDesign::order),
            ComponentSerialization.CODEC.optionalFieldOf("name").forGetter(MarkingDesign::name),
            ResourceLocation.CODEC.optionalFieldOf("texture").forGetter(MarkingDesign::texture),
            Codec.STRING.optionalFieldOf("line", "").forGetter(MarkingDesign::line),
            ARMS.optionalFieldOf("arms", 0).forGetter(MarkingDesign::arms),
            Codec.BOOL.optionalFieldOf("flips", true).forGetter(MarkingDesign::flips),
            Codec.BOOL.optionalFieldOf("dyed", true).forGetter(MarkingDesign::dyed),
            DyeColor.CODEC.optionalFieldOf("color", DyeColor.WHITE).forGetter(MarkingDesign::color),
            Codec.BOOL.optionalFieldOf("circle", false).forGetter(MarkingDesign::circle)
    ).apply(instance, MarkingDesign::new));

    /** One with no name or texture of its own, so by its id's, in white. */
    public static MarkingDesign of(MarkingGroup group, int order, boolean flips) {
        return new MarkingDesign(group, order, Optional.empty(), Optional.empty(), "", 0, flips, true, DyeColor.WHITE, false);
    }
}
