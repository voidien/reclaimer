package com.voidreclaimer.mixin;

import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * Sets up the camera benchmark's own camera ({@code client/render/camera/CameraBench}) without {@code Camera.setup}, which posts
 * {@code ViewportEvent.ComputeCameraAngles} and would run every camera handler of ours (and their smoothing) a second time a frame.
 */
@Mixin(Camera.class)
public interface CameraBenchAccessor {
    @Accessor("initialized")
    void void_reclaimer$setInitialized(boolean initialized);

    @Accessor("level")
    void void_reclaimer$setLevel(BlockGetter level);

    @Accessor("entity")
    void void_reclaimer$setEntity(Entity entity);

    @Accessor("detached")
    void void_reclaimer$setDetached(boolean detached);
}
