package com.voidreclaimer.debug.showcase.space;

import com.voidreclaimer.debug.showcase.Exhibit;
import com.voidreclaimer.debug.showcase.Footprint;
import com.voidreclaimer.debug.showcase.Plan;
import com.voidreclaimer.debug.showcase.Site;
import com.voidreclaimer.debug.showcase.Wing;
import com.voidreclaimer.registry.ModItems;
import com.voidreclaimer.starship.TestStarship;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** The test starship, the GeckoLib placeholder for the Ship size class's model and animations, drifting round its anchor. */
public final class StarshipExhibit implements Exhibit {
    public static final StarshipExhibit INSTANCE = new StarshipExhibit();
    private static final Footprint BOUNDS = new Footprint(-20, -2, -20, 19, 28, 19);
    /** Where it drifts round, from the anchor. */
    private static final BlockPos ANCHOR = new BlockPos(0, 10, 2);

    private StarshipExhibit() {}

    @Override
    public String id() {
        return "test_starship";
    }

    @Override
    public Wing wing() {
        return Wing.SPACE;
    }

    @Override
    public int slot() {
        return 26;
    }

    @Override
    public Footprint bounds() {
        return BOUNDS;
    }

    @Override
    public boolean needsEntities() {
        return true;
    }

    @Override
    public List<String> label() {
        return List.of("The test starship: a placeholder model at",
                "the Frigate size class's scale, for checking",
                "models and animations in the game",
                "It drifts round its spot and loops its gear",
                "Right-click it to play its ignition once",
                "One hit breaks it; the chest has another");
    }

    @Override
    public List<ItemStack> supplies(ServerLevel level) {
        return List.of(new ItemStack(ModItems.TEST_STARSHIP.get()));
    }

    @Override
    public void plan(Site site, Plan plan) {
        plan.floor(BOUNDS.maxX(), BOUNDS.maxZ());
        plan.spawn("the test starship", at -> TestStarship.spawn(at.level(), Vec3.atBottomCenterOf(at.at(ANCHOR))));
    }

    @Override
    public List<String> check(Site site) {
        List<TestStarship> ships = site.level().getEntitiesOfClass(TestStarship.class, AABB.of(site.bounds()));
        if (ships.size() != 1) {
            return List.of(ships.size() + " test starships in the room, not 1");
        }
        Vec3 anchor = ships.get(0).anchor();
        return anchor.distanceTo(Vec3.atBottomCenterOf(site.at(ANCHOR))) > 0.5 ? List.of("the starship drifts round " + anchor + ", not its spot") : List.of();
    }
}
