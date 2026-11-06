package com.voidreclaimer.monolith;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.VoidReclaimerRegistries;
import com.voidreclaimer.api.event.VillagerArrivedEvent;
import com.voidreclaimer.api.monolith.HouseDesign;
import com.voidreclaimer.earth.AcidDrizzle;
import com.voidreclaimer.earth.EarthAtmosphere;
import com.voidreclaimer.earth.SectorMap;
import java.util.List;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * The survivors a Data Monolith calls back: vanilla villagers, one to each finished house. They wander as vanilla decides, and they don't trade:
 * tributes are how they give. Acid Drizzle kills one who wanders past healed ground under the open sky, and another comes in a day.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class Villagers {
    /** On every villager a Monolith has called. */
    public static final String TAG = "void_reclaimer.survivor";
    /**
     * Before the spot of the Monolith that called a villager, in a second tag ({@link #ownerTag}): two villages within reach of each other
     * count only their own. A survivor from before it has none, and counts for every Monolith within reach, as it did.
     */
    public static final String OWNER_TAG = "void_reclaimer.survivor_of.";
    /** How far from its Monolith a villager still counts as part of the village. */
    private static final double VILLAGE_REACH = 96.0;
    private static final float DRIZZLE_DAMAGE = 1f;
    private static final float GATHER_SPEED = 0.5f;
    private static final int GATHER_NEAR = 6;

    private Villagers() {}

    /** The survivors around {@code monolith}. Only those in loaded chunks: {@link #allThere} says whether that is all of them. */
    public static List<Villager> around(ServerLevel level, MonolithBlockEntity monolith) {
        return around(level, monolith.getBlockPos());
    }

    /** The survivors of the Monolith at {@code monolith}, as {@link #around(ServerLevel, MonolithBlockEntity)}. */
    public static List<Villager> around(ServerLevel level, BlockPos monolith) {
        return level.getEntitiesOfClass(Villager.class, new AABB(monolith).inflate(VILLAGE_REACH), villager -> belongsTo(villager, monolith));
    }

    /** The tag on a villager the Monolith at {@code monolith} called: a word, so {@code /tag} takes it too. */
    public static String ownerTag(BlockPos monolith) {
        return OWNER_TAG + monolith.getX() + "." + monolith.getY() + "." + monolith.getZ();
    }

    /** Whether {@code villager} is a survivor of the Monolith at {@code monolith}: called by it, or by no Monolith in particular. */
    public static boolean belongsTo(Villager villager, BlockPos monolith) {
        Set<String> tags = villager.getTags();
        return tags.contains(TAG) && (tags.contains(ownerTag(monolith)) || tags.stream().noneMatch(tag -> tag.startsWith(OWNER_TAG)));
    }

    /** One second of the village at game time {@code now}. {@code powered} says whether anyone new can come. */
    public static void tick(ServerLevel level, MonolithBlockEntity monolith, long now, boolean powered) {
        List<Villager> here = around(level, monolith);
        monolith.setVillagers(here.size());
        here.forEach(Villagers::weather);
        if (com.voidreclaimer.earth.ClimateShield.justRaised(level)) {
            here.forEach(villager -> gather(villager, monolith));
        }
        if (powered) {
            arrivals(level, monolith, here.size(), now);
        }
    }

    /** A house with nobody in it yet gets someone now. One who has died is replaced a day later. */
    private static void arrivals(ServerLevel level, MonolithBlockEntity monolith, int here, long now) {
        Village village = monolith.village();
        int wanted = village.finished();
        if (here >= wanted) {
            if (village.replaceAt() != 0L) {
                monolith.setVillage(village.replacingAt(0L));
            }
            return;
        }
        if (!allThere(level, monolith)) {
            return;
        }
        if (village.arrivals() < wanted) {
            if (arrive(level, monolith, village.arrivals())) {
                monolith.setVillage(monolith.village().arrived());
            }
        } else if (village.replaceAt() == 0L) {
            monolith.setVillage(village.replacingAt(now + Config.MONOLITH_VILLAGER_RETURN_TICKS.get()));
        } else if (now >= village.replaceAt() && arrive(level, monolith, here)) {
            monolith.setVillage(monolith.village().replacingAt(0L));
        }
    }

    /** Whether every house is in an entity-ticking chunk: if not, a villager there can't be seen, and looks gone when it isn't. */
    private static boolean allThere(ServerLevel level, MonolithBlockEntity monolith) {
        return monolith.village().houses().stream().allMatch(house -> level.isPositionEntityTicking(house.corner()));
    }

    /** A villager at the door of house {@code index}. */
    private static boolean arrive(ServerLevel level, MonolithBlockEntity monolith, int index) {
        List<Village.House> houses = monolith.village().houses().stream().filter(Village.House::finished).toList();
        if (houses.isEmpty()) {
            return false;
        }
        Village.House house = houses.get(index % houses.size());
        HouseDesign design = level.registryAccess().registryOrThrow(VoidReclaimerRegistries.HOUSE_DESIGN).get(house.design());
        BlockPos door = design == null ? house.corner() : house.corner().offset(design.door());
        Villager villager = EntityType.VILLAGER.spawn(level, door, MobSpawnType.EVENT);
        if (villager == null) {
            return false;
        }
        villager.addTag(TAG);
        villager.addTag(ownerTag(monolith.getBlockPos()));
        villager.setPersistenceRequired();
        NeoForge.EVENT_BUS.post(new VillagerArrivedEvent(level, monolith.getBlockPos(), villager));
        return true;
    }

    /** Acid Drizzle never takes a body's health, but a villager is not a machine. Nothing falls on healed ground, and a roof keeps it off. */
    public static void weather(Villager villager) {
        if (Config.EARTH_ACID_DRIZZLE.get() && villager.level() instanceof ServerLevel level && exposed(level, villager)) {
            villager.hurt(level.damageSources().magic(), DRIZZLE_DAMAGE);
        }
    }

    private static boolean exposed(ServerLevel level, Villager villager) {
        return EarthAtmosphere.drizzle(SectorMap.of(level), villager.getBlockX(), villager.getBlockZ()) > 0f && AcidDrizzle.underOpenSky(villager);
    }

    /** The sky has closed, and they come out to the Monolith to see it. */
    public static void gather(Villager villager, MonolithBlockEntity monolith) {
        villager.getBrain().setMemory(MemoryModuleType.WALK_TARGET, new WalkTarget(monolith.getBlockPos(), GATHER_SPEED, GATHER_NEAR));
    }

    /** Tributes are how they give. */
    @SubscribeEvent
    static void onInteract(PlayerInteractEvent.EntityInteract event) {
        if (event.getTarget() instanceof Villager villager && villager.getTags().contains(TAG) && !event.getLevel().isClientSide()) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.CONSUME);
            event.getEntity().displayClientMessage(Component.translatable("message.void_reclaimer.survivor.no_trade").withStyle(ChatFormatting.GRAY), true);
        }
    }
}
