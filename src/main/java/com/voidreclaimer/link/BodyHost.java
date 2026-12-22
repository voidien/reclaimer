package com.voidreclaimer.link;

import com.voidreclaimer.body.BodyData;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModEntities;
import com.voidreclaimer.registry.ModTags;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * A body with nobody in it (see {@link HostRole}). The body itself is the {@code BODY} attachment, as on a player, so
 * {@link Bodies} reads it the same way. It floats where it is put, so losing the signal on ruined Earth cannot drop it, and it
 * stays in its dimension: a shell only crosses a portal with the player in it.
 */
public class BodyHost extends LivingEntity implements com.voidreclaimer.api.body.HandUsable {
    private static final EntityDataAccessor<Integer> ROLE = SynchedEntityData.defineId(BodyHost.class, EntityDataSerializers.INT);
    /** Blocks ahead per unit of scale, with one to spare: long bodies reach far past their hit box. */
    private static final double AHEAD = 4.0;
    private static final int STALE_CHECK_TICKS = 20;
    private static final org.slf4j.Logger LOGGER = com.mojang.logging.LogUtils.getLogger();

    /** Which link this copy belongs to: after a crash, a copy with an old epoch knows it is stale. */
    private long epoch;
    @Nullable
    private UUID owner;
    /** The contents, as {@code Inventory.save} writes them: kept as saved, so that one bad item cannot lose the rest. */
    private ListTag items = new ListTag();
    private ShellOrder order = ShellOrder.HOLD;
    /** How fast an order has it moving, in blocks a tick. Its own and not the entity's motion, which vanilla would apply a second time. */
    private Vec3 cruise = Vec3.ZERO;
    /** How far a wreck moves each tick in space, for good: nothing out there stops it. */
    private Vec3 drift = Vec3.ZERO;
    private int selected;
    /** Effects as the game saves them, kept as they were: a body nobody is in does not wear them down. */
    private ListTag effects = new ListTag();

    public BodyHost(EntityType<? extends BodyHost> type, Level level) {
        super(type, level);
        setNoGravity(true);
    }

    /** How many blocks up a shell set down by {@link #shellAt} will go to get clear. */
    private static final int MOST_CLIMB = 64;

    public static AttributeSupplier.Builder attributes() {
        return LivingEntity.createLivingAttributes();
    }

    /** A new host in {@code level} at full health, wearing {@code body}. */
    public static BodyHost spawn(ServerLevel level, Vec3 where, HostRole role, BodyData body, @Nullable UUID owner) {
        return spawn(level, where, role, body, owner, null);
    }

    /** {@link #spawn(ServerLevel, Vec3, HostRole, BodyData, UUID)} with a lasting {@code id}, for a scene built the same each time: the caller removes any older host of that id first. */
    public static BodyHost spawnWithId(ServerLevel level, Vec3 where, HostRole role, BodyData body, @Nullable UUID owner, UUID id) {
        return spawn(level, where, role, body, owner, id);
    }

    private static BodyHost spawn(ServerLevel level, Vec3 where, HostRole role, BodyData body, @Nullable UUID owner, @Nullable UUID id) {
        BodyHost host = new BodyHost(ModEntities.BODY_HOST.get(), level);
        if (id != null) {
            host.setUUID(id);
        }
        host.setPos(where);
        host.setRole(role);
        host.owner = owner;
        host.wear(body);
        host.setHealth(host.getMaxHealth());
        level.addFreshEntity(host);
        if (role == HostRole.SHELL) {
            Links.note(host);
        }
        return host;
    }

    /**
     * A shell back in the world after a link: the same entity id, so a stale copy of it on disk is replaced, and the link's epoch.
     * A copy that can be seen goes first. The level can still refuse it, for one in a chunk that is not ready, which is empty here:
     * the caller holds the body in the outbox until then.
     */
    public static Optional<BodyHost> restore(ServerLevel level, LinkState.Place at, UUID id, long epoch, BodySnapshot body, @Nullable UUID owner) {
        if (level.getEntity(id) instanceof BodyHost stale) {
            stale.discard();
        }
        BodyHost host = new BodyHost(ModEntities.BODY_HOST.get(), level);
        host.setUUID(id);
        host.setPos(at.position());
        host.setYRot(at.yaw());
        host.setXRot(at.pitch());
        host.setYBodyRot(at.yaw());
        host.owner = owner;
        host.epoch = epoch;
        body.applyTo(host);
        return level.addFreshEntity(host) ? Optional.of(host) : Optional.empty();
    }

