package com.voidreclaimer.body;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.VoidReclaimerRegistries;
import com.voidreclaimer.api.body.ToolModuleType;
import com.voidreclaimer.api.relic.ArtifactStat;
import com.voidreclaimer.nanite.GhostPrint;
import com.voidreclaimer.nanite.Nanites;
import com.voidreclaimer.registry.ModBlocks;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The built-in tool module types. */
public final class ToolModules {
    public static final DeferredRegister<ToolModuleType> TYPES =
            DeferredRegister.create(VoidReclaimerRegistries.TOOL_MODULE_TYPE, VoidReclaimer.MOD_ID);

    /**
     * Nanite Swarm: right-click builds in empty space ahead; sneak + right-click on a block builds against its face (a
     * plain right-click on a block still uses the block, but a worn block that wears is mended a stage, block wear PR 5c,
     * {@link com.voidreclaimer.blockwear.SwarmMend}). With broken blocks' ghosts aboard a vessel in reach, a plain use puts two back,
     * as printing does (block wear PR 6c and 6d, {@link com.voidreclaimer.blockwear.SwarmRefill}).
     */
    public static final DeferredHolder<ToolModuleType, ToolModuleType> NANITE_SWARM = TYPES.register("nanite_swarm", () -> new ToolModuleType() {
        @Override
        public boolean takes(ArtifactStat stat) {
            return stat != ArtifactStat.WORK_SPEED;
        }

        @Override
        public boolean use(ServerPlayer player, ItemStack module, boolean onBlock, boolean sneak) {
            if (player.getCooldowns().isOnCooldown(module.getItem())) {
                return false;
            }
            GhostPrint.Result print = sneak ? GhostPrint.Result.NO_GHOST : GhostPrint.use(player);
            if (print != GhostPrint.Result.NO_GHOST) {
                player.getCooldowns().addCooldown(module.getItem(), Nanites.BUILD_TICKS);
                return print == GhostPrint.Result.PRINTED;
            }
            HitResult hit = Modules.aim(player);
            BlockHitResult onBlockHit = hit instanceof BlockHitResult blockHit && hit.getType() == HitResult.Type.BLOCK ? blockHit : null;
            // A worn block aimed at is mended a stage (block wear PR 5c): an aim at it says so, even with ghosts in reach.
            if (!sneak && onBlockHit != null && com.voidreclaimer.blockwear.SwarmMend.worn(player.level().getBlockState(onBlockHit.getBlockPos()))) {
                if (com.voidreclaimer.blockwear.SwarmMend.mend(player, onBlockHit.getBlockPos()) == com.voidreclaimer.blockwear.SwarmMend.Result.MENDED) {
                    player.getCooldowns().addCooldown(module.getItem(), Nanites.BUILD_TICKS);
                    return true;
                }
                return false;
            }
            // Else the ghosts of broken blocks aboard a vessel in reach are put back, two a use, as printing does (block wear PR 6c, 6d).
            com.voidreclaimer.blockwear.SwarmRefill.Result refilled = sneak ? com.voidreclaimer.blockwear.SwarmRefill.Result.NO_GHOST
                    : com.voidreclaimer.blockwear.SwarmRefill.use(player);
            if (refilled == com.voidreclaimer.blockwear.SwarmRefill.Result.FILLED) {
                player.getCooldowns().addCooldown(module.getItem(), Nanites.BUILD_TICKS);
                return true;
            }
            if (refilled != com.voidreclaimer.blockwear.SwarmRefill.Result.NO_GHOST) {
                return false; // ghosts in reach and none put back: it said why, and builds nothing else
            }
            Nanites.Result result;
            if (onBlockHit != null) {
                if (!sneak) {
                    return false; // a plain click on a block is the block's
                }
                BlockHitResult blockHit = onBlockHit;
                result = Nanites.buildAt(player, blockHit.getBlockPos().relative(blockHit.getDirection()), blockHit.getDirection());
            } else {
                result = Nanites.build(player, Nanites.range(module));
            }
            if (result == Nanites.Result.BUILT) {
                player.getCooldowns().addCooldown(module.getItem(), Nanites.BUILD_TICKS);
                return true;
            }
            return false;
        }
    });

