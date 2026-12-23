package com.voidreclaimer.railgun;

import com.voidreclaimer.registry.ModEntities;
import com.voidreclaimer.space.ZeroGravity;
import java.util.List;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * A crate out in the world: one that was knocked off course, or that nothing caught. It holds its stacks as they were saved, so an item from a mod
 * that has gone stays in it, and it never despawns: drifting where nothing pulls and falling where something does, until someone comes for it.
 */
public class CargoCrate extends Entity implements GeoEntity, com.voidreclaimer.api.body.HandUsable {
    private static final String ITEMS = "items";
    private static final String OWNER = "owner";
    private static final double GRAVITY = 0.04;
    private static final double AIR = 0.98;
    /** Slower than this it has stopped, and need not be moved. */
    private static final double STILL = 1.0E-7;
    private static final int NOTE_TICKS = 100;
    private static final RawAnimation TUMBLE = RawAnimation.begin().thenLoop("animation.void_reclaimer.cargo_crate.idle");
    /** Ticks it takes to fall into its tumble, and to right itself once it has stopped. */
    private static final int TUMBLE_TICKS = 10;
    private static final double RIGHT_TICKS = 20;

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private ListTag items = new ListTag();
    @Nullable
    private UUID owner;

    public CargoCrate(EntityType<? extends CargoCrate> type, Level level) {
        super(type, level);
    }

    /**
     * A crate of {@code stacks} at {@code where}. {@code id} keeps it one crate if it is made twice; the first is the one that stays, as long as the chunk's
     * entities have been read. Null if the level refuses it, which a listener can do: the caller still holds the stacks and must not let them go.
     */
    @Nullable
    public static CargoCrate make(ServerLevel level, Vec3 where, Vec3 drift, List<? extends Tag> stacks, UUID id, @Nullable UUID owner) {
        if (level.getEntity(id) instanceof CargoCrate already) {
            return already;
        }
        CargoCrate crate = new CargoCrate(ModEntities.CARGO_CRATE.get(), level);
        crate.setUUID(id);
        crate.setPos(where);
        crate.setDeltaMovement(drift);
        crate.owner = owner;
        crate.items.addAll(stacks);
        if (!level.addFreshEntity(crate)) {
            return null;
        }
        CrateList.note(level, crate);
        return crate;
    }

    /** How many stacks it holds. */
    public int load() {
        return items.size();
    }

    @Nullable
    public UUID owner() {
        return owner;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {}

    @Override
    public void tick() {
        super.tick();
        Vec3 motion = getDeltaMovement();
        if (!ZeroGravity.isZeroG(level(), blockPosition())) {
            motion = onGround() ? Vec3.ZERO : motion.add(0.0, -GRAVITY, 0.0).scale(AIR);
        }
        if (motion.lengthSqr() > STILL) {
            move(MoverType.SELF, motion);
            motion = horizontalCollision || verticalCollision ? Vec3.ZERO : motion;
        }
        setDeltaMovement(motion);
        if (level() instanceof ServerLevel server && (tickCount == 1 || tickCount % NOTE_TICKS == 0)) {
            CrateList.note(server, this);
        }
    }

    /** Gone for good, as an unload isn't, or gone to another level aboard a ship ({@code earth/PortalLoads}), it leaves this level's list. */
    @Override
    public void remove(RemovalReason reason) {
        if ((reason.shouldDestroy() || reason == RemovalReason.CHANGED_DIMENSION) && level() instanceof ServerLevel server) {
            CrateList.forget(server, getUUID());
        }
        super.remove(reason);
    }

    @Override
    public boolean usedByHand(Player player) {
        return true;
    }

    /** Right-clicked, it gives what fits, and goes when it is empty. */
    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        if (!(player instanceof ServerPlayer server)) {
            return InteractionResult.SUCCESS;
        }
        HolderLookup.Provider registries = server.registryAccess();
        Inventory inventory = server.getInventory();
        ListTag left = new ListTag();
        int taken = 0;
        for (int i = 0; i < items.size(); i++) {
            // Read whole or not at all: a lenient read would hand over a known item stripped of a gone mod's component.
            ItemStack stack = com.voidreclaimer.registry.SavedStacks.readWhole(registries, items.getCompound(i)).orElse(ItemStack.EMPTY);
            if (stack.isEmpty()) {
                left.add(items.get(i));
                continue;
            }
            // Not offered with no room at all: a creative body's add() takes a stack it has nowhere to put, and it is gone.
            if (inventory.getFreeSlot() < 0 && inventory.getSlotWithRemainingSpace(stack) < 0) {
                left.add(items.get(i));
                continue;
            }
            int before = stack.getCount();
            inventory.add(stack);
            taken += stack.getCount() < before ? 1 : 0;
            if (!stack.isEmpty()) {
                left.add(stack.save(registries));
            }
        }
        items = left;
        if (items.isEmpty()) {
            discard();
        } else {
            CrateList.note(server.serverLevel(), this);
        }
        server.displayClientMessage(CargoCrateText.taken(taken, items.size()), true);
        return InteractionResult.CONSUME;
    }

    @Override
    public boolean isPickable() {
        return !isRemoved();
    }

    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        return true;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        return false;
    }

    @Override
    public boolean ignoreExplosion(net.minecraft.world.level.Explosion explosion) {
        return true;
    }

    @Override
    public boolean canChangeDimensions(Level from, Level to) {
        return false;
    }

    /** What it holds is the only copy, so the void doesn't get to have it: it stops at the bottom of the world. */
    @Override
    protected void onBelowWorld() {
        setDeltaMovement(Vec3.ZERO);
        setPos(getX(), level().getMinBuildHeight(), getZ());
    }

    /** It tumbles while it moves, which a client sees for itself, and lies straight once something has stopped it. */
    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "tumble", TUMBLE_TICKS,
                state -> getDeltaMovement().lengthSqr() > STILL ? state.setAndContinue(TUMBLE) : PlayState.STOP));
    }

    @Override
    public double getBoneResetTime() {
        return RIGHT_TICKS;
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        items = tag.getList(ITEMS, Tag.TAG_COMPOUND);
        owner = tag.hasUUID(OWNER) ? tag.getUUID(OWNER) : null;
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.put(ITEMS, items);
        if (owner != null) {
            tag.putUUID(OWNER, owner);
        }
    }
}
