package com.voidreclaimer.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.client.screen.Kit;
import com.voidreclaimer.debug.FrameCost;
import com.voidreclaimer.dust.DustKinds;
import com.voidreclaimer.helper.HelperDrone;
import com.voidreclaimer.helper.HelperDroneItem;
import com.voidreclaimer.helper.HelperLinks;
import com.voidreclaimer.helper.HelperStatus;
import com.voidreclaimer.helper.LinkMarks;
import com.voidreclaimer.helper.RepairWork;
import com.voidreclaimer.registry.ModDataComponents;
import java.util.Optional;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

/**
 * Helper drone links you can see (UI 6.2). While a Helper Drone item is in either hand: the item's own links are outlined in AI cyan
 * with a label each and the route between them drawn, and every drone near the player shows its links and route fainter, a line to
 * where it is flying now, and a mark over it saying what it is doing ({@link HelperStatus}, synced by the drone). Drawn after entities
 * as plain lines and labels, so chunk rendering is untouched.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID, value = Dist.CLIENT)
public final class HelperLinksRenderer {
    /** Drones further from the player than this show nothing. */
    private static final double RANGE = 64.0;
    /** The links' boxes: the AI's cyan. Text and routes take the one set of colours in {@link Kit}. */
    private static final int ACCENT = 0xFF2FC0E0;
    private static final int ACCENT_LIGHT = Kit.ACCENT;
    private static final int DIM_TEXT = Kit.DIM;
    private static final int CAUTION = Kit.CAUTION;
    private static final int OK = Kit.OK;
    /** The links of placed drones are drawn at this share of the held item's opacity. */
    private static final float PLACED_ALPHA = 0.45f;
    /** How faint a miner's reach is beside its own marks. */
    private static final float REACH_ALPHA = 0.4f;
    /** A label's size in blocks per GUI pixel, as vanilla's name tags. */
    private static final float LABEL_SCALE = 0.025f;
    private static final int LABEL_BACKGROUND = 0x60000000;

    private HelperLinksRenderer() {}

    /** The Helper Drone item in the player's hands, main hand first, or empty when neither holds one. */
    static ItemStack heldDrone(Player player) {
        for (ItemStack stack : new ItemStack[] {player.getMainHandItem(), player.getOffhandItem()}) {
            if (stack.getItem() instanceof HelperDroneItem) {
                return stack;
            }
        }
        return ItemStack.EMPTY;
    }

    /** The Runner's pack in the player's hands, main hand first, or empty when neither holds one. */
    private static ItemStack heldRunner(Player player) {
        ItemStack main = player.getMainHandItem();
        ItemStack held = main.has(ModDataComponents.RUNNER.get()) ? main : player.getOffhandItem();
        return held.has(ModDataComponents.RUNNER.get()) ? held : ItemStack.EMPTY;
    }

    /** A held Runner outlines its home, and says it is that. */
    private static void home(RenderLevelStageEvent event, Minecraft mc, ItemStack pack) {
        HelperLinks links = com.voidreclaimer.body.runner.Runners.links(pack);
        if (links.destination().isEmpty() || !links.fitDimension(mc.level.dimension())) {
            return;
        }
        Vec3 eye = event.getCamera().getPosition();
        PoseStack poses = event.getPoseStack();
        poses.pushPose();
        poses.translate(-eye.x, -eye.y, -eye.z);
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        links(poses, buffers.getBuffer(RenderType.lines()), links, ACCENT, ACCENT_LIGHT, 1f);
        buffers.endBatch(RenderType.lines());
        placeOf(links.destination().get()).ifPresent(at -> label(poses, event.getCamera(), mc.font, buffers, at.add(0, 0.8, 0),
                Component.translatable("hud.void_reclaimer.runner.home"), ACCENT_LIGHT));
        buffers.endBatch();
        poses.popPose();
    }

    @SubscribeEvent
    static void onRenderStage(RenderLevelStageEvent event) {
        long started = FrameCost.start();
        renderStage(event);
        FrameCost.end(FrameCost.HELPER_LINKS_STAGE, started);
    }

    private static void renderStage(RenderLevelStageEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES || mc.player == null || mc.level == null) {
            return;
        }
        ItemStack held = heldDrone(mc.player);
        if (held.isEmpty()) {
            ItemStack runner = heldRunner(mc.player);
            if (!runner.isEmpty()) {
                home(event, mc, runner);
            }
            return;
        }
        Camera camera = event.getCamera();
        Vec3 eye = camera.getPosition();
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        PoseStack poses = event.getPoseStack();
        poses.pushPose();
        poses.translate(-eye.x, -eye.y, -eye.z);
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();

        VertexConsumer lines = buffers.getBuffer(RenderType.lines());
        // Links made in another dimension name other blocks here: nothing is outlined for them.
        HelperLinks own = HelperDroneItem.links(held).fitDimension(mc.level.dimension()) ? HelperDroneItem.links(held) : HelperLinks.EMPTY;
        links(poses, lines, own, ACCENT, ACCENT_LIGHT, 1f);
        var drones = mc.level.getEntitiesOfClass(HelperDrone.class, mc.player.getBoundingBox().inflate(RANGE));
        for (HelperDrone drone : drones) {
            HelperLinks links = drone.syncedLinks();
            links(poses, lines, links, ACCENT, ACCENT_LIGHT, PLACED_ALPHA);
            Optional<BlockPos> heading = LinkMarks.heading(links, drone.phase(), drone.minePhase(), drone.collectPhase(), drone.repairPhase(), drone.watchPhase());
            heading.ifPresent(to -> placeOf(to).ifPresent(at -> line(poses, lines, drone.getPosition(partial), at, colour(drone.mark()), PLACED_ALPHA)));
        }
        buffers.endBatch(RenderType.lines());

        Font font = mc.font;
        for (LinkMarks.Mark mark : LinkMarks.marks(own)) {
            placeOf(mark.pos()).ifPresent(at -> label(poses, camera, font, buffers, at.add(0, 0.8, 0), Component.translatable(mark.key()), ACCENT_LIGHT));
        }
        for (HelperDrone drone : drones) {
            HelperStatus status = drone.mark();
            Component text = Component.literal(glyph(status) + " ").append(Component.translatable(status.key()));
            // A repair drone with no work its pad can pay for says what the nearest lacks (block wear PR 8c).
            if (status == HelperStatus.WAITING) {
                Optional<RepairWork.Lack> wants = drone.repairWants();
                if (wants.isPresent()) {
                    text = text.copy().append(Component.literal(" ")).append(wantsLine(mc, wants.get()));
                }
            }
            label(poses, camera, font, buffers, drone.getPosition(partial).add(0, drone.getBbHeight() + 0.35, 0), text, colour(status));
        }
        buffers.endBatch();
        poses.popPose();
    }

    /** "for Hull Plate" or "for Metallic dust", after a waiting repair drone's "Waiting" on its mark. */
    private static Component wantsLine(Minecraft mc, RepairWork.Lack lack) {
        if (lack.dust()) {
            return Component.translatable("hud.void_reclaimer.helper.wants_dust", DustKinds.name(mc.level.registryAccess(), lack.id()));
        }
        Item item = BuiltInRegistries.ITEM.get(lack.id());
        return Component.translatable("hud.void_reclaimer.helper.wants", item == Items.AIR ? Component.literal(lack.id().toString()) : item.getDescription());
    }

    /** Outlines each linked block and draws the route between them. */
    private static void links(PoseStack poses, VertexConsumer lines, HelperLinks links, int box, int route, float alpha) {
        for (LinkMarks.Mark mark : LinkMarks.marks(links)) {
            placeOf(mark.pos()).ifPresent(at -> LevelRenderer.renderLineBox(poses, lines, AABB.ofSize(at, 1.04, 1.04, 1.04), red(box), green(box), blue(box), alpha));
        }
        for (LinkMarks.Leg leg : LinkMarks.legs(links)) {
            Optional<Vec3> from = placeOf(leg.from());
            Optional<Vec3> to = placeOf(leg.to());
            if (from.isPresent() && to.isPresent()) {
                line(poses, lines, from.get(), to.get(), route, alpha);
            }
        }
        // A miner's reach, faint: every rock inside it is the drone's to take (i164).
        links.mine().ifPresent(mine -> {
            LinkMarks.Reach reach = LinkMarks.mineReach(mine, com.voidreclaimer.Config.HELPER_MINE_RADIUS.get());
            LevelRenderer.renderLineBox(poses, lines, AABB.encapsulatingFullBlocks(reach.min(), reach.max()), red(box), green(box), blue(box),
                    alpha * REACH_ALPHA);
        });
    }

    /** The middle of a linked block in the world: a chest on a ship is where the ship has it now, and nowhere while the ship is not loaded here. */
    private static Optional<Vec3> placeOf(BlockPos pos) {
        Vec3 at = com.voidreclaimer.ship.Ships.worldCentre(Minecraft.getInstance().level, pos);
        return Optional.ofNullable(at);
    }

    private static void line(PoseStack poses, VertexConsumer lines, Vec3 from, Vec3 to, int colour, float alpha) {
        Vec3 way = to.subtract(from);
        if (way.lengthSqr() < 1.0e-6) {
            return;
        }
        way = way.normalize();
        PoseStack.Pose last = poses.last();
        lines.addVertex(last, (float) from.x, (float) from.y, (float) from.z).setColor(red(colour), green(colour), blue(colour), alpha)
                .setNormal(last, (float) way.x, (float) way.y, (float) way.z);
        lines.addVertex(last, (float) to.x, (float) to.y, (float) to.z).setColor(red(colour), green(colour), blue(colour), alpha)
                .setNormal(last, (float) way.x, (float) way.y, (float) way.z);
    }

    /** A label facing the camera, seen through blocks like a name tag, centred over {@code at}. */
    private static void label(PoseStack poses, Camera camera, Font font, MultiBufferSource buffers, Vec3 at, Component text, int colour) {
        poses.pushPose();
        poses.translate(at.x, at.y, at.z);
        poses.mulPose(camera.rotation());
        poses.scale(LABEL_SCALE, -LABEL_SCALE, LABEL_SCALE);
        Matrix4f pose = poses.last().pose();
        float x = -font.width(text) / 2f;
        // As vanilla's name tags: faint through blocks, then full colour where nothing is in front.
        font.drawInBatch(text, x, 0, (colour & 0x00FFFFFF) | 0x60000000, false, pose, buffers, Font.DisplayMode.SEE_THROUGH, LABEL_BACKGROUND,
                LightTexture.FULL_BRIGHT);
        font.drawInBatch(text, x, 0, colour, false, pose, buffers, Font.DisplayMode.NORMAL, 0, LightTexture.FULL_BRIGHT);
        poses.popPose();
    }

    /**
     * The style guide's colour for a status: OK green at work, caution amber when blocked, low or going to charge (all fixable, so not
     * red, which is for empty or broken), cyan (energy) charging, dim while idle or waiting for work (neither is a problem).
     */
    static int colour(HelperStatus status) {
        return switch (status) {
            case WORKING -> OK;
            case BLOCKED, GOING_HOME, WORKING_LOW, SHIP_GONE -> CAUTION;
            case CHARGING -> ACCENT;
            case WAITING, IDLE, SHIP_FAST, LINKS_AWAY -> DIM_TEXT;
        };
    }

    /** The style guide's shape for a status, so it reads without its colour: each shape keeps one meaning (✓ ok, ▲ caution). */
    static String glyph(HelperStatus status) {
        return switch (status) {
            case WORKING, WORKING_LOW -> "✓";
            case BLOCKED, GOING_HOME, SHIP_GONE -> "▲";
            case CHARGING -> "+";
            case WAITING, SHIP_FAST, LINKS_AWAY -> "…";
            case IDLE -> "-";
        };
    }

    private static float red(int colour) {
        return (colour >> 16 & 0xFF) / 255f;
    }

    private static float green(int colour) {
        return (colour >> 8 & 0xFF) / 255f;
    }

    private static float blue(int colour) {
        return (colour & 0xFF) / 255f;
    }
}
