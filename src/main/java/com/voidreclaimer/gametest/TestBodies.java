package com.voidreclaimer.gametest;

import com.voidreclaimer.api.VoidReclaimerRegistries;
import com.voidreclaimer.api.body.Chassis;
import com.voidreclaimer.api.body.ModuleKind;
import com.voidreclaimer.api.body.SectionStats;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BodyData;
import com.voidreclaimer.body.BuiltinBodies;
import com.voidreclaimer.registry.ModDataComponents;
import com.voidreclaimer.registry.OrderedRegistry;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * A complete body for a test, a built-in one or one of the test pack's. {@link Bodies#preset} gives the Drone for a chassis it does not
 * know, so a test that asked it for a pack's body would run on a Drone, and could pass; this fails the test instead, naming the body.
 *
 * <p>The pack's big flying bodies stand in for ones an addon or datapack makes (copied from bodies the mod had, numbers and all, by {@code
 * tools/stand_in_bodies.py}):
 * <ul>
 *   <li>{@link #SKIFF}: scale 2, about 17 blocks long, two hull boxes. Parks aboard, a cockpit, goes through the portal.</li>
 *   <li>{@link #FREIGHTER}: scale 3, 18 blocks wide and 21 long, 31 sockets, mirrored pairs, trim. Parks aboard, a cockpit, stays in orbit.</li>
 *   <li>{@link #LEVIATHAN}: scale 8 and rank 3, about 61 blocks long, 19 boxes, one core. Parks aboard, stays in orbit.</li>
 * </ul>
 * Each takes a docked Mech. For a big body that walks use {@link BuiltinBodies#COLOSSUS}.
 */
public final class TestBodies {
    public static final ResourceKey<Chassis> SKIFF = pack("skiff");
    public static final ResourceKey<Chassis> FREIGHTER = pack("freighter");
    public static final ResourceKey<Chassis> LEVIATHAN = pack("leviathan");
    /** Scale 2, one hit box, one core mount; its size class does not park aboard. */
    public static final ResourceKey<Chassis> BARGE = pack("barge");

    private TestBodies() {}

    private static ResourceKey<Chassis> pack(String path) {
        return ResourceKey.create(VoidReclaimerRegistries.CHASSIS, ResourceLocation.fromNamespaceAndPath(GameTestPack.NAMESPACE, path));
    }

    /** {@code key}'s layout as the server loaded it; the test fails when there is none. */
    public static Chassis chassis(GameTestHelper helper, ResourceKey<Chassis> key) {
        Chassis chassis = OrderedRegistry.get(helper.getLevel().registryAccess(), VoidReclaimerRegistries.CHASSIS, key);
        if (chassis == null) {
            throw new GameTestAssertException("no body is called " + key.location());
        }
        return chassis;
    }

    /** A complete basic body on {@code key}: every section, its core, Mk I thrusters and storage pods. Fails the test when there is no such body. */
    public static BodyData of(GameTestHelper helper, ResourceKey<Chassis> key) {
        return of(helper, key, false);
    }

    /** {@link #of(GameTestHelper, ResourceKey)} with, for {@code full}, the sensors and tools too ({@link Bodies#preset(ResourceKey, boolean)}). */
    public static BodyData of(GameTestHelper helper, ResourceKey<Chassis> key, boolean full) {
        Chassis chassis = chassis(helper, key);
        return BuiltinBodies.CHASSIS.containsKey(key) ? Bodies.preset(key, full) : whole(key, Bodies.basic(chassis, full));
    }

    /** {@code body}, or a failed test when the chassis declares no basic body to build. */
    static BodyData whole(ResourceKey<Chassis> key, @Nullable BodyData body) {
        if (body == null) {
            throw new GameTestAssertException("the body " + key.location() + " declares no basic_body, so there is nothing to build");
        }
        return body;
    }

    /**
     * {@code body} with a second core mount on its core section, as a datapack's section can have (mount 1; no built-in section has two),
     * and {@code core} in it.
     */
    public static BodyData withSecondCore(BodyData body, ItemStack core) {
        ItemStack section = body.core().copy();
        SectionStats one = section.get(ModDataComponents.SECTION.get());
        Map<ModuleKind, Integer> mounts = new HashMap<>(one.mounts());
        mounts.put(ModuleKind.CORE, 2);
        section.set(ModDataComponents.SECTION.get(), new SectionStats(one.socketType(), one.tier(), one.mass(), one.massBudget(), one.maxHealth(), one.reach(),
                one.dustIntake(), one.baseRows(), one.stability(), one.turnRate(), one.wearResistance(), mounts, one.chassis()));
        Map<String, ItemStack> sections = new LinkedHashMap<>(body.sections());
        sections.put(body.coreSocket(), section);
        return new BodyData(body.coreSocket(), sections, body.modules(), body.activeTool(), body.cosmetics(), body.pending())
                .withModule(new BodyData.Mount(body.coreSocket(), ModuleKind.CORE, 1), core);
    }

    /** Puts {@code player} in {@link #of(GameTestHelper, ResourceKey)}. */
    public static void wear(GameTestHelper helper, ServerPlayer player, ResourceKey<Chassis> key) {
        Bodies.store(player, of(helper, key));
    }
}
