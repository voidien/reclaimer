package com.voidreclaimer.mixin;

import com.simibubi.create.content.contraptions.piston.PistonContraption;
import net.minecraft.core.Direction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** How far out a piston was as it took its blocks up, for {@code ship.MovingParts.takenFrom}. */
@Mixin(PistonContraption.class)
public interface PistonContraptionAccessor {
    @Accessor("orientation")
    Direction void_reclaimer$orientation();

    @Accessor("initialExtensionProgress")
    int void_reclaimer$initialExtensionProgress();
}
