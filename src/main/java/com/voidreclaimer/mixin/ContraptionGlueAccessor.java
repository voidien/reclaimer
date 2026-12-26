package com.voidreclaimer.mixin;

import com.simibubi.create.content.contraptions.Contraption;
import java.util.List;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The glue among a contraption's blocks, in its own cells, for {@code station.BayCopies}: what a piston would pull back with it. */
@Mixin(Contraption.class)
public interface ContraptionGlueAccessor {
    @Accessor("superglue")
    List<AABB> void_reclaimer$superglue();
}
