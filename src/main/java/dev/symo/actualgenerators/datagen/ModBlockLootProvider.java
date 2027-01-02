package dev.symo.actualgenerators.datagen;

import dev.symo.actualgenerators.logistics.LogicPadBlock;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModDataComponents;
import dev.symo.actualgenerators.registry.ModOres;
import dev.symo.actualgenerators.world.ArcPylonBlock;
import net.minecraft.advancements.critereon.StatePropertiesPredicate;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.data.loot.BlockLootSubProvider;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.functions.CopyComponentsFunction;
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
        add(ModBlocks.RESONANCE_CRUSHER.get(), block -> itselfCarrying(block, ModDataComponents.CALIBRATIONS.get()));
        add(ModBlocks.BLOCK_SHIFTER.get(), block -> itselfCarrying(block, ModDataComponents.CALIBRATIONS.get(), ModDataComponents.FLUIDS.get()));
        dropSelf(ModBlocks.HARVESTER.get());
        add(ModBlocks.PUMP.get(), this::itselfWithItsFluid);
        add(ModBlocks.ARC_PYLON.get(), this::itsFootWithItsFluid);
        add(ModBlocks.LOGIC_PAD.get(), this::aPadForEveryFace);
        dropSelf(ModBlocks.MACHINE_CASING.get());
        dropSelf(ModBlocks.GEOTHERMAL_CASING.get());
        dropSelf(ModBlocks.EXTREME_TEMPERATURE_CASING.get());
        dropSelf(ModBlocks.REDSTONE_HATCH.get());
        dropSelf(ModBlocks.COLLISION_TIMER.get());
        ModBlocks.packedMaterials().forEach(block -> dropSelf(block.get()));
        for (var hatch : ModBlocks.allHatches()) {
            add(hatch.get(), this::itselfWithItsFluid);
        }
        dropSelf(ModBlocks.CRUDE_BLAST_FURNACE.get());
        dropSelf(ModBlocks.ELECTRIC_BLAST_FURNACE.get());
        dropSelf(ModBlocks.COPPER_HEATING_COIL.get());
        dropSelf(ModBlocks.CONSTANTAN_HEATING_COIL.get());
        dropSelf(ModBlocks.MAGNET_COIL.get());
        dropSelf(ModBlocks.REFRACTORY_BRICKS.get());
        dropSelf(ModBlocks.REFINERY.get());
        dropSelf(ModBlocks.DISTILLATION_TRAY.get());
        dropSelf(ModBlocks.CHEMICAL_REACTOR.get());
        dropSelf(ModBlocks.REACTOR_GLASS.get());
        dropSelf(ModBlocks.GROWTH_CHAMBER.get());
        dropSelf(ModBlocks.PRESSURE_CASING.get());
        dropSelf(ModBlocks.DRILLING_RIG.get());
        dropSelf(ModBlocks.DERRICK_FRAME.get());
        dropSelf(ModBlocks.DRILL_PIPE.get());
        dropSelf(ModBlocks.PARTICLE_COLLIDER.get());
        dropSelf(ModBlocks.BEAM_MAGNET.get());
        dropSelf(ModBlocks.BEAM_TUBE.get());
        dropSelf(ModBlocks.DETECTOR.get());
        add(ModBlocks.TESLA_ARRAY.get(), block -> itselfCarrying(block, ModDataComponents.NEXT_SEED.get()));
        // The stores: what a tank holds is on its item. A vault's charge goes into its crystals, a Depot's stock lies in its Crates.
        dropSelf(ModBlocks.FLUX_GLASS.get());
        ModBlocks.STORAGE_RINGS.values().forEach(ring -> dropSelf(ring.get()));
        ModBlocks.STORE_ADD_ONS.values().forEach(addOn -> dropSelf(addOn.get()));
        add(ModBlocks.FLUX_RACK.get(), block -> itselfCarrying(block, DataComponents.CONTAINER));
        add(ModBlocks.CRATE.get(), block -> itselfCarrying(block, ModDataComponents.CRATE.get()));
        add(ModBlocks.STRATUM_TANK.get(), block -> itselfCarrying(block, ModDataComponents.FLUID_LAYERS.get()));
        dropSelf(ModBlocks.FLUX_VAULT.get());
        dropSelf(ModBlocks.DEPOT.get());
        dropSelf(ModBlocks.POLYMER_DECKING.get());
        dropSelf(ModBlocks.TESLA_COIL.get());
        dropSelf(ModBlocks.CAPACITANCE_CAGE.get());
        ores();
    }

    /**
     * A block with a block entity keeps the name an anvil gave it, as the game's own chests and furnaces do. Unlike them it outlasts
     * every explosion, as each block of ours that takes something along.
     */
    @Override
    protected void dropSelf(Block block) {
        if (block instanceof EntityBlock) {
            add(block, this::itselfCarrying);
        } else {
            super.dropSelf(block);
        }
    }

    /**
     * A hatch drops itself with its tank on the item ({@code FLUIDS}, which only a fluid hatch's
     * block entity sets), the way a shulker box keeps its name: a fluid has no floor to go to.
     */
    private LootTable.Builder itselfWithItsFluid(Block block) {
        return itselfCarrying(block, ModDataComponents.FLUIDS.get());
    }

    /**
     * The block itself with its name and what else its block entity puts on its item: a hatch's tank, a
     * Tesla Array's seeding cooldown ({@code NEXT_SEED}, so a rebuild seeds no sooner), what a
     * Resonance Crusher has calibrated, the kinds a Block Shifter knows, a Flux Rack's crystals, a
     * Crate's items. With no condition that an explosion may cost the
     * block, as the game's shulker boxes have none: what is on the item would go with it.
     */
    private LootTable.Builder itselfCarrying(Block block, DataComponentType<?>... carried) {
        return LootTable.lootTable().withPool(carrying(block, carried));
    }

    /** An Arc Pylon is two blocks and one item: its foot, where the machine is, gives it. */
    private LootTable.Builder itsFootWithItsFluid(Block block) {
        return LootTable.lootTable().withPool(carrying(block, ModDataComponents.FLUIDS.get())
                .when(LootItemBlockStatePropertyCondition.hasBlockStateProperties(block)
                        .setProperties(StatePropertiesPredicate.Builder.properties()
                                .hasProperty(ArcPylonBlock.HALF, DoubleBlockHalf.LOWER))));
    }

    private static LootPool.Builder carrying(Block block, DataComponentType<?>... carried) {
        CopyComponentsFunction.Builder taken = CopyComponentsFunction.copyComponents(CopyComponentsFunction.Source.BLOCK_ENTITY)
                .include(DataComponents.CUSTOM_NAME);
        for (DataComponentType<?> component : carried) {
            taken.include(component);
        }
        return LootPool.lootPool().setRolls(ConstantValue.exactly(1)).add(LootItem.lootTableItem(block).apply(taken));
    }

    /**
     * An ore drops its raw lump the way iron ore does (more with Fortune, itself with Silk
     * Touch); Rock Salt drops Salt the same way. A block of nine is a block and drops itself.
     */
    private void ores() {
        for (ModOres.Metal metal : ModOres.METALS) {
            add(metal.ore().get(), block -> createOreDrop(block, metal.raw().get()));
            add(metal.deepslateOre().get(), block -> createOreDrop(block, metal.raw().get()));
            dropSelf(metal.rawBlock().get());
            dropSelf(metal.block().get());
        }
        add(ModOres.ROCK_SALT.get(), block -> createOreDrop(block, ModOres.SALT.get()));
        dropSelf(ModOres.SALT_BLOCK.get());
    }

    /**
     * A pad block is as many pads as it has faces and gives every one back: one stack, a pad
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
                                                .hasProperty(LogicPadBlock.FACE_PROPERTIES.get(direction), true))))
                        .apply(SetItemCountFunction.setCount(ConstantValue.exactly(-1.0F), true)))));
    }

    @Override
    protected Iterable<Block> getKnownBlocks() {
        return ModBlocks.BLOCKS.getEntries().stream().map(holder -> (Block) holder.value()).toList();
    }
}
