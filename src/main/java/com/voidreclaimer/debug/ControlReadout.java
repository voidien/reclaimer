package com.voidreclaimer.debug;

import com.voidreclaimer.api.control.ControlSetting;
import com.voidreclaimer.api.control.NamedBlock;
import com.voidreclaimer.api.holo.HoloReadout;
import com.voidreclaimer.control.BlockIdentity;
import com.voidreclaimer.control.BlockNames;
import com.voidreclaimer.control.BlockReadouts;
import com.voidreclaimer.control.ControlReach;
import com.voidreclaimer.control.Controls;
import com.voidreclaimer.registry.ModDataMaps;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Nameable;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;

/**
 * {@code /void_reclaimer debug control [pos]} (Control Panel plan PR 44): everything the Control tab knows of one block, in one command.
 * Where its name comes from, which readout kind reads it and why no other does, the lines its row shows, each setting with its value,
 * range or options and whether it is shown and active, and the {@link ControlReach} gate a write from the one who asks would stop at.
 * Read-only: the chunk is taken with {@code getChunkNow} before anything else is read, so an unloaded block loads nothing, and the block's
 * stable id is read with {@link BlockIdentity#existing}, never given. The gate line runs {@link ControlReach#check} as a write would, which
 * reads the far screens list as checked (dropping rows a loaded chunk shows gone, as opening the list does) and writes nothing to the block.
 */
public final class ControlReadout {
    private ControlReadout() {}

    /** What {@code player} (null for a source that is no player) sees of the block at {@code pos} in {@code level}. Loads no chunk. */
    public static List<String> lines(ServerLevel level, BlockPos pos, @Nullable ServerPlayer player) {
        String at = pos.getX() + ", " + pos.getY() + ", " + pos.getZ();
        LevelChunk chunk = level.isOutsideBuildHeight(pos) ? null
                : level.getChunkSource().getChunkNow(SectionPos.blockToSectionCoord(pos.getX()), SectionPos.blockToSectionCoord(pos.getZ()));
        if (chunk == null) {
            return List.of(at + " in " + level.dimension().location() + ": its chunk is not loaded, so nothing was read (and nothing loaded)");
        }
        BlockState state = chunk.getBlockState(pos);
        ResourceLocation block = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        BlockEntity blockEntity = chunk.getBlockEntity(pos, LevelChunk.EntityCreationType.CHECK);
        List<String> lines = new ArrayList<>();
        lines.add(block + " at " + at + (blockEntity == null ? ": no block entity, so no Control row, name or settings"
                : ", block id " + BlockIdentity.existing(blockEntity).map(Object::toString).orElse("none yet (given at its first reference)")));
        if (blockEntity != null) {
            lines.add("  name: " + nameSource(blockEntity));
        }
        lines.addAll(readout(level, pos, state));
        if (blockEntity != null) {
            List<Controls.Entry> settings = Controls.settingsOf(blockEntity);
            lines.add("  settings: " + (settings.isEmpty() ? "none" : settings.size()));
            settings.forEach(entry -> lines.add("    " + setting(entry, blockEntity)));
        }
        lines.add("  write gate: " + gate(player, level, pos, block));
        return lines;
    }

    /** Where {@link BlockNames#name} takes the block's name from, as it reads it: the first of these that has one. */
    static String nameSource(BlockEntity blockEntity) {
        String name = BlockNames.name(blockEntity);
        String source;
        if (blockEntity instanceof NamedBlock) {
            source = "its own (NamedBlock)";
        } else if (blockEntity instanceof Nameable nameable && nameable.getCustomName() != null) {
            source = "its custom name (Nameable)";
        } else if (blockEntity.components().get(DataComponents.CUSTOM_NAME) != null) {
            source = "its unconsumed minecraft:custom_name component";
        } else {
            source = "none of its own (the row shows the block's name)";
        }
        Component refusal = BlockNames.refusal(blockEntity);
        return (name == null ? "" : "\"" + name + "\", from ") + source + (refusal == null ? "" : "; takes no rename (control_panel_no_rename)");
    }

