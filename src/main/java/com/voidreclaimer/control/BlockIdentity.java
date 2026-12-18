package com.voidreclaimer.control;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.registry.ModAttachments;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.attachment.AttachmentHolder;

/**
 * A block entity's stable id ({@link ModAttachments#BLOCK_ID}, the owner's answer {@code cp-pin-identity}): what a reference to a block (a
 * pin, a far-list row) keeps besides its place, so {@link BlockFinder} finds the block again after a ship is assembled or taken apart
 * and its place changed. Given lazily, at the first reference ({@link #idOf}), never to every block entity in the world
 * ({@code cp-identity-scope}: "when referred to"). Any block entity takes one, other mods' included, as long as it saves NeoForge's
 * attachments ({@code BlockEntity.saveAdditional} writes them; a subclass that skips {@code super} cannot keep one, and a reference to it
 * stays place-based). An old save has no id on any block: nothing is migrated, a reference gains one the next time it resolves.
 * Breaking a block does not carry its id to the item, so a broken block is gone, as before. Server side only; not synced.
 */
public final class BlockIdentity {
    /** The attachment's default, never read: a block entity without the attachment has no id. */
    public static final UUID NONE = new UUID(0L, 0L);
    /** The block entity classes found not to save their attachments: asked once each, then refused at once. */
    private static final Set<Class<?>> UNSAVED = ConcurrentHashMap.newKeySet();
    /** The block entity classes found to keep their attachments through a save and a load: asked once each. */
    private static final Set<Class<?>> KEPT = ConcurrentHashMap.newKeySet();

    private BlockIdentity() {}

    /** The id the block entity already holds, if any. Never gives one: for a reader that must not mark a block (control-rows-ids). */
    public static Optional<UUID> existing(BlockEntity blockEntity) {
        return Optional.ofNullable(blockEntity.getExistingDataOrNull(ModAttachments.BLOCK_ID.get()));
    }

    /** Whether the block entity's class was found not to save its attachments, so it gets no id (read-only: asks nothing new). */
    public static boolean refused(BlockEntity blockEntity) {
        return UNSAVED.contains(blockEntity.getClass());
    }

    /** Whether the block entity holds {@code id}. */
    public static boolean holds(BlockEntity blockEntity, UUID id) {
        return id.equals(blockEntity.getExistingDataOrNull(ModAttachments.BLOCK_ID.get()));
    }

    /**
     * The block entity's id, given now if it has none yet (something is about to keep a reference to it). Empty when the block entity
     * cannot keep one: it saves no attachments (checked by saving it once, {@link #keepsAttachments}), so the id would be lost at the next
     * save; the id is then taken back, the class remembered, and the reference stays place-based. Empty too for a block entity with no
     * level (not placed) or on the client.
     */
    public static Optional<UUID> idOf(BlockEntity blockEntity) {
        Optional<UUID> held = existing(blockEntity);
        Level level = blockEntity.getLevel();
        if (held.isPresent() || level == null || level.isClientSide() || UNSAVED.contains(blockEntity.getClass())) {
            return held;
        }
        UUID id = UUID.randomUUID();
        blockEntity.setData(ModAttachments.BLOCK_ID.get(), id);
        if (!keepsAttachments(blockEntity)) {
            blockEntity.removeData(ModAttachments.BLOCK_ID.get());
            if (UNSAVED.add(blockEntity.getClass())) {
                VoidReclaimer.LOGGER.info("[block-identity] {} does not save NeoForge attachments: references to it stay by place",
                        blockEntity.getClass().getName());
            }
            return Optional.empty();
        }
        return Optional.of(id);
    }

    /** Gives the block entity a fresh id, for a copy of an id'd block found beside the one that keeps it ({@link BlockFinder}). */
    static UUID renew(BlockEntity blockEntity) {
        UUID id = UUID.randomUUID();
        blockEntity.setData(ModAttachments.BLOCK_ID.get(), id);
        return id;
    }

    /**
     * Whether the block entity's save keeps its id both ways: what {@code saveWithoutMetadata} writes is what a chunk save keeps, and a
     * fresh block entity of its type loaded from that save must read the id back (a block entity whose {@code loadAdditional} skips
     * {@code super} writes the id and loses it at the next load: the {@code block-identity} review). A class that passes is not asked
     * again; one that fails is refused from then on ({@link #UNSAVED}).
     */
    static boolean keepsAttachments(BlockEntity blockEntity) {
        if (KEPT.contains(blockEntity.getClass())) {
            return true;
        }
        var registries = blockEntity.getLevel().registryAccess();
        CompoundTag saved = blockEntity.saveWithoutMetadata(registries);
        boolean keeps = keeps(saved, existing(blockEntity).orElse(null), tag -> {
            BlockEntity back = blockEntity.getType().create(blockEntity.getBlockPos(), blockEntity.getBlockState());
            if (back == null) {
                return null;
            }
            back.loadWithComponents(tag, registries);
            return existing(back);
        });
        if (keeps) {
            KEPT.add(blockEntity.getClass());
        }
        return keeps;
    }

    /**
     * Whether {@code saved} keeps {@code id}: written under the attachments and read back by {@code loadBack}. A load back that cannot be
     * tried (no fresh block entity, null) or throws (another mod's load that wants a level) trusts the save alone, as before the round
     * trip, so such a block is not wrongly refused.
     */
    static boolean keeps(CompoundTag saved, UUID id, java.util.function.Function<CompoundTag, Optional<UUID>> loadBack) {
        if (id == null || !saved.getCompound(AttachmentHolder.ATTACHMENTS_NBT_KEY).contains(VoidReclaimer.id("block_id").toString())) {
            return false;
        }
        Optional<UUID> back;
        try {
            back = loadBack.apply(saved.copy());
        } catch (RuntimeException e) {
            return true;
        }
        return back == null || back.filter(id::equals).isPresent();
    }
}
