package com.voidreclaimer.monolith;

import com.voidreclaimer.Config;
import com.voidreclaimer.api.VoidReclaimerRegistries;
import com.voidreclaimer.api.event.VillageHouseBuiltEvent;
import com.voidreclaimer.api.monolith.HouseDesign;
import com.voidreclaimer.registry.ModBlocks;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.OptionalInt;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Villagers building around a Data Monolith, a house at a time: a block at a time while someone is near enough to watch, and the rest at once when
 * nobody is, so a player who comes back finds what went up while they were away. A house that has lost blocks goes back to being built.
 * Villagers set blocks only where a spot is empty or holds Earth's own ground: a new house goes where nothing is in the way, and
 * anything a player puts in or by a house later, they build round.
 */
public final class VillageBuilder {
    /** Blocks are set with no neighbour updates: half a door or a bed would otherwise fall apart before its other half arrives. */
    private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
    private static final int MOST_FOUNDATION = 8;

    private VillageBuilder() {}

    /** One step of {@code monolith}'s village at game time {@code now}. */
    public static void tick(ServerLevel level, MonolithBlockEntity monolith, long now) {
        Village village = monolith.village();
        Registry<HouseDesign> designs = level.registryAccess().registryOrThrow(VoidReclaimerRegistries.HOUSE_DESIGN);
        OptionalInt building = village.building();
        if (building.isPresent()) {
            build(level, monolith, designs, building.getAsInt(), now);
        } else if (!lookForDamage(level, monolith, designs) && now >= village.nextHouseAt() && village.houses().size() < monolith.housesAllowed()) {
            begin(level, monolith, designs, now);
        }
    }

    private static void build(ServerLevel level, MonolithBlockEntity monolith, Registry<HouseDesign> designs, int index, long now) {
        Village village = monolith.village();
        Village.House house = village.houses().get(index);
        HouseDesign design = designs.get(house.design());
        if (design == null) {
            // Its file has gone from the datapack: nothing can say what it was, so it stands as it is.
            monolith.setVillage(village.withHouse(index, new Village.House(house.corner(), house.design(), house.placed(), true)));
            return;
        }
        List<HouseDesign.Cell> cells = design.cells();
        BlockPos corner = house.corner();
        boolean watched = level.hasNearbyAlivePlayer(corner.getX(), corner.getY(), corner.getZ(), Config.MONOLITH_WATCH_RANGE.get());
        int placed = house.placed();
        while (placed < cells.size()) {
            HouseDesign.Cell cell = cells.get(placed++);
            BlockPos pos = corner.offset(cell.at());
            BlockState there = level.getBlockState(pos);
            if (!there.is(cell.state().getBlock()) && clears(there)) {
                level.setBlock(pos, cell.state(), FLAGS);
                if (watched) {
                    level.playSound(null, pos, cell.state().getSoundType(level, pos, null).getPlaceSound(), SoundSource.BLOCKS, 0.7f, 1f);
                    break;
                }
            }
        }
        boolean finished = placed >= cells.size();
        Village next = village.withHouse(index, new Village.House(corner, house.design(), placed, finished));
        monolith.setVillage(finished ? next.nextAt(Math.max(next.nextHouseAt(), now - Config.MONOLITH_HOUSE_GAP_TICKS.get()) + Config.MONOLITH_HOUSE_GAP_TICKS.get()) : next);
        if (finished) {
            level.playSound(null, corner, SoundEvents.VILLAGER_WORK_MASON, SoundSource.NEUTRAL, 1f, 1f);
            NeoForge.EVENT_BUS.post(new VillageHouseBuiltEvent(level, monolith.getBlockPos(), corner, house.design()));
        }
    }

