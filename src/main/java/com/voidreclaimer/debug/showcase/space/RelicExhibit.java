package com.voidreclaimer.debug.showcase.space;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.relic.RelicDesign;
import com.voidreclaimer.debug.showcase.Exhibit;
import com.voidreclaimer.debug.showcase.Footprint;
import com.voidreclaimer.debug.showcase.Plan;
import com.voidreclaimer.debug.showcase.ShowcaseGrid;
import com.voidreclaimer.debug.showcase.Site;
import com.voidreclaimer.debug.showcase.Wing;
import com.voidreclaimer.registry.ModItems;
import com.voidreclaimer.relic.RelicCoreBlockEntity;
import com.voidreclaimer.relic.RelicField;
import com.voidreclaimer.relic.RelicLockerBlockEntity;
import com.voidreclaimer.relic.Relics;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;

/**
 * One wreck of each design, built by the code that writes wrecks into the world ({@link Relics#build}, {@link Relics#write}) from a fixed
 * seed, so a rebuild is the same wreck: its lockers with their loot tables, its prize, its core. A big one is written a chunk a tick.
 * Each design of today has a fixed slot; a design a pack adds is not shown.
 */
public final class RelicExhibit implements Exhibit {
    /**
     * Where a wreck's front is, from the anchor, at the furthest forward: a deep one is centred on the anchor instead. How far in front of
     * that its room starts, for the walkway, and how high its lowest block floats.
     */
    private static final int FRONT = -12;
    private static final int GAP = SpaceParts.WALK_DEPTH + 2;
    private static final int LIFT = 2;

    /**
     * A design as the showcase shows it.
     *
     * @param path    its id in our namespace
     * @param turns   quarter turns: the long way along x for a wreck too long for its room's depth
     * @param width   its size along x, y and z once turned, at least, from its fixed seed
     * @param lockers how many lockers it has, which its label says and its check holds it to
     * @param core    whether it has a data core
     * @param about   its label's first lines: what it is and where it lies
     */
    record Design(String path, int slot, int span, int turns, int width, int height, int depth, int lockers, boolean core, List<String> about) {}

    static final List<Design> DESIGNS = List.of(
            new Design("ark", 3, 1, 0, 37, 25, 53, 6, true, List.of("Ark: a large ship that fled Earth", "Lies from 6,000 blocks out from spawn")),
            new Design("cargo_section", 4, 1, 0, 11, 10, 23, 6, true, List.of("Cargo section: torn off a long ship, crates", "still clamped in its frame")),
            new Design("comms_buoy", 5, 1, 0, 9, 13, 9, 2, false, List.of("Comms buoy: an earlier AI's relay, adrift", "Lies anywhere out from spawn")),
            new Design("crashed_skiff", 6, 1, 0, 15, 11, 22, 2, false, List.of("Crashed skiff: a small ship that never got", "off Earth; there it lies half buried")),
            new Design("crashed_transport", 7, 1, 0, 22, 15, 30, 3, true, List.of("Crashed transport: a ship that never got", "off Earth; there it lies half buried")),
            new Design("escape_pod", 8, 1, 0, 9, 8, 11, 2, false, List.of("Escape pod: a small ship's last way out", "Lies anywhere out from spawn")),
            new Design("great_ark", 9, 3, 1, 106, 37, 57, 13, true, List.of("Great ark: the biggest ship that fled Earth", "Lies from 12,000 blocks out from spawn")),
            new Design("great_mind", 12, 3, 0, 119, 124, 121, 11, true, List.of("Great mind: the biggest of the earlier AIs", "Lies from 12,000 blocks out from spawn")),
            new Design("hulk", 15, 1, 0, 25, 16, 44, 4, true, List.of("Hulk: an AI's shell on a ship's frame;", "only its logs say which it was")),
            new Design("lattice", 16, 1, 0, 31, 24, 33, 2, true, List.of("Lattice: a ship's plates on an AI's frame;", "only its logs say which it was")),
            new Design("node", 17, 1, 0, 31, 22, 29, 2, true, List.of("Node: a mid-sized earlier AI", "Lies from 2,500 blocks out from spawn")),
            new Design("overseer", 18, 2, 0, 62, 44, 63, 5, true, List.of("Overseer: a large earlier AI", "Lies from 6,000 blocks out from spawn")),
            new Design("probe", 20, 1, 0, 19, 13, 19, 1, false, List.of("Probe: a small earlier AI", "Lies anywhere out from spawn")),
            new Design("skiff", 21, 1, 0, 17, 11, 24, 2, false, List.of("Skiff: a small ship that fled Earth", "Lies anywhere out from spawn")),
            new Design("transport", 22, 1, 0, 25, 16, 34, 3, true, List.of("Transport: a mid-sized ship that fled Earth", "Lies from 2,500 blocks out from spawn")));

