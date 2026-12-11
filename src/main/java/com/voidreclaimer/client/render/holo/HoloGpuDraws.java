package com.voidreclaimer.client.render.holo;

import com.mojang.blaze3d.systems.RenderSystem;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.debug.FrameCost;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * The ship holograms of this frame, drawn from their meshes on the graphics card ({@link HoloMeshBuffer}) once the block entities are drawn,
 * where the frame's buffer drew their see-through quads before: after the solid block entities, before the see-through blocks. One a
 * renderer asks for later than that (one drawn by another mod's pass) is drawn after the particles, not a frame late.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID, value = Dist.CLIENT)
public final class HoloGpuDraws {
    /** What the frame's buffer drew a ship hologram as. */
    static final RenderType TYPE = RenderType.entityTranslucentEmissive(TextureAtlas.LOCATION_BLOCKS, false);

    private record Draw(HoloMesh mesh, Matrix4f modelView, Matrix4f pose, Vector3f up, int argb) {}

    private static final List<Draw> QUEUED = new ArrayList<>();

    private HoloGpuDraws() {}

    /**
     * Queues {@code mesh} for this frame at {@code pose} (the block entity's, from the camera), with the model view as it stands now, the
     * picture's up as the light meets it and the tint.
     */
    static void queue(HoloMesh mesh, Matrix4f pose, Vector3f up, int argb) {
        QUEUED.add(new Draw(mesh, new Matrix4f(RenderSystem.getModelViewMatrix()).mul(pose), new Matrix4f(pose), up, argb));
    }

    @SubscribeEvent
    static void onRenderStage(RenderLevelStageEvent event) {
        if (QUEUED.isEmpty() || event.getStage() != RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES
                && event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) {
            return;
        }
        long started = FrameCost.start();
        for (Draw draw : QUEUED) {
            draw.mesh().gpu().draw(TYPE, draw.modelView(), draw.pose(), draw.up(), draw.argb());
        }
        QUEUED.clear();
        FrameCost.end(FrameCost.HOLO_GPU, started);
    }
}
