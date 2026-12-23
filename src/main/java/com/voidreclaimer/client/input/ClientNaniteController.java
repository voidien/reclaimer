package com.voidreclaimer.client.input;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.Modules;
import com.voidreclaimer.body.ToolModules;
import com.voidreclaimer.debug.FrameCost;
import com.voidreclaimer.nanite.NaniteTargeting;
import com.voidreclaimer.nanite.GhostPrint;
import com.voidreclaimer.nanite.Nanites;
import com.voidreclaimer.nanite.SchematicPrint;
import com.voidreclaimer.network.BodyActionPayload;
import com.voidreclaimer.network.NaniteRangePayload;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Nanite Swarm module on the client, active when it is the selected tool and the main hand is empty:
 * <ul>
 *   <li>right-click in empty space (or sneak + right-click on a block) asks the server to build;</li>
 *   <li>near a ghost or a deployed schematic, a right-click prints it instead, on a block too (sneak still builds by aim);</li>
 *   <li>with a broken block's ghost aboard a vessel in reach, a right-click puts ghosts back the same way ({@link GhostAim}, block wear PR 6c, 6d);</li>
 *   <li>a plain white outline shows where the block will go;</li>
 *   <li>sneak + scroll changes the build distance.</li>
 * </ul>
 * The outline is drawn through a NeoForge render stage (no chunk rendering changes, so Sodium is unaffected).
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID, value = Dist.CLIENT)
public final class ClientNaniteController {
    private ClientNaniteController() {}

    private static boolean naniteActive(LocalPlayer player) {
        return Modules.activeType(player) == ToolModules.NANITE_SWARM.get();
    }

    /** Under a Nanite Swarm's description: which key sets its distance, as bound. */
    @SubscribeEvent
    static void onTooltip(net.neoforged.neoforge.event.entity.player.ItemTooltipEvent event) {
        long framed = com.voidreclaimer.debug.FrameCost.start();
        onTooltipTimed(event);
        com.voidreclaimer.debug.FrameCost.end(com.voidreclaimer.debug.FrameCost.CLIENT_NANITE_CONTROLLER_TOOLTIP, framed);
    }

    private static void onTooltipTimed(net.neoforged.neoforge.event.entity.player.ItemTooltipEvent event) {
        if (com.voidreclaimer.body.Parts.toolType(event.getItemStack()) == ToolModules.NANITE_SWARM.get()) {
            event.getToolTip().add(Component.translatable("tooltip.void_reclaimer.nanite_swarm.range", Component.keybind(ModKeyMappings.NANITE_RANGE.getName()))
                    .withStyle(net.minecraft.ChatFormatting.GRAY));
        }
    }

    /** Sneaking, read from the key itself: thruster flight clears the vanilla sneak flag (Shift is "thrust down"). */
    private static boolean sneakHeld(Minecraft mc) {
        return mc.options.keyShift.isDown();
    }

    /** Where the swarm would build right now, or null when it wouldn't. */
    @Nullable
    static BlockPos ghostTarget(Minecraft mc, LocalPlayer player) {
        if (!naniteActive(player) || mc.screen != null || Nanites.source(player) == null) {
            return null;
        }
        HitResult hit = mc.hitResult;
        BlockPos pos;
        if (hit instanceof BlockHitResult blockHit && hit.getType() == HitResult.Type.BLOCK) {
            if (!sneakHeld(mc)) {
                return null;
            }
            pos = blockHit.getBlockPos().relative(blockHit.getDirection());
        } else if (!sneakHeld(mc) && printsNear(mc, player, GhostPrint.near(player))) {
            return null; // it will print the ghost or schematic, and no single block is where it goes
        } else {
            pos = Nanites.target(player, Modules.naniteRange(player));
        }
        return player.level().getBlockState(pos).canBeReplaced() ? pos : null;
    }

    /**
     * A click near a ghost, or near a deployed schematic in the offhand or pack ({@link SchematicPrint#inReach}), prints it rather than placing
     * by hand, unless it is on something to use: a block entity (a chest, the Monolith itself), a block with a use of its own (a lever, a door,
     * the top of a Helm) outside the ghost's own cells, or a menu, and as the block tags say ({@link GhostPrint#clickPrints}). A schematic has
     * no cells here (the client may not have its file), so a lever printed from one is used, not printed on. The ghosts of broken blocks
     * aboard a vessel in reach ({@link GhostAim}) count as a schematic does.
     */
    private static boolean printing(Minecraft mc, LocalPlayer player) {
        if (!naniteActive(player)) {
            return false;
        }
        net.minecraft.world.level.block.entity.BlockEntity ghost = GhostPrint.near(player);
        if (!printsNear(mc, player, ghost)) {
            return false;
        }
        if (mc.hitResult instanceof BlockHitResult hit) {
            BlockState state = player.level().getBlockState(hit.getBlockPos());
            return GhostPrint.clickPrints(player.level(), hit.getBlockPos(), state, ghost);
        }
        return true;
    }

