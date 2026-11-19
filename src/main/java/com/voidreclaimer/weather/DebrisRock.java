package com.voidreclaimer.weather;

import com.voidreclaimer.Config;
import com.voidreclaimer.body.BodyCrash;
import com.voidreclaimer.body.BoxCollision;
import com.voidreclaimer.body.CrashRules;
import com.voidreclaimer.api.body.FlightStats;
import com.voidreclaimer.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ItemSupplier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * A rock in a debris storm. It flies straight and ends at the first thing it meets, a body by its hit boxes, or a block, which it breaks if
 * it is weak enough by the crash rule. It is never saved and never a real block, so a storm leaves nothing behind but what it broke.
 */
public class DebrisRock extends Entity implements ItemSupplier {
    /** Most of a storm's rocks in the air around one body. */
    private static final int MOST_AROUND_A_BODY = 24;
    private static final double SPAWN_NEAR = 32.0;
    private static final double SPAWN_FAR = 48.0;
    private static final double SLOWEST = 18.0;
    /** The fastest a rock flies, blocks a second: armored plating stands up to it (HullGameTests). */
    public static final double FASTEST = 30.0;
    /** How far from a body's middle a rock may be aimed. */
    private static final double SCATTER = 3.0;
    /** A rock counts as this heavy in the crash rule: light, so even the fastest rock breaks glass and stops at stone. */
    /** A rock's mass to the crash rules. */
    public static final double MASS = 0.5;
    private static final int LIFE_TICKS = 200;
    private static final ItemStack LOOK = new ItemStack(Items.COBBLESTONE);

    /** How far around where it lands a falling rock can break blocks. */
    private static final int FALL_REACH = 1;
    /** The hardest block a falling rock breaks: anything a village builds with. */
    private static final float FALL_HARDEST = 3f;

    /** Whether this one has fallen from the belt onto the ground, and breaks what it lands on. Lost on a reload, as a rock in flight doesn't last that long. */
    private boolean falling;