    public static final List<RelicExhibit> ALL = DESIGNS.stream().map(RelicExhibit::new).toList();

    private final Design design;
    private final int front;
    private final Footprint bounds;

    private RelicExhibit(Design design) {
        this.design = design;
        this.front = Math.min(FRONT, -design.depth() / 2);
        int half = Math.min(ShowcaseGrid.SLOT_PITCH * design.span() / 2 - 4, design.width() / 2 + 3);
        this.bounds = new Footprint(-half, -2, front - GAP, half - 1, LIFT + design.height() + 2, Math.max(front + design.depth() + 2, 8));
    }

    /** The fixed seed of a design's wreck, the same in every world. */
    static long seedOf(String path) {
        return UUID.nameUUIDFromBytes(("void_reclaimer:showcase/relic/" + path).getBytes(StandardCharsets.UTF_8)).getMostSignificantBits();
    }

    Design design() {
        return design;
    }

    ResourceLocation designId() {
        return VoidReclaimer.id(design.path());
    }

    @Override
    public String id() {
        return "relic_" + design.path();
    }

    @Override
    public Wing wing() {
        return Wing.SPACE;
    }

    @Override
    public int slot() {
        return design.slot();
    }

    @Override
    public int span() {
        return design.span();
    }

    @Override
    public Footprint bounds() {
        return bounds;
    }

    @Override
    public int testTicks() {
        return design.span() > 1 ? 440 : 300;
    }

    @Override
    public List<String> label() {
        List<String> lines = new ArrayList<>(design.about());
        String lockers = design.lockers() == 1 ? "1 locker" : design.lockers() + " lockers";
        if (design.core()) {
            lines.add(lockers + " of loot, one with its prize, and");
            lines.add("a data core: the Salvage Tool takes it whole");
        } else {
            lines.add(lockers + " of loot; no core: its logs");
            lines.add("are data shards in its lockers");
        }
        lines.add("The Cutting Torch cuts its hull apart");
        lines.add("Out in space the Relic Scanner and the");
        lines.add("Wreck Finder lead you to wrecks like this");
        return lines;
    }

    @Override
    public List<ItemStack> supplies(ServerLevel level) {
        return List.of(new ItemStack(ModItems.RELIC_SCANNER.get()), new ItemStack(ModItems.WRECK_FINDER.get()),
                new ItemStack(ModItems.SALVAGE_TOOL.get()), new ItemStack(ModItems.CUTTING_TORCH.get()));
    }

    /** This world's entry for the design, or null if no pack has it. */
    @Nullable
    Relics.Entry entry(ServerLevel level) {
        return Relics.designs(level.registryAccess()).stream().filter(entry -> entry.id().equals(designId())).findFirst().orElse(null);
    }