    private static void begin(ServerLevel level, MonolithBlockEntity monolith, Registry<HouseDesign> designs, long now) {
        List<ResourceLocation> ids = designs.keySet().stream().sorted(Comparator.comparing(ResourceLocation::toString)).toList();
        if (ids.isEmpty()) {
            return;
        }
        ResourceLocation id = ids.get(level.getRandom().nextInt(ids.size()));
        HouseDesign design = designs.get(id);
        Village village = monolith.village();
        List<int[]> taken = new ArrayList<>();
        for (Village.House house : village.houses()) {
            HouseDesign other = designs.get(house.design());
            taken.add(new int[] {house.corner().getX(), house.corner().getZ(), other == null ? 0 : other.width(), other == null ? 0 : other.depth()});
        }
        BlockPos middle = monolith.getBlockPos();
        for (int site = 0; site < HouseSites.count(); site++) {
            BlockPos offset = HouseSites.offset(site);
            int x = middle.getX() + offset.getX() - design.width() / 2;
            int z = middle.getZ() + offset.getZ() - design.depth() / 2;
            if (HouseSites.inSector(monolith.sector(), x, z, design.width(), design.depth()) && HouseSites.clear(x, z, design.width(), design.depth(), taken)) {
                if (!level.hasChunkAt(new BlockPos(x, middle.getY(), z)) || !level.hasChunkAt(new BlockPos(x + design.width(), middle.getY(), z + design.depth()))) {
                    return;
                }
                BlockPos corner = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x + design.width() / 2, z + design.depth() / 2), z);
                if (!roomFor(level, corner, design)) {
                    continue;
                }
                foundation(level, corner, design);
                monolith.setVillage(village.with(new Village.House(corner, id, 0, false)));
                return;
            }
        }
    }

    /** Fills in under the floor where the ground falls away, and only a little: a house on a cliff's edge may overhang. */
    private static void foundation(ServerLevel level, BlockPos corner, HouseDesign design) {
        for (int x = 0; x < design.width(); x++) {
            for (int z = 0; z < design.depth(); z++) {
                BlockPos.MutableBlockPos pos = corner.offset(x, -1, z).mutable();
                for (int down = 0; down < MOST_FOUNDATION && level.getBlockState(pos).canBeReplaced(); down++) {
                    level.setBlock(pos, Blocks.DIRT.defaultBlockState(), FLAGS);
                    pos.move(0, -1, 0);
                }
            }
        }
    }

    /** Puts a finished house that has lost a block back to being built, and says if it did: what they have comes before anything new. It only looks in chunks that are there. */
    private static boolean lookForDamage(ServerLevel level, MonolithBlockEntity monolith, Registry<HouseDesign> designs) {
        Village village = monolith.village();
        for (int index = 0; index < village.houses().size(); index++) {
            Village.House house = village.houses().get(index);
            HouseDesign design = designs.get(house.design());
            if (design != null && level.hasChunkAt(house.corner()) && damaged(level, house, design)) {
                monolith.setVillage(village.withHouse(index, new Village.House(house.corner(), house.design(), 0, false)));
                return true;
            }
        }
        return false;
    }

    /**
     * By block alone: a door a villager has opened hasn't been damaged. Only a block they could set again counts as lost: what a player
     * put in its place stays, and the house stands round it.
     */
    static boolean damaged(ServerLevel level, Village.House house, HouseDesign design) {
        return design.cells().stream().anyMatch(cell -> {
            BlockState there = level.getBlockState(house.corner().offset(cell.at()));
            return !there.is(cell.state().getBlock()) && clears(there);
        });
    }

    /**
     * Whether villagers may set a house's block where {@code state} stands: an empty spot, or Earth's own ground
     * ({@code #void_reclaimer:village_clears}). Never a block that holds anything, never a player's work.
     */
    public static boolean clears(BlockState state) {
        return !state.hasBlockEntity() && (state.canBeReplaced() || state.is(ModBlocks.VILLAGE_CLEARS));
    }

    /** Whether a house fits at {@code corner} without building round anything: every block it sets goes where villagers may set one. */
    private static boolean roomFor(ServerLevel level, BlockPos corner, HouseDesign design) {
        return design.cells().stream().allMatch(cell -> {
            BlockState there = level.getBlockState(corner.offset(cell.at()));
            return there.is(cell.state().getBlock()) || clears(there);
        });
    }
}