    /**
     * This body as {@code whole}, its whole saved tag, makes it again at {@code at} in {@code level} with link number {@code epoch}: a shell a
     * ship took into another level ({@link Crossings}), with all it had, its order, its name and what an addon keeps on it too, which
     * {@link #restore}'s snapshot leaves out. At rest. Empty when the level will not take it.
     */
    static Optional<BodyHost> again(ServerLevel level, LinkState.Place at, UUID id, long epoch, CompoundTag whole, float health) {
        if (level.getEntity(id) instanceof BodyHost stale) {
            stale.discard();
        }
        BodyHost host = new BodyHost(ModEntities.BODY_HOST.get(), level);
        host.load(whole);
        host.setUUID(id);
        host.moveTo(at.position().x, at.position().y, at.position().z, at.yaw(), at.pitch());
        host.setYBodyRot(at.yaw());
        host.setYHeadRot(at.yaw());
        host.setDeltaMovement(Vec3.ZERO);
        host.epoch = epoch;
        if (!level.addFreshEntity(host)) {
            return Optional.empty();
        }
        // The body's own health limit is put back as it joins (onAddedToLevel): a tag read before that is cut to the bare one.
        host.setHealth(Math.min(health, host.getMaxHealth()));
        return Optional.of(host);
    }

    /** A new shell of {@code owner}'s in their view, far enough off for its size: what a Remote Shell item sets down. */
    public static BodyHost shellAhead(ServerPlayer owner, BodyData body) {
        Vec3 eyes = owner.getEyePosition();
        BodyHost shell = spawn(owner.serverLevel(), eyes, HostRole.SHELL, body, owner.getUUID());
        shell.setPos(eyes.add(owner.getLookAngle().scale(AHEAD * (1.0 + shell.getScale()))));
        Links.note(shell);
        return shell;
    }

    /** A shell set down at {@code where} by no one's hand, moved up clear of any rock a big one would be stuck in. Set down twice, {@code id} keeps it one shell. */
    public static BodyHost shellAt(ServerLevel level, Vec3 where, BodyData body, @Nullable UUID owner, UUID id) {
        if (level.getEntity(id) instanceof BodyHost already) {
            return already;
        }
        BodyHost shell = spawn(level, where, HostRole.SHELL, body, owner, id);
        for (int climb = 0; climb < MOST_CLIMB && !level.noCollision(shell); climb++) {
            shell.setPos(shell.position().add(0.0, 1.0, 0.0));
        }
        Links.note(shell);
        return shell;
    }

    /** A wreck in space drifts, and its owner's marker follows it. Where something holds it up, it stays. */
    private void drift() {
        if (com.voidreclaimer.space.ZeroGravity.isZeroG(level(), blockPosition())) {
            move(net.minecraft.world.entity.MoverType.SELF, drift);
        }
        if (tickCount % STALE_CHECK_TICKS == 0 && owner != null && level().getServer().getPlayerList().getPlayer(owner) instanceof ServerPlayer player) {
            com.voidreclaimer.core.DeathMarker.follow(player, getUUID(), net.minecraft.core.GlobalPos.of(level().dimension(), blockPosition()));
        }
    }

    public ShellOrder order() {
        return order;
    }

    public void setOrder(ShellOrder value) {
        order = value;
        cruise = Vec3.ZERO;
    }

    Vec3 cruise() {
        return cruise;
    }

    void setCruise(Vec3 value) {
        cruise = value;
    }

    /** Sets a wreck drifting at {@code speed} blocks a tick. */
    void setDrift(Vec3 speed) {
        drift = speed;
    }

