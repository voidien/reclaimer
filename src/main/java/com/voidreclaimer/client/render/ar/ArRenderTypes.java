package com.voidreclaimer.client.render.ar;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.TextureAtlas;

/**
 * The render types of the AR shapes ({@link ArRenderer}): vanilla's own states and shaders (Iris is unsupported), no texture but a ghost's
 * block atlas; a kept layer draws
 * with our instanced shader in their place ({@link ArInstanced}), the per-frame shapes with their {@code position_color},
 * drawn after the translucent blocks so chunk rendering is untouched (Sodium). Coloured triangles, see-through by their alpha, back faces
 * culled (each mesh is closed and wound outward, {@link ArMeshes}), writing no depth, so a see-through shape never hides what is drawn after
 * it. Each type sets its states and puts them back as it draws.
 */
public final class ArRenderTypes extends RenderType {
    /** A shape hidden behind blocks: the owner's default. */
    public static final RenderType SHAPES = create("void_reclaimer_ar_shapes", DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.TRIANGLES,
            65_536, false, false, CompositeState.builder()
                    .setShaderState(POSITION_COLOR_SHADER)
                    .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                    .setCullState(CULL)
                    .setWriteMaskState(COLOR_WRITE)
                    .setDepthTestState(LEQUAL_DEPTH_TEST)
                    .createCompositeState(false));

    /** A {@code through} shape: drawn over blocks, with no depth test. */
    public static final RenderType THROUGH = create("void_reclaimer_ar_through", DefaultVertexFormat.POSITION_COLOR,
            VertexFormat.Mode.TRIANGLES, 65_536, false, false, CompositeState.builder()
                    .setShaderState(POSITION_COLOR_SHADER)
                    .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                    .setCullState(CULL)
                    .setWriteMaskState(COLOR_WRITE)
                    .setDepthTestState(NO_DEPTH_TEST)
                    .createCompositeState(false));

    /**
     * A ghost block or item behind blocks ({@code ar-ghosts}): its model's quads on the block atlas, see-through by their alpha, lit by the
     * entity shader as an item in the world is, back faces culled, writing no depth as the other shapes.
     */
    public static final RenderType GHOSTS = ghosts("void_reclaimer_ar_ghosts", LEQUAL_DEPTH_TEST);

    /** A {@code through} ghost block or item: drawn over blocks, with no depth test. */
    public static final RenderType GHOSTS_THROUGH = ghosts("void_reclaimer_ar_ghosts_through", NO_DEPTH_TEST);

    private static RenderType ghosts(String name, DepthTestStateShard depth) {
        return create(name, DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, 65_536, false, false, CompositeState.builder()
                .setShaderState(RENDERTYPE_ENTITY_TRANSLUCENT_SHADER)
                .setTextureState(new TextureStateShard(TextureAtlas.LOCATION_BLOCKS, false, false))
                .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                .setCullState(CULL)
                .setLightmapState(LIGHTMAP)
                .setOverlayState(OVERLAY)
                .setWriteMaskState(COLOR_WRITE)
                .setDepthTestState(depth)
                .createCompositeState(false));
    }

    private ArRenderTypes(String name, VertexFormat format, VertexFormat.Mode mode, int size, boolean crumbling, boolean sort, Runnable setup,
                          Runnable clear) {
        super(name, format, mode, size, crumbling, sort, setup, clear);
    }
}
