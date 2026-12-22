package com.voidreclaimer.asteroid;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.body.ToolModuleType;
import com.voidreclaimer.api.dust.RockDust;
import com.voidreclaimer.body.Modules;
import com.voidreclaimer.body.Parts;
import com.voidreclaimer.body.ToolModules;
import com.voidreclaimer.body.Wear;
import com.voidreclaimer.dust.DustData;
import com.voidreclaimer.energy.Energy;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModBlocks;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Asteroid rock only breaks to a powered Mechanical Drill, Mining Laser or Matter Harvester (active tool module, empty hand).
 * The drill and the laser remove the block and refund a little dust of its kind (the data map {@code void_reclaimer:rock_dust}); the
 * harvester lets the block drop as an item, except ore and rich rock, which it grinds to dust as they do.
 * The laser does it from further off, slower and for more energy.
 * A fake player (a turtle's) digs with the tool module in its hand, and the rock comes out whole.
 * A powered digging tool is also the right tool for any block's drops ({@link #onHarvestCheck}): a body has no pickaxe hand, and a
 * Basin broken with the Harvester picked dropped nothing.
 * Creative players break anything. The speed rule runs on both sides so the client doesn't even start digging; the
 * break rule is the server's own check.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class Drilling {
    private static final net.minecraft.resources.ResourceLocation LASER_REACH = VoidReclaimer.id("mining_laser_reach");

    private Drilling() {}

    /**
     * Whether the player's active tool module is a powered drill, laser or harvester. A fake player (a CC: Tweaked turtle's, a Create deployer's) has no
     * body: the tool module it holds in its hand is its tool, with no energy to power (CC track, item 3), and it takes the rock whole ({@link #onBreak}).
     */
    public static boolean canDig(Player player) {
        if (player instanceof FakePlayer) {
            return digs(Parts.toolType(player.getMainHandItem()));
        }
        return digs(Modules.activeType(player)) && Energy.canPowerSystems(player);
    }

    /** Whether {@code type} is a tool that breaks asteroid rock: a drill, a laser, a harvester, or an addon's that takes ore whole. */
    public static boolean digs(ToolModuleType type) {
        return type != null && (grinds(type) || type == ToolModules.HARVESTER.get() || type.takesOreWhole());
    }

    /**
     * Whether {@code state} breaks to nothing under {@code hand}, for a body whose digging tool would have taken it whole with the hand
     * free (the owner's "Build it" of 2026-11-26, row {@code t1126e-busy-hand-loss}; the replay's lost Depot, finding 75): the hand holds an
     * item, the block is stone that wants a pickaxe (Create's Depot, Basin and press), and that item is not the right tool for it, so the
     * game drops nothing. Asteroid rock never counts: it wants no tool for its drops, and with a busy hand it does not break at all
     * ({@link #onBreakSpeed}). The HUD says it beside "EMPTY HAND NEEDED" ({@code client/hud/ModuleHudLayer}).
     */
    public static boolean breaksToNothing(net.minecraft.world.item.ItemStack hand, BlockState state) {
        return !hand.isEmpty() && state.requiresCorrectToolForDrops() && !hand.isCorrectToolForDrops(state);
    }

    /** Whether {@code type} grinds rock to dust: our drill and laser, or an addon's tool that says so ({@link ToolModuleType#grindsRock}). */
    private static boolean grinds(ToolModuleType type) {
        return type.grindsRock();
    }

    /** A laser's reach goes with it: on while it is the active tool, off the moment it isn't, and on both sides, since each checks the reach. */
    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        long framed = com.voidreclaimer.debug.FrameCost.start();
        onPlayerTickTimed(event);
        com.voidreclaimer.debug.FrameCost.end(com.voidreclaimer.debug.FrameCost.DRILLING_ON_CLIENT, framed);
    }

    private static void onPlayerTickTimed(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        AttributeInstance range = player.getAttribute(Attributes.BLOCK_INTERACTION_RANGE);
        if (range == null) {
            return;
        }
        boolean aiming = Modules.activeType(player) == ToolModules.MINING_LASER.get();
        if (aiming != range.hasModifier(LASER_REACH)) {
            if (aiming) {
                range.addTransientModifier(new AttributeModifier(LASER_REACH, Math.max(0.0, Config.LASER_REACH.get() - range.getValue()), AttributeModifier.Operation.ADD_VALUE));
            } else {
                range.removeModifier(LASER_REACH);
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    static void onBreakSpeed(PlayerEvent.BreakSpeed event) {
        long framed = com.voidreclaimer.debug.FrameCost.start();
        onBreakSpeedTimed(event);
        com.voidreclaimer.debug.FrameCost.end(com.voidreclaimer.debug.FrameCost.DRILLING_BREAK_SPEED_ON_CLIENT, framed);
    }

    private static void onBreakSpeedTimed(PlayerEvent.BreakSpeed event) {
        Player player = event.getEntity();
        if (event.getState().is(com.voidreclaimer.registry.ModTags.NEEDS_DRILL) && !player.isCreative() && !canDig(player)) {
            event.setNewSpeed(0f);
        }
    }

    /**
     * A powered drill, laser or Harvester counts as the right tool for a block's drops, so a machine that wants a pickaxe (Create's Basin,
     * Depot and press are stone to the game) comes back as its item when the body breaks it, and breaks at the pace of a right tool. Before,
     * the Harvester's empty hand broke a Basin slowly and it dropped nothing (replay of 2026-11-24, finding 24). An item in the hand still
     * decides for itself: the tool module is the active one only with the hand empty ({@link Modules#activeType}).
     */
    @SubscribeEvent
    static void onHarvestCheck(PlayerEvent.HarvestCheck event) {
        long framed = com.voidreclaimer.debug.FrameCost.start();
        onHarvestCheckTimed(event);
        com.voidreclaimer.debug.FrameCost.end(com.voidreclaimer.debug.FrameCost.DRILLING_HARVEST_CHECK_ON_CLIENT, framed);
    }

    private static void onHarvestCheckTimed(PlayerEvent.HarvestCheck event) {
        if (!event.canHarvest() && !(event.getEntity() instanceof FakePlayer) && canDig(event.getEntity())) {
            event.setCanHarvest(true);
        }
    }

    /**
     * What a body's digging tool breaks in zero-G drops at rest in the middle of where the block was (the owner's "Build it" of
     * 2026-11-25, row {@code n1125d-drops-fly-ten-blocks}). The game tosses a block's drop upward at 0.2 blocks a tick; with no gravity
     * that carried a Mechanical Press and an Encased Fan about 10 blocks, out of the Tractor Beam's reach, and they were lost unseen
     * (replay of 2026-11-25, finding 50). Under gravity, and for a block nothing with a body broke (Create's drill, a turtle), the toss stays.
     */
    @SubscribeEvent
    static void onDrops(BlockDropsEvent event) {
        if (!dropsAtRest(event.getBreaker(), event.getLevel(), event.getPos())) {
            return;
        }
        for (net.minecraft.world.entity.item.ItemEntity drop : event.getDrops()) {
            com.voidreclaimer.space.ZeroGDrops.putAtRest(drop, event.getPos());
        }
    }

    /**
     * Whether what {@code breaker} breaks at {@code pos} comes out at rest ({@link #onDrops}): a body (no fake player) whose digging tool
     * can dig, in zero-G. What the block held comes out so too ({@code space/ZeroGDrops}).
     */
    public static boolean dropsAtRest(@javax.annotation.Nullable net.minecraft.world.entity.Entity breaker, net.minecraft.world.level.Level level,
            net.minecraft.core.BlockPos pos) {
        return breaker instanceof ServerPlayer player && !(player instanceof FakePlayer) && canDig(player)
                && com.voidreclaimer.space.ZeroGravity.isZeroG(level, pos);
    }

    /**
     * Whether {@code player} works at {@code state} with no tool that digs it chosen, so nothing on the screen says why it will not give. A
     * digging tool with a busy hand or no energy is left out: the HUD says "EMPTY HAND NEEDED" or "LOW POWER" then.
     */
    static boolean lacksDrill(Player player, BlockState state) {
        return state.is(com.voidreclaimer.registry.ModTags.NEEDS_DRILL) && !player.isCreative() && !(player instanceof FakePlayer)
                && !digs(Parts.toolType(com.voidreclaimer.body.Bodies.activeTool(player)));
    }

    /**
     * Says what rock needs as a body starts on it without a digging tool chosen (drill-needed-line; the survival pass of 2026-12-20, finding
     * 38). The break speed is 0 then ({@link #onBreakSpeed}), so the rock never breaks and the line in {@link #onBreak} never came.
     */
    @SubscribeEvent
    static void onStartBreaking(PlayerInteractEvent.LeftClickBlock event) {
        if (event.getAction() == PlayerInteractEvent.LeftClickBlock.Action.START && event.getEntity() instanceof ServerPlayer player
                && lacksDrill(player, event.getLevel().getBlockState(event.getPos()))) {
            sayNeeded(player);
        }
    }

    private static void sayNeeded(ServerPlayer player) {
        player.displayClientMessage(Component.translatable("message.void_reclaimer.drill.needed").withStyle(ChatFormatting.GRAY), true);
    }

    @SubscribeEvent
    static void onBreak(BlockEvent.BreakEvent event) {
        BlockState state = event.getState();
        if (!(event.getPlayer() instanceof ServerPlayer player) || player.isCreative() || !state.is(com.voidreclaimer.registry.ModTags.NEEDS_DRILL)) {
            return;
        }
        if (!canDig(player)) {
            event.setCanceled(true);
            if (!(player instanceof FakePlayer)) {
                sayNeeded(player);
            }
            return;
        }
        if (player instanceof FakePlayer) {
            // A turtle's or a deployer's drill: no body to spend energy or wear, no dust meter to refund; the rock and the ore come out whole, as the Harvester's do.
            return;
        }
        ToolModuleType type = Modules.activeType(player);
        float cost = type.energyPerBreak(Config.DRILL_ENERGY.get().floatValue());
        // An addon's cost below 0, or NaN, costs nothing (NaN > 0 is false): a NaN would otherwise become the body's energy.
        com.voidreclaimer.body.Modules.spend(player, cost > 0f ? cost : 0f);
        Wear.onToolUse(player);
        boolean rich = state.is(ModBlocks.RICH_ROCK);
        if (ground(state.is(ModBlocks.ASTEROID_ORES), rich, state.is(ModBlocks.ASTEROID_BLOCKS), grinds(type), type.takesOreWhole())) {
            // Ground to dust: no drop, a refund of the block's own kind. Plain rock can come out whole, by the Harvester, and ore only by a tool that takes it whole.
            event.setCanceled(true);
            ServerLevel level = player.serverLevel();
            level.destroyBlock(event.getPos(), false, player);
            Fracture.drilled(level, event.getPos());
            RockDust rock = state.getBlockHolder().getData(com.voidreclaimer.registry.ModDataMaps.ROCK_DUST);
            if (rock != null && knownKind(level, rock.kind())) {
                DustData dust = player.getData(ModAttachments.DUST);
                float yield = dustYield(Config.DRILL_DUST_YIELD.get().floatValue(), rock.yield(), rich, Config.RICH_ROCK_DUST.get().floatValue());
                DustData gained = dust.add(rock.kind(), yield, DustData.capacity(player));
                player.setData(ModAttachments.DUST, gained);
                com.voidreclaimer.dust.DustLedger.record(player, rock.kind(), gained.get(rock.kind()) - dust.get(rock.kind()));
            }
        }
    }

    /**
     * Whether a block that needs a drill is ground to dust (no drop) when a digging tool breaks it, from its tags and the tool, as
     * {@link #onBreak} decides it; otherwise it comes out whole. Ore is ground by any tool that does not take it whole, rich rock by any
     * tool (the Harvester too: the owner's "Build it" of 2026-11-24, n1124d-rich-rock-whole; its worth is the dust), plain asteroid rock
     * by a tool that grinds. Whether a block is ground is the tags' business; only the dust it then gives is data (n1201a-x-pack-ore-dust):
     * its rock_dust entry, or none without one (row n1201d-rock-dust-no-fallback). {@code debug rockdust} reads it too.
     */
    public static boolean ground(boolean ore, boolean rich, boolean asteroidRock, boolean toolGrinds, boolean toolTakesOreWhole) {
        if (ore) {
            return !toolTakesOreWhole;
        }
        return rich || (toolGrinds && asteroidRock);
    }

    /** The dust one ground block gives: the config's {@code drillDustYield}, times its entry's yield, times {@code richRockDust} for rich rock. */
    public static float dustYield(float drillDustYield, float entryYield, boolean rich, float richRockDust) {
        return drillDustYield * entryYield * (rich ? richRockDust : 1f);
    }

    /** Whether {@code type} grinds rock to dust; {@code null} (no tool) does not. For {@code debug rockdust}. */
    public static boolean grindsRock(@javax.annotation.Nullable ToolModuleType type) {
        return type != null && grinds(type);
    }

    /** The {@code rock_dust} kinds no pack registers that a grind has met and warned of, each once. */
    private static final java.util.Set<net.minecraft.resources.ResourceLocation> WARNED_KINDS = java.util.concurrent.ConcurrentHashMap.newKeySet();

    /**
     * Whether {@code kind}, named by a block's {@code rock_dust} entry, is a registered dust kind. One that is not (a pack's typo, a
     * gone mod's kind) is never granted, so it can't count toward {@code dust_kinds_held}; it is warned of once and the entry stays as
     * loaded (rule 9 of "Extensibility").
     */
    private static boolean knownKind(ServerLevel level, net.minecraft.resources.ResourceLocation kind) {
        if (com.voidreclaimer.dust.DustKinds.get(level.registryAccess(), kind) != null) {
            return true;
        }
        if (WARNED_KINDS.add(kind)) {
            VoidReclaimer.LOGGER.warn("A rock_dust entry names the dust kind {}, which no pack registers: the block is ground for no dust", kind);
        }
        return false;
    }
}
