package com.voidreclaimer.gametest.debug;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.VoidReclaimerRegistries;
import com.voidreclaimer.api.monolith.HouseDesign;
import com.voidreclaimer.debug.showcase.Exhibit;
import com.voidreclaimer.debug.showcase.Showcase;
import com.voidreclaimer.debug.showcase.ShowcaseBuilder;
import com.voidreclaimer.debug.showcase.ShowcaseGrid;
import com.voidreclaimer.debug.showcase.Site;
import com.voidreclaimer.earth.EarthRestoration;
import com.voidreclaimer.earth.PortalLinks;
import com.voidreclaimer.earth.RuinedEarth;
import com.voidreclaimer.earth.SectorMap;
import com.voidreclaimer.gametest.ShowcaseChecks;
import com.voidreclaimer.monolith.MonolithBlockEntity;
import com.voidreclaimer.monolith.Monoliths;
import com.voidreclaimer.monolith.Village;
import com.voidreclaimer.monolith.Villagers;
import com.voidreclaimer.registry.ModAttachments;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The showcase's Earth wing, which the generated tests ({@link ShowcaseExhibitGameTests}) leave out: its exhibits stand at their real
 * spots on the test world's Earth, and they change what is one value for the whole planet (the sector map, the portal links), so each test
 * puts back what it changed, and they run in a batch of their own. Each exhibit is built twice through the real queue and checked as every
 * exhibit is ({@link ShowcaseChecks#problems}, {@link ShowcaseChecks#census}).
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ShowcaseEarthGameTests {
    static final String BATCH = "showcase_earth";

    private ShowcaseEarthGameTests() {}

    static ServerLevel earth(GameTestHelper helper) {
        ServerLevel earth = helper.getLevel().getServer().getLevel(RuinedEarth.DIMENSION);
        helper.assertTrue(earth != null, "ruined_earth is not loaded");
        return earth;
    }

    public static Exhibit exhibit(GameTestHelper helper, String id) {
        Exhibit exhibit = Showcase.byId(id).orElse(null);
        helper.assertTrue(exhibit != null, "no exhibit " + id);
        return exhibit;
    }

    /** Where {@code exhibit} is built in a test: deep space ones on a grid of their own, as the generated tests place them; Earth's where they stand. */
    public static Site site(GameTestHelper helper, Exhibit exhibit, Set<String> flags) {
        int index = Showcase.all().indexOf(exhibit);
        ShowcaseGrid grid = new ShowcaseGrid(new BlockPos(ShowcaseChecks.TEST_X + ShowcaseChecks.TEST_STEP * index, 600, 0));
        Site site = Showcase.site(helper.getLevel().getServer(), exhibit, grid, null, flags);
        helper.assertTrue(site != null, "no level for " + exhibit.id());
        return site;
    }

    /** Builds {@code site}'s exhibit through the real queue, then runs {@code then}; {@code undo} runs whatever happens. */
    public static void build(GameTestHelper helper, Site site, int ticks, Runnable undo, Runnable then) {
        AtomicReference<String> result = new AtomicReference<>();
        ShowcaseBuilder.build(site, text -> {
            if (text.startsWith("Built ") || text.startsWith("Could not build ")) {
                result.set(text);
            }
        });
        waitFor(helper, result, ticks, undo, then);
    }

    private static void waitFor(GameTestHelper helper, AtomicReference<String> result, int left, Runnable undo, Runnable then) {
        String said = result.get();
        if (said == null && left > 0) {
            helper.runAfterDelay(1, () -> waitFor(helper, result, left - 1, undo, then));
            return;
        }
        guarded(undo, () -> {
            helper.assertTrue(said != null, "the showcase never finished building: still on " + ShowcaseBuilder.queue().working());
            helper.assertTrue(said.startsWith("Built "), said);
            then.run();
        });
    }

    /** Runs {@code body}, and {@code undo} if it fails, so a failed test leaves the planet as it found it. */
    public static void guarded(Runnable undo, Runnable body) {
        try {
            body.run();
        } catch (RuntimeException | AssertionError e) {
            undo.run();
            throw e;
        }
    }

    /** Builds the exhibit, checks it, builds it again and checks it is the same; then {@code then}. */
    public static void twice(GameTestHelper helper, Site site, Runnable undo, Runnable then) {
        int ticks = Math.min(900, site.exhibit().testTicks());
        build(helper, site, ticks, undo, () -> {
            List<String> problems = ShowcaseChecks.problems(site);
            helper.assertTrue(problems.isEmpty(), site.exhibit().id() + " built wrong: " + problems);
            String once = ShowcaseChecks.census(site);
            build(helper, site, ticks, undo, () -> {
                String again = ShowcaseChecks.census(site);
                helper.assertTrue(again.equals(once), site.exhibit().id() + " built again is not the same:\n" + once + "\n" + again);
                helper.assertTrue(ShowcaseChecks.problems(site).isEmpty(), site.exhibit().id() + " built again is wrong: " + ShowcaseChecks.problems(site));
                then.run();
            });
        });
    }

    /** Sets sector {@code sector} restored or not, and gives back a way to put it as it was, touching no other sector's bit. */
    static Runnable markSector(ServerLevel earth, int sector, boolean restored) {
        boolean was = SectorMap.of(earth).isRestored(sector);
        set(earth, sector, restored);
        return () -> set(earth, sector, was);
    }

    private static void set(ServerLevel earth, int sector, boolean restored) {
        SectorMap map = SectorMap.of(earth);
        EarthRestoration.set(earth, restored ? map.with(sector) : map.without(sector));
    }

    /**
     * The portal in deep space, unlit, points the way back from Earth to itself and makes sure Earth has its gate; the label by Earth's
     * gate stands clear of it. Both twice, and the portal links put back.
     */
    @GameTest(template = "empty", timeoutTicks = 900, batch = BATCH)
    public static void showcaseEarthGates(GameTestHelper helper) {
        ServerLevel earth = earth(helper);
        PortalLinks before = earth.getData(ModAttachments.PORTAL_LINKS);
        Runnable undo = () -> earth.setData(ModAttachments.PORTAL_LINKS, before);
        Site gate = site(helper, exhibit(helper, "earth_gate"), Set.of());
        Site back = site(helper, exhibit(helper, "earth_return_gate"), Set.of());
        twice(helper, gate, undo, () -> twice(helper, back, undo, () -> {
            undo.run();
            helper.succeed();
        }));
    }

    /** The Spire stands assembled and idle in the middle of sector 9 while that is ruined. The test keeps sector 9 ruined, and puts it back. */
    @GameTest(template = "empty", timeoutTicks = 900, batch = BATCH)
    public static void showcaseEarthSpire(GameTestHelper helper) {
        ServerLevel earth = earth(helper);
        Runnable undo = markSector(earth, 9, false);
        Site site = site(helper, exhibit(helper, "earth_spire"), Set.of());
        guarded(undo, () -> helper.assertTrue(com.voidreclaimer.earth.Sectors.at(site.anchor().getX(), site.anchor().getZ()) == 9,
                "the Spire is not in sector 9: " + site.anchor().toShortString()));
        twice(helper, site, undo, () -> {
            undo.run();
            helper.succeed();
        });
    }

    /**
     * The village, with the sector marked healed by the test rather than healed chunk by chunk ({@link Site#SKIP_HEAL}): the Monolith is
     * raised, a house is finished, a villager came, and it is left dark. Built once, as a village takes most of the time a test has;
     * the Monolith, its houses, its villagers and the sector's bit are put back afterwards. Its own batch: its long build would hold up the
     * queue the other Earth tests wait in.
     */
    @GameTest(template = "empty", timeoutTicks = 900, batch = BATCH + "_village")
    public static void showcaseEarthVillage(GameTestHelper helper) {
        ServerLevel earth = earth(helper);
        Runnable unmark = markSector(earth, 10, true);
        Site site = site(helper, exhibit(helper, "earth_village"), Set.of(Site.SKIP_HEAL));
        // A level with no player and no forced chunk stops ticking block entities after 300 ticks (ServerLevel.tick), and the Monolith
        // with it, after its first house: the builder's tickets don't count. Held forced, Earth ticks whatever ran before.
        earth.setChunkForced(site.anchor().getX() >> 4, site.anchor().getZ() >> 4, true);
        Runnable undo = () -> {
            clearVillage(earth, site);
            unmark.run();
            earth.setChunkForced(site.anchor().getX() >> 4, site.anchor().getZ() >> 4, false);
        };
        build(helper, site, 850, undo, () -> {
            List<String> problems = ShowcaseChecks.problems(site);
            helper.assertTrue(problems.isEmpty(), "earth_village built wrong: " + problems);
            undo.run();
            helper.succeed();
        });
    }

    /** Takes the village away: its houses, its villagers, its stones and its Monolith, which leaves the level's list as it goes. */
    private static void clearVillage(ServerLevel earth, Site site) {
        if (!(earth.getBlockEntity(site.anchor()) instanceof MonolithBlockEntity monolith)) {
            return;
        }
        var designs = earth.registryAccess().registryOrThrow(VoidReclaimerRegistries.HOUSE_DESIGN);
        for (Village.House house : monolith.village().houses()) {
            HouseDesign design = designs.get(house.design());
            if (design != null) {
                design.cells().forEach(cell -> earth.setBlock(house.corner().offset(cell.at()), Blocks.AIR.defaultBlockState(), 2));
            }
        }
        Villagers.around(earth, monolith).forEach(net.minecraft.world.entity.Entity::discard);
        Monoliths.shape(earth).cells().forEach(cell -> earth.setBlock(site.anchor().offset(cell), Blocks.AIR.defaultBlockState(), 2));
        monolith.clearContent();
        earth.setBlock(site.anchor(), Blocks.AIR.defaultBlockState(), 3);
    }
}
