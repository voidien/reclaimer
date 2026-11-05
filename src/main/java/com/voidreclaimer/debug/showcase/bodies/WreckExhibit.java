package com.voidreclaimer.debug.showcase.bodies;

import com.voidreclaimer.body.BodyData;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BuiltinBodies;
import com.voidreclaimer.debug.showcase.Footprint;
import com.voidreclaimer.debug.showcase.Plan;
import com.voidreclaimer.debug.showcase.Site;
import com.voidreclaimer.link.BodyHost;
import com.voidreclaimer.link.HostRole;
import com.voidreclaimer.registry.ModItems;
import java.util.List;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/**
 * What a destroyed shell leaves: a wreck ({@link HostRole#WRECK}) holding a few things, with no owner, so anyone can salvage it, and a
 * rebuild brings it back full.
 */
final class WreckExhibit extends BodiesExhibit {
    WreckExhibit() {
        super("wreck", 8);
    }

    /** What the wreck holds: a few parts and a little metal. */
    static List<ItemStack> contents() {
        return List.of(new ItemStack(ModItems.THRUSTER_MK1.get()), new ItemStack(ModItems.STORAGE_MK1.get()), new ItemStack(ModItems.DUST_SENSOR.get()),
                new ItemStack(Items.IRON_INGOT, 12), new ItemStack(Items.COPPER_INGOT, 8));
    }

    private static BodyData body() {
        return Bodies.preset(BuiltinBodies.MECH);
    }

    @Override
    public Footprint bounds() {
        return new Footprint(-10, -2, -10, 9, 8, 9);
    }

    @Override
    public boolean needsEntities() {
        return true;
    }

    @Override
    public List<String> label() {
        return List.of("Wreck: what is left when a shell is destroyed.",
                "It keeps the shell's items and parts until",
                "they are taken: right-click it to salvage.",
                "It goes once it is empty (a rebuild brings",
                "this one back). Your own body leaves a wreck",
                "too when it dies, and drifts in space.",
                "The Salvage Tool (chest) takes back placed",
                "blocks for dust.");
    }

    @Override
    public List<ItemStack> supplies(ServerLevel level) {
        return List.of(new ItemStack(ModItems.SALVAGE_TOOL.get()));
    }

    @Override
    public void plan(Site site, Plan plan) {
        plan.floor(8, 8);
        plan.spawn("the wreck", at -> {
            BodyHost wreck = Shells.standOwnerless(at, 0, HostRole.WRECK, body(), new Vec3(0.5, 0.0, 0.5), ShellExhibit.NORTH);
            ListTag items = new ListTag();
            for (ItemStack stack : contents()) {
                items.add(stack.save(at.level().registryAccess()));
            }
            wreck.setItems(items);
            return wreck;
        });
    }

    @Override
    public List<String> check(Site site) {
        List<String> problems = Shells.check(site, 0, HostRole.WRECK, body());
        if (site.level().getEntity(site.entityId(0)) instanceof BodyHost wreck && wreck.items().size() != contents().size()) {
            problems.add("the wreck holds " + wreck.items().size() + " stacks, not " + contents().size());
        }
        return problems;
    }
}
