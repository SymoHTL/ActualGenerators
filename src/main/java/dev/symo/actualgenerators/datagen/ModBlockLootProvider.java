package dev.symo.actualgenerators.datagen;

import dev.symo.actualgenerators.logistics.LinkPortBlock;
import dev.symo.actualgenerators.registry.ModBlocks;
import net.minecraft.advancements.critereon.StatePropertiesPredicate;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.loot.BlockLootSubProvider;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.functions.SetItemCountFunction;
import net.minecraft.world.level.storage.loot.predicates.LootItemBlockStatePropertyCondition;
import net.minecraft.world.level.storage.loot.providers.number.ConstantValue;

import java.util.Set;

/**
 * Machines drop themselves. Their contents are dropped by the block entity instead, so upgrades
 * and half-finished copper are never lost to a pickaxe.
 */
public class ModBlockLootProvider extends BlockLootSubProvider {

    public ModBlockLootProvider(HolderLookup.Provider registries) {
        super(Set.of(), FeatureFlags.REGISTRY.allFlags(), registries);
    }

    @Override
    protected void generate() {
        dropSelf(ModBlocks.CORROSION_CELL.get());
        dropSelf(ModBlocks.HYDROSTATIC_GENERATOR.get());
        dropSelf(ModBlocks.GEOTHERMAL_TAP.get());
        dropSelf(ModBlocks.PHOTOVORE.get());
        dropSelf(ModBlocks.IMPACT_DYNAMO.get());
        dropSelf(ModBlocks.SPAWNER_SIPHON.get());
        dropSelf(ModBlocks.ENCHANTMENT_COMBUSTOR.get());
        dropSelf(ModBlocks.SURGE_BANK.get());
        dropSelf(ModBlocks.ENERGY_INJECTOR.get());
        dropSelf(ModBlocks.CRYSTAL_CHARGER.get());
        dropSelf(ModBlocks.RESONANCE_CRUSHER.get());
        add(ModBlocks.LOGIC_PORT.get(), this::aPadForEveryFace);
        dropSelf(ModBlocks.MACHINE_CASING.get());
        dropSelf(ModBlocks.GEOTHERMAL_CASING.get());
        dropSelf(ModBlocks.REDSTONE_HATCH.get());
        for (var hatch : ModBlocks.allHatches()) {
            dropSelf(hatch.get());
        }
        dropSelf(ModBlocks.ANNIHILATION_FURNACE.get());
        dropSelf(ModBlocks.CRUDE_BLAST_FURNACE.get());
        dropSelf(ModBlocks.REFRACTORY_BRICKS.get());
        dropSelf(ModBlocks.TESLA_ARRAY.get());
        dropSelf(ModBlocks.POLYMER_DECKING.get());
        dropSelf(ModBlocks.TESLA_COIL.get());
        dropSelf(ModBlocks.CAPACITANCE_CAGE.get());
    }

    /**
     * A port block is as many pads as it has faces and gives every one back: one stack, a pad
     * counted in for each face that is set, the way vanilla counts glow lichen. It dropped
     * itself once, whatever it carried, and a block of two pads gave one.
     */
    private LootTable.Builder aPadForEveryFace(Block block) {
        return LootTable.lootTable().withPool(applyExplosionCondition(block, LootPool.lootPool()
                .setRolls(ConstantValue.exactly(1.0F))
                .add(LootItem.lootTableItem(block)
                        .apply(Direction.values(), direction -> SetItemCountFunction.setCount(ConstantValue.exactly(1.0F), true)
                                .when(LootItemBlockStatePropertyCondition.hasBlockStateProperties(block)
                                        .setProperties(StatePropertiesPredicate.Builder.properties()
                                                .hasProperty(LinkPortBlock.FACE_PROPERTIES.get(direction), true))))
                        .apply(SetItemCountFunction.setCount(ConstantValue.exactly(-1.0F), true)))));
    }

    @Override
    protected Iterable<Block> getKnownBlocks() {
        return ModBlocks.BLOCKS.getEntries().stream().map(holder -> (Block) holder.value()).toList();
    }
}