    /** Repair Arm: see {@link RepairArm}. */
    public static final DeferredHolder<ToolModuleType, ToolModuleType> REPAIR_ARM = TYPES.register("repair_arm", () -> new ToolModuleType() {
        @Override
        public boolean takes(ArtifactStat stat) {
            return stat != ArtifactStat.WORK_SPEED;
        }

        @Override
        public boolean use(ServerPlayer player, ItemStack module, boolean onBlock, boolean sneak) {
            return RepairArm.use(player, module);
        }
    });

    /** Tractor Beam: draws in loose items while active, and a use tugs a small ship: see {@link com.voidreclaimer.ship.TractorBeam}. */
    public static final DeferredHolder<ToolModuleType, ToolModuleType> TRACTOR_BEAM = TYPES.register("tractor_beam", () -> new ToolModuleType() {
        @Override
        public boolean takes(ArtifactStat stat) {
            return stat != ArtifactStat.WORK_SPEED;
        }

        @Override
        public boolean worksOnItsOwn() {
            return true;
        }

        @Override
        public boolean use(ServerPlayer player, ItemStack module, boolean onBlock, boolean sneak) {
            return com.voidreclaimer.ship.TractorBeam.drag(player);
        }
    });

    /** Salvage Tool: breaks salvageable blocks fast; the refund is in {@link com.voidreclaimer.salvage.Salvage}. */
    public static final DeferredHolder<ToolModuleType, ToolModuleType> SALVAGE = TYPES.register("salvage", () -> new ToolModuleType() {
        @Override
        public boolean takes(ArtifactStat stat) {
            return stat != ArtifactStat.USE_ENERGY;
        }

        @Override
        public float breakSpeed(Player player, ItemStack module, BlockState state, float speed) {
            return state.is(ModBlocks.SALVAGEABLE) ? Math.max(speed, SALVAGE_SPEED) : speed;
        }
    });

    /**
     * Heavy Salvage Tool: cuts heavy parts free ({@code #void_reclaimer:heavy_salvage}, {@link com.voidreclaimer.salvage.HeavySalvage}), which
     * nothing else breaks; a Mech and up carries it (the owner's answers, rows n1207c-heavy-cutter and n1207c-heavy-name).
     */
    public static final DeferredHolder<ToolModuleType, ToolModuleType> HEAVY_SALVAGE = TYPES.register("heavy_salvage", () -> new ToolModuleType() {
        @Override
        public boolean takes(ArtifactStat stat) {
            return stat != ArtifactStat.USE_ENERGY;
        }

        @Override
        public boolean cutsHeavyParts() {
            return true;
        }

        @Override
        public float breakSpeed(Player player, ItemStack module, BlockState state, float speed) {
            return state.is(ModBlocks.HEAVY_SALVAGE) ? Math.max(speed, HEAVY_SALVAGE_SPEED) : speed;
        }
    });

    /** Mechanical Drill: breaks asteroid rock fast; the dust refund is in {@link com.voidreclaimer.asteroid.Drilling}. */
    public static final DeferredHolder<ToolModuleType, ToolModuleType> DRILL = TYPES.register("drill", () -> new ToolModuleType() {
        @Override
        public float breakSpeed(Player player, ItemStack module, BlockState state, float speed) {
            return state.is(com.voidreclaimer.registry.ModTags.NEEDS_DRILL) ? DRILL_SPEED : speed;
        }

        @Override
        public boolean grindsRock() {
            return true;
        }
    });

    /** Mining Laser: grinds rock as the drill does, at a distance and more slowly, for more energy; the reach is in {@link com.voidreclaimer.asteroid.Drilling}. */
    public static final DeferredHolder<ToolModuleType, ToolModuleType> MINING_LASER = TYPES.register("mining_laser", () -> new ToolModuleType() {
        @Override
        public float breakSpeed(Player player, ItemStack module, BlockState state, float speed) {
            return state.is(com.voidreclaimer.registry.ModTags.NEEDS_DRILL) ? LASER_SPEED : speed;
        }

        @Override
        public boolean grindsRock() {
            return true;
        }

        @Override
        public float energyPerBreak(float drillEnergy) {
            return com.voidreclaimer.Config.LASER_ENERGY.get().floatValue();
        }

        @Override
        public boolean takesOreWhole() {
            return true;
        }
    });

