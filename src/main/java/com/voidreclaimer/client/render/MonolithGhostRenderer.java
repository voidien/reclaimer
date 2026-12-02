package com.voidreclaimer.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.voidreclaimer.api.monolith.MonolithShape;
import com.voidreclaimer.debug.FrameCost;
import com.voidreclaimer.monolith.Monoliths;
import com.voidreclaimer.monolith.Raised;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;

/** The ghost of a block still being raised, a Data Monolith or a pylon: every cell left to fill, the lowest layer brightest, since that is the one to fill next. */
public class MonolithGhostRenderer<T extends BlockEntity & Raised> implements BlockEntityRenderer<T> {
    private static final float RED = 0.62f;
    private static final float GREEN = 0.45f;
    private static final float BLUE = 1f;
    private static final float NEXT = 0.38f;
    private static final float LATER = 0.07f;
    private static final float INSET = 0.04f;
    private static final float OUTSET = 0.02f;
    private static final float BLOCKED_RED = 1.0f;
    private static final float BLOCKED_GREEN = 0.15f;
    private static final float BLOCKED_BLUE = 0.15f;
    private static final float BLOCKED = 0.55f;
    private static final int VIEW_DISTANCE = 128;
    /** How long a look at what's left lasts, in ticks: a pylon is thousands of cells, and this runs every frame. */
    private static final int LOOK_TICKS = 5;
    private static final int MOST_REMEMBERED = 8;

    /** A look at a ghost: the height of the layer being filled, the cells worth drawing, and the cells with something in the way. */
    private record Look(long at, int next, List<BlockPos> cells, List<BlockPos> blocked) {}

    private final Map<BlockPos, Look> looks = new HashMap<>();

    public MonolithGhostRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public void render(T monolith, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        long started = FrameCost.start();
        renderTimed(monolith, partialTick, pose, buffers, light, overlay);
        FrameCost.end(FrameCost.MONOLITH_GHOST, started);
    }

    private void renderTimed(T monolith, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (monolith.getLevel() == null || monolith.raised()) {
            return;
        }
        Look look = look(monolith);
        if (look.cells().isEmpty() && look.blocked().isEmpty()) {
            return;
        }
        int next = look.next();
        VertexConsumer buffer = buffers.getBuffer(RenderType.debugFilledBox());
        // Outside the block in the way, since a ghost box would sit hidden in it, and first, since this render type writes depth and the ghost would hide it.
        for (BlockPos cell : look.blocked()) {
            float x = cell.getX();
            float y = cell.getY();
            float z = cell.getZ();
            LevelRenderer.addChainedFilledBoxVertices(pose, buffer, x - OUTSET, y - OUTSET, z - OUTSET, x + 1f + OUTSET, y + 1f + OUTSET, z + 1f + OUTSET,
                    BLOCKED_RED, BLOCKED_GREEN, BLOCKED_BLUE, BLOCKED);
        }
        for (BlockPos cell : look.cells()) {
            float x = cell.getX();
            float y = cell.getY();
            float z = cell.getZ();
            LevelRenderer.addChainedFilledBoxVertices(pose, buffer, x + INSET, y + INSET, z + INSET, x + 1f - INSET, y + 1f - INSET, z + 1f - INSET,
                    RED, GREEN, BLUE, cell.getY() == next ? NEXT : LATER);
        }
    }

    private Look look(T monolith) {
        long now = monolith.getLevel().getGameTime();
        Look look = looks.get(monolith.getBlockPos());
        if (look == null || now - look.at() >= LOOK_TICKS || now < look.at()) {
            if (looks.size() >= MOST_REMEMBERED) {
                looks.clear();
            }
            MonolithShape shape = Monoliths.shape(monolith.getLevel(), monolith.shapeKey());
            List<BlockPos> left = Monoliths.left(monolith.getLevel(), monolith.getBlockPos(), monolith.shapeKey());
            int next = left.isEmpty() ? 0 : left.get(0).getY();
            Level level = monolith.getLevel();
            BlockPos origin = monolith.getBlockPos();
            Map<Boolean, List<BlockPos>> blocked = left.stream().collect(Collectors.partitioningBy(cell -> !level.getBlockState(origin.offset(cell)).canBeReplaced()));
            // Above the layer being filled only the skin shows: the rest would cost a lot and add nothing.
            look = new Look(now, next, blocked.get(false).stream().filter(cell -> cell.getY() == next || shape.surface(cell)).toList(), blocked.get(true));
            looks.put(monolith.getBlockPos(), look);
        }
        return look;
    }

    @Override
    public boolean shouldRenderOffScreen(T monolith) {
        return true;
    }

    @Override
    public int getViewDistance() {
        return VIEW_DISTANCE;
    }

    @Override
    public AABB getRenderBoundingBox(T monolith) {
        var shape = Monoliths.shape(monolith.getLevel(), monolith.shapeKey());
        return new AABB(monolith.getBlockPos()).inflate(shape.half()).expandTowards(0.0, shape.height(), 0.0);
    }
}