    /**
     * Whether something the Swarm prints is near: {@code ghost} ({@link GhostPrint#near}), a deployed schematic in reach, or the ghosts of
     * broken blocks aboard a vessel in reach. The outline ({@link #ghostTarget}) and the click ({@link #printing}) both ask this, so one is
     * never drawn where the other prints (L113: the outline left out only the schematic, 2026-11-30).
     */
    private static boolean printsNear(Minecraft mc, LocalPlayer player, @Nullable net.minecraft.world.level.block.entity.BlockEntity ghost) {
        return ghost != null || SchematicPrint.inReach(player) || GhostAim.anyInReach(mc, player);
    }

    /**
     * Whether a plain right-click on the block aimed at is the Swarm's mend (block wear PR 5c, {@code blockwear/SwarmMend}): the Swarm is
     * the tool and the block wears and is worn. The server decides the rest (dust, energy, an addon's refusal) and says so.
     */
    private static boolean mends(Minecraft mc, LocalPlayer player) {
        if (Modules.activeType(player) != ToolModules.NANITE_SWARM.get() || !(mc.hitResult instanceof BlockHitResult hit)) {
            return false;
        }
        BlockState state = player.level().getBlockState(hit.getBlockPos());
        return com.voidreclaimer.api.blockwear.BlockWearStage.of(state) > com.voidreclaimer.api.blockwear.BlockWearStage.WHOLE;
    }

    /** Whether the active tool says a plain right-click on the block aimed at is its own ({@code ToolModuleType.takesPlainUse}): the Harvester on a log. */
    private static boolean toolTakes(Minecraft mc, LocalPlayer player) {
        if (!(mc.hitResult instanceof BlockHitResult hit)) {
            return false;
        }
        return Modules.activeType(player).takesPlainUse(player, Bodies.activeTool(player), hit.getBlockPos(), player.level().getBlockState(hit.getBlockPos()));
    }

    /** Whose the press of the use key now down is: a parked body takes one only from its start ({@link UsePress}). */
    private static final UsePress PRESS = new UsePress();

    @SubscribeEvent
    static void onPressEnds(net.neoforged.neoforge.client.event.ClientTickEvent.Post event) {
        long started = FrameCost.start();
        if (!Minecraft.getInstance().options.keyUse.isDown()) {
            PRESS.released();
            lifterSpent = false;
        }
        FrameCost.end(FrameCost.CLIENT_NANITE_CONTROLLER_TICK, started);
    }

    /** Whether the press now down has lifted or set down a block: held on, it does nothing more, or it would open the chest it just set down. */
    private static boolean lifterSpent;

    /**
     * Whether an empty hand's click is the Lifter's, and it was sent: a sneaking one on a block it may carry, or any but a sneaking one while it
     * carries (a sneaking one then uses doors and chests, as a click does otherwise).
     */
    private static boolean lifterTakes(Minecraft mc, LocalPlayer player) {
        com.voidreclaimer.body.lifter.Lifters.Fitted lifter = player.getMainHandItem().isEmpty() ? com.voidreclaimer.body.lifter.Lifters.fitted(Bodies.data(player)) : null;
        if (lifter == null) {
            return false;
        }
        if (lifterSpent) {
            return true;
        }
        BlockHitResult face = mc.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK ? hit : null;
        boolean sneak = sneakHeld(mc);
        if (lifter.load() == null) {
            BlockState aimed = face == null ? null : player.level().getBlockState(face.getBlockPos());
            if (!sneak || aimed == null || !com.voidreclaimer.body.lifter.LiftRules.listed(aimed) || aimed.is(com.voidreclaimer.registry.ModBlocks.SNEAK_USE)) {
                return false;
            }
        } else if (sneak || mc.hitResult instanceof net.minecraft.world.phys.EntityHitResult) {
            return false;
        }
        lifterSpent = true;
        PacketDistributor.sendToServer(BodyActionPayload.useLifter(sneak, face));
        return true;
    }

