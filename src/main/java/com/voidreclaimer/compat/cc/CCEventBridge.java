package com.voidreclaimer.compat.cc;

import com.voidreclaimer.api.event.FabricatorJobFinishedEvent;
import com.voidreclaimer.api.event.MassDriverLaunchEvent;
import com.voidreclaimer.api.event.MonolithRaisedEvent;
import com.voidreclaimer.api.event.ProbeFiredEvent;
import com.voidreclaimer.api.event.PylonChargedEvent;
import com.voidreclaimer.api.event.RailgunArrivedEvent;
import com.voidreclaimer.api.event.RailgunFiredEvent;
import com.voidreclaimer.api.event.SectorRestoredEvent;
import com.voidreclaimer.api.event.VillageHouseBuiltEvent;
import com.voidreclaimer.api.event.VillageTributeEvent;
import com.voidreclaimer.api.event.VillagerArrivedEvent;
import com.voidreclaimer.terraform.SpireBlockEntity;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;

/**
 * Turns our own events ({@code api.event}) into CC events on the computers listening to the block each one names
 * ({@link ListeningComputers}), so a script waits with {@code os.pullEvent} instead of asking over and over. On the game bus only while
 * CC: Tweaked is loaded. Every event's name starts {@code vr_}; its values are listed in {@code docs/CC_PERIPHERALS.md}.
 */
public final class CCEventBridge {
    /** A Fabricator finished a job: the recipe's id, then what went into its output as a list of {name, count}. */
    public static final String FABRICATOR_DONE = "vr_fabricator_done";

    /** A Cargo Railgun fired: its Catcher's x, y and z, then how many stacks went. */
    public static final String RAILGUN_FIRED = "vr_railgun_fired";
    /** A crate ended its flight to a Railgun Catcher: whether the Catcher caught it. */
    public static final String RAILGUN_ARRIVED = "vr_railgun_arrived";

    /** A Probe Launcher fired: its target's x, y and z, then the payload as {name, count}. */
    public static final String PROBE_FIRED = "vr_probe_fired";
    /** A Launch Controller's mass driver fired: the payload as {name, count}, then the satellites and trusses it counted for. */
    public static final String LAUNCH = "vr_launch";

    /** A Climate Shield pylon is fully charged: no values. */
    public static final String PYLON_CHARGED = "vr_pylon_charged";

    /** A Data Monolith's shape was filled and it began to call villagers: no values. */
    public static final String MONOLITH_RAISED = "vr_monolith_raised";
    /** Villagers finished a house round a Data Monolith, a repair included: the house's corner x, y and z, then its design's id. */
    public static final String HOUSE_BUILT = "vr_house_built";
    /** A survivor came to a Data Monolith's village: no values. */
    public static final String VILLAGER_ARRIVED = "vr_villager_arrived";
    /** A village gave its tribute: the trust it was sized by, then the items as a list of {name, count}. */
    public static final String TRIBUTE = "vr_tribute";

    /** A sector of ruined Earth was restored, told to every Terraforming Spire on the planet: the sector, then how many are restored now. */
    public static final String SECTOR_RESTORED = "vr_sector_restored";

    private CCEventBridge() {}

    @SubscribeEvent
    static void onFabricatorJobFinished(FabricatorJobFinishedEvent event) {
        ListeningComputers.queue(event.getLevel(), event.getFabricator(), FABRICATOR_DONE, event.getRecipe().toString(), items(event.getDelivered()));
    }

    /**
     * {@link RailgunFiredEvent} comes before the shot and can be cancelled, and nothing else can stop the shot after it. So this hears
     * it last, when every listener that came before has let it go (a cancelled event is not handed on).
     */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onRailgunFired(RailgunFiredEvent event) {
        BlockPos catcher = event.catcher();
        ListeningComputers.queue(event.level(), event.railgun(), RAILGUN_FIRED, catcher.getX(), catcher.getY(), catcher.getZ(), event.stacks());
    }

    /** To the Catcher the crate was sent to, caught or not: a crate that came down beside it or was knocked off course was not. */
    @SubscribeEvent
    static void onRailgunArrived(RailgunArrivedEvent event) {
        ListeningComputers.queue(event.level(), event.catcher(), RAILGUN_ARRIVED, event.caught());
    }

    /** As {@link #onRailgunFired}: {@link ProbeFiredEvent} comes before the shot and can be cancelled, so this hears it last. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onProbeFired(ProbeFiredEvent event) {
        BlockPos target = event.target();
        ListeningComputers.queue(event.level(), event.launcher(), PROBE_FIRED, target.getX(), target.getY(), target.getZ(), LuaValues.item(event.payload()));
    }

    /**
     * Heard last, so the counts are what the listeners left. A cancelled launch still uses its payload and is still a launch, so it is
     * told too, as counting for nothing.
     */
    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
    static void onMassDriverLaunch(MassDriverLaunchEvent event) {
        long satellites = event.isCanceled() ? 0L : event.getSatellites();
        long trusses = event.isCanceled() ? 0L : event.getTrusses();
        ListeningComputers.queue(event.getLevel(), event.getDriverPos(), LAUNCH, LuaValues.item(event.getPayload()), satellites, trusses);
    }

    @SubscribeEvent
    static void onPylonCharged(PylonChargedEvent event) {
        ListeningComputers.queue(event.getLevel(), event.getPos(), PYLON_CHARGED);
    }

    @SubscribeEvent
    static void onMonolithRaised(MonolithRaisedEvent event) {
        ListeningComputers.queue(event.getLevel(), event.getPos(), MONOLITH_RAISED);
    }

    @SubscribeEvent
    static void onHouseBuilt(VillageHouseBuiltEvent event) {
        BlockPos house = event.getHouse();
        ListeningComputers.queue(event.getLevel(), event.getMonolith(), HOUSE_BUILT, house.getX(), house.getY(), house.getZ(), event.getDesign().toString());
    }

    @SubscribeEvent
    static void onVillagerArrived(VillagerArrivedEvent event) {
        ListeningComputers.queue(event.getLevel(), event.getMonolith(), VILLAGER_ARRIVED);
    }

    /**
     * Heard last: {@link VillageTributeEvent} can be cancelled, for no tribute today, and its listeners may change the items. The items
     * are what the village gave; what the Monolith's slots had no room for stayed in the village.
     */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onTribute(VillageTributeEvent event) {
        ListeningComputers.queue(event.getLevel(), event.getMonolith(), TRIBUTE, event.getTrust(), items(event.getItems()));
    }

    /**
     * To every Spire on the planet that a computer listens to, whichever tower restored the sector: a script watching one tower sees the
     * planet's count move. A Spire in a chunk that is not loaded is left alone; its computer is not running either.
     */
    @SubscribeEvent
    static void onSectorRestored(SectorRestoredEvent event) {
        ServerLevel level = event.getLevel();
        ListeningComputers.queueWhere(level, pos -> level.isLoaded(pos) && level.getBlockEntity(pos) instanceof SpireBlockEntity, SECTOR_RESTORED,
                event.getSector(), event.getRestored());
    }

    private static List<Map<String, Object>> items(List<ItemStack> stacks) {
        List<Map<String, Object>> items = new ArrayList<>();
        for (ItemStack stack : stacks) {
            if (!stack.isEmpty()) {
                items.add(LuaValues.item(stack));
            }
        }
        return items;
    }
}