    /** How fast a wreck drifts, in blocks a tick; none for a shell. */
    public Vec3 driftSpeed() {
        return drift;
    }

    /** The void takes nothing with a body in it, or a parked body could be lost for good. It is held at the bottom of the world. */
    @Override
    protected void onBelowWorld() {
        if (role() == HostRole.MIRROR) {
            super.onBelowWorld();
        } else {
            setPos(getX(), level().getMinBuildHeight(), getZ());
            setDeltaMovement(Vec3.ZERO);
        }
    }

    /** Puts {@code body} on this host: its size, health limit and reach follow. */
    public void wear(BodyData body) {
        // Setting it sends it to whoever tracks the shell (nobody before it is added): a sync after it sent it again (2026-12-01).
        setData(ModAttachments.BODY, body);
        Bodies.apply(this);
        refreshDimensions();
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide && role() == HostRole.WRECK && drift.lengthSqr() > 0.0) {
            drift();
        }
        if (!level().isClientSide && role() == HostRole.SHELL && order != ShellOrder.HOLD) {
            ShellOrders.step(this);
        }
        if (!level().isClientSide && tickCount % STALE_CHECK_TICKS == 0 && role() != HostRole.MIRROR) {
            if (!goIfReplaced()) {
                if (Links.stale(this)) {
                    Links.noteOldCopy(this);
                } else {
                    Links.moved(this);
                    Links.relayed(this);
                }
            }
        }
    }

    /**
     * Removes this copy if its owner's list holds a newer body of it, and says whether it did. Its tick asks once a second; a test asks
     * at once, to fix what comes first.
     */
    public boolean goIfReplaced() {
        if (level().isClientSide || role() == HostRole.MIRROR || !Links.replaced(this)) {
            return false;
        }
        LOGGER.info("Shell {} was an old copy and has been removed", getUUID());
        Outboxes.oldCopyGoes(this);
        discard();
        return true;
    }

    @Override
    public void remove(RemovalReason reason) {
        if (!level().isClientSide && reason == RemovalReason.KILLED && role() != HostRole.MIRROR) {
            Links.destroyed(this);
        }
        super.remove(reason);
    }

    /** Only a command can reach a host, by a damage that nothing resists: a shell then leaves a wreck, not items on the floor. */
    @Override
    public void die(DamageSource source) {
        // What leaves no wreck (a black hole's edge) ends a shell as a wreck's death does: removed as killed, so the list marks it gone.
        if (!level().isClientSide && role() == HostRole.SHELL && !source.is(ModTags.LEAVES_NO_WRECK)) {
            Wrecks.make(this);
            // A new generation, as after a scrap: the list now says wreck, and the next thing to save it must not leave a chunk's shell under it.
            Links.salvaged(this);
        } else {
            if (!level().isClientSide && role() != HostRole.MIRROR) {
                // Gone now, and saved now: the chunk may be written without the body before the next autosave, and a crash between the two
                // would bring it back from an outbox, or leave a list entry for nothing. Marked gone, it is also stale while its death plays out.
                Links.destroyed(this);
                Links.saveNow(getServer());
            }
            super.die(source);
        }
    }

    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        return !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY);
    }

    /**
     * Whether a right-click is for this body: a wreck to salvage, a shell to scrap with sneak held, or a parked shell to climb into (the
     * owner's answer, 2026-12-22; docking is the separation key's), unless what the player clicks with works on bodies
     * ({@code #void_reclaimer:shell_tools}: the Repair Arm as the active tool, a name tag in the hand), which keeps the click. Whose shell it
     * is, is the server's to say: the client does not know a shell's owner.
     */
    @Override
    public boolean usedByHand(Player player) {
        return role() == HostRole.WRECK || role() == HostRole.SHELL && (sneaking(player) || climbsBy(player));
    }

    /** A sneaking click, or a flying body's: in flight Shift is the down thruster and the client clears the sneak (known issue L22). */
    private static boolean sneaking(Player player) {
        return player.isSecondaryUseActive() || com.voidreclaimer.flight.FlightSneakUse.sneaking(player);
    }

    private static boolean climbsBy(Player player) {
        return !Bodies.activeTool(player).is(ModTags.SHELL_TOOLS) && !player.getMainHandItem().is(ModTags.SHELL_TOOLS);
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        boolean scrap = role() == HostRole.SHELL && sneaking(player);
        if (hand != InteractionHand.MAIN_HAND || !usedByHand(player)) {
            return InteractionResult.PASS;
        }
        if (player instanceof ServerPlayer server && !isDeadOrDying() && !Links.stale(this)) {
            if (scrap) {
                Wrecks.scrap(server, this);
            } else if (role() == HostRole.SHELL) {
                Climbs.say(server, Climbs.climb(server, this), this);
            } else {
                Wrecks.salvage(server, this);
            }
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    /** The scale is a modifier that is not saved, so a host loaded from disk has to put it back. */
    @Override
    public void onAddedToLevel() {
        super.onAddedToLevel();
        if (!level().isClientSide) {
            Bodies.apply(this);
            refreshDimensions();
        }
    }

    /** A wreck is named a wreck ({@link HostRole#nameKey}); {@link #getName} still prefers a custom name. */
    @Override
    protected net.minecraft.network.chat.Component getTypeName() {
        return net.minecraft.network.chat.Component.translatable(role().nameKey());
    }

    public HostRole role() {
        return HostRole.values()[entityData.get(ROLE)];
    }

    public void setRole(HostRole role) {
        entityData.set(ROLE, role.ordinal());
    }

    public long epoch() {
        return epoch;
    }

    public void setEpoch(long epoch) {
        this.epoch = epoch;
    }

    @Nullable
    public UUID owner() {
        return owner;
    }

    public ListTag items() {
        return items.copy();
    }

    public void setItems(ListTag items) {
        this.items = items.copy();
    }

    public int selected() {
        return selected;
    }

    public void setSelected(int selected) {
        this.selected = selected;
    }

    public ListTag effects() {
        return effects.copy();
    }

    public void setEffects(ListTag effects) {
        this.effects = effects.copy();
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(ROLE, HostRole.SHELL.ordinal());
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putString("role", role().id());
        tag.putLong("epoch", epoch);
        if (owner != null) {
            tag.putUUID("owner", owner);
        }
        tag.put("items", items.copy());
        tag.putInt("selected", selected);
        tag.put("held_effects", effects.copy());
        tag.putString("order", order.id());
        if (drift.lengthSqr() > 0.0) {
            tag.put("drift", newDoubleList(drift.x, drift.y, drift.z));
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        setRole(HostRole.parse(tag.getString("role")));
        epoch = tag.getLong("epoch");
        owner = tag.hasUUID("owner") ? tag.getUUID("owner") : null;
        items = tag.getList("items", Tag.TAG_COMPOUND).copy();
        selected = tag.getInt("selected");
        effects = tag.getList("held_effects", Tag.TAG_COMPOUND).copy();
        order = ShellOrder.parse(tag.getString("order"));
        ListTag way = tag.getList("drift", Tag.TAG_DOUBLE);
        drift = way.size() == 3 ? new Vec3(way.getDouble(0), way.getDouble(1), way.getDouble(2)) : Vec3.ZERO;
    }

    @Override
    public boolean shouldBeSaved() {
        return role() != HostRole.MIRROR && super.shouldBeSaved();
    }

    @Override
    public boolean canUsePortal(boolean allowPassengers) {
        return false;
    }

    @Override
    public boolean canChangeDimensions(Level oldLevel, Level newLevel) {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public Iterable<ItemStack> getArmorSlots() {
        return List.of();
    }

    @Override
    public ItemStack getItemBySlot(EquipmentSlot slot) {
        return ItemStack.EMPTY;
    }

    @Override
    public void setItemSlot(EquipmentSlot slot, ItemStack stack) {}

    @Override
    public HumanoidArm getMainArm() {
        return HumanoidArm.RIGHT;
    }
}
