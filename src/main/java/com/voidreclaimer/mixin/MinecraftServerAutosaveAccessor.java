package com.voidreclaimer.mixin;

import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Lets {@link GameTestAutosaveMixin} set the ticks left to the GameTest server's first autosave. Only a setter: it changes nothing alone. */
@Mixin(MinecraftServer.class)
public interface MinecraftServerAutosaveAccessor {
    @Accessor("ticksUntilAutosave")
    void void_reclaimer$setTicksUntilAutosave(int ticks);
}