    /** The readout kind that reads the block and why no other does, then its row's lines ({@link BlockReadouts#rowLines}). */
    private static List<String> readout(ServerLevel level, BlockPos pos, BlockState state) {
        List<String> lines = new ArrayList<>();
        ResourceLocation mapped = state.getBlockHolder().getData(ModDataMaps.READOUT);
        HoloReadout<?> kind = BlockReadouts.kind(level, pos);
        List<String> row = BlockReadouts.rowLines(level, pos);
        if (mapped == null) {
            lines.add("  readout: device, as it has no void_reclaimer:readout entry (no other kind is asked)"
                    + (row.isEmpty() ? "; it stores no energy or fluid, so it reads nothing" : ""));
        } else if (kind == null) {
            lines.add("  readout: its entry names " + mapped + ", which is no readout kind (a gone addon's: kept, reads nothing)");
        } else {
            lines.add("  readout: " + mapped + ", by its void_reclaimer:readout entry (a mapped block is read by its entry's kind only), "
                    + (kind.titled() ? "titled (the row leaves out its first line)" : "not titled"));
        }
        lines.add("  row lines: " + (row.isEmpty() ? "none" : row.size()));
        row.forEach(line -> lines.add("    " + line));
        return lines;
    }

    /** "#order id (kind): value, what it shows[, hidden][, greyed]", read through the setting's own target type. */
    static String setting(Controls.Entry entry, BlockEntity blockEntity) {
        return describe(entry, entry.setting(), blockEntity);
    }

    private static <T extends BlockEntity> String describe(Controls.Entry entry, ControlSetting<T> setting, BlockEntity blockEntity) {
        T target = setting.target().cast(blockEntity);
        String kind = switch (setting) {
            case ControlSetting.Toggle<T> toggle -> "toggle): " + (toggle.read().test(target) ? "on" : "off");
            case ControlSetting.Choice<T> choice -> "choice of " + String.join(", ", choice.options()) + "): " + choice.read().apply(target);
            case ControlSetting.Slider<T> slider -> "slider " + number(slider.min(target)) + " to " + number(slider.max(target))
                    + ", step " + number(slider.step()) + "): " + number(slider.read().applyAsDouble(target));
        };
        return "#" + setting.order() + " " + entry.id() + " (" + kind + ", shows " + setting.display(target).getString()
                + (setting.shown(target) ? "" : ", hidden") + (setting.active(target) ? "" : ", greyed");
    }

    private static String number(double value) {
        return value == Math.rint(value) && Math.abs(value) < 1e15 ? Long.toString((long) value) : Double.toString(value);
    }

    /** The gate of {@link ControlReach#GATES} a write from {@code player} to the block would stop at, or "reached". */
    static String gate(@Nullable ServerPlayer player, ServerLevel level, BlockPos pos, ResourceLocation block) {
        if (player == null) {
            return "not checked (run it as a player: the gates read the player's body, grid and network)";
        }
        ControlReach.Reached reached = ControlReach.check(player, GlobalPos.of(level.dimension(), pos), block);
        return reached.reached() ? "reached (every gate passed: a write from you would act)"
                : "stops at gate " + reached.stoppedAt() + ", " + reached.gate() + " (says " + reached.refusal().getString() + ")";
    }

    public static int command(CommandSourceStack source, BlockPos pos) {
        lines(source.getLevel(), pos, source.getPlayer()).forEach(line -> source.sendSuccess(() -> Component.literal(line), false));
        return 1;
    }

    /** The block under the crosshair ({@link SectionReadout#lookedPos}). */
    public static int looked(CommandSourceStack source) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        BlockPos pos = SectionReadout.lookedPos(source);
        return pos == null ? 0 : command(source, pos);
    }
}
