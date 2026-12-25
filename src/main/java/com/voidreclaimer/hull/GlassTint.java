package com.voidreclaimer.hull;

import com.voidreclaimer.body.MayBuild;
import java.util.Locale;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.EnumProperty;

/**
 * The tint of a window's glass (windows-domes, 2026-12-25; the owner's answers n1225d-windows and n1225d-tint: any dye, a colour only): clear, or
 * one of the game's sixteen dyes. It lets as much light and sight through as clear glass does. A window saved before there was a tint is clear.
 */
public enum GlassTint implements StringRepresentable {
    CLEAR(null),
    WHITE(DyeColor.WHITE), ORANGE(DyeColor.ORANGE), MAGENTA(DyeColor.MAGENTA), LIGHT_BLUE(DyeColor.LIGHT_BLUE), YELLOW(DyeColor.YELLOW), LIME(DyeColor.LIME),
    PINK(DyeColor.PINK), GRAY(DyeColor.GRAY), LIGHT_GRAY(DyeColor.LIGHT_GRAY), CYAN(DyeColor.CYAN), PURPLE(DyeColor.PURPLE), BLUE(DyeColor.BLUE), BROWN(DyeColor.BROWN),
    GREEN(DyeColor.GREEN), RED(DyeColor.RED), BLACK(DyeColor.BLACK);

    /** A window's tint, in its state: so every client sees it with the block, and a ship or a print carries it. */
    public static final EnumProperty<GlassTint> TINT = EnumProperty.create("tint", GlassTint.class);

    private final String id = name().toLowerCase(Locale.ROOT);
    @Nullable
    private final DyeColor dye;

    GlassTint(@Nullable DyeColor dye) {
        this.dye = dye;
    }

    @Override
    public String getSerializedName() {
        return id;
    }

    /** The dye that gives this tint; null for clear glass. */
    @Nullable
    public DyeColor dye() {
        return dye;
    }

    public static GlassTint of(DyeColor dye) {
        return values()[dye.ordinal() + 1];
    }

    /** The tint {@code id} is saved as; clear for one that is no tint. */
    public static GlassTint byName(String id) {
        for (GlassTint tint : values()) {
            if (tint.id.equals(id)) {
                return tint;
            }
        }
        return CLEAR;
    }

    /** The 0xRRGGBB its glass is multiplied by. */
    public int colour() {
        return dye == null ? 0xFFFFFF : dye.getTextureDiffuseColor() & 0xFFFFFF;
    }

    /** The tint the dye {@code stack} would give glass that is {@code now}; null for no dye, or for the one it has. */
    @Nullable
    static GlassTint next(ItemStack stack, GlassTint now) {
        DyeColor colour = DyeColor.getColor(stack);
        return colour == null || of(colour) == now ? null : of(colour);
    }

    /** A click with {@code stack} on a window: a dye of another colour tints it, one dye a window, as a ship light takes its colour. Any other click goes on. */
    static ItemInteractionResult use(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player) {
        GlassTint tint = next(stack, state.getValue(TINT));
        if (tint == null || !MayBuild.at(player, level, pos)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (!level.isClientSide()) {
            level.setBlock(pos, state.setValue(TINT, tint), Block.UPDATE_ALL);
            level.playSound(null, pos, SoundEvents.DYE_USE, SoundSource.BLOCKS, 1.0F, 1.0F);
            stack.consume(1, player);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide());
    }
}
