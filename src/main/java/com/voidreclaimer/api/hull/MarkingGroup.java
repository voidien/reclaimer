package com.voidreclaimer.api.hull;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;

/** The kinds of marking, in the order of the marking wheel's inner ring. A fixed set: a {@link MarkingDesign} says which it is in. */
public enum MarkingGroup implements StringRepresentable {
    LINES("lines"),
    ARROWS("arrows"),
    NUMBERS("numbers"),
    LETTERS("letters"),
    SIGNS("signs"),
    LANDING("landing");

    public static final Codec<MarkingGroup> CODEC = StringRepresentable.fromEnum(MarkingGroup::values);

    private final String name;

    MarkingGroup(String name) {
        this.name = name;
    }

    @Override
    public String getSerializedName() {
        return name;
    }

    public String nameKey() {
        return "marking_group.void_reclaimer." + name;
    }
}
