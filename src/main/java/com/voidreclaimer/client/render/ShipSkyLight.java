package com.voidreclaimer.client.render;

import com.mojang.blaze3d.shaders.Uniform;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;
import javax.annotation.Nullable;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.ShaderInstance;

/**
 * Sable gives the shaders blocks are drawn with a number of its own, {@link #SCALE}: how much of the sky light a ship gets. It sets it for each
 * ship and back to 1 after the last, so until the first ship is drawn it is 0, and what a block entity's renderer draws with one of them (an
 * opening Sliding Hatch, a machine's shaft) has no sky light: nearly black in space (2026-12-25). So each frame starts with it at 1.
 */
final class ShipSkyLight {
    static final String SCALE = "SableSkyLightScale";
    /** The shaders of the render types that chunks are made of ({@code RenderType.chunkBufferLayers()}), which Sable changes. */
    private static final List<Supplier<ShaderInstance>> SHADERS = List.of(GameRenderer::getRendertypeSolidShader, GameRenderer::getRendertypeCutoutMippedShader,
            GameRenderer::getRendertypeCutoutShader, GameRenderer::getRendertypeTranslucentShader, GameRenderer::getRendertypeTripwireShader);
    private static final Function<ShaderInstance, Consumer<Float>> NUMBER = shader -> {
        Uniform scale = shader.getUniform(SCALE);
        return scale == null ? null : scale::set;
    };

    private ShipSkyLight() {}

    /** All of the sky light for what is drawn next. A ship's own share is set by Sable when it draws the ship. */
    static void whole() {
        whole(SHADERS, NUMBER);
    }

    /** {@code number}: how a shader's number is set, null where it has none (a Sable that names it otherwise). A shader not loaded yet is null. */
    static <S> void whole(List<Supplier<S>> shaders, Function<S, Consumer<Float>> number) {
        for (Supplier<S> loaded : shaders) {
            @Nullable S shader = loaded.get();
            @Nullable Consumer<Float> scale = shader == null ? null : number.apply(shader);
            if (scale != null) {
                scale.accept(1f);
            }
        }
    }
}
