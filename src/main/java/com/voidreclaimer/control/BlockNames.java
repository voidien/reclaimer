package com.voidreclaimer.control;

import com.voidreclaimer.api.control.NamedBlock;
import com.voidreclaimer.api.event.BlockRenameEvent;
import com.voidreclaimer.registry.ModBlocks;
import javax.annotation.Nullable;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.component.TypedDataComponent;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.StringUtil;
import net.minecraft.world.Nameable;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.common.NeoForge;

/**
 * One way to read and write a block's name, for any block entity, other mods' included ({@code n1203g-cp2}: a name is vanilla's
 * {@code minecraft:custom_name} on the block entity, with {@link NamedBlock} for blocks that own one, at most {@link #MAX_LENGTH}
 * characters, an empty name clearing it). One authority per block: a {@link NamedBlock} owns its name; a {@link Nameable} that has a
 * custom name reads it; else the block entity's unconsumed {@code minecraft:custom_name} component.
 */
public final class BlockNames {
    /** The longest name a block takes ({@code cp-name-cap}); a Backup Core cuts its own at 24. */
    public static final int MAX_LENGTH = 32;
    /** What a refused rename says ({@link #refusal}). */
    public static final String NO_RENAME = "message.void_reclaimer.control.no_rename";

    private BlockNames() {}

    /** {@code name} as a block takes it: vanilla's chat filter (no control characters), stripped and cut at {@link #MAX_LENGTH}. */
    public static String clean(String name) {
        String clean = StringUtil.filterText(name).strip();
        return clean.length() > MAX_LENGTH ? clean.substring(0, MAX_LENGTH).strip() : clean;
    }

    /** The block's name, or null when it has none of its own (it then shows the block's name). */
    @Nullable
    public static String name(BlockEntity blockEntity) {
        if (blockEntity instanceof NamedBlock named) {
            return named.name();
        }
        if (blockEntity instanceof Nameable nameable && nameable.getCustomName() != null) {
            return nameable.getCustomName().getString();
        }
        Component custom = blockEntity.components().get(DataComponents.CUSTOM_NAME);
        return custom == null ? null : custom.getString();
    }

    /**
     * Why the block takes no rename, or null when it may: a block in {@code #void_reclaimer:control_panel_no_rename} keeps its own name
     * (the owner's answer {@code cp-rename-guard}), whoever asks.
     */
    @Nullable
    public static Component refusal(BlockEntity blockEntity) {
        return blockEntity.getBlockState().is(ModBlocks.CONTROL_PANEL_NO_RENAME) ? Component.translatable(NO_RENAME) : null;
    }

    /**
     * Renames the block to {@code name}, cleaned; empty clears it back to the block's default. Returns false, changing nothing, for a block
     * {@link #refusal} refuses; then fires {@link BlockRenameEvent}, and returns false when a listener cancels it (or the block entity is
     * not in a server level), true once renamed.
     * <ul>
     * <li>A {@link NamedBlock} takes it through its setter.</li>
     * <li>A {@link Nameable} (vanilla's and most mods' containers) consumes {@code minecraft:custom_name} as it is placed from an item, so
     * it takes the name the same way: {@code applyComponents} with a patch of everything it gives back ({@code collectComponents}) plus the name, the
     * round trip vanilla makes when a block is placed from a pick-block copy. Its contents, lock and other components come back unchanged.</li>
     * <li>Any other block entity keeps the name among its unconsumed components, which vanilla saves and copies with it.</li>
     * </ul>
     */
    public static boolean rename(BlockEntity blockEntity, String name, @Nullable ServerPlayer player) {
        if (!(blockEntity.getLevel() instanceof ServerLevel level)) {
            return false;
        }
        if (refusal(blockEntity) != null) {
            return false;
        }
        String clean = clean(name);
        if (NeoForge.EVENT_BUS.post(new BlockRenameEvent(level, blockEntity.getBlockPos(), blockEntity, clean, player)).isCanceled()) {
            return false;
        }
        Component custom = clean.isEmpty() ? null : Component.literal(clean);
        if (blockEntity instanceof NamedBlock named) {
            named.setName(clean);
        } else if (blockEntity instanceof Nameable) {
            // As a patch, not as defaults: applyComponents keeps only a patch's unconsumed components on the block entity.
            DataComponentPatch.Builder all = DataComponentPatch.builder();
            for (TypedDataComponent<?> component : blockEntity.collectComponents()) {
                if (component.type() != DataComponents.CUSTOM_NAME) {
                    put(all, component);
                }
            }
            if (custom != null) {
                all.set(DataComponents.CUSTOM_NAME, custom);
            }
            blockEntity.applyComponents(DataComponentMap.EMPTY, all.build());
        } else {
            DataComponentMap.Builder kept = DataComponentMap.builder().addAll(blockEntity.components());
            kept.set(DataComponents.CUSTOM_NAME, custom);
            blockEntity.setComponents(kept.build());
        }
        blockEntity.setChanged();
        level.sendBlockUpdated(blockEntity.getBlockPos(), blockEntity.getBlockState(), blockEntity.getBlockState(), Block.UPDATE_CLIENTS);
        return true;
    }

    private static <T> void put(DataComponentPatch.Builder patch, TypedDataComponent<T> component) {
        patch.set(component.type(), component.value());
    }
}
