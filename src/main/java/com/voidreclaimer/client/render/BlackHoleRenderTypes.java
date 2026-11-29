package com.voidreclaimer.client.render;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.RenderType;

/**
 * The render types of the black hole look (black holes Phase 4): vanilla's own states, no texture and no shader of ours (Iris is
 * unsupported), drawn after the particles so chunk rendering is untouched (Sodium).
 */
public final class BlackHoleRenderTypes extends RenderType {
    /**
     * Light that adds up, as glowing gas does: vanilla's lightning blend, no texture, both faces, drawn over the world by depth and writing
     * none. Not sorted on upload: added light comes out the same in any order. The full look ({@link BlackHoleLook}) and the far disc and
     * ring ({@link BlackHoleFar}) draw with it.
     */
    public static final RenderType GLOW = create("void_reclaimer_black_hole_glow", DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS,
            1536, false, false, CompositeState.builder()
                    .setShaderState(POSITION_COLOR_SHADER)
                    .setTransparencyState(LIGHTNING_TRANSPARENCY)
                    .setCullState(NO_CULL)
                    .setWriteMaskState(COLOR_WRITE)
                    .setDepthTestState(LEQUAL_DEPTH_TEST)
                    .createCompositeState(false));

    /**
     * The black of a shadow: see-through by its alpha (a far disc fading in), both faces, drawn over the world by depth and, as every
     * layer of a black hole, writing none, so each is drawn in the painter's order (far pieces, shadow, near pieces) and a point pulled
     * in toward the far plane ({@link FarSize#depth}) never hides the world. A far wreck's beacon ({@link RelicBeaconRenderer}) is drawn
     * with it too, for the same reason.
     */
    public static final RenderType SHADOW = create("void_reclaimer_black_hole_shadow", DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS,
            1536, false, false, CompositeState.builder()
                    .setShaderState(POSITION_COLOR_SHADER)
                    .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                    .setCullState(NO_CULL)
                    .setWriteMaskState(COLOR_WRITE)
                    .setDepthTestState(LEQUAL_DEPTH_TEST)
                    .createCompositeState(false));

    private BlackHoleRenderTypes(String name, VertexFormat format, VertexFormat.Mode mode, int size, boolean crumbling, boolean sort,
                                 Runnable setup, Runnable clear) {
        super(name, format, mode, size, crumbling, sort, setup, clear);
    }
}
