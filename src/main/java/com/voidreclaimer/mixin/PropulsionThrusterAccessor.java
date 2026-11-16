package com.voidreclaimer.mixin;

import dev.propulsionteam.propulsionsimulated.content.thruster.AbstractThrusterBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * Reads a Create Propulsion thruster's control mode and digital input, which Propulsion (MIT) keeps in protected fields with setters
 * only: the Helm must know whether a computer flies one, and what it was set to, every tick it flies (i100, {@code ship/PropulsionThrusters}).
 * Reading them from the thruster's saved tag instead cost a whole Create block entity write each time.
 */
@Mixin(value = AbstractThrusterBlockEntity.class, remap = false)
public interface PropulsionThrusterAccessor {
    @Accessor("controlMode")
    AbstractThrusterBlockEntity.ControlMode void_reclaimer$controlMode();

    @Accessor("digitalInput")
    float void_reclaimer$digitalInput();
}