    /** Matter Harvester: takes asteroid rock out whole, as the block item, more slowly than the drill; a use strips a log. */
    public static final DeferredHolder<ToolModuleType, ToolModuleType> HARVESTER = TYPES.register("harvester", () -> new ToolModuleType() {
        @Override
        public float breakSpeed(Player player, ItemStack module, BlockState state, float speed) {
            return state.is(com.voidreclaimer.registry.ModTags.NEEDS_DRILL) ? HARVESTER_SPEED : speed;
        }

        @Override
        public boolean takesPlainUse(Player player, ItemStack module, net.minecraft.core.BlockPos pos, BlockState state) {
            return net.minecraft.world.item.AxeItem.getAxeStrippingState(state) != null;
        }

        /** A use on a log strips it, as an axe does (the owner's answer of 2026-11-25): a body has no axe of its own, and an Andesite Casing wants a stripped log. */
        @Override
        public boolean use(ServerPlayer player, ItemStack module, boolean onBlock, boolean sneak) {
            return onBlock && Modules.aim(player) instanceof BlockHitResult hit && strip(player, hit);
        }
    });

    /**
     * Strips the log {@code hit} names as an axe would, through the game's tool event and the axe's own table, so an addon's change
     * or refusal of a strip holds. Nothing is spent but the tool's wear.
     */
    static boolean strip(ServerPlayer player, BlockHitResult hit) {
        net.minecraft.world.level.Level level = player.level();
        net.minecraft.core.BlockPos pos = hit.getBlockPos();
        if (!MayBuild.at(player, level, pos)) {
            return false;
        }
        BlockState state = level.getBlockState(pos);
        var context = new net.minecraft.world.item.context.UseOnContext(level, player, net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY, hit);
        // Not state.getToolModifiedState: it asks the item in hand whether it can strip, and the hand is empty. The same two steps by hand:
        // the tool event first (an addon may change or cancel the outcome), then the axe's own table.
        BlockState stripped = net.neoforged.neoforge.event.EventHooks.onToolUse(state, context, net.neoforged.neoforge.common.ItemAbilities.AXE_STRIP, false);
        if (stripped == state) {
            stripped = net.minecraft.world.item.AxeItem.getAxeStrippingState(state);
        }
        if (stripped == null) {
            return false;
        }
        level.setBlock(pos, stripped, net.minecraft.world.level.block.Block.UPDATE_ALL_IMMEDIATE);
        level.gameEvent(net.minecraft.world.level.gameevent.GameEvent.BLOCK_CHANGE, pos, net.minecraft.world.level.gameevent.GameEvent.Context.of(player, stripped));
        level.playSound(null, pos, net.minecraft.sounds.SoundEvents.AXE_STRIP, net.minecraft.sounds.SoundSource.BLOCKS, 1f, 1f);
        return true;
    }

    /** Cutting Torch: the fastest thing there is through rock, and hard on the arm that holds it. */
    public static final DeferredHolder<ToolModuleType, ToolModuleType> CUTTING_TORCH = TYPES.register("cutting_torch", () -> new ToolModuleType() {
        @Override
        public float breakSpeed(Player player, ItemStack module, BlockState state, float speed) {
            return state.is(com.voidreclaimer.registry.ModTags.NEEDS_DRILL) ? TORCH_SPEED : speed;
        }

        @Override
        public float wear() {
            return TORCH_WEAR;
        }
    });

    private static final float TORCH_SPEED = 25f;
    private static final float TORCH_WEAR = 3f;
    private static final float SALVAGE_SPEED = 20f;
    /** How fast the Heavy Salvage Tool cuts a heavy part: a placeholder, as fast as the Salvage Tool takes a salvageable block apart. */
    private static final float HEAVY_SALVAGE_SPEED = 20f;
    private static final float DRILL_SPEED = 10f;
    private static final float HARVESTER_SPEED = 4f;
    private static final float LASER_SPEED = 5f;

    private ToolModules() {}

    public static ResourceKey<ToolModuleType> key(String name) {
        return ResourceKey.create(VoidReclaimerRegistries.TOOL_MODULE_TYPE, VoidReclaimer.id(name));
    }

    /** Whether the active tool module is of {@code type} and the hand is free to use it. */
    public static boolean isActive(Player player, DeferredHolder<ToolModuleType, ToolModuleType> type) {
        return player.getMainHandItem().isEmpty() && isPicked(player, type);
    }

    /** Whether the active tool module is of {@code type}, whatever the hand holds: the tool the player picked. */
    public static boolean isPicked(Player player, DeferredHolder<ToolModuleType, ToolModuleType> type) {
        return Parts.toolType(Bodies.activeTool(player)) == type.get();
    }
}