    /**
     * Every block of the wreck at {@code site}: built from its fixed seed, then moved so it floats behind the walkway, centred across,
     * {@value #LIFT} blocks up. A wreck is the same wherever it is built, so moving the blocks is building it there.
     */
    List<Relics.Placed> blocks(Site site, Relics.Entry entry) {
        RelicField.Spot spot = new RelicField.Spot(0, 0, site.anchor(), seedOf(design.path()), design.turns());
        List<Relics.Placed> built = Relics.build(site.level().getServer(), spot, entry);
        if (built.isEmpty()) {
            return built;
        }
        BoundingBox box = BoundingBox.encapsulatingPositions(built.stream().map(Relics.Placed::at).toList()).orElseThrow();
        BlockPos shift = new BlockPos(site.anchor().getX() - Math.floorDiv(box.minX() + box.maxX(), 2), site.anchor().getY() + LIFT - box.minY(),
                site.anchor().getZ() + front - box.minZ());
        return built.stream().map(block -> new Relics.Placed(block.at().offset(shift), block.state(), block.tag())).toList();
    }

    @Override
    public void plan(Site site, Plan plan) {
        SpaceParts.walkway(plan, bounds);
        Relics.Entry entry = entry(site.level());
        if (entry == null) {
            return;
        }
        List<Relics.Placed> blocks = blocks(site, entry);
        // A chunk's share a tick, as the world writes a wreck chunk by chunk; each share sees the whole list, so the prize is the same locker.
        Map<Long, Integer> chunks = new LinkedHashMap<>();
        blocks.forEach(block -> chunks.merge(ChunkPos.asLong(block.at().getX() >> 4, block.at().getZ() >> 4), 1, Integer::sum));
        for (long chunk : chunks.keySet()) {
            int x = ChunkPos.getX(chunk);
            int z = ChunkPos.getZ(chunk);
            plan.then("write the wreck in chunk " + x + " " + z,
                    at -> Relics.write(at.level(), entry, blocks, pos -> pos.getX() >> 4 == x && pos.getZ() >> 4 == z));
        }
    }

    @Override
    public List<String> check(Site site) {
        List<String> problems = new ArrayList<>();
        ServerLevel level = site.level();
        Relics.Entry entry = entry(level);
        if (entry == null) {
            return List.of("this world has no design " + designId());
        }
        RelicDesign relic = entry.design();
        List<Relics.Placed> blocks = blocks(site, entry);
        if (blocks.isEmpty()) {
            return List.of(designId() + " builds no blocks");
        }
        BoundingBox room = site.bounds();
        int outside = 0;
        int wrong = 0;
        int lockers = 0;
        int cores = 0;
        for (Relics.Placed block : blocks) {
            if (!room.isInside(block.at()) || block.at().getZ() < site.anchor().getZ() + bounds.minZ() + SpaceParts.WALK_DEPTH) {
                outside++;
            }
            if (!level.getBlockState(block.at()).is(block.state().getBlock())) {
                wrong++;
                continue;
            }
            if (level.getBlockEntity(block.at()) instanceof RelicLockerBlockEntity locker) {
                lockers++;
                if (locker.getLootTable() == null) {
                    problems.add("the locker at " + block.at().toShortString() + " has no loot table");
                }
            }
            if (level.getBlockEntity(block.at()) instanceof RelicCoreBlockEntity core) {
                cores++;
                if (!relic.kind().equals(core.kind())) {
                    problems.add("the core at " + block.at().toShortString() + " holds " + core.kind() + ", not " + relic.kind());
                }
            }
        }
        if (outside > 0) {
            problems.add(outside + " of its " + blocks.size() + " blocks lie outside its room or over its walkway: widen " + design.path() + "'s size");
        }
        if (wrong > 0) {
            problems.add(wrong + " of its " + blocks.size() + " blocks are not what Relics.build put there");
        }
        if (lockers != design.lockers() || (cores > 0) != design.core()) {
            problems.add("its label says " + design.lockers() + " lockers and " + (design.core() ? "a core" : "no core") + ", the wreck has "
                    + lockers + " lockers and " + cores + " cores");
        }
        List<ItemEntity> loose = level.getEntitiesOfClass(ItemEntity.class, AABB.of(room));
        if (!loose.isEmpty()) {
            problems.add(loose.size() + " loose items lie in its room: a build spilled loot");
        }
        return problems;
    }
}
