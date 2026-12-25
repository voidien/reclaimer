package com.voidreclaimer.client.render;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.body.MayBuild;
import com.voidreclaimer.debug.FrameCost;
import com.voidreclaimer.hull.Dome;
import com.voidreclaimer.hull.DomeBuilderItem;
import com.voidreclaimer.hull.DomeShape;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/**
 * The ribs of the dome a click of the Dome Builder would put up where the player aims: cyan when it fits and there is glass for it, amber when there
 * is not enough, and red where a click would be refused for anything else ({@link DomeBuilderItem#refusal}): a block in its way, which is outlined,
 * somebody standing there, or a ship it would touch nothing of.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID, value = Dist.CLIENT)
public final class DomeGhost {
    private static final float[] CUBE = cube();
    /** What was aimed at last, and what that gave: looked at again each tick, not each frame. */
    private static Aim aim;
    private static Dome dome;
    private static boolean refused;
    private static float[] ribs = {};

    private record Aim(BlockPos pos, Direction side, int width, long tick) {}

    private DomeGhost() {}

    @SubscribeEvent
    static void onRenderStage(RenderLevelStageEvent event) {
        long started = FrameCost.start();
        renderStage(event);
        FrameCost.end(FrameCost.DOME_GHOST_STAGE, started);
    }

    private static void renderStage(RenderLevelStageEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES || mc.player == null || mc.level == null || mc.screen != null || mc.options.hideGui
                || !(mc.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) {
            return;
        }
        ItemStack builder = DomeBuilderItem.held(mc.player);
        if (builder.isEmpty() || !MayBuild.at(mc.player, mc.level, hit.getBlockPos())) {
            return;
        }
        Aim now = new Aim(hit.getBlockPos(), hit.getDirection(), DomeBuilderItem.width(builder), mc.level.getGameTime());
        if (!now.equals(aim)) {
            Dome was = dome;
            aim = now;
            dome = Dome.at(mc.level, hit, now.width());
            refused = DomeBuilderItem.refusal(mc.player, dome) != null;
            if (was == null || was.width() != dome.width() || was.up() != dome.up()) {
                ribs = ribs(dome.width(), dome.up());
            }
        }
        if (dome.blocked().isEmpty() && dome.missing().isEmpty()) {
            return;
        }
        if (!dome.blocked().isEmpty()) {
            PlateShapeGhost.outline(event, mc, dome.blocked().get(0), CUBE, 1f, 0.3f, 0.25f);
        }
        if (!refused) {
            PlateShapeGhost.outline(event, mc, dome.origin(), ribs, 0.55f, 0.91f, 0.97f);
        } else if (!dome.stopped() && !dome.adrift() && DomeBuilderItem.isShort(mc.player, dome)) {
            PlateShapeGhost.outline(event, mc, dome.origin(), ribs, 1f, 0.72f, 0.3f);
        } else {
            PlateShapeGhost.outline(event, mc, dome.origin(), ribs, 1f, 0.3f, 0.25f);
        }
    }

    private static float[] ribs(int width, Direction up) {
        float[] from = DomeShape.of(width).ribs();
        float[] out = new float[from.length];
        for (int i = 0; i < from.length; i += 3) {
            DomeShape.turn(from[i], from[i + 1], from[i + 2], up, out, i);
            for (int axis = 0; axis < 3; axis++) {
                out[i + axis] += 0.5f;
            }
        }
        return out;
    }

    private static float[] cube() {
        float[] out = new float[12 * 6];
        int at = 0;
        for (int axis = 0; axis < 3; axis++) {
            for (int corner = 0; corner < 4; corner++) {
                out[at + (axis + 1) % 3] = out[at + 3 + (axis + 1) % 3] = corner & 1;
                out[at + (axis + 2) % 3] = out[at + 3 + (axis + 2) % 3] = corner >> 1;
                out[at + 3 + axis] = 1;
                at += 6;
            }
        }
        return out;
    }
}
