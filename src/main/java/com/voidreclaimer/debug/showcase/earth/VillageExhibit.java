package com.voidreclaimer.debug.showcase.earth;

import com.voidreclaimer.debug.TestScenes;
import com.voidreclaimer.debug.VillageReadout;
import com.voidreclaimer.debug.showcase.Exhibit;
import com.voidreclaimer.debug.showcase.Footprint;
import com.voidreclaimer.debug.showcase.Plan;
import com.voidreclaimer.debug.showcase.ShowcaseGrid;
import com.voidreclaimer.debug.showcase.Site;
import com.voidreclaimer.debug.showcase.Supplies;
import com.voidreclaimer.debug.showcase.Wing;
import com.voidreclaimer.earth.EarthRestoration;
import com.voidreclaimer.earth.RuinedEarth;
import com.voidreclaimer.earth.RuinedTerrain;
import com.voidreclaimer.earth.SectorMap;
import com.voidreclaimer.earth.Sectors;
import com.voidreclaimer.monolith.MonolithBlockEntity;
import com.voidreclaimer.monolith.Monoliths;
import com.voidreclaimer.monolith.Villagers;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModItems;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.AABB;

/**
 * A healed sector with its village: sector 10 healed chunk by chunk as a Spire's pulse heals (the owner's answer: one healed sector), a
 * Data Monolith raised in its middle with the mod's own debug tools ({@link VillageReadout}), powered once so the villagers build their
 * houses and come to them, then left dark with power in its chest. A GameTest sets {@link Site#SKIP_HEAL} and marks the sector itself.
 */
final class VillageExhibit implements Exhibit {
    static final int SECTOR = 10;
    private static final int HALF = 28;
    /** The first ring of houses stands this far out, and a house is at most 7 across: the room holds every house a dark village has. */
    private static final int MONOLITH_PAD = 3;

    @Override
    public String id() {
        return "earth_village";
    }

    @Override
    public Wing wing() {
        return Wing.EARTH;
    }

    @Override
    public int slot() {
        return 3;
    }

    @Override
    public ResourceKey<Level> dimension() {
        return RuinedEarth.DIMENSION;
    }

    @Override
    public boolean needsEntities() {
        return true;
    }

    @Override
    public int testTicks() {
        return 800;
    }

    /** The Monolith is 24 tall; the first ring of houses stands 16 out. */
    @Override
    public Footprint bounds() {
        return new Footprint(-HALF, -24, -HALF, HALF, 30, HALF);
    }

    @Override
    public BlockPos slotAnchor(ShowcaseGrid grid) {
        return SpireExhibit.centre(SECTOR, RuinedTerrain.BASE_Y + 1);
    }

    @Override
    public BlockPos anchor(ServerLevel level, BlockPos slotAnchor) {
        return slotAnchor.atY(EarthGround.surface(level, slotAnchor.getX(), slotAnchor.getZ()) + 1);
    }

    @Override
    public List<String> label() {
        return List.of("Data Monolith on healed ground, sector 10",
                "Villagers came back to it and built houses",
                "It is dark now: set the creative energy block",
                "from the chest against it to light it",
                "Lit, it builds more houses as trust grows,",
                "calls a villager to each, and leaves a tribute",
                "in its slots each day. Shield pylons need all",
                "16 sectors healed, so none stand here yet");
    }

    @Override
    public List<ItemStack> supplies(ServerLevel level) {
        return List.of(Supplies.creativeEnergy(1), new ItemStack(ModItems.PLANETARY_GRID.get()));
    }

