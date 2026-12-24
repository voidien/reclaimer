package com.voidreclaimer.client.render.holo;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.RenderType;

/** The render type of a hologram's blue wash: vanilla's own states and shaders, as {@code ArRenderTypes}. */
public final class HoloRenderTypes extends RenderType {
    /**
     * The wash over a model or a body: as vanilla's see-through glowing entities, but only on the faces turned to the viewer. On every face,
     * the ones behind washed the model again through its own see-through front, and its paint hardly showed (n1223e-idea-holo-wash). It
     * writes no depth, so a hologram never hides glass or particles behind it.
     */
    public static final RenderType WASH = create("void_reclaimer_holo_wash", DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS,
            1536, true, true, CompositeState.builder()
                    .setShaderState(RENDERTYPE_ENTITY_TRANSLUCENT_EMISSIVE_SHADER)
                    .setTextureState(new TextureStateShard(HoloStyle.PANEL, false, false))
                    .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                    .setCullState(CULL)
                    .setWriteMaskState(COLOR_WRITE)
                    .setOverlayState(OVERLAY)
                    .createCompositeState(false));

    private HoloRenderTypes(String name, VertexFormat format, VertexFormat.Mode mode, int size, boolean crumbling, boolean sort, Runnable setup,
                            Runnable clear) {
        super(name, format, mode, size, crumbling, sort, setup, clear);
    }
}
