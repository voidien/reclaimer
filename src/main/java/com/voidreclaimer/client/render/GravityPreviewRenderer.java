package com.voidreclaimer.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.voidreclaimer.debug.FrameCost;
import com.voidreclaimer.station.GravityGeneratorBlockEntity;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.world.phys.AABB;

/**
 * A Gravity Generator's field as phantom blocks in the world (the owner's answer of 2026-11-10), as a Data Monolith's ghost print
 * shows: the field's skin ({@link FieldPreview}), violet where it pulls and amber where it pushes. Only for the generators this
 * client has switched it on for, on the generator's screen; nothing of it is saved or sent. Drawn in the generator's own block
 * coordinates, so aboard a ship it turns with the ship.
 */
public class GravityPreviewRenderer implements BlockEntityRenderer<GravityGeneratorBlockEntity> {
    private static final float INSET = 0.3f;
    private static final float ALPHA = 0.45f;
    private static final int VIEW_DISTANCE = 256;
    private static final int MOST_REMEMBERED = 8;

    /** The generators whose field this client shows. */
    private static final Set<GlobalPos> SHOWN = new HashSet<>();

    static {
        com.voidreclaimer.client.ClientResets.register("gravity previews shown", SHOWN::size, SHOWN::clear);
    }

    /** The cells last worked out for a generator, kept while its settings stay as they were. */
    private record Look(FieldPreview.Shape shape, List<BlockPos> cells) {}

    private final Map<BlockPos, Look> looks = new HashMap<>();

    public GravityPreviewRenderer(BlockEntityRendererProvider.Context context) {}

    private static GlobalPos key(GravityGeneratorBlockEntity generator) {
        return GlobalPos.of(generator.getLevel().dimension(), generator.getBlockPos());
    }

    /** Whether this client shows {@code generator}'s field. */
    public static boolean shown(GravityGeneratorBlockEntity generator) {
        return generator.getLevel() != null && SHOWN.contains(key(generator));
    }

    /** Shows {@code generator}'s field if it was hidden, hides it if it was shown. */
    public static void toggle(GravityGeneratorBlockEntity generator) {
        if (generator.getLevel() != null && !SHOWN.add(key(generator))) {
            SHOWN.remove(key(generator));
        }
    }

    static FieldPreview.Shape shape(GravityGeneratorBlockEntity generator) {
        return new FieldPreview.Shape(generator.mode(), generator.isBox(), generator.facing(), generator.radius(), generator.width(), generator.height(), generator.depth());
    }

    @Override
    public void render(GravityGeneratorBlockEntity generator, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        long started = FrameCost.start();
        renderTimed(generator, partialTick, pose, buffers, light, overlay);
        FrameCost.end(FrameCost.GRAVITY_PREVIEW, started);
    }

    private void renderTimed(GravityGeneratorBlockEntity generator, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (!shown(generator)) {
            return;
        }
        FieldPreview.Shape shape = shape(generator);
        Look look = looks.get(generator.getBlockPos());
        if (look == null || !look.shape().equals(shape)) {
            if (looks.size() >= MOST_REMEMBERED) {
                looks.clear();
            }
            look = new Look(shape, FieldPreview.cells(shape));
            looks.put(generator.getBlockPos(), look);
        }
        boolean push = generator.strength() < 0.0;
        float red = push ? 1.0f : 0.62f;
        float green = push ? 0.62f : 0.45f;
        float blue = push ? 0.2f : 1.0f;
        VertexConsumer buffer = buffers.getBuffer(RenderType.debugFilledBox());
        for (BlockPos cell : look.cells()) {
            float x = cell.getX();
            float y = cell.getY();
            float z = cell.getZ();
            LevelRenderer.addChainedFilledBoxVertices(pose, buffer, x + INSET, y + INSET, z + INSET, x + 1f - INSET, y + 1f - INSET, z + 1f - INSET, red, green, blue, ALPHA);
        }
    }

    @Override
    public boolean shouldRenderOffScreen(GravityGeneratorBlockEntity generator) {
        return shown(generator);
    }

    @Override
    public int getViewDistance() {
        return VIEW_DISTANCE;
    }

    @Override
    public AABB getRenderBoundingBox(GravityGeneratorBlockEntity generator) {
        return shown(generator) ? AABB.INFINITE : new AABB(generator.getBlockPos());
    }
}