    @Override
    public void plan(Site site, Plan plan) {
        plan.then("send the last build's villagers away", VillageExhibit::sendAway);
        BlockPos label = site.labelPos().subtract(site.anchor());
        EarthGround.regrow(plan, site, EarthGround.levelled(site, site.anchor().getY() - 1,
                new BlockPos(-MONOLITH_PAD, 0, -MONOLITH_PAD), new BlockPos(MONOLITH_PAD, 0, MONOLITH_PAD),
                label.offset(-3, 0, -2), label.offset(11, 0, 2)));
        if (!site.flag(Site.SKIP_HEAL) && !SectorMap.of(site.level()).isRestored(SECTOR)) {
            int minX = Sectors.minX(SECTOR) >> 4;
            int minZ = Sectors.minZ(SECTOR) >> 4;
            int chunks = Sectors.SIZE >> 4;
            for (int x = minX; x < minX + chunks; x++) {
                for (int z = minZ; z < minZ + chunks; z++) {
                    int chunkX = x;
                    int chunkZ = z;
                    plan.then("heal chunk " + chunkX + " " + chunkZ, at -> EarthGround.healChunk(at.level(), SECTOR, chunkX, chunkZ));
                }
            }
        }
        plan.then("mark the sector healed", at -> EarthRestoration.restore(at.level(), SECTOR));
        plan.then("set the Monolith", at -> at.level().setBlock(at.anchor(), ModBlocks.DATA_MONOLITH.get().defaultBlockState(), Block.UPDATE_ALL));
        plan.then("raise the Monolith", at -> VillageReadout.raise(at.level(), require(at)));
        plan.until("the Monolith rising", at -> monolith(at) != null && monolith(at).raised(), at -> {}, 100);
        plan.then("power it once", at -> VillageReadout.power(require(at)));
        plan.until("the houses going up", at -> {
            MonolithBlockEntity monolith = require(at);
            return monolith.village().building().isEmpty() && monolith.village().finished() >= monolith.housesAllowed();
        }, at -> {
            MonolithBlockEntity monolith = require(at);
            VillageReadout.power(monolith);
            VillageReadout.hurry(at.level(), monolith);
        }, 900);
        plan.until("the villagers coming", at -> {
            MonolithBlockEntity monolith = require(at);
            return Villagers.around(at.level(), monolith).size() >= monolith.village().finished();
        }, at -> VillageReadout.power(require(at)), 400);
        plan.then("leave it dark", at -> {
            MonolithBlockEntity monolith = require(at);
            // Tagged, so the next build sends them away with the rest of the showcase's entities.
            Villagers.around(at.level(), monolith).forEach(villager -> villager.addTag(Plan.TAG));
            // Its buffer emptied as /data would, so it goes dark at once and the village stands as it is until someone powers it.
            CompoundTag saved = monolith.saveWithoutMetadata(at.level().registryAccess());
            saved.putInt("energy", 0);
            monolith.loadWithComponents(saved, at.level().registryAccess());
            monolith.setChanged();
        });
    }

    /** The survivors a last build called, wherever they wandered in the sector's loaded chunks. */
    private static void sendAway(Site site) {
        AABB sector = new AABB(Sectors.minX(SECTOR), site.level().getMinBuildHeight(), Sectors.minZ(SECTOR),
                Sectors.minX(SECTOR) + Sectors.SIZE, site.level().getMaxBuildHeight(), Sectors.minZ(SECTOR) + Sectors.SIZE);
        site.level().getEntitiesOfClass(Villager.class, sector, villager -> villager.getTags().contains(Villagers.TAG)).forEach(Villager::discard);
    }

    @Nullable
    static MonolithBlockEntity monolith(Site site) {
        return site.level().getBlockEntity(site.anchor()) instanceof MonolithBlockEntity monolith ? monolith : null;
    }

    private static MonolithBlockEntity require(Site site) {
        MonolithBlockEntity monolith = monolith(site);
        if (monolith == null) {
            throw new IllegalStateException("no Monolith at " + site.anchor());
        }
        return monolith;
    }

    @Override
    public TestScenes.View view(Site site) {
        return EarthGround.standing(site, 0, bounds().minZ() - 8, 0f, -15f);
    }

    @Override
    public List<String> check(Site site) {
        List<String> problems = new ArrayList<>(EarthGround.problems(site));
        if (!SectorMap.of(site.level()).isRestored(SECTOR)) {
            problems.add("sector " + SECTOR + " is not healed");
        }
        MonolithBlockEntity monolith = monolith(site);
        if (monolith == null) {
            problems.add("no Monolith at " + site.anchor().toShortString());
            return problems;
        }
        if (!monolith.raised()) {
            problems.add("the Monolith is not raised");
        }
        if (Monoliths.of(site.level()).monoliths().stream().noneMatch(entry -> entry.pos().equals(site.anchor()))) {
            problems.add("the Monolith is not on the level's list");
        }
        if (monolith.village().finished() < 1) {
            problems.add("no house is finished: " + monolith.village());
        }
        if (Villagers.around(site.level(), monolith).isEmpty()) {
            problems.add("no villager came");
        }
        if (monolith.isLit() || monolith.storedEnergy() > 0) {
            problems.add("the Monolith is not left dark: " + monolith.storedEnergy() + " FE");
        }
        return problems;
    }
}
