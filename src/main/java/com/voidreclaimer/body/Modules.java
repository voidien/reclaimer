package com.voidreclaimer.body;

import com.voidreclaimer.api.relic.ArtifactStat;
import com.voidreclaimer.energy.Energy;
import com.voidreclaimer.relic.Artifact;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.body.ToolModuleType;
import com.voidreclaimer.api.event.ModuleUseEvent;
import com.voidreclaimer.nanite.NaniteTargeting;
import com.voidreclaimer.nanite.Nanites;
import com.voidreclaimer.registry.ModDataComponents;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.ship.motion.ClickRewind;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

/**
 * Tool modules: the body's active tool (picked on the module wheel) works whenever the main hand is empty. What a
 * tool does comes from its {@link ToolModuleType} ({@link ToolModules} has the built-ins). Sensor modules work
 * passively (see {@link com.voidreclaimer.dust.DustSensor}).
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class Modules {
    private Modules() {}

    /** The active tool module's type when the hand is free to use it, or null; a body that carries a block uses none. */
    public static ToolModuleType activeType(Player player) {
        return player.getMainHandItem().isEmpty() && !com.voidreclaimer.body.lifter.Lifters.carrying(player) ? Parts.toolType(Bodies.activeTool(player)) : null;
    }

    /** Which tool types do something of their own on a right-click: {@link ToolModuleType#use} is overridden. A drill's isn't. Found once a class. */
    private static final ClassValue<Boolean> HAS_USE = new ClassValue<>() {
        @Override
        protected Boolean computeValue(Class<?> type) {
            return java.util.Arrays.stream(type.getMethods()).anyMatch(method -> !method.isBridge() && method.getReturnType() == boolean.class
                    && method.getParameterCount() >= 3 && method.getParameterTypes()[0] == ServerPlayer.class && method.getParameterTypes()[1] == ItemStack.class
                    && method.getParameterTypes()[2] == boolean.class && method.getDeclaringClass() != ToolModuleType.class);
        }
    };

    /** Whether {@code type} takes the use key with an empty hand for itself. */
    public static boolean hasUse(ToolModuleType type) {
        return HAS_USE.get(type.getClass());
    }

    public static int naniteRange(Player player) {
        return Nanites.range(Bodies.activeTool(player));
    }

    /** Sets the Nanite Swarm's build distance, stored on the active tool module. */
    public static void setNaniteRange(ServerPlayer player, int range) {
        BodyView view = Bodies.view(player);
        BodyData.Mount mount = view.activeToolMount();
        ItemStack tool = view.activeTool();
        if (mount != null && Parts.toolType(tool) == ToolModules.NANITE_SWARM.get()) {
            tool.set(ModDataComponents.NANITE_RANGE.get(), NaniteTargeting.clampRange(range));
            Bodies.store(player, view.data().withModule(mount, tool));
        }
    }

    /** Uses the active tool module (sent by the client when right-clicking with an empty hand). */
    public static void use(ServerPlayer player) {
        use(player, player.isShiftKeyDown());
    }

    /** As {@link #use(ServerPlayer)}, with the sneak state the client reports (thruster flight hides it from the server). */
    public static void use(ServerPlayer player, boolean sneak) {
        use(player, sneak, null);
    }

    /**
     * As {@link #use(ServerPlayer, boolean)}, with the block face the client aimed at, or null. A tool asks {@link #aim} for what it is
     * aimed at, which is that face when the server takes it.
     */
    public static void use(ServerPlayer player, boolean sneak, @Nullable BlockHitResult clientAim) {
        ItemStack tool = Bodies.activeTool(player);
        ToolModuleType type = player.getMainHandItem().isEmpty() ? Parts.toolType(tool) : null;
        if (type == null || NeoForge.EVENT_BUS.post(new ModuleUseEvent(player, tool, type)).isCanceled()) {
            return;
        }
        if (misfires(player, tool)) {
            return;
        }
        aimer = player;
        aimed = clientAim != null && takesAim(player, clientAim) ? clientAim : null;
        try {
            if (type.use(player, tool, aim(player).getType() == HitResult.Type.BLOCK, sneak)) {
                Wear.onToolUse(player);
            }
        } finally {
            aimer = null;
            aimed = null;
        }
    }

    /** The player whose tool use is running, and the client's aim that use took, or null (server thread only). */
    @Nullable
    private static ServerPlayer aimer;
    @Nullable
    private static BlockHitResult aimed;

    /**
     * What {@code player}'s tool is aimed at: during a use, the block face its client aimed at if the server took it; otherwise the server's own
     * look. On a fast ship the server's look misses the block the client saw: the packet arrives ticks after the click, and the ship has moved
     * on ({@code docs/design/plans.md}, "Click rewind on fast ships").
     */
    public static HitResult aim(ServerPlayer player) {
        if (aimer == player && aimed != null) {
            return aimed;
        }
        return player.pick(player.blockInteractionRange(), 1f, false);
    }

    /**
     * Whether the server takes the client's {@code aim}: only a block aboard a ship, which the server's look may miss, that is solid and that the
     * player reaches now or reached a moment ago ({@link ClickRewind}). A block in the world stays where the server's own look sees it.
     */
    public static boolean takesAim(ServerPlayer player, BlockHitResult aim) {
        BlockPos pos = aim.getBlockPos();
        return aim.getType() == HitResult.Type.BLOCK && player.level() instanceof ServerLevel level && level.isLoaded(pos)
                && Ships.shipAt(level, pos) != null && !level.getBlockState(pos).isAir()
                && (player.canInteractWithBlock(pos, 1.0) || ClickRewind.reachedBefore(player, pos, 1.0));
    }

    /** Whether {@code tool} fails this once, which an unstable one does now and then. */
    private static boolean misfires(ServerPlayer player, ItemStack tool) {
        if (player.getRandom().nextFloat() >= Artifact.multiplier(tool, ArtifactStat.MISFIRE) - 1f) {
            return false;
        }
        player.displayClientMessage(Component.translatable("message.void_reclaimer.artifact.misfire").withStyle(ChatFormatting.GRAY), true);
        return true;
    }

    /** Breaking a block is the only use a mining tool has, so that is where it misfires. It runs first, so a failed break costs no wear or energy. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    static void onBlockBreak(BlockEvent.BreakEvent event) {
        if (event.getPlayer() instanceof ServerPlayer player && !player.isCreative() && activeType(player) != null && misfires(player, Bodies.activeTool(player))) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    static void onBreakSpeed(PlayerEvent.BreakSpeed event) {
        long framed = com.voidreclaimer.debug.FrameCost.start();
        onBreakSpeedTimed(event);
        com.voidreclaimer.debug.FrameCost.end(com.voidreclaimer.debug.FrameCost.MODULES_BREAK_SPEED_ON_CLIENT, framed);
    }

    private static void onBreakSpeedTimed(PlayerEvent.BreakSpeed event) {
        Player player = event.getEntity();
        ToolModuleType type = activeType(player);
        if (type != null) {
            ItemStack tool = Bodies.activeTool(player);
            event.setNewSpeed(type.breakSpeed(player, tool, event.getState(), event.getNewSpeed()) * Artifact.multiplier(tool, ArtifactStat.WORK_SPEED));
        }
    }

    /** Pays {@code amount} of energy for using the active tool, as the tool's own traits change it. */
    public static void spend(ServerPlayer player, float amount) {
        Energy.consume(player, amount * Artifact.multiplier(Bodies.activeTool(player), ArtifactStat.USE_ENERGY));
    }

    /** Whether the body has any tool mounts (for the module wheel key). */
    public static boolean hasToolMounts(Player player) {
        return !Bodies.view(player).toolMounts().isEmpty();
    }
}