    public DebrisRock(EntityType<? extends DebrisRock> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    /** One rock from {@code from}, moving {@code speed} blocks a tick. */
    public static DebrisRock launch(ServerLevel level, Vec3 from, Vec3 speed) {
        DebrisRock rock = new DebrisRock(ModEntities.DEBRIS_ROCK.get(), level);
        rock.setPos(from);
        rock.setDeltaMovement(speed);
        level.addFreshEntity(rock);
        return rock;
    }

    /** One rock falling from the belt from {@code from}, moving {@code speed} blocks a tick, which breaks a little of what it lands on. */
    public static DebrisRock fall(ServerLevel level, Vec3 from, Vec3 speed) {
        DebrisRock rock = launch(level, from, speed);
        rock.falling = true;
        return rock;
    }

    /** One rock from somewhere around {@code body}, aimed at it, unless there are enough in the air there already. */
    public static void aimAt(ServerPlayer body) {
        ServerLevel level = body.serverLevel();
        Vec3 middle = body.getBoundingBox().getCenter();
        if (level.getEntitiesOfClass(DebrisRock.class, new AABB(middle, middle).inflate(SPAWN_FAR)).size() >= MOST_AROUND_A_BODY) {
            return;
        }
        RandomSource random = body.getRandom();
        Vec3 way = new Vec3(random.nextDouble() - 0.5, random.nextDouble() - 0.5, random.nextDouble() - 0.5);
        if (way.lengthSqr() < 1.0e-4) {
            return;
        }
        Vec3 from = middle.add(way.normalize().scale(SPAWN_NEAR + random.nextDouble() * (SPAWN_FAR - SPAWN_NEAR)));
        Vec3 aim = middle.add((random.nextDouble() - 0.5) * SCATTER, (random.nextDouble() - 0.5) * SCATTER, (random.nextDouble() - 0.5) * SCATTER);
        BlockPos start = BlockPos.containing(from);
        if (!level.getBlockState(start).getCollisionShape(level, start).isEmpty()) {
            return;
        }
        double speed = (SLOWEST + random.nextDouble() * (FASTEST - SLOWEST)) / FlightStats.TICKS_PER_SECOND;
        launch(level, from, aim.subtract(from).normalize().scale(speed));
    }

    /** The ticks it has left before it is gone, if it hits nothing. */
    public int ticksLeft() {
        return Math.max(LIFE_TICKS - tickCount, 0);
    }

    @Override
    public void tick() {
        super.tick();
        Vec3 from = position();
        Vec3 to = from.add(getDeltaMovement());
        if (!level().isClientSide && level() instanceof ServerLevel server) {
            if (tickCount > LIFE_TICKS) {
                discard();
                return;
            }
            BlockHitResult block = server.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
            // Only as far as the block: a body behind it is covered.
            LivingEntity struck = BoxCollision.bodyOnLine(server, from, block.getType() == HitResult.Type.MISS ? to : block.getLocation());
            if (struck != null) {
                hit(server, struck);
                return;
            }
            if (block.getType() != HitResult.Type.MISS) {
                hit(server, block);
                return;
            }
        }
        setPos(to);
    }

    private void hit(ServerLevel level, LivingEntity body) {
        if (body instanceof ServerPlayer player) {
            if (Deflectors.stops(player)) {
                level.sendParticles(ParticleTypes.ELECTRIC_SPARK, getX(), getY(), getZ(), 12, 0.3, 0.3, 0.3, 0.1);
                level.playSound(null, getX(), getY(), getZ(), SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, 0.6f, 1.6f);
            } else {
                BodyCrash.struck(player, speed(), Config.WEATHER_ROCK_DAMAGE.get());
            }
        }
        end(level);
    }

    private void hit(ServerLevel level, BlockHitResult block) {
        if (falling) {
            for (BlockPos pos : BlockPos.betweenClosed(block.getBlockPos().offset(-FALL_REACH, -FALL_REACH, -FALL_REACH), block.getBlockPos().offset(FALL_REACH, FALL_REACH, FALL_REACH))) {
                float hardness = level.getBlockState(pos).getDestroySpeed(level, pos);
                if (hardness >= 0f && hardness <= FALL_HARDEST && !level.getBlockState(pos).isAir() && !level.getBlockState(pos).is(com.voidreclaimer.registry.ModBlocks.CRASH_PROOF)) {
                    // A block that wears wears a stage instead (block wear, cause (b)).
                    if (!wore(level, pos)) {
                        com.voidreclaimer.blockwear.Ghosts.breakLeaving(level, pos.immutable(), false, null);
                    }
                }
            }
            level.playSound(null, getX(), getY(), getZ(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 0.7f, 1.2f);
        } else if (BodyCrash.canBreak(level, block.getBlockPos(), CrashRules.hardness(speed(), MASS, Config.CRASH_SAFE_SPEED.get()))
                && !wore(level, block.getBlockPos())) {
            com.voidreclaimer.blockwear.Ghosts.breakLeaving(level, block.getBlockPos(), true, null);
        }
        end(level);
    }

    /** A block that wears, hit where it would break, wears a stage instead (block wear, cause (b)): whether it did, or an addon kept it. */
    private static boolean wore(ServerLevel level, BlockPos pos) {
        if (!com.voidreclaimer.blockwear.BlockWear.wearsNow(level.getBlockState(pos))) {
            return false;
        }
        com.voidreclaimer.api.blockwear.BlockWearStage.wear(level, pos, 1, com.voidreclaimer.api.blockwear.BlockWearStage.DEBRIS);
        return true;
    }

    private void end(ServerLevel level) {
        level.sendParticles(ParticleTypes.POOF, getX(), getY(), getZ(), 6, 0.2, 0.2, 0.2, 0.02);
        discard();
    }

    /** In blocks a second. */
    private double speed() {
        return getDeltaMovement().length() * FlightStats.TICKS_PER_SECOND;
    }

    @Override
    public ItemStack getItem() {
        return LOOK;
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {}

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {}

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {}
}
