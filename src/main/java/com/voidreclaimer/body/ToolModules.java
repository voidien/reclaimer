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

    /** Mechanical Drill: breaks asteroid rock fast; the dust refund is in {@link com.voidreclaimer.asteroid.Drilling}. */
    public static final DeferredHolder<ToolModuleType, ToolModuleType> DRILL = TYPES.register("drill", () -> new ToolModuleType() {
        @Override
        public float breakSpeed(Player player, ItemStack module, BlockState state, float speed) {
            return state.is(com.voidreclaimer.registry.ModTags.NEEDS_DRILL) ? DRILL_SPEED : speed;
        }
    });

    /** Mining Laser: grinds rock as the drill does, at a distance and more slowly, for more energy; the reach is in {@link com.voidreclaimer.asteroid.Drilling}. */
    public static final DeferredHolder<ToolModuleType, ToolModuleType> MINING_LASER = TYPES.register("mining_laser", () -> new ToolModuleType() {
        @Override
        public float breakSpeed(Player player, ItemStack module, BlockState state, float speed) {
            return state.is(com.voidreclaimer.registry.ModTags.NEEDS_DRILL) ? LASER_SPEED : speed;
        }

        @Override
        public boolean takesOreWhole() {
            return true;
        }
    });

    /** Matter Harvester: takes asteroid rock out whole, as the block item, more slowly than the drill. */
    public static final DeferredHolder<ToolModuleType, ToolModuleType> HARVESTER = TYPES.register("harvester", () -> new ToolModuleType() {
        @Override
        public float breakSpeed(Player player, ItemStack module, BlockState state, float speed) {
            return state.is(com.voidreclaimer.registry.ModTags.NEEDS_DRILL) ? HARVESTER_SPEED : speed;
        }
    });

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
