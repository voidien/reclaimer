package com.voidreclaimer.hull.air;

import java.util.List;
import java.util.Locale;
import net.minecraft.network.chat.Component;
import net.minecraft.util.StringRepresentable;

/** What an Air Vent does with its room's air: a block state, turned through by a wrench or set by a computer. */
public enum AirVentMode implements StringRepresentable {
    /** Lets either gas in from the pipe or tank behind it. */
    FILL(),
    /** Lets both out, oxygen first: no pipe takes two gases at once. */
    DRAIN(RoomGas.OXYGEN, RoomGas.CARBON_DIOXIDE),
    DRAIN_OXYGEN(RoomGas.OXYGEN),
    DRAIN_CARBON_DIOXIDE(RoomGas.CARBON_DIOXIDE);

    private final List<RoomGas> out;

    AirVentMode(RoomGas... out) {
        this.out = List.of(out);
    }

    /** What it lets out of the room, in that order; nothing for one that fills. */
    public List<RoomGas> out() {
        return out;
    }

    /** The next one a wrench sets. */
    public AirVentMode next() {
        return values()[(ordinal() + 1) % values().length];
    }

    public Component title() {
        return Component.translatable("goggles.void_reclaimer.air_vent.mode." + getSerializedName());
    }

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }
}
