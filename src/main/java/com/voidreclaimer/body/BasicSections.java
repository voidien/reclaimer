package com.voidreclaimer.body;

import com.voidreclaimer.api.body.Chassis;
import com.voidreclaimer.registry.ModItems;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** The plain sections each built-in chassis starts from, one for every socket a basic body fills. */
public final class BasicSections {
    private BasicSections() {}

    /** The basic sections of {@code chassis}, its core section included; the Drone's for a chassis that is not built in. */
    public static Map<String, ItemStack> of(ResourceKey<Chassis> chassis) {
        Map<String, ItemStack> sections = new LinkedHashMap<>();
        if (chassis.equals(BuiltinBodies.MECH)) {
            put(sections, "torso", ModItems.MECH_TORSO.get());
            put(sections, "head", ModItems.MECH_HEAD.get());
            put(sections, "pelvis", ModItems.MECH_PELVIS.get());
            for (String side : List.of("left", "right")) {
                put(sections, side + "_upper_arm", ModItems.MECH_UPPER_ARM.get());
                put(sections, side + "_forearm", ModItems.MECH_FOREARM.get());
                put(sections, side + "_hand", ModItems.MECH_HAND.get());
                put(sections, side + "_thigh", ModItems.MECH_THIGH.get());
                put(sections, side + "_shin", ModItems.MECH_SHIN.get());
                put(sections, side + "_foot", ModItems.MECH_FOOT.get());
            }
        } else if (chassis.equals(BuiltinBodies.DIVER)) {
            put(sections, "suit", ModItems.DIVER_SUIT.get());
            put(sections, "helmet", ModItems.DIVER_HELMET.get());
            for (String side : List.of("left", "right")) {
                put(sections, side + "_arm", ModItems.DIVER_ARM.get());
                put(sections, side + "_leg", ModItems.DIVER_LEG.get());
                put(sections, side + "_tank", ModItems.DIVER_TANK.get());
            }
        } else if (chassis.equals(BuiltinBodies.COLOSSUS)) {
            // The heavy pieces, with the Mech's limbs for the rest, and the back frame for the jetpack.
            put(sections, "torso", ModItems.COLOSSUS_TORSO.get());
            put(sections, "head", ModItems.COLOSSUS_HEAD.get());
            put(sections, "pelvis", ModItems.COLOSSUS_PELVIS.get());
            put(sections, "back", ModItems.COLOSSUS_BACK_FRAME.get());
            for (String side : List.of("left", "right")) {
                put(sections, side + "_upper_arm", ModItems.MECH_UPPER_ARM.get());
                put(sections, side + "_forearm", ModItems.MECH_FOREARM.get());
                put(sections, side + "_hand", ModItems.COLOSSUS_HAND.get());
                put(sections, side + "_thigh", ModItems.MECH_THIGH.get());
                put(sections, side + "_shin", ModItems.MECH_SHIN.get());
                put(sections, side + "_foot", ModItems.MECH_FOOT.get());
            }
        } else {
            put(sections, "hull", ModItems.DRONE_HULL.get());
            put(sections, "sensor_dome", ModItems.SENSOR_DOME.get());
            put(sections, "rotor_front_left", ModItems.ROTOR_ARM.get());
            put(sections, "rotor_front_right", ModItems.ROTOR_ARM.get());
            put(sections, "rotor_back_left", ModItems.ROTOR_ARM.get());
            put(sections, "rotor_back_right", ModItems.ROTOR_ARM.get());
            put(sections, "tool_claw", ModItems.TOOL_CLAW.get());
        }
        return sections;
    }

    private static void put(Map<String, ItemStack> sections, String socket, Item item) {
        sections.put(socket, new ItemStack(item));
    }
}
