package com.voidreclaimer.mixin;

import com.simibubi.create.content.schematics.SchematicItem;
import com.voidreclaimer.blueprint.PackSchematics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Lets Create read a schematic of a datapack's structure on the server ({@link PackSchematics}): its Schematicannon, its creative print and
 * our printers all read through {@code SchematicItem.loadSchematic}, which knows only the files players uploaded. A client's reads are
 * {@code SchematicLoadMixin}'s.
 */
@Mixin(value = SchematicItem.class, remap = false)
abstract class PackSchematicMixin {
    @Inject(method = "loadSchematic", at = @At("HEAD"), cancellable = true)
    private static void void_reclaimer$fromDatapack(Level level, ItemStack blueprint, CallbackInfoReturnable<StructureTemplate> info) {
        if (level.isClientSide() || level.getServer() == null) {
            return;
        }
        ResourceLocation structure = PackSchematics.structure(blueprint);
        if (structure != null) {
            // With no such structure Create gets the empty schematic it takes for one it can't read.
            info.setReturnValue(PackSchematics.template(level.getServer(), structure).orElseGet(StructureTemplate::new));
        }
    }
}
