package com.voidreclaimer.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.debug.FrameCost;
import com.voidreclaimer.hull.NextPlaced;
import com.voidreclaimer.hull.PlateItem;
import com.voidreclaimer.hull.PlateShape;
import com.voidreclaimer.hull.PlateShapeChoice;
import com.voidreclaimer.hull.ShapedBlock;
import com.voidreclaimer.hull.TrimBlock;
import com.voidreclaimer.ship.Ships;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import java.util.HashMap;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderHighlightEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/**
 * The outline of the shape a hull plate would go in as, where the player aims (hull-shape-wheel): with a shape picked on the wheel, a slope or a
 * corner shows which way round it will lie before the plate is spent. A whole plate shows its cube: the game's own outline is black and marks the
 * block aimed at, and on dark hull in space neither it nor the side of the block can be made out. A trim in hand shows the strip a click would add, a Marking what it would paint ({@link MarkingGhost}), and any
 * other block of ours the block as it would go in, facing and all (part-outline). The game's
 * outline of a shape already placed is drawn here too, along its true edges.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID, value = Dist.CLIENT)
public final class PlateShapeGhost {
    private static final float RED = 0.55f;
    private static final float GREEN = 0.91f;
    private static final float BLUE = 0.97f;
    private static final float ALPHA = 0.8f;
    /** The edges of each way a shape can lie, made when first shown: six numbers an edge. */
    private static final Map<Integer, float[]> EDGES = new HashMap<>();
    /** The edges of a trim's strip or of stairs, by the shape their block keeps for it. */
    private static final Map<net.minecraft.world.phys.shapes.VoxelShape, float[]> STRIPS = new java.util.IdentityHashMap<>();

    /** The edges of each piece of station tube that was aimed at, and of each part an item would set down, by its first piece. */
    private static final Map<BlockState, float[]> TUBES = new HashMap<>();
    private static final Map<BlockState, float[]> TUBE_PARTS = new HashMap<>();

    static {
        com.voidreclaimer.client.ClientResets.register("plate shape picked", () -> PlateShapeChoice.client() == null ? 0 : 1, () -> PlateShapeChoice.setClient(null));
        com.voidreclaimer.client.ClientResets.register("marking picked", () -> com.voidreclaimer.hull.MarkingChoice.client().equals(com.voidreclaimer.hull.Marking.LINE) ? 0 : 1,
                () -> com.voidreclaimer.hull.MarkingChoice.setClient(com.voidreclaimer.hull.Marking.LINE));
    }

    private PlateShapeGhost() {}

    @SubscribeEvent
    static void onRenderStage(RenderLevelStageEvent event) {
        long started = FrameCost.start();
        renderStage(event);
        FrameCost.end(FrameCost.PLATE_SHAPE_GHOST_STAGE, started);
    }

    /** The game's black outline of the shape aimed at, along its own edges: its hit box is made of steps, which drew a staircase over a smooth slope. */
    @SubscribeEvent
    static void onHighlight(RenderHighlightEvent.Block event) {
        long started = FrameCost.start();
        Minecraft mc = Minecraft.getInstance();
        BlockPos pos = event.getTarget().getBlockPos();
        float[] edges = mc.level == null || !mc.level.getWorldBorder().isWithinBounds(pos) ? null : trueEdges(mc.level.getBlockState(pos));
        if (edges != null) {
            // From the real camera: aboard a ship Sable hands the event one of its own, in the ship's plot.
            outline(new PoseStack(), mc.gameRenderer.getMainCamera().getPosition(), event.getDeltaTracker().getGameTimeDeltaPartialTick(false), mc, pos, edges, 0f, 0f, 0f, 0.4f);
            event.setCanceled(true);
        }
        FrameCost.end(FrameCost.PLATE_SHAPE_GHOST_STAGE, started);
    }

    /** The edges of a placed shape as it is drawn; null for any other block, whose own outline is right. */
    @Nullable
    static float[] trueEdges(BlockState state) {
        if (state.getBlock() instanceof com.voidreclaimer.hull.tube.TubeBlock tube) {
            return TUBES.computeIfAbsent(state, piece -> tube.way(piece).points(tube.part().edges(tube.spot(piece))));
        }
        PlateShape shape = ShapedBlock.shape(state);
        return shape == null ? null : EDGES.computeIfAbsent((shape.ordinal() * 4 + state.getValue(ShapedBlock.FACING).get2DDataValue()) * 2 + state.getValue(ShapedBlock.HALF).ordinal(),
                key -> PlateShape.edges(shape.sides(state.getValue(ShapedBlock.FACING), state.getValue(ShapedBlock.HALF))));
    }

    /** Where the plate in {@code mc}'s player's hand would go and as what; null when it would go nowhere. */
    @Nullable
    private static Map.Entry<BlockPos, BlockState> next(Minecraft mc) {
        if (mc.player == null || mc.level == null || mc.screen != null || mc.options.hideGui
                || !(mc.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) {
            return null;
        }
        PlateItem plate = PlateItem.held(mc.player);
        if (plate == null || !mc.player.mayBuild()) {
            return null;
        }
        InteractionHand hand = mc.player.getMainHandItem().getItem() == plate ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
        BlockPlaceContext context = new BlockPlaceContext(mc.player, hand, mc.player.getItemInHand(hand), hit);
        BlockState state = context.canPlace() ? plate.family().placed(context, plate.family().next(PlateShapeChoice.client())) : null;
        return state == null ? null : Map.entry(context.getClickedPos(), state);
    }

    private static void renderStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        var next = next(mc);
        if (next == null) {
            strip(event, mc);
            return;
        }
        BlockPos pos = next.getKey();
        BlockState state = next.getValue();
        float[] edges = trueEdges(state);
        if (edges == null) {
            // The whole plate's cube, or stairs, a block of their own: as they join those beside them.
            edges = STRIPS.computeIfAbsent(state.getShape(mc.level, pos), PlateShapeGhost::edges);
        }
        outline(event, mc, pos, edges, RED, GREEN, BLUE);
    }

    /** With a trim in hand: the strip a click would put on the face the player aims at. */
    private static void strip(RenderLevelStageEvent event, Minecraft mc) {
        if (mc.player == null || mc.level == null || mc.screen != null || mc.options.hideGui || !mc.player.mayBuild()
                || !(mc.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) {
            return;
        }
        if (stencil(event, mc, hit)) {
            return;
        }
        InteractionHand hand = Block.byItem(mc.player.getMainHandItem().getItem()) instanceof TrimBlock ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
        if (!(Block.byItem(mc.player.getItemInHand(hand).getItem()) instanceof TrimBlock trim)) {
            if (!MarkingGhost.draw(event, mc, hit)) {
                part(event, mc, hit);
            }
            return;
        }
        BlockPlaceContext context = new BlockPlaceContext(mc.player, hand, mc.player.getItemInHand(hand), hit);
        BlockState state = context.canPlace() ? trim.getStateForPlacement(context) : null;
        if (state != null) {
            BlockState there = mc.level.getBlockState(context.getClickedPos());
            outline(event, mc, context.getClickedPos(), STRIPS.computeIfAbsent(trim.next(state, there), PlateShapeGhost::edges), RED, GREEN, BLUE);
        }
    }

    /** With a Stencil in hand: the side of a hull plate a click would paint or wipe, outlined as a Marking put there would be, with the picked marking in it when it paints. Returns whether one is held. */
    private static boolean stencil(RenderLevelStageEvent event, Minecraft mc, BlockHitResult hit) {
        ItemStack main = mc.player.getMainHandItem();
        if (!((main.isEmpty() ? mc.player.getOffhandItem() : main).getItem() instanceof com.voidreclaimer.hull.StencilItem)) {
            return false;
        }
        if (com.voidreclaimer.hull.StencilItem.takes(mc.player, hit.getBlockPos())) {
            BlockPos sheet = hit.getBlockPos().relative(hit.getDirection());
            BlockState state = com.voidreclaimer.registry.ModBlocks.MARKING.get().defaultBlockState().setValue(com.voidreclaimer.hull.MarkingBlock.FACING, hit.getDirection());
            outline(event, mc, sheet, STRIPS.computeIfAbsent(state.getShape(mc.level, sheet), PlateShapeGhost::edges), RED, GREEN, BLUE);
            MarkingGhost.draw(event, mc, hit);
        }
        return true;
    }

    /** The last part outlined, and its edges: made again when it would go in elsewhere or another way round. */
    @Nullable
    private static NextPlaced lastPart;
    private static float[] lastEdges = {};

    /** With any other block of ours in hand: that block as a click would set it down, a door with its upper half, and a diamond on the front of one whose outline is a plain cube. */
    private static void part(RenderLevelStageEvent event, Minecraft mc, BlockHitResult hit) {
        for (InteractionHand hand : InteractionHand.values()) {
            if (mc.player.getItemInHand(hand).getItem() instanceof com.voidreclaimer.hull.tube.TubeItem tube) {
                tube(event, mc, tube, new BlockPlaceContext(mc.player, hand, mc.player.getItemInHand(hand), hit));
                return;
            }
        }
        InteractionHand hand = mc.player.getMainHandItem().isEmpty() ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
        ItemStack stack = mc.player.getItemInHand(hand);
        NextPlaced next = NextPlaced.shows(stack) ? NextPlaced.of(new BlockPlaceContext(mc.player, hand, stack, hit)) : null;
        if (next == null) {
            lastPart = null;
            return;
        }
        if (!next.equals(lastPart)) {
            lastPart = next;
            var shape = next.state().getShape(mc.level, next.pos(), CollisionContext.of(mc.player));
            net.minecraft.core.Direction front = NextPlaced.hiddenFront(next.state(), shape);
            lastEdges = front == null ? edges(shape) : com.google.common.primitives.Floats.concat(edges(shape), NextPlaced.frontMark(front));
        }
        outline(event, mc, next.pos(), lastEdges, RED, GREEN, BLUE);
        if (next.state().getOptionalValue(BlockStateProperties.DOUBLE_BLOCK_HALF).filter(DoubleBlockHalf.LOWER::equals).isPresent()) {
            outline(event, mc, next.pos().above(), lastEdges, RED, GREEN, BLUE);
        }
    }

    /** With pieces of station tube in hand: the whole part a click would set down, in red when it can't be, or there are too few pieces for it. */
    private static void tube(RenderLevelStageEvent event, Minecraft mc, com.voidreclaimer.hull.tube.TubeItem item, BlockPlaceContext context) {
        com.voidreclaimer.hull.tube.TubePlan plan = item.plan(context);
        if (plan.why() == com.voidreclaimer.hull.tube.TubePlan.Refusal.TAKEN || plan.why() == com.voidreclaimer.hull.tube.TubePlan.Refusal.SLANTING) {
            return;
        }
        float[] edges = TUBE_PARTS.computeIfAbsent(plan.block().state(plan.turn(), 0), first -> plan.edges());
        boolean fits = plan.why() == null && plan.missing().size() <= item.pieces(context);
        outline(event, mc, plan.start(), edges, fits ? RED : 1f, fits ? GREEN : 0.35f, fits ? BLUE : 0.3f);
    }

    private static float[] edges(net.minecraft.world.phys.shapes.VoxelShape shape) {
        it.unimi.dsi.fastutil.floats.FloatArrayList all = new it.unimi.dsi.fastutil.floats.FloatArrayList();
        shape.forAllEdges((x0, y0, z0, x1, y1, z1) -> all.addElements(all.size(), new float[] {(float) x0, (float) y0, (float) z0, (float) x1, (float) y1, (float) z1}));
        return all.toFloatArray();
    }

    /** The edges of a thin shape a block keeps, made once. */
    static float[] strip(net.minecraft.world.phys.shapes.VoxelShape shape) {
        return STRIPS.computeIfAbsent(shape, PlateShapeGhost::edges);
    }

    /** The same in the outline's own cyan. */
    static void outline(RenderLevelStageEvent event, Minecraft mc, BlockPos pos, float[] edges) {
        outline(event, mc, pos, edges, RED, GREEN, BLUE);
    }

    /** Draws {@code edges} (six numbers each, 0 to 1 within the block) round the place {@code pos}. */
    static void outline(RenderLevelStageEvent event, Minecraft mc, BlockPos pos, float[] edges, float red, float green, float blue) {
        outline(event.getPoseStack(), event.getCamera().getPosition(), event.getPartialTick().getGameTimeDeltaPartialTick(false), mc, pos, edges, red, green, blue, ALPHA);
    }

    private static void outline(PoseStack poses, Vec3 eye, float partialTick, Minecraft mc, BlockPos pos, float[] edges, float red, float green, float blue, float alpha) {
        poses.pushPose();
        moveTo(poses, eye, partialTick, mc, pos);
        poses.scale(1.002f, 1.002f, 1.002f);
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        VertexConsumer lines = buffers.getBuffer(RenderType.lines());
        PoseStack.Pose last = poses.last();
        for (int i = 0; i < edges.length; i += 6) {
            float dx = edges[i + 3] - edges[i];
            float dy = edges[i + 4] - edges[i + 1];
            float dz = edges[i + 5] - edges[i + 2];
            float length = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
            for (int end = 0; end < 6; end += 3) {
                lines.addVertex(last, edges[i + end] - 0.5f, edges[i + end + 1] - 0.5f, edges[i + end + 2] - 0.5f).setColor(red, green, blue, alpha)
                        .setNormal(last, dx / length, dy / length, dz / length);
            }
        }
        buffers.endBatch(RenderType.lines());
        poses.popPose();
    }

    /** Moves {@code poses} to the middle of the place {@code pos}, turned as it is: aboard a ship the place is in the ship's plot, so through the ship's pose as it is shown. */
    static void moveTo(PoseStack poses, Vec3 eye, float partialTick, Minecraft mc, BlockPos pos) {
        Vec3 middle = Vec3.atCenterOf(pos);
        if (Ships.shipAt(mc.level, pos) instanceof ClientSubLevel ship) {
            var pose = ship.renderPose(partialTick);
            Vec3 at = pose.transformPosition(middle).subtract(eye);
            poses.translate(at.x, at.y, at.z);
            poses.mulPose(new org.joml.Quaternionf().set(pose.orientation()));
        } else {
            poses.translate(middle.x - eye.x, middle.y - eye.y, middle.z - eye.z);
        }
    }
}
