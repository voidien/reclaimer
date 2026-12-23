package com.voidreclaimer.client.render;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.body.MayBuild;
import com.voidreclaimer.debug.FrameCost;
import com.voidreclaimer.flight.FlightSneakUse;
import com.voidreclaimer.hull.Carver;
import com.voidreclaimer.hull.Carving;
import com.voidreclaimer.hull.PlateCarverItem;
import com.voidreclaimer.hull.Turns;
import it.unimi.dsi.fastutil.floats.FloatArrayList;
import java.util.BitSet;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/** The outline of the pieces a click of the Plate Carver would cut (amber), or a sneaking one would fill (cyan), where the player aims. */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID, value = Dist.CLIENT)
public final class CarveGhost {
    /** The outline drawn last, kept while the aim stays on the same pieces. */
    private static float[] edges = {};
    private static Object shown = "";

    private CarveGhost() {}

    @SubscribeEvent
    static void onRenderStage(RenderLevelStageEvent event) {
        long started = FrameCost.start();
        renderStage(event);
        FrameCost.end(FrameCost.CARVE_GHOST_STAGE, started);
    }

    private static void renderStage(RenderLevelStageEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES || mc.player == null || mc.level == null || mc.screen != null || mc.options.hideGui
                || !(mc.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) {
            return;
        }
        ItemStack carver = PlateCarverItem.held(mc.player);
        Carver.Places places = carver.isEmpty() || !MayBuild.at(mc.player, mc.level, hit.getBlockPos()) ? null : PlateCarverItem.places(mc.player, carver, hit);
        if (places == null) {
            return;
        }
        record Seen(Direction facing, Direction.Axis thin, BitSet places) {}
        Seen seen = new Seen(places.facing(), places.thin(), places.places());
        if (!seen.equals(shown)) {
            shown = seen;
            edges = edges(places);
        }
        boolean filling = FlightSneakUse.sneaking(mc.player);
        PlateShapeGhost.outline(event, mc, places.pos(), edges, filling ? 0.55f : 1f, filling ? 0.91f : 0.72f, filling ? 0.97f : 0.3f);
    }

    /** The edges of what the pieces make together, six numbers each. */
    private static float[] edges(Carver.Places places) {
        FloatArrayList all = new FloatArrayList();
        Turns.turn(Carving.empty(places.thin()).with(places.places()::get, Blocks.STONE.defaultBlockState()).shape(), Turns.to(places.facing()))
                .forAllEdges((x0, y0, z0, x1, y1, z1) -> all.addElements(all.size(), new float[] {(float) x0, (float) y0, (float) z0, (float) x1, (float) y1, (float) z1}));
        return all.toFloatArray();
    }
}