    @SubscribeEvent
    static void onUseKey(InputEvent.InteractionKeyMappingTriggered event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (event.isUseItem() && event.getHand() == InteractionHand.MAIN_HAND && player != null) {
            boolean onBody = mc.hitResult instanceof net.minecraft.world.phys.EntityHitResult hit
                    && hit.getEntity() instanceof com.voidreclaimer.link.BodyHost body && body.role() == com.voidreclaimer.link.HostRole.SHELL && body.usedByHand(player);
            UsePress.Answer answer = PRESS.click(onBody);
            // A press held on after a climb does nothing more; one swept over a parked body goes on as the tool's, or stops here with none.
            if (answer == UsePress.Answer.SPENT || onBody && answer == UsePress.Answer.AS_USUAL && Modules.activeType(player) == null) {
                event.setCanceled(true);
                event.setSwingHand(false);
                return;
            }
            if (answer == UsePress.Answer.BODY) {
                return;
            }
        }
        if (event.isUseItem() && event.getHand() == InteractionHand.MAIN_HAND && player != null && lifterTakes(mc, player)) {
            event.setCanceled(true);
            event.setSwingHand(false);
            return;
        }
        if (event.isUseItem() && event.getHand() == InteractionHand.MAIN_HAND && player != null && ClientWakerController.free(mc, player)) {
            return; // a Waker's: the tool has no use for the key
        }
        // Any tool module, not just the swarm: addon tools get the same empty-hand right-click.
        if (!event.isUseItem() || event.getHand() != InteractionHand.MAIN_HAND || player == null || Modules.activeType(player) == null) {
            return;
        }
        if (mc.hitResult instanceof net.minecraft.world.phys.EntityHitResult hit && hit.getEntity() instanceof com.voidreclaimer.api.body.HandUsable thing && thing.usedByHand(player)
                && !(thing instanceof com.voidreclaimer.link.BodyHost body && body.role() == com.voidreclaimer.link.HostRole.SHELL)) {
            return; // what wants a hand gets it, as a block does
        }
        boolean onBlock = mc.hitResult != null && mc.hitResult.getType() == HitResult.Type.BLOCK;
        if (onBlock && !sneakHeld(mc) && !printing(mc, player) && !mends(mc, player) && !toolTakes(mc, player)) {
            return; // a plain right-click on a block uses the block
        }
        if (onBlock && sneakHeld(mc) && mc.hitResult instanceof BlockHitResult aimed
                && player.level().getBlockState(aimed.getBlockPos()).is(com.voidreclaimer.registry.ModBlocks.SNEAK_USE)) {
            return; // a block made for an empty-hand sneaking use gets it, not the tool (n1126b-sneak-use-in-flight)
        }
        event.setCanceled(true);
        if (!player.getCooldowns().isOnCooldown(Bodies.activeTool(player).getItem())) {
            event.setSwingHand(true);
            // The face aimed at goes too: on a fast ship the server's own look misses it (Modules.aim).
            PacketDistributor.sendToServer(BodyActionPayload.useTool(sneakHeld(mc),
                    onBlock && mc.hitResult instanceof BlockHitResult aimed ? aimed : null));
        } else {
            event.setSwingHand(false);
        }
    }

    @SubscribeEvent
    static void onRenderStage(RenderLevelStageEvent event) {
        long started = FrameCost.start();
        renderStage(event);
        FrameCost.end(FrameCost.NANITE_STAGE, started);
    }

    private static void renderStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui) {
            return;
        }
        BlockPos target = ghostTarget(mc, mc.player);
        if (target == null) {
            return;
        }
        boolean onFace = mc.hitResult != null && mc.hitResult.getType() == HitResult.Type.BLOCK;
        boolean aboard = com.voidreclaimer.ship.Ships.shipAt(mc.level, target) != null;
        if (!SwarmBox.shown(mc.player.getDeltaMovement().length() * 20.0, onFace, aboard)) {
            return;
        }
        Vec3 cam = event.getCamera().getPosition();
        PoseStack poseStack = event.getPoseStack();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        VertexConsumer lines = buffers.getBuffer(RenderType.lines());
        if (com.voidreclaimer.ship.Ships.shipAt(mc.level, target) instanceof dev.ryanhcode.sable.sublevel.ClientSubLevel ship) {
            // Aboard a ship the target is a place in the ship's plot: drawn where the ship is drawn this frame, turned with it.
            var pose = ship.renderPose(event.getPartialTick().getGameTimeDeltaPartialTick(false));
            Vec3 middle = pose.transformPosition(Vec3.atCenterOf(target));
            poseStack.pushPose();
            poseStack.translate(middle.x - cam.x, middle.y - cam.y, middle.z - cam.z);
            poseStack.mulPose(new org.joml.Quaternionf().set(pose.orientation()));
            LevelRenderer.renderLineBox(poseStack, lines, new AABB(-0.5, -0.5, -0.5, 0.5, 0.5, 0.5).inflate(0.002), 1f, 1f, 1f, 0.8f);
            poseStack.popPose();
        } else {
            AABB box = new AABB(target).move(-cam.x, -cam.y, -cam.z).inflate(0.002);
            LevelRenderer.renderLineBox(poseStack, lines, box, 1f, 1f, 1f, 0.8f);
        }
        buffers.endBatch(RenderType.lines());
    }

    /**
     * The Nanite Range key held and the wheel turned set the Swarm's build distance. It runs before the orbit camera's zoom, which shares
     * Left Alt (Free Look) by default, so the distance takes the scroll.
     */
    @SubscribeEvent(priority = net.neoforged.bus.api.EventPriority.HIGH)
    static void onScroll(InputEvent.MouseScrollingEvent event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.screen != null || !ModKeyMappings.NANITE_RANGE.isDown() || !naniteActive(player)) {
            return;
        }
        int current = Modules.naniteRange(player);
        int next = NaniteTargeting.adjustRange(current, event.getScrollDeltaY());
        event.setCanceled(true);
        if (next != current) {
            PacketDistributor.sendToServer(new NaniteRangePayload(next));
            player.displayClientMessage(Component.translatable("message.void_reclaimer.nanite.range", next), true);
        }
    }
}
