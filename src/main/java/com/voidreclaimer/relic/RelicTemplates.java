package com.voidreclaimer.relic;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.relic.RelicShape;
import com.voidreclaimer.mixin.StructureTemplateAccessor;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.RandomizableContainer;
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
    /** The most cells, walls and all, of a room behind a Sealed Door. */
    private static final int ROOM = 256;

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
        Set<BlockPos> air = new HashSet<>();
        List<Relics.Placed> placed = new ArrayList<>(blocks.size());
        for (StructureTemplate.StructureBlockInfo block : blocks) {
            BlockPos cell = block.pos().subtract(centre);
            if (block.state().isAir()) {
                air.add(cell);
                placed.add(placed(block, cell, middle, rotation));
            } else {
                byCell.put(cell, block);
                solid.add(new RelicShape.Cell(cell, block.state().hasBlockEntity() ? KEPT : SOLID));
            }
        }
        Set<BlockPos> walls = roomWalls(byCell, air);
        if (!walls.isEmpty()) {
            solid.replaceAll(cell -> walls.contains(cell.at()) ? new RelicShape.Cell(cell.at(), KEPT) : cell);
        }
        for (RelicShape.Cell cell : RelicDamage.apply(solid, damage, Math.max(size.getX(), size.getZ()), random, KEPT::equals)) {
            placed.add(placed(byCell.get(cell.at()), cell.at(), middle, rotation));
        }
        return placed;
    }

    /**
     * The blocks that shut in the room behind each Sealed Door of a template (template-locked-room): the damage leaves them, or most rooms would
     * have a hole beside the door only a woken wreck opens. A room is the drawn air, and what has a block entity, that can be reached from
     * behind the door; one that is open somewhere, or bigger than {@link #ROOM} cells, is no room and keeps nothing.
     */
    private static Set<BlockPos> roomWalls(Map<BlockPos, StructureTemplate.StructureBlockInfo> solid, Set<BlockPos> air) {
        Set<BlockPos> walls = new HashSet<>();
        solid.forEach((at, block) -> {
            if (block.state().getBlock() instanceof WreckDoorBlock) {
                walls.addAll(wallsFrom(at.relative(block.state().getValue(WreckDoorBlock.FACING).getOpposite()), solid, air));
            }
        });
        return walls;
    }

    private static Set<BlockPos> wallsFrom(BlockPos inside, Map<BlockPos, StructureTemplate.StructureBlockInfo> solid, Set<BlockPos> air) {
        Set<BlockPos> room = new HashSet<>(Set.of(inside));
        Set<BlockPos> walls = new HashSet<>();
        Deque<BlockPos> next = new ArrayDeque<>(room);
        while (!next.isEmpty()) {
            BlockPos at = next.poll();
            StructureTemplate.StructureBlockInfo block = solid.get(at);
            if (block == null && !air.contains(at) || room.size() > ROOM) {
                return Set.of();
            }
            if (block != null && (!block.state().hasBlockEntity() || block.state().getBlock() instanceof WreckDoorBlock)) {
                walls.add(at);
                continue;
            }
            for (Direction way : Direction.values()) {
                BlockPos beside = at.relative(way);
                if (room.add(beside)) {
                    next.add(beside);
                }
            }
        }
        return walls;
    }

    /** A container that was saved with a loot table of its own keeps it, as the cache of a drawn locked room does. */
    private static Relics.Placed placed(StructureTemplate.StructureBlockInfo block, BlockPos cell, BlockPos middle, Rotation rotation) {
        ResourceLocation loot = block.nbt() == null ? null : ResourceLocation.tryParse(block.nbt().getString(RandomizableContainer.LOOT_TABLE_TAG));
        return new Relics.Placed(middle.offset(cell.rotate(rotation)), block.state().rotate(rotation), block.nbt(),
                loot == null || loot.getPath().isEmpty() ? null : ResourceKey.create(Registries.LOOT_TABLE, loot));
    }
}
