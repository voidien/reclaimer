package com.voidreclaimer.relic;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.relic.RelicShape;
import com.voidreclaimer.mixin.StructureTemplateAccessor;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;

/**
 * A wreck made from a structure template, which anyone can build in game with a Structure Block. It comes down to the same list of blocks as a wreck
 * built from parts, so the rest doesn't know the difference: {@link RelicDamage} goes over it, each chunk writes its share, and every chunk has the same
 * list to agree on. A template's entities are left out, and its air is written, so a wreck buried in rock keeps its rooms.
 */
public final class RelicTemplates {
    /** The block of a template, as a part {@link RelicDamage} can tell apart. */
    private static final String SOLID = RelicShape.HULL;
    /** Whatever has a block entity: a locker or a core, and it survives. */
    private static final String KEPT = RelicShape.LOCKER;

    private RelicTemplates() {}

    /** Every block of the template {@code id} around {@code middle}, with {@code damage} done. Empty, and logged, if there is no such template. */
    static List<Relics.Placed> build(StructureTemplateManager templates, ResourceLocation id, float damage, BlockPos middle, Rotation rotation, RandomSource random) {
        StructureTemplate template = templates.get(id).orElse(null);
        List<StructureTemplate.Palette> palettes = template == null ? List.of() : ((StructureTemplateAccessor) template).void_reclaimer$palettes();
        if (palettes.isEmpty()) {
            VoidReclaimer.LOGGER.warn("A relic's template {} is missing or empty", id);
            return List.of();
        }
        Vec3i size = template.getSize();
        BlockPos centre = new BlockPos(size.getX() / 2, size.getY() / 2, size.getZ() / 2);
        List<StructureTemplate.StructureBlockInfo> blocks = palettes.get(random.nextInt(palettes.size())).blocks();
        Map<BlockPos, StructureTemplate.StructureBlockInfo> byCell = new HashMap<>();
        List<RelicShape.Cell> solid = new ArrayList<>();
        List<Relics.Placed> placed = new ArrayList<>(blocks.size());
        for (StructureTemplate.StructureBlockInfo block : blocks) {
            BlockPos cell = block.pos().subtract(centre);
            if (block.state().isAir()) {
                placed.add(placed(block, cell, middle, rotation));
            } else {
                byCell.put(cell, block);
                solid.add(new RelicShape.Cell(cell, block.state().hasBlockEntity() ? KEPT : SOLID));
            }
        }
        for (RelicShape.Cell cell : RelicDamage.apply(solid, damage, Math.max(size.getX(), size.getZ()), random, KEPT::equals)) {
            placed.add(placed(byCell.get(cell.at()), cell.at(), middle, rotation));
        }
        return placed;
    }

    private static Relics.Placed placed(StructureTemplate.StructureBlockInfo block, BlockPos cell, BlockPos middle, Rotation rotation) {
        return new Relics.Placed(middle.offset(cell.rotate(rotation)), block.state().rotate(rotation), block.nbt());
    }
}
